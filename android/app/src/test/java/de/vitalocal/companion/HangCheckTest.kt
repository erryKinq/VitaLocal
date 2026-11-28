package de.vitalocal.companion

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HangCheckTest {
    private var now = 0L
    private val check = HangCheck { now }

    @Test
    fun `raw touch without compose touch fires once after three seconds`() {
        check.resumed()
        check.rawTouch()
        now += 3_001L
        assertTrue(check.check())
        assertFalse(check.check())
    }

    @Test
    fun `compose touch prevents the warning`() {
        check.resumed()
        check.rawTouch()
        check.composeTouch()
        now += 10_000L
        assertFalse(check.check())
    }

    @Test
    fun `two seconds is not stuck yet`() {
        check.resumed()
        check.rawTouch()
        now += 2_000L
        assertFalse(check.check())
    }

    @Test
    fun `no touch never fires`() {
        check.resumed()
        now += 60_000L
        assertFalse(check.check())
    }

    @Test
    fun `a new resume allows another warning`() {
        check.resumed()
        check.rawTouch()
        now += 3_001L
        assertTrue(check.check())

        check.resumed()
        check.rawTouch()
        now += 3_001L
        assertTrue(check.check())
    }

    @Test
    fun `main thread is blocked only after four seconds`() {
        assertFalse(isMainBlocked(0L, 4_000L))
        assertTrue(isMainBlocked(0L, 4_001L))
    }
}
