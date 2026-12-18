package org.organiza.presentation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UsageTrendTest {
    @Test
    fun `hourly trend accumulates monotonically from start of day and identifies peak hour`() {
        val perHour = MutableList(24) { 0L }.apply {
            this[8] = 15
            this[14] = 45
            this[21] = 20
        }
        val points = UsageReport.buildHourly(perHour)
        assertEquals(24, points.size)
        assertEquals(0L, points[0].cumulative)
        assertEquals(15L, points[8].cumulative)
        assertEquals(60L, points[14].cumulative)
        assertEquals(80L, points[23].cumulative)

        val peak = UsageReport.peakHour(points)
        assertEquals(14, peak?.hour)
        assertEquals(45L, peak?.minutes)
        assertNull(UsageReport.peakHour(UsageReport.buildHourly(List(24) { 0L })))
    }
}
