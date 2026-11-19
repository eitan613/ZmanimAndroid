package com.example.zmanim.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LearningReferenceTest {
    @Test fun hebrewSectionNumbersInBothLanguages() {
        assertEquals("הלכות לשון הרע ח:ו–ח:ז", hebrewLearningReference("הלכות לשון הרע 8.6-8.7"))
        assertEquals("Hilchos LH ח:ו–ח:ז", hebrewLearningReference("Hilchos LH 8.6-8.7"))
        assertEquals("Hakdamah כח, לג, לד", hebrewLearningReference("Hakdamah 28, 33, 34"))
    }
}
