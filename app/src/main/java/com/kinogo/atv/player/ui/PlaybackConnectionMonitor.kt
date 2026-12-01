package com.kinogo.atv.player.ui

import com.kinogo.atv.player.PlaybackQualityPolicy

internal data class PlaybackConnectionWarning(
    val throughputBitsPerSecond: Long?,
    val currentQuality: String,
    val recommendedQuality: String?,
)

/** Uses Media3's media-transfer estimates only; it never starts a separate speed test. */
internal class PlaybackConnectionMonitor(
    private val sustainedBufferingMs: Long = 5_000L,
    private val unknownThroughputBufferingMs: Long = 10_000L,
    private val stableDismissMs: Long = 3_000L,
    private val cooldownMs: Long = 30_000L,
    private val sampleCount: Int = 5,
) {
    private val estimates = ArrayDeque<Long>()
    private var bufferingSinceMs: Long? = null
    private var stableSinceMs: Long? = null
    private var warningIssuedForCurrentBuffering = false
    private var lastWarningAtMs = Long.MIN_VALUE
    private var activeWarning: PlaybackConnectionWarning? = null

    fun recordBandwidthEstimate(bitsPerSecond: Long) {
        if (bitsPerSecond <= 0L) return
        estimates.addLast(bitsPerSecond)
        while (estimates.size > sampleCount) estimates.removeFirst()
    }

    fun observe(
        nowMs: Long,
        buffering: Boolean,
        playbackIntended: Boolean,
        currentQuality: String,
        currentBitrate: Int?,
        availableQualities: List<String>,
    ): PlaybackConnectionWarning? {
        if (!playbackIntended) {
            bufferingSinceMs = null
            stableSinceMs = null
            activeWarning = null
            return null
        }
        if (!buffering) {
            bufferingSinceMs = null
            stableSinceMs = stableSinceMs ?: nowMs
            if (nowMs - requireNotNull(stableSinceMs) >= stableDismissMs) {
                activeWarning = null
                warningIssuedForCurrentBuffering = false
            }
            return activeWarning
        }

        stableSinceMs = null
        val startedAt = bufferingSinceMs ?: nowMs.also { bufferingSinceMs = it }
        val elapsed = nowMs - startedAt
        if (
            warningIssuedForCurrentBuffering ||
            lastWarningAtMs != Long.MIN_VALUE && nowMs - lastWarningAtMs < cooldownMs
        ) {
            return activeWarning
        }
        val throughput = estimates.takeIf { it.isNotEmpty() }?.average()?.toLong()
        val measuredSlow = throughput != null && currentBitrate != null &&
            throughput < currentBitrate.toLong() * 115L / 100L
        val shouldWarn = elapsed >= sustainedBufferingMs && measuredSlow ||
            elapsed >= unknownThroughputBufferingMs
        if (!shouldWarn) return activeWarning

        warningIssuedForCurrentBuffering = true
        lastWarningAtMs = nowMs
        activeWarning = PlaybackConnectionWarning(
            throughputBitsPerSecond = throughput,
            currentQuality = currentQuality,
            recommendedQuality = nextLowerAvailableQuality(currentQuality, availableQualities),
        )
        return activeWarning
    }

    fun dismiss(nowMs: Long) {
        activeWarning = null
        warningIssuedForCurrentBuffering = true
        lastWarningAtMs = nowMs
    }
}

internal fun nextLowerAvailableQuality(
    currentQuality: String,
    availableQualities: List<String>,
): String? {
    val currentHeight = PlaybackQualityPolicy.height(currentQuality) ?: return null
    return availableQualities
        .mapNotNull { label -> PlaybackQualityPolicy.height(label)?.let { it to label } }
        .filter { (height, _) -> height < currentHeight }
        .maxByOrNull { (height, _) -> height }
        ?.second
}
