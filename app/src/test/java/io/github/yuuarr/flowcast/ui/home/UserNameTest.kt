package io.github.yuuarr.flowcast.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class UserNameTest {
    @Test fun initial_is_first_letter_of_the_name() {
        assertEquals("Y", initialOf("yudis"))
        assertEquals("A", initialOf("  andi jalu "))
        assertEquals("", initialOf("   "))
        assertEquals("", initialOf("123"))
    }

    @Test fun welcome_uses_the_name_when_set() {
        assertEquals("Halo, Yudis 👋", welcomeFor(" Yudis "))
        assertEquals("Selamat datang 👋", welcomeFor(""))
    }

    @Test fun cleanName_trims_and_caps_length() {
        assertEquals("Yudis", cleanName("  Yudis \n"))
        assertEquals(20, cleanName("x".repeat(50)).length)
    }
}
