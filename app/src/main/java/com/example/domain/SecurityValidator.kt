package com.example.domain

import java.text.Normalizer

data class ValidatedTelegramLink(
    val normalizedUrl: String,
    val username: String,
    val isInviteLink: Boolean,
)

data class SecurityAnalysisResult(
    val isLinkValid: Boolean,
    val linkError: String? = null,
    val normalizedLink: ValidatedTelegramLink? = null,
    val riskScore: Int,
    val riskFlags: List<String>,
    val isBlocked: Boolean,
) {
    val riskLevelLabel: String
        get() = when {
            isBlocked -> "Bloqueado"
            riskScore >= 55 -> "Riesgo alto"
            riskScore >= 25 -> "Revisar"
            else -> "Seguro"
        }
}

object SecurityValidator {
    private val handleRegex = Regex("^[A-Za-z][A-Za-z0-9_]{3,31}$")
    private val inviteRegex = Regex("^\\+[A-Za-z0-9_\\-]{8,64}$")
    private val legacyJoinRegex = Regex("^joinchat/([A-Za-z0-9_\\-]{8,64})$")
    private val firestoreLinkRegex = Regex("^https://t\\.me/[A-Za-z0-9_+\\-]{4,128}$")
    private val embeddedUrlRegex = Regex("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+", RegexOption.IGNORE_CASE)

    private val shortenerDomains = listOf(
        "bit.ly", "tinyurl.com", "t.co", "cutt.ly", "rb.gy", "is.gd", "shorturl.at", "ow.ly", "goo.gl"
    )

    private val suspiciousTlds = listOf(".xyz", ".tk", ".ml", ".ga", ".cf", ".gq", ".top", ".click")

    private val scamPatterns = listOf(
        "doblar dinero" to "Promesa de dinero rápido",
        "duplicar bitcoin" to "Posible estafa cripto",
        "double crypto" to "Posible estafa cripto",
        "free money" to "Promesa engañosa",
        "ganar 1000 diarios" to "Promesa financiera irreal",
        "hackear whatsapp" to "Contenido malicioso",
        "hackear cuenta" to "Contenido malicioso",
        "carding" to "Actividad fraudulenta",
        "binning" to "Actividad fraudulenta",
        "clonar tarjeta" to "Actividad fraudulenta",
        "phishing" to "Riesgo de phishing",
        "giveaway gratis" to "Posible sorteo falso",
        "enviar seed phrase" to "Robo de credenciales",
        "frase semilla" to "Robo de credenciales",
    )

    private val spamPhrases = listOf(
        "entra ya!!!",
        "gana ya",
        "100% garantizado",
        "sin inversion",
        "unete rapido antes que cierre",
    )

    fun parseAndValidateTelegramLink(rawInput: String): Result<ValidatedTelegramLink> {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Ingresa un enlace de Telegram válido (ej. https://t.me/mi_grupo)."))
        }

        val lower = cleaned.lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:")) {
            return Result.failure(IllegalArgumentException("Esquema de enlace bloqueado por seguridad."))
        }

        if (shortenerDomains.any { lower.contains(it) }) {
            return Result.failure(IllegalArgumentException("No se permiten acortadores de enlaces por seguridad."))
        }

        if (lower.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("Usa únicamente enlaces seguros HTTPS (https://t.me/...)."))
        }

        val candidate = when {
            cleaned.startsWith("@") -> "https://t.me/${cleaned.removePrefix("@")}"
            lower.startsWith("https://telegram.me/") -> "https://t.me/${cleaned.substringAfter("telegram.me/").trimEnd('/')}"
            lower.startsWith("https://t.me/") -> "https://t.me/${cleaned.substringAfter("t.me/").substringBefore('?').substringBefore('#').trimEnd('/')}"
            lower.startsWith("t.me/") -> "https://t.me/${cleaned.substringAfter("t.me/").substringBefore('?').substringBefore('#').trimEnd('/')}"
            lower.startsWith("telegram.me/") -> "https://t.me/${cleaned.substringAfter("telegram.me/").substringBefore('?').substringBefore('#').trimEnd('/')}"
            else -> return Result.failure(IllegalArgumentException("Solo se aceptan enlaces oficiales https://t.me/ o @usuario."))
        }

        val pathPart = candidate.removePrefix("https://t.me/")
        if (pathPart.contains("@") || pathPart.contains("..")) {
            return Result.failure(IllegalArgumentException("El enlace contiene caracteres sospechosos."))
        }

        // Convert legacy joinchat to canonical +hash so Firestore regex matches cleanly
        val legacyMatch = legacyJoinRegex.matchEntire(pathPart)
        if (legacyMatch != null) {
            val inviteHash = legacyMatch.groupValues[1]
            val normalized = "https://t.me/+$inviteHash"
            if (!firestoreLinkRegex.matches(normalized)) {
                return Result.failure(IllegalArgumentException("Formato de invitación inválido."))
            }
            return Result.success(ValidatedTelegramLink(normalized, "invite_${inviteHash.take(8)}", true))
        }

        if (inviteRegex.matches(pathPart)) {
            if (!firestoreLinkRegex.matches(candidate)) {
                return Result.failure(IllegalArgumentException("Enlace de invitación demasiado largo o inválido."))
            }
            return Result.success(ValidatedTelegramLink(candidate, "invite_${pathPart.removePrefix("+").take(8)}", true))
        }

        if (!handleRegex.matches(pathPart)) {
            return Result.failure(IllegalArgumentException("Usuario inválido: usa 4-32 letras, números o guión bajo."))
        }

        return Result.success(ValidatedTelegramLink(candidate, pathPart, false))
    }

    fun isSafeExternalTelegramUrl(url: String): Boolean {
        val trimmed = url.trim()
        return firestoreLinkRegex.matches(trimmed) &&
            !trimmed.contains("..") &&
            !shortenerDomains.any { trimmed.lowercase().contains(it) }
    }

    fun analyzeSubmission(
        name: String,
        description: String,
        rawLink: String,
        keywordsText: String,
    ): SecurityAnalysisResult {
        val linkResult = parseAndValidateTelegramLink(rawLink)
        val flags = mutableListOf<String>()
        var score = 0

        if (linkResult.isFailure) {
            flags.add("Enlace Telegram inválido")
            score += 45
        }

        val combinedNormalized = normalizeForScan("$name $description $keywordsText")

        scamPatterns.forEach { (term, reason) ->
            if (combinedNormalized.contains(term) && flags.none { it == reason }) {
                flags.add(reason)
                score += 40
            }
        }

        spamPhrases.forEach { phrase ->
            if (combinedNormalized.contains(normalizeForScan(phrase)) && flags.none { it == "Patrón de spam detectado" }) {
                flags.add("Patrón de spam detectado")
                score += 18
            }
        }

        // Check excessive external URLs inside description
        val embeddedUrls = embeddedUrlRegex.findAll(description).map { it.value.lowercase() }.toList()
        val nonTelegramUrls = embeddedUrls.filterNot { it.startsWith("https://t.me/") || it.startsWith("https://telegram.org/") }
        if (nonTelegramUrls.size >= 2) {
            flags.add("Múltiples enlaces externos en descripción")
            score += 20
        }
        if (nonTelegramUrls.any { url -> shortenerDomains.any { url.contains(it) } }) {
            flags.add("Acortador sospechoso en descripción")
            score += 35
        }
        if (nonTelegramUrls.any { url -> suspiciousTlds.any { url.contains(it) } }) {
            flags.add("Dominio externo poco confiable")
            score += 25
        }

        // Excessive uppercase check
        val letters = name.filter { it.isLetter() }
        if (letters.length >= 8 && letters.count { it.isUpperCase() }.toFloat() / letters.length > 0.85f) {
            flags.add("Exceso de mayúsculas en el título")
            score += 12
        }

        // Repeated punctuation check
        if (name.contains("!!!") || description.contains("!!!!")) {
            flags.add("Puntuación repetitiva típica de spam")
            score += 10
        }

        // Too many identical words
        val words = description.lowercase().split(Regex("\\s+")).filter { it.length > 3 }
        if (words.size >= 12) {
            val uniqueRatio = words.toSet().size.toFloat() / words.size
            if (uniqueRatio < 0.42f) {
                flags.add("Texto altamente repetitivo")
                score += 20
            }
        }

        val cappedScore = score.coerceIn(0, 100)
        val blocked = linkResult.isFailure || cappedScore >= 80

        return SecurityAnalysisResult(
            isLinkValid = linkResult.isSuccess,
            linkError = linkResult.exceptionOrNull()?.message,
            normalizedLink = linkResult.getOrNull(),
            riskScore = cappedScore,
            riskFlags = flags.take(10),
            isBlocked = blocked,
        )
    }

    fun parseKeywords(raw: String): List<String> {
        return raw.split(',', ';', '\n')
            .map { it.trim().lowercase().removePrefix("#").take(30) }
            .filter { it.length >= 2 }
            .distinct()
            .take(10)
    }

    private fun normalizeForScan(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase()
    }
}
