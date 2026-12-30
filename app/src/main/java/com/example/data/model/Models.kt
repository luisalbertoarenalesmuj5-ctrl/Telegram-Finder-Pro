package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class EntityType(val label: String) {
    GROUP("Grupo"),
    CHANNEL("Canal");

    companion object {
        fun fromRaw(raw: String?): EntityType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GROUP
    }
}

enum class GroupStatus(val raw: String, val label: String) {
    PENDING("pending", "Pendiente"),
    APPROVED("approved", "Aprobado"),
    REJECTED("rejected", "Rechazado");

    companion object {
        fun fromRaw(raw: String?): GroupStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class ReportReason(val label: String) {
    SPAM("Spam o publicidad excesiva"),
    SCAM("Posible estafa o fraude"),
    SUSPICIOUS_LINK("Enlace sospechoso / phishing"),
    INAPPROPRIATE("Contenido inapropiado"),
    BROKEN_LINK("Enlace caído o inválido"),
    OTHER("Otro motivo");

    companion object {
        fun fromRaw(raw: String?): ReportReason =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class ReportStatus(val raw: String, val label: String) {
    OPEN("open", "Abierto"),
    RESOLVED("resolved", "Resuelto"),
    DISMISSED("dismissed", "Descartado");

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class SortOption(val label: String) {
    RELEVANCE("Relevancia"),
    POPULARITY("Popularidad"),
    RECENT("Más recientes"),
}

@Keep
@IgnoreExtraProperties
data class TelegramGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "other",
    val country: String = "GLOBAL",
    val language: String = "es",
    val telegramLink: String = "",
    val username: String = "",
    val keywords: List<String> = emptyList(),
    val entityType: String = EntityType.GROUP.name,
    val ownerId: String = "",
    val ownerName: String = "",
    val status: String = GroupStatus.PENDING.raw,
    val moderationNote: String? = null,
    val riskScore: Long = 0L,
    val riskFlags: List<String> = emptyList(),
    val visitsCount: Long = 0L,
    val reportsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedEntityType: EntityType get() = EntityType.fromRaw(entityType)
    val parsedStatus: GroupStatus get() = GroupStatus.fromRaw(status)
    val safeRiskScore: Int get() = riskScore.toInt().coerceIn(0, 100)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val preferredTheme: String = "DARK",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FavoriteGroup(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val category: String = "other",
    val country: String = "GLOBAL",
    val telegramLink: String = "",
    val entityType: String = EntityType.GROUP.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SearchHistoryEntry(
    @DocumentId val id: String = "",
    val query: String = "",
    val category: String = "ALL",
    val country: String = "ALL",
    val language: String = "ALL",
    val resultCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GroupReport(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val reporterId: String = "",
    val reason: String = ReportReason.SPAM.name,
    val details: String = "",
    val status: String = ReportStatus.OPEN.raw,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedReason: ReportReason get() = ReportReason.fromRaw(reason)
    val parsedStatus: ReportStatus get() = ReportStatus.fromRaw(status)
}

data class SearchFilters(
    val query: String = "",
    val category: String = "ALL",
    val country: String = "ALL",
    val language: String = "ALL",
    val entityType: String = "ALL",
    val sortBy: SortOption = SortOption.RELEVANCE,
) {
    val activeFilterCount: Int
        get() = listOf(
            category != "ALL",
            country != "ALL",
            language != "ALL",
            entityType != "ALL",
        ).count { it }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
