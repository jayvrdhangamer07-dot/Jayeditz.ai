package com.example

import kotlinx.coroutines.delay

data class EditRequest(val videoId: String, val prompt: String)
data class EditResponse(val status: String, val message: String, val processTime: Long)

interface VideoEditingApi {
    suspend fun applySmartTrimming(request: EditRequest): EditResponse
    suspend fun applyTransitions(request: EditRequest): EditResponse
    suspend fun applyBeatSyncing(request: EditRequest): EditResponse
    suspend fun applySoundDesign(request: EditRequest): EditResponse
    suspend fun applyColorGrading(request: EditRequest): EditResponse
}

class MockVideoEditingApi : VideoEditingApi {
    override suspend fun applySmartTrimming(request: EditRequest): EditResponse {
        delay(1200)
        return EditResponse("SUCCESS", "Trimmed 3 silent segments based on AI analysis.", 1200)
    }

    override suspend fun applyTransitions(request: EditRequest): EditResponse {
        delay(1200)
        return EditResponse("SUCCESS", "Applied motion blur and smooth zooms matching '${request.prompt}'.", 1200)
    }

    override suspend fun applyBeatSyncing(request: EditRequest): EditResponse {
        delay(1200)
        return EditResponse("SUCCESS", "Synced 14 cuts to 120 BPM audio track.", 1200)
    }

    override suspend fun applySoundDesign(request: EditRequest): EditResponse {
        delay(1200)
        return EditResponse("SUCCESS", "Layered cinematic swooshes and bass drops.", 1200)
    }

    override suspend fun applyColorGrading(request: EditRequest): EditResponse {
        delay(1200)
        return EditResponse("SUCCESS", "Applied dark cinematic LUT based on requested vibe.", 1200)
    }
}
