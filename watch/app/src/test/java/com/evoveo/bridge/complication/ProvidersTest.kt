package com.evoveo.bridge.complication

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvidersTest {

    @Test
    fun `cardinal maps headings to 8-point names`() {
        assertEquals("N", Compass.cardinal(0f))
        assertEquals("N", Compass.cardinal(360f))
        assertEquals("N", Compass.cardinal(359f))
        assertEquals("NE", Compass.cardinal(45f))
        assertEquals("E", Compass.cardinal(90f))
        assertEquals("SE", Compass.cardinal(135f))
        assertEquals("S", Compass.cardinal(180f))
        assertEquals("SW", Compass.cardinal(225f))
        assertEquals("W", Compass.cardinal(269f))
        assertEquals("NW", Compass.cardinal(315f))
        assertEquals("N", Compass.cardinal(-5f))
    }

    @Test
    fun `elevation label uses metric with sign`() {
        assertEquals("~ +66 M", Elevation.label(66.0, imperial = false))
        assertEquals("~ -12 M", Elevation.label(-12.4, imperial = false))
    }

    @Test
    fun `elevation label uses feet when imperial`() {
        assertEquals("~ +217 FT", Elevation.label(66.0, imperial = true))
    }

    @Test
    fun `altitude from pressure uses standard atmosphere`() {
        assertEquals(0.0, Elevation.fromPressure(1013.25f), 0.5)
        val higher = Elevation.fromPressure(1000f)
        assertTrue(higher > 100.0)
    }

    @Test
    fun `rings fractions divide by goals and clamp`() {
        val (move, exercise, stand) = Rings.fractions(
            steps = 5000.0, calories = 300.0, distanceM = 2500.0,
        )
        assertEquals(0.5f, move, 0.001f)
        assertEquals(0.5f, exercise, 0.001f)
        assertEquals(0.5f, stand, 0.001f)

        val over = Rings.fractions(20000.0, 900.0, 9000.0)
        assertEquals(1f, over.first, 0.001f)
        assertEquals(1f, over.second, 0.001f)
        assertEquals(1f, over.third, 0.001f)
    }
}
