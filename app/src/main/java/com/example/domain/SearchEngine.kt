package com.example.domain

import com.example.data.model.DirectoryCatalog
import com.example.data.model.FavoriteGroup
import com.example.data.model.SearchFilters
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.SortOption
import com.example.data.model.TelegramGroup
import com.google.firebase.Timestamp
import java.text.Normalizer

object SearchEngine {

    fun filterAndSort(
        groups: List<TelegramGroup>,
        filters: SearchFilters,
    ): List<TelegramGroup> {
        val queryNormalized = normalize(filters.query)
        val tokens = queryNormalized.split(Regex("\\s+")).filter { it.isNotBlank() }

        val filtered = groups.filter { group ->
            val catOk = filters.category == DirectoryCatalog.ALL || group.category == filters.category
            val countryOk = filters.country == DirectoryCatalog.ALL || group.country.equals(filters.country, ignoreCase = true)
            val langOk = filters.language == DirectoryCatalog.ALL || group.language.equals(filters.language, ignoreCase = true)
            val typeOk = filters.entityType == DirectoryCatalog.ALL || group.entityType.equals(filters.entityType, ignoreCase = true)
            val matchScore = if (tokens.isEmpty()) 1 else computeRelevanceScore(group, queryNormalized, tokens)
            catOk && countryOk && langOk && typeOk && matchScore > 0
        }

        return when (filters.sortBy) {
            SortOption.RELEVANCE -> {
                if (tokens.isEmpty()) {
                    filtered.sortedWith(
                        compareByDescending<TelegramGroup> { it.visitsCount }
                            .thenBy { it.safeRiskScore }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                } else {
                    filtered.sortedWith(
                        compareByDescending<TelegramGroup> { computeRelevanceScore(it, queryNormalized, tokens) }
                            .thenByDescending { it.visitsCount }
                            .thenBy { it.safeRiskScore }
                    )
                }
            }
            SortOption.POPULARITY -> {
                filtered.sortedWith(
                    compareByDescending<TelegramGroup> { it.visitsCount }
                        .thenBy { it.safeRiskScore }
                )
            }
            SortOption.RECENT -> {
                filtered.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
        }
    }

    fun recommendGroups(
        allApproved: List<TelegramGroup>,
        favorites: List<FavoriteGroup>,
        history: List<SearchHistoryEntry>,
        limit: Int = 8,
    ): List<TelegramGroup> {
        if (allApproved.isEmpty()) return emptyList()

        val favoriteIds = favorites.map { it.groupId }.toSet()
        val preferredCategories = favorites.map { it.category }.toMutableSet()
        val preferredCountries = favorites.map { it.country }.toMutableSet()
        val recentTerms = history
            .take(12)
            .flatMap { normalize(it.query).split(Regex("\\s+")) }
            .filter { it.length >= 3 }
            .toSet()

        history.take(8).forEach {
            if (it.category != DirectoryCatalog.ALL) preferredCategories.add(it.category)
            if (it.country != DirectoryCatalog.ALL) preferredCountries.add(it.country)
        }

        return allApproved
            .filter { it.safeRiskScore < 55 }
            .sortedByDescending { group ->
                var score = 0.0
                if (group.category in preferredCategories) score += 28.0
                if (group.country in preferredCountries) score += 18.0
                if (group.id !in favoriteIds) score += 6.0
                val haystack = normalize("${group.name} ${group.description} ${group.keywords.joinToString(" ")}")
                score += recentTerms.count { haystack.contains(it) } * 14.0
                score += (group.visitsCount.coerceAtMost(500L) / 10.0)
                score += ((100 - group.safeRiskScore) * 0.2)
                score
            }
            .take(limit)
    }

    private fun computeRelevanceScore(
        group: TelegramGroup,
        fullQuery: String,
        tokens: List<String>,
    ): Int {
        val nameN = normalize(group.name)
        val userN = normalize(group.username)
        val descN = normalize(group.description)
        val keywordsN = group.keywords.map { normalize(it) }
        val categoryLabelN = normalize(DirectoryCatalog.categoryById(group.category).label)
        val countryNameN = normalize(DirectoryCatalog.countryByCode(group.country).name)

        var score = 0
        if (nameN.contains(fullQuery)) score += 60
        if (userN.contains(fullQuery)) score += 50
        if (keywordsN.any { it == fullQuery }) score += 45

        var matchedAll = true
        for (token in tokens) {
            var tokenMatched = false
            if (nameN.contains(token)) { score += 25; tokenMatched = true }
            if (userN.contains(token)) { score += 20; tokenMatched = true }
            if (keywordsN.any { it.contains(token) }) { score += 18; tokenMatched = true }
            if (categoryLabelN.contains(token)) { score += 12; tokenMatched = true }
            if (countryNameN.contains(token)) { score += 12; tokenMatched = true }
            if (descN.contains(token)) { score += 8; tokenMatched = true }
            if (!tokenMatched) matchedAll = false
        }

        return if (matchedAll) score else 0
    }

    private fun normalize(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase()
    }
}
