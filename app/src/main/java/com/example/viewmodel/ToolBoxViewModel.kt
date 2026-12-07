package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiBackendContract
import com.example.data.AiBackendNotConfiguredException
import com.example.data.AiRepository
import com.example.data.AiRequest
import com.example.data.AiResponse
import com.example.data.AppPreferences
import com.example.data.SecureBackendAiRepository
import com.example.model.ToolId
import com.example.model.ToolMetadata
import com.example.model.ToolRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Success(val response: AiResponse) : AiUiState
    data class BackendNotConfigured(val message: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

class ToolBoxViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val preferences = AppPreferences(application)
    private val aiRepository: AiRepository = SecureBackendAiRepository()

    val darkModeOverride: StateFlow<Boolean?> = preferences.darkModeOverride
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val aiBackendEndpoint: StateFlow<String> = preferences.aiBackendEndpoint
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val recentTools: StateFlow<List<ToolMetadata>> = preferences.recentToolRouteIds
        .map { routeIds ->
            routeIds.mapNotNull { routeId -> ToolRegistry.findByRouteId(routeId) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        viewModelScope.launch {
            preferences.setDarkMode(!currentlyDark)
        }
    }

    fun recordToolOpened(toolId: ToolId) {
        viewModelScope.launch {
            preferences.recordToolUsed(toolId.routeId)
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
        val endpoint = aiBackendEndpoint.value.trim()
        if (endpoint.isEmpty()) {
            _aiUiState.value = AiUiState.BackendNotConfigured(
                "Live AI generation requires an optional secure HTTPS backend API connected to an AI model. ToolBoxHub will not generate fake results without a live AI model.",
            )
            return
        }
        viewModelScope.launch {
            _aiUiState.value = AiUiState.Loading
            aiRepository.generate(endpoint, request)
                .onSuccess { response ->
                    _aiUiState.value = AiUiState.Success(response)
                }
                .onFailure { error ->
                    _aiUiState.value = if (error is AiBackendNotConfiguredException) {
                        AiUiState.BackendNotConfigured(error.message ?: "No secure AI backend connected.")
                    } else {
                        AiUiState.Error(error.localizedMessage ?: "Unable to reach the configured AI backend API.")
                    }
                }
        }
    }
}
