package com.hereliesaz.smartfolders.core.web

/**
 * When a web widget's home-screen snapshot should be re-rendered. Home widgets cannot host a
 * WebView, so the face is an image refreshed by a background job; tapping opens the live view.
 */
data class SnapshotPolicy(
    val intervalMinutes: Long = 60,
    val minIntervalMinutes: Long = 15,
    val unmeteredOnly: Boolean = true,
    /** WorkManager runs periodic work up to its flex window early or late; without slack a run a hair early skips a widget for a whole interval. */
    val slackMinutes: Long = 10,
) {
    init { require(minIntervalMinutes >= 15) { "WorkManager periodic floor is 15 minutes" } }

    val effectiveIntervalMinutes: Long get() = maxOf(intervalMinutes, minIntervalMinutes)

    fun isStale(lastRenderedMs: Long?, nowMs: Long): Boolean =
        lastRenderedMs == null || nowMs - lastRenderedMs >= (effectiveIntervalMinutes - minOf(slackMinutes, effectiveIntervalMinutes / 2)) * 60_000
}
