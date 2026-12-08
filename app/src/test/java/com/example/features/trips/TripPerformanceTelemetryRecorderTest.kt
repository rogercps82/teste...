package com.example.features.trips

import com.example.features.obd.Elm327ProtocolEngine
import com.example.features.obd.ObdConnectionState
import com.example.features.obd.ObdLiveSnapshot
import com.example.features.trips.gps.TripGpsLiveSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripPerformanceTelemetryRecorderTest {

    @Test
    fun longSessionKeepsRepresentativeSamplesFromStartMiddleAndEnd() {
        val recorder = TripPerformanceTelemetryRecorder(
            maxSamples = 3,
            minSampleIntervalMs = 0L
        )

        repeat(5) { index ->
            val now = 1_000L + index * 1_000L
            val obd = ObdLiveSnapshot(
                connectionState = ObdConnectionState.CONNECTED,
                rpm = 1_000f + index * 100f,
                pidLastUpdatedMs = mapOf(
                    Elm327ProtocolEngine.PID_ENGINE_RPM to now
                )
            )
            recorder.recordObservation(
                activeTrip = null,
                gpsSnapshot = TripGpsLiveSnapshot(),
                obdSnapshot = obd,
                nowMillis = now
            )
        }

        val samples = recorder.sessionAnalytics.value.samples
        assertEquals(3, samples.size)
        assertEquals(listOf(1_000L, 3_000L, 5_000L), samples.map { it.timestampMs })
        assertEquals(1_000f, samples.first().rpm!!, 0.001f)
        assertEquals(1_200f, samples[1].rpm!!, 0.001f)
        assertEquals(1_400f, samples.last().rpm!!, 0.001f)
    }

    @Test
    fun staleObdPidIsNotRecordedAsCurrentTelemetry() {
        val recorder = TripPerformanceTelemetryRecorder(
            maxSamples = 120,
            minSampleIntervalMs = 0L
        )
        val obd = ObdLiveSnapshot(
            connectionState = ObdConnectionState.CONNECTED,
            rpm = 1_800f,
            pidLastUpdatedMs = mapOf(
                Elm327ProtocolEngine.PID_ENGINE_RPM to 1_000L
            )
        )

        recorder.recordObservation(
            activeTrip = null,
            gpsSnapshot = TripGpsLiveSnapshot(),
            obdSnapshot = obd,
            nowMillis = 14_001L
        )

        assertTrue(recorder.sessionAnalytics.value.samples.isEmpty())
    }
}
