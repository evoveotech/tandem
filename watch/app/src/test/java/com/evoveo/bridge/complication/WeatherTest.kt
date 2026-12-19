package com.evoveo.bridge.complication

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTest {

    private fun hourly(startHour: Int, count: Int): Triple<List<String>, List<Double>, List<Int>> {
        val times = (0 until count).map { "2026-12-19T%02d:00".format((startHour + it) % 24) }
        val temps = (0 until count).map { 20.0 + it }
        val codes = List(count) { 0 }
        return Triple(times, temps, codes)
    }

    @Test
    fun `selectHours returns 5 entries starting at current hour with NOW first`() {
        val (times, temps, codes) = hourly(14, 10)
        val hours = Weather.selectHours(times, temps, codes, currentHour = 16)
        assertEquals(5, hours.size)
        assertEquals("NOW", hours[0].label)
        assertEquals(22.0, hours[0].temp, 0.001)
        assertEquals("17", hours[1].label)
        assertEquals("20", hours[4].label)
    }

    @Test
    fun `selectHours clamps when fewer than 5 hours remain`() {
        val (times, temps, codes) = hourly(20, 3)
        val hours = Weather.selectHours(times, temps, codes, currentHour = 20)
        assertEquals(3, hours.size)
        assertEquals("NOW", hours[0].label)
        assertEquals("22", hours[2].label)
    }

    @Test
    fun `selectHours falls back to first hours when current hour not found`() {
        val (times, temps, codes) = hourly(9, 6)
        val hours = Weather.selectHours(times, temps, codes, currentHour = 16)
        assertEquals(5, hours.size)
        assertEquals("NOW", hours[0].label)
        assertEquals("10", hours[1].label)
    }

    @Test
    fun `wmo code maps to icon`() {
        assertEquals(Weather.Icon.SUN, Weather.iconFor(0))
        assertEquals(Weather.Icon.PARTLY, Weather.iconFor(1))
        assertEquals(Weather.Icon.PARTLY, Weather.iconFor(2))
        assertEquals(Weather.Icon.CLOUD, Weather.iconFor(3))
        assertEquals(Weather.Icon.FOG, Weather.iconFor(45))
        assertEquals(Weather.Icon.RAIN, Weather.iconFor(61))
        assertEquals(Weather.Icon.RAIN, Weather.iconFor(80))
        assertEquals(Weather.Icon.SNOW, Weather.iconFor(73))
        assertEquals(Weather.Icon.STORM, Weather.iconFor(95))
    }

    @Test
    fun `header formats current temp and daily high low`() {
        val report = Weather.Report(
            currentTemp = 27.4, high = 29.2, low = 18.6, currentCode = 2,
            hours = emptyList(),
        )
        assertEquals("27°  H:29°  L:19°", Weather.formatHeader(report))
    }
}
