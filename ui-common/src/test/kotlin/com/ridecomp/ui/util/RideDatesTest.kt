package com.ridecomp.ui.util

import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains

class RideDatesTest {
    private val before = Locale.getDefault()

    @AfterTest
    fun tearDown() = Locale.setDefault(before)

    @Test
    fun `dates follow a language change while the app is open`() {
        val augustMs = 1_786_500_000_000
        Locale.setDefault(Locale.ENGLISH)
        assertContains(rideDate(augustMs), "Aug")
        Locale.setDefault(Locale.forLanguageTag("id"))
        assertContains(rideDate(augustMs), "Agu")
        assertContains(rideShortDate(augustMs), "Agu")
    }
}
