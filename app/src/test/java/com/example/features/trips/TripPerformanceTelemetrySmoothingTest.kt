package com.example.features.trips

import com.example.features.obd.ObdConnectionState
import com.example.features.obd.ObdLiveSnapshot
import com.example.features.trips.gps.TripGpsLiveSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class TripPerformanceTelemetrySmoothingTest {


    @Test
    fun staleEngineLoadIsExcludedFromTripPerformanceSamples() {
        val recorder = TripPerformanceTelemetryRecorder()
        val gps = TripGpsLiveSnapshot()
        val staleLoad = ObdLiveSnapshot(
            connectionState = ObdConnectionState.CONNECTED,
            engineLoadPct = 62.0,
            pidLastUpdatedMs = mapOf(
                com.example.features.obd.Elm327ProtocolEngine.PID_ENGINE_LOAD to 1_000L
            )
        )

        recorder.recordObservation(null, gps, staleLoad, nowMillis = 20_000L)
        assertEquals(
            "Carga antiga não pode ser registrada como amostra atual.",
            0,
            recorder.sessionAnalytics.value.samples.size
        )

        val freshLoad = staleLoad.copy(
            pidLastUpdatedMs = mapOf(
                com.example.features.obd.Elm327ProtocolEngine.PID_ENGINE_LOAD to 19_999L
            )
        )
        recorder.recordObservation(null, gps, freshLoad, nowMillis = 20_000L)
        assertEquals(1, recorder.sessionAnalytics.value.samples.size)
        assertEquals(
            62.0,
            recorder.sessionAnalytics.value.samples.last().engineLoadPct!!,
            0.01
        )
    }

    @Test
    fun motionCountersArePublishedAtMostOncePerSecond() {
        val recorder = TripPerformanceTelemetryRecorder()
        val obd = ObdLiveSnapshot(
            connectionState = ObdConnectionState.CONNECTED,
            vehicleSpeedKmh = 0
        )
        val gps = TripGpsLiveSnapshot()

        recorder.recordObservation(null, gps, obd, nowMillis = 10_000L)
        val initialStoppedTime = recorder.sessionAnalytics.value.obdStoppedTimeMs

        recorder.recordObservation(null, gps, obd, nowMillis = 10_200L)
        assertEquals(
            "Sub-second OBD ticks must not trigger another chart-state emission.",
            initialStoppedTime,
            recorder.sessionAnalytics.value.obdStoppedTimeMs
        )

        recorder.recordObservation(null, gps, obd, nowMillis = 11_000L)
        assertEquals(1_000L, recorder.sessionAnalytics.value.obdStoppedTimeMs)
    }
}
