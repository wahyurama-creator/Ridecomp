package com.ridecomp.ui.component

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** On a phone, as the words and their order come from Android. */
@RunWith(AndroidJUnit4::class)
class FullDateTest {
    @Test
    fun theDayOfTheMonthHasNoLeadingZero() {
        val day = LocalDate.of(2027, 3, 9)

        assertEquals("Selasa, 9 Maret 2027", fullDate(day, Locale.forLanguageTag("id")))
        assertEquals("Tuesday, March 9, 2027", fullDate(day, Locale.US))
    }
}
