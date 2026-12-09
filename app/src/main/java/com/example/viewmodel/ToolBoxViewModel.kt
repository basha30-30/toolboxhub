package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiBackendContract
import com.example.data.AiRequest
import com.example.data.AiResponse
import com.example.data.AppPreferences
import com.example.data.SecureBackendAiRepository
import com.example.firebase.FirebaseAiRepository
import com.example.firebase.SavedToolResult
import com.example.firebase.ToolBoxCloudRepository
import com.example.model.ToolId
import com.example.model.ToolMetadata
import com.example.model.ToolRegistry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val VM_TAG = "ToolBoxViewModel"

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val response: AiResponse) : AiUiState
    data class BackendNotConfigured(val message: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

class ToolBoxViewModel(
    private val preferences: AppPreferences,
    private val cloudRepository: ToolBoxCloudRepository,
    private val firebaseAiRepository: FirebaseAiRepository,
    private val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String?,
) : ViewModel() {

    private val customBackendAiRepository = SecureBackendAiRepository()

    private val cloudProfile = cloudRepository.observeProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(VM_TAG, "Error observing cloud profile", firestoreError ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val darkModeOverride: StateFlow<Boolean?> = combine(
        preferences.darkModeOverride,
        cloudProfile,
    ) { localOverride, profile ->
        localOverride ?: profile?.darkModeEnabled
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val aiBackendEndpoint: StateFlow<String> = preferences.aiBackendEndpoint
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val recentTools: StateFlow<List<ToolMetadata>> = combine(
        preferences.recentToolRouteIds,
        cloudProfile,
    ) { localIds, profile ->
        val merged = (localIds + profile?.recentToolIds.orEmpty()).distinct().take(12)
        merged.mapNotNull { routeId -> ToolRegistry.findByRouteId(routeId) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedResultsState: StateFlow<CloudUiState<List<SavedToolResult>>> =
        cloudRepository.observeSavedResults(currentUserId)
            .map<List<SavedToolResult>, CloudUiState<List<SavedToolResult>>> { items ->
                val sorted = items.sortedWith(
                    compareByDescending<SavedToolResult> { it.pinned }
                        .thenByDescending { it.createdAt?.seconds ?: 0L },
                )
                CloudUiState.Success(sorted)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(VM_TAG, "Error observing saved results", rootError)
                emit(CloudUiState.Error(rootError.localizedMessage ?: "Failed to sync saved results."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CloudUiState.Loading,
            )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    init {
        viewModelScope.launch {
            val localDark = preferences.darkModeOverride.first() ?: false
            val localRecent = preferences.recentToolRouteIds.first()
            cloudRepository.ensureUserProfile(
                userId = currentUserId,
                displayName = userDisplayName,
                darkModeEnabled = localDark,
                recentToolIds = localRecent,
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        val nextDark = !currentlyDark
        viewModelScope.launch {
            preferences.setDarkMode(nextDark)
            cloudRepository.updateDarkMode(currentUserId, nextDark)
        }
    }

    fun recordToolOpened(toolId: ToolId) {
        viewModelScope.launch {
            preferences.recordToolUsed(toolId.routeId)
            val updated = (listOf(toolId.routeId) + preferences.recentToolRouteIds.first())
                .distinct()
                .take(12)
            cloudRepository.updateRecentTools(currentUserId, updated)
        }
    }

    fun saveAiBackendEndpoint(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            clearAiBackendEndpoint()
            return Result.success("")
        }
        val validated = AiBackendContract.validateEndpointUrl(trimmed)
        validated.onSuccess { cleanUrl ->
            viewModelScope.launch {
                preferences.setAiBackendEndpoint(cleanUrl)
            }
            if (_aiUiState.value is AiUiState.BackendNotConfigured) {
                _aiUiState.value = AiUiState.Idle
            }
        }
        return validated
    }

    fun clearAiBackendEndpoint() {
        viewModelScope.launch {
            preferences.setAiBackendEndpoint("")
        }
        _aiUiState.value = AiUiState.Idle
    }

    fun resetAiState() {
        _aiUiState.value = AiUiState.Idle
    }

    fun runAiTool(request: AiRequest) {
        if (request.primaryInput.isBlank()) {
            _aiUiState.value = AiUiState.Error("Please enter some text or a topic before generating.")
            return
        }
        val customEndpoint = aiBackendEndpoint.value.trim()
        viewModelScope.launch {
            _aiUiState.value = AiUiState.Loading
            if (customEndpoint.isNotEmpty()) {
                customBackendAiRepository.generate(customEndpoint, request)
                    .onSuccess { response ->
                        _aiUiState.value = AiUiState.Success(response)
                    }
                    .onFailure { error ->
                        _aiUiState.value = AiUiState.Error(
                            error.localizedMessage ?: "Unable to reach the configured custom AI backend.",
                        )
                    }
            } else {
                firebaseAiRepository.generateStream(
                    request = request,
                    onResetAttempt = { _aiUiState.value = AiUiState.Loading },
                    onChunk = { partialText -> _aiUiState.value = AiUiState.Streaming(partialText) },
                ).onSuccess { response ->
                    _aiUiState.value = AiUiState.Success(response)
                }.onFailure { error ->
                    _aiUiState.value = AiUiState.Error(
                        error.localizedMessage ?: "AI generation failed. Please try again.",
                    )
                }
            }
        }
    }

    suspend fun saveResultToCloud(
        tool: ToolMetadata,
        title: String,
        content: String,
    ): Result<String> = cloudRepository.saveToolResult(
        userId = currentUserId,
        toolRouteId = tool.id.routeId,
        toolTitle = tool.title,
        title = title,
        content = content,
    )

    fun toggleSavedResultPin(item: SavedToolResult) {
        viewModelScope.launch {
            cloudRepository.togglePinned(currentUserId, item.id, !item.pinned)
        }
    }

    fun deleteSavedResult(resultId: String) {
        viewModelScope.launch {
            cloudRepository.deleteSavedResult(currentUserId, resultId)
        }
    }
}
