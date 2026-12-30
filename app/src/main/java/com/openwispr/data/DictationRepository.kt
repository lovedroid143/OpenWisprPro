package com.openwispr.data

import java.io.File

/**
 * Shared contract for cloud dictation providers.
 *
 * The existing [GroqResult] is intentionally reused so the recording pipeline can
 * handle transcription, refinement, and fallback errors identically for Groq and Sarvam.
 */
interface DictationRepository {
    suspend fun transcribeAudio(
        baseUrl: String,
        apiKey: String,
        model: String,
        audioFile: File,
        spokenLanguage: String?
    ): GroqResult<String>

    suspend fun refineText(
        baseUrl: String,
        apiKey: String,
        model: String,
        rawText: String,
        systemPrompt: String,
        temperature: Double,
        targetLanguage: String?
    ): GroqResult<String>
}
