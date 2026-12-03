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

/**
 * Synthetic sample texts for demonstrating deterministic receipt and SMS parsing.
 */
object CaptureSamples {
    /** Synthetic M-Pesa confirmation SMS fixture. */
    const val MPESA_SAMPLE_SMS =
        "UB42KLM901 Confirmed. Ksh1,450.00 paid to JAVA HOUSE on 3/12/26 at 2:14 PM. " +
            "New M-PESA balance is Ksh12,300.00."

    /** Synthetic US USD thermal receipt fixture. */
    const val USD_RECEIPT_SAMPLE =
        "ACME CLOUD HARDWARE\n" +
            "Date: 2026-12-03\n" +
            "USB-C Hub       $29.00\n" +
            "SUBTOTAL        $29.00\n" +
            "TAX             $2.32\n" +
            "TOTAL           $31.32"
}
