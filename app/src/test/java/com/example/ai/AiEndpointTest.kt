package com.example.ai

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AiEndpointTest {
    @Test
    fun acceptsHttpsEndpointsAndBlank() {
        listOf("", "  ", "https://api.openai.com/v1", "https://openrouter.ai/api/v1/", "HTTPS://my-proxy.example.com:8443/v1")
            .forEach { assertNull(it, AiEndpoint.baseUrlError(it)) }
    }

    @Test
    fun rejectsPlainHttpAndMalformedAddresses() {
        listOf(
            "http://api.example.com/v1", "api.example.com/v1", "ftp://x.com", "https://", "https:// bad host",
            "https://user:pass@api.example.com", "https://api.example.com/v1?key=abc", "https://api.example.com#x"
        ).forEach { assertNotNull(it, AiEndpoint.baseUrlError(it)) }
    }
}
