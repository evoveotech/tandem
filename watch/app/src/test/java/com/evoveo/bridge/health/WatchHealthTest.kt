package com.evoveo.bridge.health

import org.junit.Assert.assertEquals
import org.junit.Test

class WatchHealthTest {

    @Test
    fun `packet layout matches iOS HealthPacket decode`() {
        val p = WatchHealth.packet(WatchHealth.TYPE_HR, 72, atMs = 1_000_000L)
        assertEquals(13, p.size)
        assertEquals(WatchHealth.TYPE_HR, p[0])
        var ms = 0L
        for (i in 0..7) ms = ms or ((p[1 + i].toLong() and 0xFF) shl (8 * i))
        assertEquals(1_000_000L, ms)
        var v = 0L
        for (i in 0..3) v = v or ((p[9 + i].toLong() and 0xFF) shl (8 * i))
        assertEquals(72L, v)
    }
}
