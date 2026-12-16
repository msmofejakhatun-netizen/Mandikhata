package com.example

import com.example.data.model.SabjiItemDto
import com.example.util.MandiVoiceParser
import com.example.util.VoiceRateSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MandiVoiceParserTest {

    private val masterItems = listOf(
        SabjiItemDto(id = "1", name = "Potato (Aloo)", defaultRate = 24.0, unit = "Kg"),
        SabjiItemDto(id = "2", name = "Tomato (Tamatar)", defaultRate = 40.0, unit = "Kg"),
        SabjiItemDto(id = "3", name = "Onion (Pyaz)", defaultRate = 32.0, unit = "Kg"),
        SabjiItemDto(id = "4", name = "Green Chili (Mirchi)", defaultRate = 60.0, unit = "Kg"),
        SabjiItemDto(id = "5", name = "Coriander (Dhaniya)", defaultRate = 40.0, unit = "Kg"),
        SabjiItemDto(id = "6", name = "Cauliflower (Gobhi)", defaultRate = 45.0, unit = "Kg"),
        SabjiItemDto(id = "7", name = "Ginger (Adrak)", defaultRate = 120.0, unit = "Kg"),
        SabjiItemDto(id = "8", name = "Garlic (Lehsun)", defaultRate = 160.0, unit = "Kg"),
        SabjiItemDto(id = "9", name = "Lady Finger (Bhindi)", defaultRate = 55.0, unit = "Kg")
    )

    @Test
    fun parsesMultiItemHinglishWithGramToKgConversion() {
        val result = MandiVoiceParser.parseTranscript(
            "5 kilo aloo, 2.5 kilo tamatar aur 500 gram mirchi",
            masterItems
        )

        assertEquals(3, result.size)

        assertEquals("Potato (Aloo)", result[0].itemName)
        assertEquals(5.0, result[0].quantity, 0.001)
        assertEquals("Kg", result[0].unit)
        assertEquals(24.0, result[0].rate, 0.01)
        assertEquals(120.0, result[0].totalPrice, 0.01)

        assertEquals("Tomato (Tamatar)", result[1].itemName)
        assertEquals(2.5, result[1].quantity, 0.001)
        assertEquals("Kg", result[1].unit)
        assertEquals(40.0, result[1].rate, 0.01)
        assertEquals(100.0, result[1].totalPrice, 0.01)

        assertEquals("Green Chili (Mirchi)", result[2].itemName)
        assertEquals(0.5, result[2].quantity, 0.001)
        assertEquals("Kg", result[2].unit)
        assertEquals(60.0, result[2].rate, 0.01)
        assertEquals(30.0, result[2].totalPrice, 0.01)
        assertTrue(result[2].convertedFromGrams)
    }

    @Test
    fun parsesHindiFractionsAndNumberWords() {
        val result = MandiVoiceParser.parseTranscript(
            "aadha kilo pyaz, dedh kilo gobhi, dhai kilo batata, sawa kilo adrak aur paune kilo lehsun",
            masterItems
        )

        assertEquals(5, result.size)
        assertEquals(0.5, result[0].quantity, 0.001)
        assertEquals("Onion (Pyaz)", result[0].itemName)

        assertEquals(1.5, result[1].quantity, 0.001)
        assertEquals("Cauliflower (Gobhi)", result[1].itemName)

        assertEquals(2.5, result[2].quantity, 0.001)
        assertEquals("Potato (Aloo)", result[2].itemName)

        assertEquals(1.25, result[3].quantity, 0.001)
        assertEquals("Ginger (Adrak)", result[3].itemName)

        assertEquals(0.75, result[4].quantity, 0.001)
        assertEquals("Garlic (Lehsun)", result[4].itemName)
    }

    @Test
    fun overridesMasterRateWhenSpokenRateIsProvided() {
        val result = MandiVoiceParser.parseTranscript(
            "5 kilo aloo 25 rupaye ke bhav se aur 5 kg potato rate 28",
            masterItems
        )

        assertEquals(2, result.size)
        assertEquals(25.0, result[0].rate, 0.01)
        assertEquals(VoiceRateSource.SPOKEN_OVERRIDE, result[0].rateSource)
        assertEquals(125.0, result[0].totalPrice, 0.01)

        assertEquals(28.0, result[1].rate, 0.01)
        assertEquals(VoiceRateSource.SPOKEN_OVERRIDE, result[1].rateSource)
        assertEquals(140.0, result[1].totalPrice, 0.01)
    }

    @Test
    fun supportsImplicitSplitsAndMandiWholesaleUnits() {
        val result = MandiVoiceParser.parseTranscript(
            "2 peti tamatar 3 katta kanda 1 darjan nimbu",
            masterItems
        )

        assertEquals(3, result.size)
        assertEquals("Tomato (Tamatar)", result[0].itemName)
        assertEquals(2.0, result[0].quantity, 0.001)
        assertEquals("Crate", result[0].unit)

        assertEquals("Onion (Pyaz)", result[1].itemName)
        assertEquals(3.0, result[1].quantity, 0.001)
        assertEquals("Katta", result[1].unit)

        assertEquals(1.0, result[2].quantity, 0.001)
        assertEquals("Dozen", result[2].unit)
        assertEquals(0.0, result[2].rate, 0.01)
        assertEquals(VoiceRateSource.MISSING_NEEDS_INPUT, result[2].rateSource)
        assertTrue(result[2].toDraftBillItem().needsRateReview)
    }

    @Test
    fun parsesDevanagariHindiTranscript() {
        val result = MandiVoiceParser.parseTranscript(
            "५ किलो आलू 25 रुपये के भाव से और ५०० ग्राम धनिया",
            masterItems
        )

        assertEquals(2, result.size)
        assertEquals("Potato (Aloo)", result[0].itemName)
        assertEquals(5.0, result[0].quantity, 0.001)
        assertEquals(25.0, result[0].rate, 0.01)

        assertEquals("Coriander (Dhaniya)", result[1].itemName)
        assertEquals(0.5, result[1].quantity, 0.001)
        assertEquals("Kg", result[1].unit)
        assertEquals(40.0, result[1].rate, 0.01)
    }
}
