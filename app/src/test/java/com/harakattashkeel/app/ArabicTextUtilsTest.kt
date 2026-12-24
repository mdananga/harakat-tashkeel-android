package com.harakattashkeel.app

import com.harakattashkeel.app.engine.ArabicTextUtils
import com.harakattashkeel.app.model.TashkeelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicTextUtilsTest {

    @Test
    fun normalizeForIchkil_stripsDiacriticsAndMapsVariants() {
        val raw = "ٱلسَّلَامُ\u200B عَلَيْـکُمْ"
        val normalized = ArabicTextUtils.normalizeForIchkil(raw)
        assertEquals("السلام عليكم", normalized)
    }

    @Test
    fun stripLastMarkFromWord_preservesTrailingPunctuation() {
        assertEquals("كِتَاب،", ArabicTextUtils.stripLastMarkFromWord("كِتَابٌ،"))
        assertEquals("الْعِلْم.", ArabicTextUtils.stripLastMarkFromWord("الْعِلْمُ."))
        assertEquals("مُحَمَّد", ArabicTextUtils.stripLastMarkFromWord("مُحَمَّدٌ"))
    }

    @Test
    fun reduceWordHarakat_keepsShaddaAndTanwinRemovesRedundantMadd() {
        val out = ArabicTextUtils.reduceWordHarakat("كِتَابٌ")
        assertEquals("كِتابٌ", out)
        val lam = ArabicTextUtils.reduceWordHarakat("الْعِلْمُ")
        assertFalse(lam.contains("لْ"))
    }

    @Test
    fun normalizeArabicText_standardizesAlefAndRemovesTatweel() {
        assertEquals("اسلام احمد", ArabicTextUtils.normalizeArabicText("إِسْـلَام".replace("\u064E", "").replace("\u0650", "").replace("\u0652", "") + " أَحمد".replace("\u064E", "")))
    }

    @Test
    fun needsAiRepair_detectsLowConfOcrArtifactsAndMissingHarakat() {
        assertTrue(ArabicTextUtils.needsAiRepair("كت3اب", TashkeelMode.FULL, 0.99))
        assertTrue(ArabicTextUtils.needsAiRepair("كتاب", TashkeelMode.FULL, 0.95))
        assertTrue(ArabicTextUtils.needsAiRepair("كَتَبَ", TashkeelMode.FULL, 0.60))
        assertFalse(ArabicTextUtils.needsAiRepair("كَتَبَ", TashkeelMode.FULL, 0.92))
    }

    @Test
    fun labelTable_has16Entries() {
        assertEquals(16, ArabicTextUtils.LABEL_TO_COMBO.size)
        assertEquals("\u0651\u064E", ArabicTextUtils.LABEL_TO_COMBO[7])
        assertEquals("\u0651\u064D", ArabicTextUtils.LABEL_TO_COMBO[15])
    }

    @Test
    fun softmax_sumsToOne() {
        val logits = floatArrayOf(1f, 2f, 3f, 0.5f)
        val probs = ArabicTextUtils.softmax(logits, 0, logits.size)
        assertEquals(1.0, probs.sum(), 1e-6)
        assertTrue(probs[2] > probs[1] && probs[1] > probs[0])
    }
}
