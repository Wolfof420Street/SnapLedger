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
package com.wolf.snapledger

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocalizationParityTest {
    @Test
    fun when_comparing_english_and_swahili_strings_then_keys_match_and_values_are_non_blank() {
        // Given
        val resourcesDir = findComposeResourcesDir()
        val enFile = File(resourcesDir, "values/strings.xml")
        val swFile = File(resourcesDir, "values-sw/strings.xml")
        assertTrue(enFile.exists(), "English strings.xml not found at ${enFile.absolutePath}")
        assertTrue(swFile.exists(), "Swahili strings.xml not found at ${swFile.absolutePath}")

        // When
        val enStrings = parseStrings(enFile)
        val swStrings = parseStrings(swFile)
        val enPlurals = parsePlurals(enFile)
        val swPlurals = parsePlurals(swFile)

        // Then
        assertEquals(enStrings.keys, swStrings.keys, "String key sets differ between English and Swahili")
        enStrings.forEach { (key, value) ->
            assertTrue(value.isNotBlank(), "English string '$key' must not be blank")
        }
        swStrings.forEach { (key, value) ->
            assertTrue(value.isNotBlank(), "Swahili string '$key' must not be blank")
        }

        assertEquals(enPlurals.keys, swPlurals.keys, "Plural key sets differ between English and Swahili")
        enPlurals.forEach { (key, quantities) ->
            assertEquals(
                quantities.keys,
                swPlurals[key]?.keys,
                "Plural quantities differ for key '$key'",
            )
            quantities.forEach { (qty, value) ->
                assertTrue(value.isNotBlank(), "English plural '$key[$qty]' must not be blank")
            }
            swPlurals[key]?.forEach { (qty, value) ->
                assertTrue(value.isNotBlank(), "Swahili plural '$key[$qty]' must not be blank")
            }
        }
    }

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return buildMap {
            for (i in 0 until nodes.length) {
                val element = nodes.item(i) as Element
                val key = element.getAttribute("name")
                put(key, element.textContent.trim())
            }
        }
    }

    private fun parsePlurals(file: File): Map<String, Map<String, String>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val pluralNodes = doc.getElementsByTagName("plurals")
        return buildMap {
            for (i in 0 until pluralNodes.length) {
                val pluralElement = pluralNodes.item(i) as Element
                val key = pluralElement.getAttribute("name")
                val items = pluralElement.getElementsByTagName("item")
                val quantities =
                    buildMap {
                        for (j in 0 until items.length) {
                            val item = items.item(j) as Element
                            put(item.getAttribute("quantity"), item.textContent.trim())
                        }
                    }
                put(key, quantities)
            }
        }
    }

    private fun findComposeResourcesDir(): File {
        val candidates =
            listOf(
                File("src/commonMain/composeResources"),
                File("app/shared/src/commonMain/composeResources"),
            )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate composeResources directory from ${File(".").absolutePath}")
    }
}
