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
package com.wolf.snapledger.feature.sync

import com.wolf.snapledger.data.sync.KtorLanSyncClient
import com.wolf.snapledger.data.sync.createSnapLedgerHttpClient
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import com.wolf.snapledger.domain.sync.SyncFailure
import com.wolf.snapledger.domain.sync.SyncReport
import com.wolf.snapledger.domain.util.IdGenerator
import kotlin.time.Clock

private const val MAX_PORT = 65535
private const val DEMO_AMOUNT_CENTS = 45_000L

internal sealed interface PayloadValidationResult {
    data class Valid(
        val payload: PairingPayload,
    ) : PayloadValidationResult

    data class Invalid(
        val error: SyncUiError,
    ) : PayloadValidationResult
}

internal fun validatePairingInputs(state: SyncUiState): PayloadValidationResult {
    val host = state.hostInput.trim()
    val port =
        state.portInput
            .trim()
            .toIntOrNull()
            ?.takeIf { it in 1..MAX_PORT }
    val token = state.tokenInput.trim()
    val name = state.desktopNameInput.trim().ifEmpty { SyncUiState.DEFAULT_DESKTOP_NAME }

    return when {
        host.isEmpty() || token.isEmpty() -> {
            PayloadValidationResult.Invalid(SyncUiError.INVALID_PAIRING_CODE)
        }

        port == null -> {
            PayloadValidationResult.Invalid(SyncUiError.INVALID_PORT)
        }

        else -> {
            PayloadValidationResult.Valid(
                PairingPayload(hostIp = host, port = port, sessionToken = token, desktopName = name),
            )
        }
    }
}

internal fun Throwable.toSyncUiError(): SyncUiError =
    when (this) {
        is SyncFailure.Unauthorized -> SyncUiError.UNAUTHORIZED
        is SyncFailure.LockedOut -> SyncUiError.LOCKED_OUT
        is SyncFailure.IncompatibleProtocol -> SyncUiError.INCOMPATIBLE_PROTOCOL
        is SyncFailure.ServerError -> SyncUiError.SERVER_ERROR
        else -> SyncUiError.UNREACHABLE
    }

internal suspend fun runSimulatedPhoneSyncDemo(
    payload: PairingPayload,
    idGenerator: IdGenerator,
    clock: Clock,
): Result<SyncReport> {
    val demoRepo = InMemoryLedgerRepository(clock)
    val now = clock.now().toEpochMilliseconds()
    demoRepo.upsertEntry(
        LedgerEntry(
            id = idGenerator.generate(),
            merchant = "Phone Demo Coffee",
            amountCents = DEMO_AMOUNT_CENTS,
            currency = "KES",
            category = ExpenseCategory.MEALS,
            transactionDateEpochMs = now,
            notes = "Simulated spoke sync",
            isBillable = true,
            syncStatus = SyncStatus.PENDING_SYNC,
            updatedAtEpochMs = now,
        ),
    )
    val httpClient = createSnapLedgerHttpClient()
    return try {
        KtorLanSyncClient(httpClient, demoRepo).syncOnce(payload)
    } finally {
        httpClient.close()
    }
}
