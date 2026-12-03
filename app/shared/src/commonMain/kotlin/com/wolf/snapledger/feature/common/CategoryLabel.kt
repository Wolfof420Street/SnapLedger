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
package com.wolf.snapledger.feature.common

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.category_airtime_and_data
import com.wolf.snapledger.resources.category_equipment
import com.wolf.snapledger.resources.category_meals
import com.wolf.snapledger.resources.category_office
import com.wolf.snapledger.resources.category_other
import com.wolf.snapledger.resources.category_software
import com.wolf.snapledger.resources.category_travel
import org.jetbrains.compose.resources.StringResource

/**
 * Returns the localized [StringResource] for this [ExpenseCategory].
 */
fun ExpenseCategory.labelResource(): StringResource =
    when (this) {
        ExpenseCategory.TRAVEL -> Res.string.category_travel
        ExpenseCategory.SOFTWARE -> Res.string.category_software
        ExpenseCategory.MEALS -> Res.string.category_meals
        ExpenseCategory.EQUIPMENT -> Res.string.category_equipment
        ExpenseCategory.OFFICE -> Res.string.category_office
        ExpenseCategory.AIRTIME_AND_DATA -> Res.string.category_airtime_and_data
        ExpenseCategory.OTHER -> Res.string.category_other
    }
