package com.evoveo.tandem.health

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthPacketTest {

    @Test
    fun `v2 frame layout is 21 bytes`() {
        val p = HealthRecord(HealthRecord.TYPE_STEPS, 1_000L, 61_000L, 250.0).encode()
        assertEquals(21, p.size)
        assertEquals(HealthRecord.TYPE_STEPS, p[0])
        var start = 0L
        for (i in 0..7) start = start or ((p[1 + i].toLong() and 0xFF) shl (8 * i))
        assertEquals(1_000L, start)
        var end = 0L
        for (i in 0..7) end = end or ((p[9 + i].toLong() and 0xFF) shl (8 * i))
        assertEquals(61_000L, end)
        var bits = 0
        for (i in 0..3) bits = bits or ((p[17 + i].toInt() and 0xFF) shl (8 * i))
        assertEquals(250.0f, Float.fromBits(bits))
    }
}
