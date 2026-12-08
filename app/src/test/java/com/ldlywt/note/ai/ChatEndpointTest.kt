package com.ldlywt.note.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatEndpointTest {

    @Test
    fun `appends chat completions path`() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            chatEndpoint("https://api.deepseek.com/v1"),
        )
    }

    @Test
    fun `keeps full endpoint and trims trailing slash`() {
        assertEquals(
            "https://example.com/chat/completions",
            chatEndpoint("https://example.com/chat/completions/"),
        )
    }

    @Test
    fun `blank input stays blank`() {
        assertEquals("", chatEndpoint("  "))
    }
}
