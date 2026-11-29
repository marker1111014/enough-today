package app.finitude.ledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class TimeBoundaryCalculatorTest {

    private val start = 8 * 60 + 30 // 08:30
    private val end = 17 * 60 + 30  // 17:30

    @Test
    fun `before start time yields zero progress and before phase`() {
        val snap = TimeBoundaryCalculator.calculate(start, end, LocalTime.of(8, 0))
        assertEquals(BoundaryPhase.BEFORE_START, snap.phase)
        assertEquals(0f, snap.progressFraction, 0.0001f)
        assertEquals("08:30", snap.startLabel)
        assertEquals("17:30", snap.endLabel)
    }

    @Test
    fun `midpoint of workday yields half progress and within boundary phase`() {
        val snap = TimeBoundaryCalculator.calculate(start, end, LocalTime.of(13, 0))
        assertEquals(BoundaryPhase.WITHIN_BOUNDARY, snap.phase)
        assertEquals(0.5f, snap.progressFraction, 0.001f)
    }

    @Test
    fun `after end time yields full progress and after end phase`() {
        val snap = TimeBoundaryCalculator.calculate(start, end, LocalTime.of(18, 15))
        assertEquals(BoundaryPhase.AFTER_END, snap.phase)
        assertEquals(1f, snap.progressFraction, 0.0001f)
    }

    @Test
    fun `millisUntilEnd returns null after boundary end and positive before end`() {
        assertNotNull(TimeBoundaryCalculator.millisUntilEnd(end, LocalTime.of(17, 0)))
        assertNull(TimeBoundaryCalculator.millisUntilEnd(end, LocalTime.of(17, 30)))
        assertNull(TimeBoundaryCalculator.millisUntilEnd(end, LocalTime.of(19, 0)))
    }
}
