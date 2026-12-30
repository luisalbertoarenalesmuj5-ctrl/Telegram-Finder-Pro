package com.example.data

import com.example.data.model.EntityType
import com.example.data.model.FavoriteGroup
import com.example.data.model.GroupReport
import com.example.data.model.GroupStatus
import com.example.data.model.OfficialChannelTemplate
import com.example.data.model.ReportReason
import com.example.data.model.ReportStatus
import com.example.data.model.SearchFilters
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.TelegramGroup
import com.example.domain.SecurityValidator
import com.example.ui.theme.ThemePreference
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val BOOTSTRAPPED_ADMIN_EMAIL = "leomessimuj@gmail.com"

class TelegramFinderRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val groupsCol = db.collection("telegram_groups")
    private val reportsCol = db.collection("reports")
    private val adminsCol = db.collection("admins")

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Debes iniciar sesión con Google para continuar.")
        }
        return uid
    }

    private fun isBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        if (userId.isBlank()) return false
        if (isBootstrappedAdmin()) return true
        return try {
            adminsCol.document(userId).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$userId")
            false
        }
    }

    fun observeApprovedGroups(ownerUidForLogging: String): Flow<List<TelegramGroup>> = flow {
        val path = "telegram_groups"
        emitAll(
            groupsCol
                .whereEqualTo("status", GroupStatus.APPROVED.raw)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TelegramGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.visitsCount }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, ownerUidForLogging)
                    throw error
                }
        )
    }

    fun observeMySubmissions(userId: String): Flow<List<TelegramGroup>> = flow {
        val path = "telegram_groups"
        emitAll(
            groupsCol
                .whereEqualTo("ownerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TelegramGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeAllGroupsForAdmin(adminUid: String): Flow<List<TelegramGroup>> = flow {
        val path = "telegram_groups"
        emitAll(
            groupsCol
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TelegramGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, adminUid)
                    throw error
                }
        )
    }

    fun observeReportsForAdmin(adminUid: String): Flow<List<GroupReport>> = flow {
        val path = "reports"
        emitAll(
            reportsCol
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GroupReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, adminUid)
                    throw error
                }
        )
    }

    fun observeFavorites(userId: String): Flow<List<FavoriteGroup>> = flow {
        val path = "users/$userId/favorites"
        emitAll(
            db.collection("users").document(userId).collection("favorites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FavoriteGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeSearchHistory(userId: String): Flow<List<SearchHistoryEntry>> = flow {
        val path = "users/$userId/search_history"
        emitAll(
            db.collection("users").document(userId).collection("search_history")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SearchHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }.take(25)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun syncUserProfile(
        displayName: String,
        email: String,
        photoUrl: String?,
        preferredTheme: ThemePreference,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "users/$uid/profile/info"
        return try {
            val docRef = db.collection("users").document(uid).collection("profile").document("info")
            val exists = docRef.get().await().exists()
            val safeName = displayName.trim().ifBlank { "Usuario" }.take(80)
            val safeEmail = email.trim().ifBlank { "usuario@local" }.take(160)
            val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 }

            if (!exists) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    put("email", safeEmail)
                    cleanPhoto?.let { put("photoUrl", it) }
                    put("preferredTheme", preferredTheme.name)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", safeName)
                    put("email", safeEmail)
                    cleanPhoto?.let { put("photoUrl", it) }
                    put("preferredTheme", preferredTheme.name)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileTheme(themePreference: ThemePreference): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "users/$uid/profile/info"
        return try {
            db.collection("users").document(uid).collection("profile").document("info")
                .update(
                    mapOf(
                        "preferredTheme" to themePreference.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitGroup(
        name: String,
        description: String,
        category: String,
        country: String,
        language: String,
        rawLink: String,
        keywordsRaw: String,
        entityType: EntityType,
        ownerName: String,
        approveImmediately: Boolean,
        isAdmin: Boolean,
    ): Result<GroupStatus> {
        var docPath = "telegram_groups"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanDesc = description.trim()
            require(cleanName.length in 3..80) { "El nombre debe tener entre 3 y 80 caracteres." }
            require(cleanDesc.length in 10..600) { "La descripción debe tener entre 10 y 600 caracteres." }

            val analysis = SecurityValidator.analyzeSubmission(cleanName, cleanDesc, rawLink, keywordsRaw)
            require(analysis.isLinkValid && analysis.normalizedLink != null) {
                analysis.linkError ?: "Enlace de Telegram inválido."
            }
            require(!analysis.isBlocked) {
                "Publicación bloqueada por seguridad: ${analysis.riskFlags.joinToString(", ")}."
            }

            val keywords = SecurityValidator.parseKeywords(keywordsRaw)
            val status = if (isAdmin && approveImmediately) GroupStatus.APPROVED else GroupStatus.PENDING
            val docRef = groupsCol.document()
            docPath = docRef.path

            val payload = mapOf(
                "name" to cleanName,
                "description" to cleanDesc,
                "category" to category.take(32),
                "country" to country.take(16),
                "language" to language.take(16),
                "telegramLink" to analysis.normalizedLink.normalizedUrl,
                "username" to analysis.normalizedLink.username,
                "keywords" to keywords,
                "entityType" to entityType.name,
                "ownerId" to uid,
                "ownerName" to ownerName.trim().ifBlank { "Miembro" }.take(80),
                "status" to status.raw,
                "riskScore" to analysis.riskScore.toLong(),
                "riskFlags" to analysis.riskFlags,
                "visitsCount" to 0L,
                "reportsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOwnGroup(
        groupId: String,
        name: String,
        description: String,
        category: String,
        country: String,
        language: String,
        rawLink: String,
        keywordsRaw: String,
        entityType: EntityType,
        isAdmin: Boolean,
        keepStatus: GroupStatus? = null,
    ): Result<Unit> {
        val docPath = "telegram_groups/$groupId"
        return try {
            requireUserId()
            require(groupId.isNotBlank()) { "ID inválido." }
            val cleanName = name.trim()
            val cleanDesc = description.trim()
            require(cleanName.length in 3..80) { "El nombre debe tener entre 3 y 80 caracteres." }
            require(cleanDesc.length in 10..600) { "La descripción debe tener entre 10 y 600 caracteres." }

            val analysis = SecurityValidator.analyzeSubmission(cleanName, cleanDesc, rawLink, keywordsRaw)
            require(analysis.isLinkValid && analysis.normalizedLink != null) {
                analysis.linkError ?: "Enlace de Telegram inválido."
            }
            require(!analysis.isBlocked) {
                "Actualización bloqueada por seguridad: ${analysis.riskFlags.joinToString(", ")}."
            }

            val nextStatus = if (isAdmin && keepStatus != null) keepStatus else GroupStatus.PENDING
            val updates = mapOf(
                "name" to cleanName,
                "description" to cleanDesc,
                "category" to category.take(32),
                "country" to country.take(16),
                "language" to language.take(16),
                "telegramLink" to analysis.normalizedLink.normalizedUrl,
                "username" to analysis.normalizedLink.username,
                "keywords" to SecurityValidator.parseKeywords(keywordsRaw),
                "entityType" to entityType.name,
                "status" to nextStatus.raw,
                "riskScore" to analysis.riskScore.toLong(),
                "riskFlags" to analysis.riskFlags,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            groupsCol.document(groupId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun moderateGroup(
        groupId: String,
        newStatus: GroupStatus,
        note: String? = null,
    ): Result<Unit> {
        val docPath = "telegram_groups/$groupId"
        return try {
            requireUserId()
            val cleanNote = note?.trim()?.take(300)
            val updates = buildMap<String, Any> {
                put("status", newStatus.raw)
                if (!cleanNote.isNullOrEmpty()) {
                    put("moderationNote", cleanNote)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            groupsCol.document(groupId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(groupId: String): Result<Unit> {
        val docPath = "telegram_groups/$groupId"
        return try {
            requireUserId()
            groupsCol.document(groupId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementVisitCount(groupId: String): Result<Unit> {
        val docPath = "telegram_groups/$groupId"
        return try {
            requireUserId()
            groupsCol.document(groupId).update(
                mapOf(
                    "visitsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        group: TelegramGroup,
        reason: ReportReason,
        details: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión para reportar."))
        val reportId = "${group.id}_$uid"
        val reportPath = "reports/$reportId"
        return try {
            val cleanDetails = details.trim().take(400)
            val existingReport = reportsCol.document(reportId).get().await()
            if (existingReport.exists()) {
                return Result.failure(IllegalStateException("Ya enviaste un reporte para este grupo."))
            }

            val batch = db.batch()
            val reportRef = reportsCol.document(reportId)
            val groupRef = groupsCol.document(group.id)

            batch.set(
                reportRef,
                mapOf(
                    "groupId" to group.id,
                    "groupName" to group.name.take(80),
                    "reporterId" to uid,
                    "reason" to reason.name,
                    "details" to cleanDetails,
                    "status" to ReportStatus.OPEN.raw,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                groupRef,
                mapOf(
                    "reportsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reportPath)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, newStatus: ReportStatus): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            reportsCol.document(reportId).update(
                mapOf(
                    "status" to newStatus.raw,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(group: TelegramGroup, isCurrentlyFavorite: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Inicia sesión para guardar favoritos."))
        val path = "users/$uid/favorites/${group.id}"
        return try {
            val favRef = db.collection("users").document(uid).collection("favorites").document(group.id)
            if (isCurrentlyFavorite) {
                favRef.delete().await()
                Result.success(false)
            } else {
                favRef.set(
                    mapOf(
                        "groupId" to group.id,
                        "groupName" to group.name.take(80),
                        "category" to group.category.take(32),
                        "country" to group.country.take(16),
                        "telegramLink" to group.telegramLink,
                        "entityType" to group.entityType,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFavoriteById(groupId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "users/$uid/favorites/$groupId"
        return try {
            db.collection("users").document(uid).collection("favorites").document(groupId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordSearchHistory(filters: SearchFilters, resultCount: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val trimmedQuery = filters.query.trim()
        if (trimmedQuery.length < 2 && filters.activeFilterCount == 0) {
            return Result.success(Unit)
        }
        val colPath = "users/$uid/search_history"
        return try {
            val ref = db.collection("users").document(uid).collection("search_history").document()
            ref.set(
                mapOf(
                    "query" to trimmedQuery.take(120),
                    "category" to filters.category.take(32),
                    "country" to filters.country.take(16),
                    "language" to filters.language.take(16),
                    "resultCount" to resultCount.coerceAtLeast(0).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHistoryEntry(historyId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "users/$uid/search_history/$historyId"
        return try {
            db.collection("users").document(uid).collection("search_history").document(historyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSearchHistory(entries: List<SearchHistoryEntry>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val colPath = "users/$uid/search_history"
        return try {
            val batch = db.batch()
            val col = db.collection("users").document(uid).collection("search_history")
            entries.take(50).forEach { entry ->
                if (entry.id.isNotBlank()) {
                    batch.delete(col.document(entry.id))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }

    suspend fun registerOfficialChannel(
        template: OfficialChannelTemplate,
        ownerName: String,
    ): Result<Unit> {
        val docId = "official_${template.username.lowercase()}"
        val path = "telegram_groups/$docId"
        return try {
            val uid = requireUserId()
            val existing = groupsCol.document(docId).get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("Este canal oficial ya está registrado."))
            }
            groupsCol.document(docId).set(
                mapOf(
                    "name" to template.name,
                    "description" to template.description,
                    "category" to template.category,
                    "country" to template.country,
                    "language" to template.language,
                    "telegramLink" to template.telegramLink,
                    "username" to template.username,
                    "keywords" to template.keywords,
                    "entityType" to template.entityType.name,
                    "ownerId" to uid,
                    "ownerName" to ownerName.trim().ifBlank { "Admin" }.take(80),
                    "status" to GroupStatus.APPROVED.raw,
                    "moderationNote" to "Fuente oficial de Telegram verificada",
                    "riskScore" to 0L,
                    "riskFlags" to emptyList<String>(),
                    "visitsCount" to 0L,
                    "reportsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
