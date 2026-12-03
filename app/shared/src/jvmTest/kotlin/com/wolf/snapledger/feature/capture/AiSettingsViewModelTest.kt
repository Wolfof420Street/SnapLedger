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

import com.wolf.snapledger.domain.ai.AiConfigStore
import com.wolf.snapledger.domain.ai.AiProviderConfig
import com.wolf.snapledger.domain.ai.AiProviderType
import com.wolf.snapledger.domain.util.IdGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AiSettingsViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var store: FakeAiConfigStore

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        store = FakeAiConfigStore()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun when_selecting_presets_then_populates_expected_defaults() {
        val vm = AiSettingsViewModel(store, IdGenerator { "ai-1" })

        vm.onSelectPreset(AiProviderPreset.OPEN_ROUTER)
        assertEquals(AiProviderType.OPENAI_COMPATIBLE, vm.uiState.value.providerType)
        assertEquals(AiSettingsUiState.OPEN_ROUTER_ENDPOINT, vm.uiState.value.endpointUrl)

        vm.onSelectPreset(AiProviderPreset.OLLAMA)
        assertEquals(AiSettingsUiState.OLLAMA_ENDPOINT, vm.uiState.value.endpointUrl)

        vm.onSelectPreset(AiProviderPreset.GEMINI)
        assertEquals(AiProviderType.GEMINI, vm.uiState.value.providerType)
    }

    @Test
    fun when_adding_invalid_or_valid_provider_then_validates_persists_toggles_and_deletes() =
        runTest {
            val vm = AiSettingsViewModel(store, IdGenerator { "ai-1" })

            vm.onDisplayNameChange("")
            vm.onAddProvider()
            assertEquals(AiSettingsError.BLANK_NAME, vm.uiState.value.error)

            vm.onDisplayNameChange("Ollama")
            vm.onModelNameChange("")
            vm.onAddProvider()
            assertEquals(AiSettingsError.BLANK_MODEL, vm.uiState.value.error)

            vm.onModelNameChange("llava")
            vm.onEndpointUrlChange("http://public-insecure.example.com/v1")
            vm.onAddProvider()
            assertEquals(AiSettingsError.INVALID_ENDPOINT, vm.uiState.value.error)

            vm.onEndpointUrlChange("http://localhost:11434/v1")
            vm.onApiKeyChange("opt-key")
            vm.onSupportsImagesChange(false)
            vm.onAddProvider()

            assertEquals(1, vm.uiState.value.providers.size)
            assertEquals("", vm.uiState.value.apiKey)
            assertFalse(
                vm.uiState.value.providers
                    .first()
                    .supportsImages,
            )

            vm.onToggleProvider("ai-1")
            assertFalse(
                vm.uiState.value.providers
                    .first()
                    .isEnabled,
            )

            vm.onDeleteProvider("ai-1")
            assertTrue(
                vm.uiState.value.providers
                    .isEmpty(),
            )
        }

    private class FakeAiConfigStore : AiConfigStore {
        private val flow = MutableStateFlow<List<AiProviderConfig>>(emptyList())

        override fun observeProviders(): Flow<List<AiProviderConfig>> = flow

        override suspend fun saveProviders(providers: List<AiProviderConfig>): Result<Unit> {
            flow.value = providers
            return Result.success(Unit)
        }
    }
}
