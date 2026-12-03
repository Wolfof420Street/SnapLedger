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

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class HardcodedUiStringGuardTest {
    @Test
    fun when_scanning_designsystem_and_preview_then_no_hardcoded_ui_string_literals_exist() {
        // Given
        val sourceRoots = findUiSourceRoots()
        assertTrue(sourceRoots.isNotEmpty(), "Expected designsystem or preview source directories to exist")

        val forbiddenPatterns =
            listOf(
                Regex("""\bText\s*\(\s*"[^"]*""""),
                Regex("""\blabel\s*=\s*"[^"]*""""),
                Regex("""\bcontentDescription\s*=\s*"[^"]*""""),
            )

        // When
        val violations = mutableListOf<String>()
        sourceRoots.forEach { root ->
            root
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .forEach { file ->
                    file.readLines().forEachIndexed { index, line ->
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("//") && !trimmed.startsWith("*")) {
                            forbiddenPatterns.forEach { pattern ->
                                if (pattern.containsMatchIn(line)) {
                                    violations.add("${file.path}:${index + 1}: $trimmed")
                                }
                            }
                        }
                    }
                }
        }

        // Then
        assertTrue(
            violations.isEmpty(),
            "Found hardcoded UI string literals:\n${violations.joinToString("\n")}",
        )
    }

    private fun findUiSourceRoots(): List<File> {
        val baseCandidates =
            listOf(
                File("src/commonMain/kotlin/com/wolf/snapledger"),
                File("app/shared/src/commonMain/kotlin/com/wolf/snapledger"),
            )
        val base =
            baseCandidates.firstOrNull { it.isDirectory }
                ?: error("Could not locate commonMain kotlin directory from ${File(".").absolutePath}")
        val excludedDirs = setOf("data", "di", "generated", "resources")
        return base
            .listFiles()
            ?.filter { it.isDirectory && it.name !in excludedDirs }
            .orEmpty()
    }
}
