package app.finitude.ledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinitudeRulesTest {

    @Test
    fun `closed list permits up to 10 items and rejects 11th`() {
        assertEquals(10, FinitudeRules.MAX_CLOSED_LIST_SIZE)
        assertTrue(FinitudeRules.canAddToClosedList(0))
        assertTrue(FinitudeRules.canAddToClosedList(9))
        assertFalse(FinitudeRules.canAddToClosedList(10))
        assertFalse(FinitudeRules.canAddToClosedList(15))
        assertFalse(FinitudeRules.canAddToClosedList(-1))
    }

    @Test
    fun `normalizeTitle trims whitespace and rejects blank strings`() {
        assertNull(FinitudeRules.normalizeTitle(""))
        assertNull(FinitudeRules.normalizeTitle("   \n\t  "))
        assertEquals("泡一杯咖啡", FinitudeRules.normalizeTitle("  泡一杯咖啡  "))
    }
}
