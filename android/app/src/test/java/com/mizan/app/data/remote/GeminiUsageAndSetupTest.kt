package com.mizan.app.data.remote

import com.mizan.app.domain.model.AiCallUsage
import com.mizan.app.ui.components.formatUsd
import com.mizan.app.ui.components.looksLikeGeminiKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiUsageAndSetupTest {

    @Test
    fun `looksLikeGeminiKey validates realistic keys and rejects noise`() {
        assertTrue(looksLikeGeminiKey("AIzaSyD1234567890abcdefghijklmnopqrstuvwx"))
        assertTrue(looksLikeGeminiKey("  AIzaSyD1234567890abcdefghijklmnopqrstuvwx  "))
        assertFalse(looksLikeGeminiKey("short"))
        assertFalse(looksLikeGeminiKey("AIzaSyD1234567890 abcdefghijklmnopqrstuvwx"))
        assertFalse(looksLikeGeminiKey(""))
        assertFalse(looksLikeGeminiKey(null))
    }

    @Test
    fun `estimateCostUsd computes tier prices per million tokens`() {
        val liteCost = DirectGeminiService.estimateCostUsd(
            model = "gemini-3.5-flash-lite",
            inputTokens = 1_000_000,
            outputTokens = 1_000_000,
        )
        assertEquals(2.80, liteCost, 0.0001)

        val flashCost = DirectGeminiService.estimateCostUsd(
            model = "gemini-3.5-flash",
            inputTokens = 1_000_000,
            outputTokens = 1_000_000,
        )
        assertEquals(4.50, flashCost, 0.0001)

        val typicalMealCost = DirectGeminiService.estimateCostUsd(
            model = "gemini-3.5-flash-lite",
            inputTokens = 1200,
            outputTokens = 1500,
        )
        assertTrue(typicalMealCost > 0.003 && typicalMealCost < 0.005)
    }

    @Test
    fun `AiCallUsage totals input and output tokens`() {
        val usage = AiCallUsage(
            model = "gemini-3.5-flash-lite",
            inputTokens = 1150,
            outputTokens = 1420,
            estimatedCostUsd = 0.0039,
        )
        assertEquals(2570, usage.totalTokens)
    }

    @Test
    fun `formatUsd formats zero, sub-cent, and standard dollar amounts`() {
        assertEquals("$0", formatUsd(0.0))
        assertEquals("<$0,01", formatUsd(0.004))
        assertEquals("$1,25", formatUsd(1.25))
    }

    @Test
    fun `AVAILABLE_MODELS includes free and paid models with accurate lookup and pricing`() {
        val models = DirectGeminiService.AVAILABLE_MODELS
        assertTrue(models.any { it.id == "gemini-3.5-flash" && it.isFreeTier })
        assertTrue(models.any { it.id == "gemini-3.5-flash-lite" && it.isFreeTier })
        assertTrue(models.any { it.id == "gemini-3.8-flash" && it.isFreeTier })
        assertTrue(models.any { it.id == "gemini-4-neon" && !it.isFreeTier })
        assertEquals("gemini-3.5-flash", DirectGeminiService.FALLBACK_MODELS.first())

        val flash35 = DirectGeminiService.findModelOption("gemini-3.5-flash")
        assertEquals("Ücretsiz", flash35.tierLabelTr)

        val flash38 = DirectGeminiService.findModelOption("gemini-3.8-flash")
        assertEquals("Ücretsiz", flash38.tierLabelTr)

        val neon = DirectGeminiService.findModelOption("gemini-4-neon")
        assertEquals("Ücretli", neon.tierLabelTr)
        assertFalse(neon.isFreeTier)

        val hydroCost = DirectGeminiService.estimateCostUsd("gemini-4-hydrogen", 1_000_000, 1_000_000)
        assertEquals(9.0, hydroCost, 0.0001)

        val neonCost = DirectGeminiService.estimateCostUsd("gemini-4-neon", 1_000_000, 1_000_000)
        assertEquals(18.0, neonCost, 0.0001)
    }

    @Test
    fun `thinkingLevelForModel selects fast thinking levels for Gemini 3 and 4 models`() {
        assertEquals("minimal", DirectGeminiService.thinkingLevelForModel("gemini-3.5-flash"))
        assertEquals("minimal", DirectGeminiService.thinkingLevelForModel("gemini-3.5-flash-lite"))
        assertEquals("minimal", DirectGeminiService.thinkingLevelForModel("gemini-3.6-flash"))
        assertEquals("low", DirectGeminiService.thinkingLevelForModel("gemini-3.8-flash"))
        assertEquals("low", DirectGeminiService.thinkingLevelForModel("gemini-4-hydrogen"))
        assertEquals("low", DirectGeminiService.thinkingLevelForModel("gemini-4-neon"))
        assertEquals(null, DirectGeminiService.thinkingLevelForModel("gemini-flash-latest"))
    }

    @Test
    fun `resolveMeaningfulCorrection detects real dictation fixes and ignores casing`() {
        assertEquals(
            "Tereyağlı soslu tavuk",
            DirectGeminiService.resolveMeaningfulCorrection("derya soslu tavuk", "Tereyağlı soslu tavuk"),
        )
        assertEquals(
            null,
            DirectGeminiService.resolveMeaningfulCorrection("1 tabak mercimek çorbası", "1 Tabak Mercimek Çorbası"),
        )
        assertEquals(null, DirectGeminiService.resolveMeaningfulCorrection("pilav", null))
    }

    @Test
    fun `buildUserPrompt includes alternative STT hypotheses when voice input has them`() {
        val prompt = DirectGeminiService.buildUserPrompt(
            userText = "derya soslu tavuk",
            isVoiceInput = true,
            voiceAlternatives = listOf("derya soslu tavuk", "tereyağlı soslu tavuk", "deryalı soslu tavuk"),
        )
        assertTrue(prompt.contains("derya soslu tavuk"))
        assertTrue(prompt.contains("tereyağlı soslu tavuk"))
        assertTrue(prompt.contains("corrected_text_tr"))

        val fullDayPrompt = DirectGeminiService.buildUserPrompt(
            userText = "2 yumurta, kuru fasulye, mercimek çorbası, 1 elma",
            isVoiceInput = false,
            voiceAlternatives = emptyList(),
            autoDistributeMeals = true,
        )
        assertTrue(fullDayPrompt.contains("TÜM GÜN MODU"))
        assertTrue(fullDayPrompt.contains("meal_type"))
    }
}
