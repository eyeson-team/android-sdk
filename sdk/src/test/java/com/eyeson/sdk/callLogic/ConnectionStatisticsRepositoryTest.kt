package com.eyeson.sdk.callLogic

import com.eyeson.sdk.model.local.call.ConnectionStatisticLocal
import com.eyeson.sdk.model.local.call.ConnectionStatisticLocal.EntryReceived
import com.eyeson.sdk.model.local.call.ConnectionStatisticLocal.EntrySent
import org.webrtc.RTCStats
import org.webrtc.RTCStatsReport
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * `ConnectionStatisticUpdated`'s `*Delta` values are how much each cumulative WebRTC counter grew
 * since the previous report. The counters can also go down: `packetsLost` when duplicate or late
 * packets arrive, and every counter when renegotiation replaces an RTP stream.
 */
class ConnectionStatisticsRepositoryTest {

    private val repository = ConnectionStatisticsRepository()

    @Test
    fun noStatisticBeforeTheSecondReport() {
        repository.addNewRTCStatsReport(report(1_000_000, Totals(1_000, 100, 1)))

        assertNull(repository.getStatsInfo())
    }

    @Test
    fun deltasCountSinceThePreviousReport() {
        repository.addNewRTCStatsReport(
            report(
                1_000_000,
                audioIn = Totals(1_000, 50, 1),
                videoIn = Totals(20_000, 200, 2),
                audioOut = Totals(3_000, 60, 3),
                videoOut = Totals(40_000, 400, 4),
            )
        )
        repository.addNewRTCStatsReport(
            report(
                2_000_000,
                audioIn = Totals(1_500, 75, 2),
                videoIn = Totals(26_000, 260, 5),
                audioOut = Totals(3_700, 90, 3),
                videoOut = Totals(49_000, 480, 8),
            )
        )

        assertEquals(
            ConnectionStatisticLocal(
                2_000_000,
                audioOut = EntrySent(AUDIO_OUT_JITTER, 700, 30, 0, AUDIO_RTT),
                videoOut = EntrySent(VIDEO_OUT_JITTER, 9_000, 80, 4, VIDEO_RTT),
                audioIn = EntryReceived(AUDIO_IN_JITTER, 500, 25, 1),
                videoIn = EntryReceived(VIDEO_IN_JITTER, 6_000, 60, 3),
            ),
            repository.getStatsInfo()
        )
    }

    @Test
    fun decreasedPacketsLostCountsAsNoLoss() {
        repository.addNewRTCStatsReport(report(1_000_000, Totals(1_000, 100, 10)))
        repository.addNewRTCStatsReport(report(2_000_000, Totals(1_100, 110, 7)))

        assertEquals(statistic(2_000_000, Totals(100, 10, 0)), repository.getStatsInfo())
    }

    @Test
    fun restartedCountersCountAsNothing() {
        repository.addNewRTCStatsReport(report(1_000_000, Totals(50_000, 500, 20)))
        repository.addNewRTCStatsReport(report(2_000_000, Totals(1_200, 12, 0)))

        assertEquals(statistic(2_000_000, Totals(0, 0, 0)), repository.getStatsInfo())
    }

    @Test
    fun deltasResumeFromRestartedCounters() {
        repository.addNewRTCStatsReport(report(1_000_000, Totals(50_000, 500, 20)))
        repository.addNewRTCStatsReport(report(2_000_000, Totals(1_200, 12, 0)))
        repository.addNewRTCStatsReport(report(3_000_000, Totals(2_000, 20, 1)))

        assertEquals(statistic(3_000_000, Totals(800, 8, 1)), repository.getStatsInfo())
    }

    /** One stream's cumulative counters, or the deltas expected for it. */
    private data class Totals(val bytes: Long, val packets: Long, val lost: Int)

    /** Outbound packet loss is what the remote side reports, in `remote-inbound-rtp`. */
    private fun report(
        timestampUs: Long,
        audioIn: Totals,
        videoIn: Totals = audioIn,
        audioOut: Totals = audioIn,
        videoOut: Totals = audioIn,
    ): RTCStatsReport {
        val stats = listOf(
            stats(
                "inbound-rtp", "audio",
                "bytesReceived" to BigInteger.valueOf(audioIn.bytes),
                "packetsReceived" to audioIn.packets,
                "packetsLost" to audioIn.lost,
                "jitter" to AUDIO_IN_JITTER,
            ),
            stats(
                "inbound-rtp", "video",
                "bytesReceived" to BigInteger.valueOf(videoIn.bytes),
                "packetsReceived" to videoIn.packets,
                "packetsLost" to videoIn.lost,
                "jitter" to VIDEO_IN_JITTER,
            ),
            stats(
                "outbound-rtp", "audio",
                "bytesSent" to BigInteger.valueOf(audioOut.bytes),
                "packetsSent" to audioOut.packets,
            ),
            stats(
                "outbound-rtp", "video",
                "bytesSent" to BigInteger.valueOf(videoOut.bytes),
                "packetsSent" to videoOut.packets,
            ),
            stats(
                "remote-inbound-rtp", "audio",
                "packetsLost" to audioOut.lost,
                "jitter" to AUDIO_OUT_JITTER,
                "roundTripTime" to AUDIO_RTT,
            ),
            stats(
                "remote-inbound-rtp", "video",
                "packetsLost" to videoOut.lost,
                "jitter" to VIDEO_OUT_JITTER,
                "roundTripTime" to VIDEO_RTT,
            ),
        )
        return RTCStatsReport(timestampUs, stats.associateBy { it.id })
    }

    private fun stats(type: String, kind: String, vararg members: Pair<String, Any>): RTCStats {
        return RTCStats(0, type, "$type-$kind", mapOf("kind" to kind, *members))
    }

    /** The same deltas for every stream. */
    private fun statistic(timestampUs: Long, delta: Totals): ConnectionStatisticLocal {
        val lost = delta.lost.toLong()
        return ConnectionStatisticLocal(
            timestampUs,
            audioOut = EntrySent(AUDIO_OUT_JITTER, delta.bytes, delta.packets, lost, AUDIO_RTT),
            videoOut = EntrySent(VIDEO_OUT_JITTER, delta.bytes, delta.packets, lost, VIDEO_RTT),
            audioIn = EntryReceived(AUDIO_IN_JITTER, delta.bytes, delta.packets, lost),
            videoIn = EntryReceived(VIDEO_IN_JITTER, delta.bytes, delta.packets, lost),
        )
    }

    private companion object {
        // Distinct per stream, so a value read from the wrong stream fails the comparison.
        const val AUDIO_IN_JITTER = 0.01
        const val VIDEO_IN_JITTER = 0.02
        const val AUDIO_OUT_JITTER = 0.03
        const val VIDEO_OUT_JITTER = 0.04
        const val AUDIO_RTT = 0.05
        const val VIDEO_RTT = 0.06
    }
}
