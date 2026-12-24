package com.harakattashkeel.app

import com.harakattashkeel.app.engine.AiApiClient
import com.harakattashkeel.app.model.AiConfig
import com.harakattashkeel.app.model.AiProvider
import com.harakattashkeel.app.model.AiStats
import com.harakattashkeel.app.model.AppLanguage
import com.harakattashkeel.app.model.AppSettings
import com.harakattashkeel.app.model.EngineMode
import com.harakattashkeel.app.model.HybridAiMode
import com.harakattashkeel.app.model.OcrEngineMode
import com.harakattashkeel.app.model.TashkeelMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProxyProtocolTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun buildProxyRepairBody_encodesExpectedSchema() {
        val words = buildJsonArray {
            add(buildJsonObject {
                put("i", 0)
                put("w", "كتاب")
                put("ctx", "قرات كتاب جديد")
            })
        }
        val body = AiApiClient.buildProxyRepairBody(TashkeelMode.REDUCED, false, words)
        val obj = json.parseToJsonElement(body).jsonObject
        assertEquals("REDUCED", obj["mode"]?.jsonPrimitive?.content)
        assertEquals("false", obj["lastMark"]?.jsonPrimitive?.content)
        assertEquals(1, obj["words"]?.jsonArray?.size)
    }

    @Test
    fun parseProxyRepairResponse_extractsFixesProviderAndTokens() {
        val raw = """{"fixes":[{"i":0,"f":"كِتَابٌ"}],"provider":"groq","model":"qwen/qwen3.8-27b","tokens":142}"""
        val parsed = AiApiClient.parseProxyRepairResponse(raw)
        assertEquals("groq", parsed.provider)
        assertEquals("qwen/qwen3.8-27b", parsed.model)
        assertEquals(142, parsed.tokens)
        assertEquals(1, parsed.fixes.size)
        assertEquals("كِتَابٌ", parsed.fixes[0].jsonObject["f"]?.jsonPrimitive?.content)
    }

    @Test
    fun aiConfig_canUseHybridAi_respectsSelectedMode() {
        val freeUnset = AiConfig(hybridAiMode = HybridAiMode.FREE_PROXY, proxyUrl = "", apiKey = "sk-abc")
        assertFalse(freeUnset.canUseHybridAi)

        val freeReady = AiConfig(hybridAiMode = HybridAiMode.FREE_PROXY, proxyUrl = "https://proxy.example.workers.dev")
        assertTrue(freeReady.canUseHybridAi)

        val byokUnset = AiConfig(hybridAiMode = HybridAiMode.BYOK, proxyUrl = "https://proxy.example.workers.dev", apiKey = "")
        assertFalse(byokUnset.canUseHybridAi)

        val byokReady = AiConfig(hybridAiMode = HybridAiMode.BYOK, apiKey = "AIzaTest")
        assertTrue(byokReady.canUseHybridAi)
    }

    @Test
    fun models_deserializeLegacyJsonWithoutNewFields() {
        val legacyConfig = json.decodeFromString(
            AiConfig.serializer(),
            """{"provider":"GEMINI","baseUrl":"https://api.openai.com/v1","model":"gemini-2.5-flash","apiKey":"k"}"""
        )
        assertEquals(AiProvider.GEMINI, legacyConfig.provider)
        assertEquals(HybridAiMode.FREE_PROXY, legacyConfig.hybridAiMode)
        assertEquals("", legacyConfig.proxyUrl)

        val legacyStats = json.decodeFromString(
            AiStats.serializer(),
            """{"mode":"hybrid","totalWords":10,"flaggedCount":2,"repairedCount":1,"apiCalls":1,"totalTokens":50,"skippedAi":false}"""
        )
        assertNull(legacyStats.providerUsed)
    }

    @Test
    fun appSettings_defaultsToFullOffline() {
        val defaults = AppSettings()
        assertEquals(EngineMode.OFFLINE, defaults.engineMode)
        assertEquals(OcrEngineMode.TESSERACT, defaults.ocrMode)
        assertEquals(AppLanguage.ID, defaults.language)
        assertTrue(defaults.lastMark)
        assertFalse(defaults.aiConfig.hasApiKey)
    }
}
