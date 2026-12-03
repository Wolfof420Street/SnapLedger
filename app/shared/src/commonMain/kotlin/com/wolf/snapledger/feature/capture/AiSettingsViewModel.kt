/*
 * Copyright (c) 2026 Bill Odida
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.wolf.snapledger.feature.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wolf.snapledger.domain.ai.AiConfigStore
import com.wolf.snapledger.domain.ai.AiProviderConfig
import com.wolf.snapledger.domain.ai.AiProviderType
import com.wolf.snapledger.domain.ai.EndpointPolicy
import com.wolf.snapledger.domain.util.IdGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Quick-fill presets for optional AI/OCR receipt extraction providers.
 */
enum class AiProviderPreset {
    /** Google Gemini REST API preset. */
    GEMINI,

    /** OpenRouter OpenAI-compatible preset. */
    OPEN_ROUTER,

    /** Local Ollama OpenAI-compatible preset. */
    OLLAMA,
}

/**
 * Validation and persistence errors for AI provider configuration.
 */
enum class AiSettingsError {
    /** Provider display name is blank. */
    BLANK_NAME,

    /** Model identifier is blank. */
    BLANK_MODEL,

    /** Endpoint URL violates [EndpointPolicy]. */
    INVALID_ENDPOINT,

    /** Local persistence failed. */
    SAVE_FAILED,
}

/**
 * UI state for managing optional local AI/OCR provider configurations.
 *
 * @property providers Currently saved providers in failover order.
 * @property selectedPreset Active quick-fill preset.
 * @property displayName Editable provider display name.
 * @property providerType API dialect for the provider being added.
 * @property endpointUrl Editable endpoint base URL.
 * @property modelName Editable model identifier.
 * @property apiKey Optional API key input.
 * @property supportsImages Whether the configured model accepts images.
 * @property error Validation or persistence error, if any.
 * @property isSaving Whether a save operation is in progress.
 */
data class AiSettingsUiState(
    val providers: List<AiProviderConfig> = emptyList(),
    val selectedPreset: AiProviderPreset = AiProviderPreset.GEMINI,
    val displayName: String = GEMINI_NAME,
    val providerType: AiProviderType = AiProviderType.GEMINI,
    val endpointUrl: String = GEMINI_ENDPOINT,
    val modelName: String = GEMINI_MODEL,
    val apiKey: String = "",
    val supportsImages: Boolean = true,
    val error: AiSettingsError? = null,
    val isSaving: Boolean = false,
) {
    /** Default preset values. */
    companion object {
        /** Default display name for Gemini. */
        const val GEMINI_NAME = "Gemini"

        /** Default endpoint URL for Gemini. */
        const val GEMINI_ENDPOINT = "https://generativelanguage.googleapis.com"

        /** Default model name for Gemini. */
        const val GEMINI_MODEL = "gemini-2.5-flash"

        /** Default display name for OpenRouter. */
        const val OPEN_ROUTER_NAME = "OpenRouter"

        /** Default endpoint URL for OpenRouter. */
        const val OPEN_ROUTER_ENDPOINT = "https://openrouter.ai/api/v1"

        /** Default model name for OpenRouter. */
        const val OPEN_ROUTER_MODEL = "google/gemini-2.5-flash"

        /** Default display name for Ollama. */
        const val OLLAMA_NAME = "Ollama"

        /** Default endpoint URL for local Ollama. */
        const val OLLAMA_ENDPOINT = "http://localhost:11434/v1"

        /** Default model name for local Ollama. */
        const val OLLAMA_MODEL = "llava"
    }
}

/**
 * ViewModel for configuring optional local-only AI/OCR receipt extraction providers.
 */
class AiSettingsViewModel(
    private val aiConfigStore: AiConfigStore,
    private val idGenerator: IdGenerator,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AiSettingsUiState())

    /** Observable UI state for optional AI/OCR provider settings. */
    val uiState: StateFlow<AiSettingsUiState> = _uiState.asStateFlow()

    init {
        aiConfigStore
            .observeProviders()
            .onEach { providers -> _uiState.update { it.copy(providers = providers) } }
            .launchIn(viewModelScope)
    }

    /** Applies default endpoint, dialect, and model values for [preset]. */
    fun onSelectPreset(preset: AiProviderPreset) {
        _uiState.update { state ->
            when (preset) {
                AiProviderPreset.GEMINI -> {
                    state.copy(
                        selectedPreset = preset,
                        displayName = AiSettingsUiState.GEMINI_NAME,
                        providerType = AiProviderType.GEMINI,
                        endpointUrl = AiSettingsUiState.GEMINI_ENDPOINT,
                        modelName = AiSettingsUiState.GEMINI_MODEL,
                        supportsImages = true,
                        error = null,
                    )
                }

                AiProviderPreset.OPEN_ROUTER -> {
                    state.copy(
                        selectedPreset = preset,
                        displayName = AiSettingsUiState.OPEN_ROUTER_NAME,
                        providerType = AiProviderType.OPENAI_COMPATIBLE,
                        endpointUrl = AiSettingsUiState.OPEN_ROUTER_ENDPOINT,
                        modelName = AiSettingsUiState.OPEN_ROUTER_MODEL,
                        supportsImages = true,
                        error = null,
                    )
                }

                AiProviderPreset.OLLAMA -> {
                    state.copy(
                        selectedPreset = preset,
                        displayName = AiSettingsUiState.OLLAMA_NAME,
                        providerType = AiProviderType.OPENAI_COMPATIBLE,
                        endpointUrl = AiSettingsUiState.OLLAMA_ENDPOINT,
                        modelName = AiSettingsUiState.OLLAMA_MODEL,
                        supportsImages = true,
                        error = null,
                    )
                }
            }
        }
    }

    /** Updates the provider display name field. */
    fun onDisplayNameChange(value: String) {
        _uiState.update { it.copy(displayName = value, error = null) }
    }

    /** Updates the endpoint URL field. */
    fun onEndpointUrlChange(value: String) {
        _uiState.update { it.copy(endpointUrl = value, error = null) }
    }

    /** Updates the model name field. */
    fun onModelNameChange(value: String) {
        _uiState.update { it.copy(modelName = value, error = null) }
    }

    /** Updates the optional API key field. */
    fun onApiKeyChange(value: String) {
        _uiState.update { it.copy(apiKey = value, error = null) }
    }

    /** Updates whether the provider supports multimodal image inputs. */
    fun onSupportsImagesChange(value: Boolean) {
        _uiState.update { it.copy(supportsImages = value) }
    }

    /** Validates the draft fields and appends a new provider configuration. */
    fun onAddProvider() {
        val state = _uiState.value
        val name = state.displayName.trim()
        val endpoint = state.endpointUrl.trim()
        val model = state.modelName.trim()
        val validationError =
            when {
                name.isEmpty() -> AiSettingsError.BLANK_NAME
                model.isEmpty() -> AiSettingsError.BLANK_MODEL
                !EndpointPolicy.isAllowed(endpoint) -> AiSettingsError.INVALID_ENDPOINT
                else -> null
            }
        if (validationError != null) {
            _uiState.update { it.copy(error = validationError) }
            return
        }

        val added =
            AiProviderConfig(
                id = idGenerator.generate(),
                displayName = name,
                providerType = state.providerType,
                endpointUrl = endpoint,
                modelName = model,
                apiKey = state.apiKey.trim(),
                supportsImages = state.supportsImages,
                isEnabled = true,
            )
        persistProviders(state.providers + added, clearApiKey = true)
    }

    /** Toggles the enabled state of the provider identified by [id]. */
    fun onToggleProvider(id: String) {
        val updated =
            _uiState.value.providers.map { provider ->
                if (provider.id == id) provider.copy(isEnabled = !provider.isEnabled) else provider
            }
        persistProviders(updated)
    }

    /** Deletes the provider identified by [id]. */
    fun onDeleteProvider(id: String) {
        val updated = _uiState.value.providers.filterNot { it.id == id }
        persistProviders(updated)
    }

    private fun persistProviders(
        updated: List<AiProviderConfig>,
        clearApiKey: Boolean = false,
    ) {
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val result = aiConfigStore.saveProviders(updated)
            _uiState.update { state ->
                if (result.isSuccess) {
                    state.copy(
                        providers = updated,
                        apiKey = if (clearApiKey) "" else state.apiKey,
                        isSaving = false,
                        error = null,
                    )
                } else {
                    state.copy(isSaving = false, error = AiSettingsError.SAVE_FAILED)
                }
            }
        }
    }
}
