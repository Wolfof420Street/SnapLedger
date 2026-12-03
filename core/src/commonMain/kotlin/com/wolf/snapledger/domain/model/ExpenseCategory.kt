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
package com.wolf.snapledger.domain.model

import kotlinx.serialization.Serializable

/**
 * Categorization for ledger expense entries.
 */
@Serializable
enum class ExpenseCategory {
    /** Flights, transit, mileage, and lodging expenses. */
    TRAVEL,

    /** Software subscriptions, licenses, and cloud tooling. */
    SOFTWARE,

    /** Business meals and refreshments. */
    MEALS,

    /** Hardware, devices, and durable tools. */
    EQUIPMENT,

    /** Office supplies and workspace expenses. */
    OFFICE,

    /** Mobile airtime and internet data bundles. */
    AIRTIME_AND_DATA,

    /** Uncategorized or unrecognized expense category. */
    OTHER,
}
