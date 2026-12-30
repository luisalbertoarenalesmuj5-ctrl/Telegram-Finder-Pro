package com.example.domain

import com.example.data.model.EntityType
import java.io.IOException
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class LiveTelegramResult(
    val username: String,
    val title: String,
    val description: String,
    val telegramLink: String,
    val entityType: EntityType,
    val memberLabel: String,
    val photoUrl: String? = null,
    val isTelegramVerified: Boolean = false,
)

data class LiveSearchResponse(
    val query: String,
    val results: List<LiveTelegramResult>,
    val webIndexReachable: Boolean,
    val errorMessage: String? = null,
)

sealed interface LiveSearchState {
    data object Idle : LiveSearchState
    data class Loading(val query: String) : LiveSearchState
    data class Success(val response: LiveSearchResponse) : LiveSearchState
    data class Error(val query: String, val message: String) : LiveSearchState
}

/**
 * Discovers real public Telegram groups and channels live over HTTPS:
 * 1. Direct verification against https://t.me/<handle> (OpenGraph + member/subscriber metadata).
 * 2. Live public web index query restricted strictly to site:t.me (no API key required).
 *
 * Never invents or simulates Telegram groups. Only returns entries confirmed live from t.me.
 */
class TelegramLiveSearchService(
    private val client: OkHttpClient = defaultHttpClient(),
) {
    private val handleRegex = Regex("^[A-Za-z][A-Za-z0-9_]{3,31}$")
    private val tmeLinkInHtmlRegex = Regex(
        """(?:https?://)?(?:www\.)?t\.me/(?:s/)?([A-Za-z][A-Za-z0-9_]{3,31})(?=[^A-Za-z0-9_]|$)""",
        RegexOption.IGNORE_CASE,
    )
    private val ddgRedirectRegex = Regex(
        """uddg=([^&"'<>]+)""",
        RegexOption.IGNORE_CASE,
    )
    private val ogTitleRegex = Regex(
        """<meta\s+property=["']og:title["']\s+content=["']([^"']*)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val ogDescRegex = Regex(
        """<meta\s+property=["']og:description["']\s+content=["']([^"']*)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val ogImageRegex = Regex(
        """<meta\s+property=["']og:image["']\s+content=["']([^"']*)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val pageExtraRegex = Regex(
        """<div\s+class=["']tgme_page_extra["'][^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val pageTitleRegex = Regex(
        """<div\s+class=["']tgme_page_title["'][^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val htmlTagRegex = Regex("<[^>]+>")

    private val reservedHandles = setOf(
        "share", "joinchat", "proxy", "addstickers", "addemoji", "iv", "s", "boost",
        "nft", "socks", "login", "auth", "contact", "faq", "tos", "privacy", "dl",
        "confirmphone", "setlanguage", "addtheme", "bg", "invoice", "c", "m",
    )

    suspend fun searchRealGroups(rawQuery: String): LiveSearchResponse = withContext(Dispatchers.IO) {
        val cleanQuery = rawQuery.trim()
        require(cleanQuery.length >= 2) { "Escribe al menos 2 caracteres para buscar en Telegram." }

        val candidateHandles = LinkedHashSet<String>()

        // 1. If the user entered a direct link or @handle, check that exact handle first.
        val parsedDirect = SecurityValidator.parseAndValidateTelegramLink(cleanQuery).getOrNull()
        if (parsedDirect != null && !parsedDirect.isInviteLink) {
            candidateHandles.add(parsedDirect.username)
        }

        // 2. Query real public web search index for site:t.me matching the user's keywords.
        var webIndexReachable = false
        var webError: String? = null
        if (parsedDirect == null) {
            try {
                val discovered = discoverHandlesFromPublicSearch(cleanQuery)
                webIndexReachable = true
                candidateHandles.addAll(discovered)
            } catch (e: Exception) {
                webError = e.message
            }
        } else {
            webIndexReachable = true
        }

        // 3. Also derive clean direct handle candidates from the query terms (no invention — verified live on t.me).
        deriveDirectHandleCandidates(cleanQuery).forEach { candidateHandles.add(it) }

        val cappedCandidates = candidateHandles
            .filter { isValidCandidateHandle(it) }
            .take(MAX_CANDIDATES_TO_VERIFY)

        // 4. Verify every candidate live directly against https://t.me/<handle>.
        val verifiedResults = coroutineScope {
            cappedCandidates.map { handle ->
                async(Dispatchers.IO) {
                    runCatching { fetchAndVerifyTelegramHandle(handle) }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }

        // Deduplicate by lowercase username and sort verified + popular first.
        val uniqueResults = verifiedResults
            .distinctBy { it.username.lowercase() }
            .sortedWith(
                compareByDescending<LiveTelegramResult> { it.isTelegramVerified }
                    .thenByDescending { extractNumericCount(it.memberLabel) }
            )

        LiveSearchResponse(
            query = cleanQuery,
            results = uniqueResults,
            webIndexReachable = webIndexReachable,
            errorMessage = if (uniqueResults.isEmpty() && !webIndexReachable) {
                "No se pudo conectar al índice web de búsqueda (${webError ?: "sin respuesta"}). Prueba escribiendo un @usuario o enlace t.me directo."
            } else {
                null
            },
        )
    }

    suspend fun fetchAndVerifyTelegramHandle(rawInput: String): LiveTelegramResult? = withContext(Dispatchers.IO) {
        val handle = rawInput.trim()
            .removePrefix("https://t.me/")
            .removePrefix("https://telegram.me/")
            .removePrefix("t.me/")
            .removePrefix("s/")
            .removePrefix("@")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')

        if (!isValidCandidateHandle(handle)) return@withContext null

        val targetUrl = "https://t.me/$handle"
        val request = Request.Builder()
            .url(targetUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            // Ensure we did not follow a redirect to an untrusted host.
            if (!response.request.url.host.equals("t.me", ignoreCase = true)) {
                return@withContext null
            }
            val html = readLimitedBody(response) ?: return@withContext null
            parseTelegramPageHtml(handle, targetUrl, html)
        }
    }

    private fun discoverHandlesFromPublicSearch(query: String): List<String> {
        val encoded = URLEncoder.encode("site:t.me $query", "UTF-8")
        val searchUrl = "https://html.duckduckgo.com/html/?q=$encoded"
        val request = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
            .build()

        val found = LinkedHashSet<String>()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val html = readLimitedBody(response) ?: return emptyList()

            // First decode DuckDuckGo redirect targets (`uddg=https%3A%2F%2Ft.me%2F...`)
            ddgRedirectRegex.findAll(html).forEach { match ->
                val decodedUrl = runCatching {
                    java.net.URLDecoder.decode(match.groupValues[1], "UTF-8")
                }.getOrDefault("")
                extractHandleFromUrl(decodedUrl)?.let { found.add(it) }
            }

            // Also scan direct visible t.me references
            tmeLinkInHtmlRegex.findAll(html).forEach { match ->
                val candidate = match.groupValues[1]
                if (isValidCandidateHandle(candidate)) {
                    found.add(candidate)
                }
            }
        }
        return found.toList()
    }

    private fun parseTelegramPageHtml(
        handle: String,
        canonicalUrl: String,
        html: String,
    ): LiveTelegramResult? {
        val extraRaw = pageExtraRegex.find(html)?.groupValues?.get(1) ?: return null
        val extraText = stripTagsAndDecode(extraRaw).trim()
        val extraLower = extraText.lowercase()

        // Only accept real public GROUPS or CHANNELS (reject personal user profiles starting with @handle).
        val isChannel = extraLower.contains("subscriber") || extraLower.contains("suscriptor")
        val isGroup = extraLower.contains("member") || extraLower.contains("miembro") || extraLower.contains("online")
        if (!isChannel && !isGroup) return null

        val entityType = if (isChannel) EntityType.CHANNEL else EntityType.GROUP
        val memberLabel = localizeMemberCount(extraText, isChannel)

        val rawTitle = ogTitleRegex.find(html)?.groupValues?.get(1)
            ?: pageTitleRegex.find(html)?.groupValues?.get(1)
            ?: handle
        val cleanTitle = stripTagsAndDecode(rawTitle)
            .removePrefix("Telegram: Contact @")
            .trim()
            .ifBlank { handle }
            .take(80)

        val rawDesc = ogDescRegex.find(html)?.groupValues?.get(1).orEmpty()
        val cleanDesc = stripTagsAndDecode(rawDesc)
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(600)
            .ifBlank {
                if (isChannel) "Canal público verificado en Telegram (@$handle)."
                else "Grupo público verificado en Telegram (@$handle)."
            }

        val ogImage = ogImageRegex.find(html)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.startsWith("https://") && !it.contains("t_logo_2x") && it.length <= 500 }

        val isVerified = html.contains("verified-icon", ignoreCase = true)

        return LiveTelegramResult(
            username = handle,
            title = cleanTitle,
            description = cleanDesc,
            telegramLink = canonicalUrl,
            entityType = entityType,
            memberLabel = memberLabel,
            photoUrl = ogImage,
            isTelegramVerified = isVerified,
        )
    }

    private fun extractHandleFromUrl(url: String): String? {
        if (!url.contains("t.me/", ignoreCase = true)) return null
        val match = tmeLinkInHtmlRegex.find(url) ?: return null
        val handle = match.groupValues[1]
        return handle.takeIf { isValidCandidateHandle(it) }
    }

    private fun deriveDirectHandleCandidates(query: String): List<String> {
        val normalized = Normalizer.normalize(query.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9\\s_]"), " ")
            .trim()

        val words = normalized.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()

        val out = LinkedHashSet<String>()
        val joined = words.joinToString("")
        val underscored = words.joinToString("_")
        if (isValidCandidateHandle(joined)) out.add(joined)
        if (isValidCandidateHandle(underscored)) out.add(underscored)
        if (words.size >= 2) {
            words.forEach { w -> if (isValidCandidateHandle(w)) out.add(w) }
        }
        return out.toList()
    }

    private fun isValidCandidateHandle(handle: String): Boolean {
        val h = handle.trim()
        if (!handleRegex.matches(h)) return false
        val lower = h.lowercase()
        if (lower in reservedHandles) return false
        if (lower.endsWith("bot")) return false
        return true
    }

    private fun localizeMemberCount(raw: String, isChannel: Boolean): String {
        val cleaned = raw.replace(Regex("\\s+"), " ").trim()
        val numberPart = Regex("[0-9][0-9\\s.,]*").find(cleaned)?.value?.trim().orEmpty()
        return if (numberPart.isNotEmpty()) {
            if (isChannel) "$numberPart suscriptores" else "$numberPart miembros"
        } else {
            if (isChannel) "Canal público" else "Grupo público"
        }
    }

    private fun extractNumericCount(label: String): Long {
        val digits = label.filter { it.isDigit() }
        return digits.toLongOrNull() ?: 0L
    }

    private fun stripTagsAndDecode(raw: String): String {
        val noTags = htmlTagRegex.replace(raw, "")
        return noTags
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("&#(\\d+);")) { match ->
                val code = match.groupValues[1].toIntOrNull()
                if (code != null && code in 32..0x10FFFF) {
                    String(Character.toChars(code))
                } else {
                    ""
                }
            }
            .replace(Regex("&#x([0-9a-fA-F]+);")) { match ->
                val code = match.groupValues[1].toIntOrNull(16)
                if (code != null && code in 32..0x10FFFF) {
                    String(Character.toChars(code))
                } else {
                    ""
                }
            }
    }

    private fun readLimitedBody(response: okhttp3.Response): String? {
        val body = response.body ?: return null
        val source = body.source()
        source.request(MAX_BODY_BYTES)
        val bytes = source.buffer.readByteArray(minOf(source.buffer.size, MAX_BODY_BYTES))
        return bytes.toString(Charsets.UTF_8)
    }

    private companion object {
        const val MAX_BODY_BYTES = 262_144L // 256 KB safety limit
        const val MAX_CANDIDATES_TO_VERIFY = 12
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
