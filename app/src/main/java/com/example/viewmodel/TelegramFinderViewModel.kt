package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TelegramFinderRepository
import com.example.data.ThemePreferences
import com.example.data.friendlyFirestoreMessage
import com.example.data.model.EntityType
import com.example.data.model.FavoriteGroup
import com.example.data.model.GroupReport
import com.example.data.model.GroupStatus
import com.example.data.model.OfficialChannelTemplate
import com.example.data.model.ReportReason
import com.example.data.model.ReportStatus
import com.example.data.model.SearchFilters
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.SortOption
import com.example.data.model.TelegramGroup
import com.example.data.model.UiState
import com.example.domain.LiveSearchState
import com.example.domain.LiveTelegramResult
import com.example.domain.SearchEngine
import com.example.domain.SecurityValidator
import com.example.domain.TelegramLiveSearchService
import com.example.ui.theme.ThemePreference
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TelegramFinderViewModel(
    private val repository: TelegramFinderRepository,
    private val themePreferences: ThemePreferences,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String,
    val currentUserPhotoUrl: String?,
    private val liveSearchService: TelegramLiveSearchService = TelegramLiveSearchService(),
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _filters = MutableStateFlow(SearchFilters())
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()

    private val _liveSearchState = MutableStateFlow<LiveSearchState>(LiveSearchState.Idle)
    val liveSearchState: StateFlow<LiveSearchState> = _liveSearchState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private var lastSubmissionTimeMs = 0L
    private var liveSearchJob: Job? = null

    val themePreference: StateFlow<ThemePreference> = themePreferences.themePreference
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ThemePreference.DARK,
        )

    val approvedGroupsState: StateFlow<UiState<List<TelegramGroup>>> =
        repository.observeApprovedGroups(currentUserId)
            .map<List<TelegramGroup>, UiState<List<TelegramGroup>>> { UiState.Success(it) }
            .catch { emitError(it, "No se pudo cargar el directorio de grupos.") }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val mySubmissionsState: StateFlow<UiState<List<TelegramGroup>>> =
        repository.observeMySubmissions(currentUserId)
            .map<List<TelegramGroup>, UiState<List<TelegramGroup>>> { UiState.Success(it) }
            .catch { emitError(it, "No se pudieron cargar tus publicaciones.") }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val favoritesState: StateFlow<UiState<List<FavoriteGroup>>> =
        repository.observeFavorites(currentUserId)
            .map<List<FavoriteGroup>, UiState<List<FavoriteGroup>>> { UiState.Success(it) }
            .catch { emitError(it, "No se pudieron cargar tus favoritos.") }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val searchHistoryState: StateFlow<UiState<List<SearchHistoryEntry>>> =
        repository.observeSearchHistory(currentUserId)
            .map<List<SearchHistoryEntry>, UiState<List<SearchHistoryEntry>>> { UiState.Success(it) }
            .catch { emitError(it, "No se pudo cargar el historial.") }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val adminGroupsState: StateFlow<UiState<List<TelegramGroup>>> =
        _isAdmin.flatMapLatest { admin ->
            if (!admin) flowOf<UiState<List<TelegramGroup>>>(UiState.Success(emptyList()))
            else repository.observeAllGroupsForAdmin(currentUserId)
                .map<List<TelegramGroup>, UiState<List<TelegramGroup>>> { UiState.Success(it) }
                .catch { emitError(it, "No se pudo cargar la cola de moderación.") }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val adminReportsState: StateFlow<UiState<List<GroupReport>>> =
        _isAdmin.flatMapLatest { admin ->
            if (!admin) flowOf<UiState<List<GroupReport>>>(UiState.Success(emptyList()))
            else repository.observeReportsForAdmin(currentUserId)
                .map<List<GroupReport>, UiState<List<GroupReport>>> { UiState.Success(it) }
                .catch { emitError(it, "No se pudieron cargar los reportes.") }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val filteredGroups: StateFlow<List<TelegramGroup>> = combine(
        approvedGroupsState,
        _filters,
    ) { state, currentFilters ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        SearchEngine.filterAndSort(list, currentFilters)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList(),
    )

    val recommendedGroups: StateFlow<List<TelegramGroup>> = combine(
        approvedGroupsState,
        favoritesState,
        searchHistoryState,
    ) { groupsState, favState, histState ->
        val groups = (groupsState as? UiState.Success)?.data.orEmpty()
        val favs = (favState as? UiState.Success)?.data.orEmpty()
        val hist = (histState as? UiState.Success)?.data.orEmpty()
        SearchEngine.recommendGroups(groups, favs, hist)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList(),
    )

    val favoriteGroupIds: StateFlow<Set<String>> = favoritesState
        .map { state -> (state as? UiState.Success)?.data?.map { it.groupId }?.toSet().orEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptySet(),
        )

    init {
        viewModelScope.launch {
            val admin = repository.checkIsAdmin(currentUserId)
            _isAdmin.value = admin
            repository.syncUserProfile(
                displayName = currentUserName,
                email = currentUserEmail,
                photoUrl = currentUserPhotoUrl,
                preferredTheme = themePreference.value,
            )
        }
    }

    fun updateQuery(query: String) {
        _filters.update { it.copy(query = query) }
    }

    fun updateCategory(category: String) {
        _filters.update { it.copy(category = category) }
    }

    fun updateCountry(country: String) {
        _filters.update { it.copy(country = country) }
    }

    fun updateLanguage(language: String) {
        _filters.update { it.copy(language = language) }
    }

    fun updateEntityType(entityType: String) {
        _filters.update { it.copy(entityType = entityType) }
    }

    fun updateSort(sortBy: SortOption) {
        _filters.update { it.copy(sortBy = sortBy) }
    }

    fun resetFilters() {
        _filters.value = SearchFilters()
    }

    fun applyHistoryEntry(entry: SearchHistoryEntry) {
        _filters.value = SearchFilters(
            query = entry.query,
            category = entry.category,
            country = entry.country,
            language = entry.language,
        )
    }

    fun commitCurrentSearchToHistory() {
        val current = _filters.value
        val count = filteredGroups.value.size
        viewModelScope.launch {
            repository.recordSearchHistory(current, count)
        }
    }

    fun searchLiveTelegram(queryOverride: String? = null) {
        val rawQuery = (queryOverride ?: _filters.value.query).trim()
        if (rawQuery.length < 2) {
            emitMessage("Escribe al menos 2 caracteres (o @usuario) para buscar en Telegram.")
            return
        }
        if (queryOverride != null && queryOverride != _filters.value.query) {
            _filters.update { it.copy(query = queryOverride) }
        }
        liveSearchJob?.cancel()
        liveSearchJob = viewModelScope.launch {
            _liveSearchState.value = LiveSearchState.Loading(rawQuery)
            try {
                val response = liveSearchService.searchRealGroups(rawQuery)
                _liveSearchState.value = LiveSearchState.Success(response)
                repository.recordSearchHistory(
                    _filters.value.copy(query = rawQuery),
                    response.results.size + filteredGroups.value.size,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _liveSearchState.value = LiveSearchState.Error(
                    query = rawQuery,
                    message = "No se pudo completar la búsqueda en Telegram en vivo. Verifica tu conexión.",
                )
            }
        }
    }

    fun clearLiveSearch() {
        liveSearchJob?.cancel()
        _liveSearchState.value = LiveSearchState.Idle
    }

    fun verifyLiveLink(
        rawLink: String,
        onResult: (LiveTelegramResult?, String?) -> Unit,
    ) {
        val parsed = SecurityValidator.parseAndValidateTelegramLink(rawLink)
        if (parsed.isFailure) {
            onResult(null, parsed.exceptionOrNull()?.message ?: "Enlace inválido.")
            return
        }
        val info = parsed.getOrThrow()
        if (info.isInviteLink) {
            onResult(null, "Los enlaces privados de invitación (+) no muestran vista previa pública en t.me.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val verified = liveSearchService.fetchAndVerifyTelegramHandle(info.username)
                if (verified != null) {
                    emitMessage("Verificado en vivo: ${verified.title} (${verified.memberLabel}).")
                    onResult(verified, null)
                } else {
                    onResult(null, "No se encontró un grupo o canal público activo para @${info.username}.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onResult(null, "No se pudo contactar t.me en este momento.")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveLiveResultToDirectory(result: LiveTelegramResult) {
        val existingApproved = (approvedGroupsState.value as? UiState.Success)?.data.orEmpty()
        if (existingApproved.any { it.username.equals(result.username, ignoreCase = true) }) {
            emitMessage("@${result.username} ya está en el directorio.")
            return
        }
        val guessedCategory = _filters.value.category.takeIf { it != "ALL" } ?: "social"
        val guessedCountry = _filters.value.country.takeIf { it != "ALL" } ?: "GLOBAL"
        val guessedLang = _filters.value.language.takeIf { it != "ALL" } ?: "es"
        val keywords = SecurityValidator.parseKeywords("${_filters.value.query}, ${result.username}, telegram")

        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitGroup(
                name = result.title.take(80),
                description = result.description.let {
                    if (it.length >= 10) it.take(600) else "${result.entityType.label} público verificado en Telegram (@${result.username})."
                },
                category = guessedCategory,
                country = guessedCountry,
                language = guessedLang,
                rawLink = result.telegramLink,
                keywordsRaw = keywords.joinToString(", "),
                entityType = result.entityType,
                ownerName = currentUserName,
                approveImmediately = _isAdmin.value,
                isAdmin = _isAdmin.value,
            )
            _isBusy.value = false
            res.onSuccess { status ->
                val msg = if (status == GroupStatus.APPROVED) {
                    "@${result.username} guardado y aprobado en el directorio."
                } else {
                    "@${result.username} enviado a revisión para el directorio."
                }
                emitMessage(msg)
            }.onFailure { err ->
                val msg = if (err is IllegalArgumentException) {
                    err.message ?: "No se pudo guardar la comunidad."
                } else {
                    friendlyFirestoreMessage(err, "No se pudo guardar en el directorio.")
                }
                emitMessage(msg)
            }
        }
    }

    fun deleteHistoryEntry(historyId: String) {
        viewModelScope.launch {
            repository.deleteHistoryEntry(historyId)
        }
    }

    fun clearAllHistory() {
        val entries = (searchHistoryState.value as? UiState.Success)?.data.orEmpty()
        if (entries.isEmpty()) return
        viewModelScope.launch {
            repository.clearSearchHistory(entries)
                .onSuccess { emitMessage("Historial limpiado.") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "No se pudo limpiar el historial.")) }
        }
    }

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            themePreferences.setThemePreference(preference)
            repository.updateProfileTheme(preference)
        }
    }

    fun toggleFavorite(group: TelegramGroup) {
        val isFav = group.id in favoriteGroupIds.value
        viewModelScope.launch {
            repository.toggleFavorite(group, isFav)
                .onSuccess { added ->
                    emitMessage(if (added) "Guardado en favoritos." else "Eliminado de favoritos.")
                }
                .onFailure {
                    emitMessage(friendlyFirestoreMessage(it, "No se pudo actualizar favoritos."))
                }
        }
    }

    fun removeFavorite(groupId: String) {
        viewModelScope.launch {
            repository.removeFavoriteById(groupId)
                .onSuccess { emitMessage("Eliminado de favoritos.") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "No se pudo eliminar.")) }
        }
    }

    fun recordVisit(group: TelegramGroup) {
        if (group.parsedStatus != GroupStatus.APPROVED) return
        viewModelScope.launch {
            repository.incrementVisitCount(group.id)
        }
    }

    fun submitGroup(
        name: String,
        description: String,
        category: String,
        country: String,
        language: String,
        rawLink: String,
        keywordsRaw: String,
        entityType: EntityType,
        approveImmediately: Boolean,
        onSuccess: () -> Unit,
    ) {
        val now = System.currentTimeMillis()
        if (!_isAdmin.value && now - lastSubmissionTimeMs < 8_000L) {
            emitMessage("Espera unos segundos antes de enviar otra publicación (protección anti-spam).")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.submitGroup(
                name = name,
                description = description,
                category = category,
                country = country,
                language = language,
                rawLink = rawLink,
                keywordsRaw = keywordsRaw,
                entityType = entityType,
                ownerName = currentUserName,
                approveImmediately = approveImmediately,
                isAdmin = _isAdmin.value,
            )
            _isBusy.value = false
            result.onSuccess { status ->
                lastSubmissionTimeMs = System.currentTimeMillis()
                val msg = if (status == GroupStatus.APPROVED) {
                    "Comunidad publicada y aprobada en el directorio."
                } else {
                    "Enviado a revisión de moderación."
                }
                emitMessage(msg)
                onSuccess()
            }.onFailure { error ->
                val msg = if (error is IllegalArgumentException) {
                    error.message ?: "Revisa los campos del formulario."
                } else {
                    friendlyFirestoreMessage(error, "No se pudo enviar la publicación.")
                }
                emitMessage(msg)
            }
        }
    }

    fun updateOwnGroup(
        group: TelegramGroup,
        name: String,
        description: String,
        category: String,
        country: String,
        language: String,
        rawLink: String,
        keywordsRaw: String,
        entityType: EntityType,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateOwnGroup(
                groupId = group.id,
                name = name,
                description = description,
                category = category,
                country = country,
                language = language,
                rawLink = rawLink,
                keywordsRaw = keywordsRaw,
                entityType = entityType,
                isAdmin = _isAdmin.value,
                keepStatus = if (_isAdmin.value) group.parsedStatus else null,
            )
            _isBusy.value = false
            result.onSuccess {
                emitMessage(
                    if (_isAdmin.value) "Publicación actualizada."
                    else "Cambios guardados y enviados nuevamente a revisión."
                )
                onSuccess()
            }.onFailure { error ->
                val msg = if (error is IllegalArgumentException) {
                    error.message ?: "Revisa los datos ingresados."
                } else {
                    friendlyFirestoreMessage(error, "No se pudieron guardar los cambios.")
                }
                emitMessage(msg)
            }
        }
    }

    fun deleteGroup(groupId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteGroup(groupId)
                .onSuccess { emitMessage("Publicación eliminada.") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "No se pudo eliminar la publicación.")) }
            _isBusy.value = false
        }
    }

    fun moderateGroup(groupId: String, status: GroupStatus, note: String? = null) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.moderateGroup(groupId, status, note)
                .onSuccess {
                    emitMessage(
                        when (status) {
                            GroupStatus.APPROVED -> "Grupo aprobado y visible en el directorio."
                            GroupStatus.REJECTED -> "Publicación rechazada."
                            GroupStatus.PENDING -> "Movido a pendientes."
                        }
                    )
                }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Error al moderar la publicación.")) }
            _isBusy.value = false
        }
    }

    fun submitReport(group: TelegramGroup, reason: ReportReason, details: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitReport(group, reason, details)
                .onSuccess {
                    emitMessage("Reporte enviado al equipo de moderación.")
                    onDone()
                }
                .onFailure { error ->
                    val msg = if (error is IllegalStateException) {
                        error.message ?: "No se pudo enviar el reporte."
                    } else {
                        friendlyFirestoreMessage(error, "No se pudo enviar el reporte.")
                    }
                    emitMessage(msg)
                }
            _isBusy.value = false
        }
    }

    fun updateReportStatus(reportId: String, status: ReportStatus) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.updateReportStatus(reportId, status)
                .onSuccess { emitMessage("Estado del reporte actualizado.") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "No se pudo actualizar el reporte.")) }
        }
    }

    fun registerOfficialChannel(template: OfficialChannelTemplate) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.registerOfficialChannel(template, currentUserName)
                .onSuccess { emitMessage("Canal oficial @${template.username} agregado.") }
                .onFailure { error ->
                    val msg = if (error is IllegalStateException) {
                        error.message ?: "Ya existe en el directorio."
                    } else {
                        friendlyFirestoreMessage(error, "No se pudo registrar el canal oficial.")
                    }
                    emitMessage(msg)
                }
            _isBusy.value = false
        }
    }

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<UiState<T>>.emitError(
        error: Throwable,
        fallback: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error, fallback)))
    }

    private fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
