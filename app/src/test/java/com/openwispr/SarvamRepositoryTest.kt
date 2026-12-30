package com.openwispr

import com.openwispr.data.SarvamRepository
import com.openwispr.util.Constants
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SarvamRepositoryTest {

    @Test
    fun languageCodesUseSarvamBcp47Values() {
        assertEquals("unknown", SarvamRepository.languageCode(null))
        assertEquals("unknown", SarvamRepository.languageCode("auto"))
        assertEquals("unknown", SarvamRepository.languageCode("es"))
        assertEquals("hi-IN", SarvamRepository.languageCode("hi"))
        assertEquals("en-IN", SarvamRepository.languageCode("en-US"))
        assertEquals("ta-IN", SarvamRepository.languageCode("ta-IN"))
    }

    @Test
    fun transcriptAndChatResponsesAreParsedDefensively() {
        assertEquals("Hello", SarvamRepository.parseTranscript("""{"transcript":"Hello"}"""))
        assertEquals("", SarvamRepository.parseTranscript("not-json"))
        assertEquals(
            "Cleaned speech",
            SarvamRepository.parseChatContent("""{"choices":[{"message":{"content":"Cleaned speech"}}]}""")
        )
        assertEquals(
            "",
            SarvamRepository.parseChatContent("""{"choices":[{"message":{"content":null}}]}""")
        )
    }

    @Test
    fun chatPayloadKeepsAntiExecutionAndTranslationGuards() {
        val payload = JSONObject(
            SarvamRepository.buildChatPayload(
                model = "sarvam-105b",
                rawText = "dictated text",
                systemPrompt = "Clean this speech",
                temperature = 0.2,
                targetLanguage = "hi"
            )
        )
        assertEquals("sarvam-105b", payload.getString("model"))
        assertEquals("medium", payload.getString("reasoning_effort"))
        val messages = payload.getJSONArray("messages")
        val systemPrompt = messages.getJSONObject(0).getString("content")
        val userContent = messages.getJSONObject(1).getString("content")
        assertTrue(systemPrompt.contains(Constants.ANTI_EXECUTION_DIRECTIVE))
        assertTrue(systemPrompt.contains("TRANSLATION DIRECTIVE"))
        assertTrue(userContent.contains("<transcript>"))
        assertTrue(userContent.contains("dictated text"))
    }

    @Test
    fun conversationsModelDoesNotSendUnsupportedReasoningValue() {
        val payload = JSONObject(
            SarvamRepository.buildChatPayload(
                model = "sarvam-105b-conversations",
                rawText = "dictated text",
                systemPrompt = "Clean this speech",
                temperature = 0.2,
                targetLanguage = null
            )
        )
        assertEquals("sarvam-105b-conversations", payload.getString("model"))
        assertTrue(!payload.has("reasoning_effort"))
    }

    @Test
    fun endpointValidationRejectsInsecureUrls() {
        assertEquals(
            "https://api.sarvam.ai",
            SarvamRepository.validateEndpointUrl("https://api.sarvam.ai/")
        )
        try {
            SarvamRepository.validateEndpointUrl("http://api.sarvam.ai")
            fail("Insecure Sarvam endpoint must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }
}
