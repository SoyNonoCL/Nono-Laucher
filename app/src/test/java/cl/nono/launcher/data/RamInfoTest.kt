package cl.nono.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RamInfoTest {
    private val gib = 1024L * 1024 * 1024

    @Test fun nominal() {
        assertEquals(8, RamInfo.nominalGb((7.3 * gib).toLong()))
        assertEquals(12, RamInfo.nominalGb((11.2 * gib).toLong()))
        assertEquals(4, RamInfo.nominalGb((3.6 * gib).toLong()))
    }

    @Test fun label() {
        val r = RamInfo.from((7.3 * gib).toLong(), (2.2 * gib).toLong(), (0.3 * gib).toLong(), false)
        assertEquals("RAM 5,1 / 8 GB", r.label())
        assertEquals(RamInfo.Level.OK, r.level)
    }

    @Test fun levels() {
        val t = (7.3 * gib).toLong(); val th = (0.3 * gib).toLong()
        assertEquals(RamInfo.Level.HIGH, RamInfo.from(t, (0.5 * gib).toLong(), th, false).level)
        assertEquals(RamInfo.Level.CRITICAL, RamInfo.from(t, (0.25 * gib).toLong(), th, false).level)
        assertEquals(RamInfo.Level.CRITICAL, RamInfo.from(t, (2 * gib), th, true).level)
    }

    @Test fun swap() {
        val (used, total) = RamInfo.parseSwap("MemTotal:  7654321 kB\nSwapTotal:      16777216 kB\nSwapFree:       14574592 kB\n")
        assertEquals(16L * gib, total)
        val r = RamInfo.from((7.3 * gib).toLong(), (2.2 * gib).toLong(), (0.3 * gib).toLong(), false).copy(swapUsedBytes = used, swapTotalBytes = total)
        assertEquals("Boost 2,1 / 16 GB", r.swapLabel())
    }
}
