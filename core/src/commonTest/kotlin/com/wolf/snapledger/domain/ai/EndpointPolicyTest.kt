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
package com.wolf.snapledger.domain.ai

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EndpointPolicyTest {
    @Test
    fun when_url_is_https_or_local_lan_http_then_is_allowed() {
        assertTrue(EndpointPolicy.isAllowed("https://generativelanguage.googleapis.com"))
        assertTrue(EndpointPolicy.isAllowed("http://localhost:11434/v1"))
        assertTrue(EndpointPolicy.isAllowed("http://127.0.0.1:11434/v1"))
        assertTrue(EndpointPolicy.isAllowed("http://10.0.2.2:11434/v1"))
        assertTrue(EndpointPolicy.isAllowed("http://192.168.1.42:11434/v1"))
        assertTrue(EndpointPolicy.isAllowed("http://10.0.0.8:8080"))
        assertTrue(EndpointPolicy.isAllowed("http://172.16.0.1:8080"))
        assertTrue(EndpointPolicy.isAllowed("http://172.31.255.1:8080"))
    }

    @Test
    fun when_url_is_public_http_or_invalid_scheme_then_is_rejected() {
        assertFalse(EndpointPolicy.isAllowed("http://api.openai.com/v1"))
        assertFalse(EndpointPolicy.isAllowed("http://172.15.0.1:8080"))
        assertFalse(EndpointPolicy.isAllowed("http://172.32.0.1:8080"))
        assertFalse(EndpointPolicy.isAllowed("ftp://localhost/file"))
        assertFalse(EndpointPolicy.isAllowed("https://"))
        assertFalse(EndpointPolicy.isAllowed(""))
    }
}
