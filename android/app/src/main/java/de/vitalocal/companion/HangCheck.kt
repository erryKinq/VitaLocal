package de.vitalocal.companion

const val STUCK_MS = 3_000L

/** Detects touches that reach the Activity but never reach Compose after a resume. */
class HangCheck(private val now: () -> Long) {
    private var firstRawTouch: Long? = null
    private var composeTouched = false
    private var fired = false

    fun resumed() {
        firstRawTouch = null
        composeTouched = false
        fired = false
    }

    fun rawTouch() {
        if (firstRawTouch == null) firstRawTouch = now()
    }

    fun composeTouch() {
        composeTouched = true
    }

    fun check(): Boolean {
        if (fired || composeTouched) return false
        val start = firstRawTouch ?: return false
        if (now() - start <= STUCK_MS) return false
        fired = true
        return true
    }
}

fun isMainBlocked(lastBeatMs: Long, nowMs: Long): Boolean = nowMs - lastBeatMs > 4_000L
