package com.example.features.trips

import com.example.features.obd.ObdConnectionState
import com.example.features.obd.ObdLiveSnapshot
import com.example.features.trips.gps.TripGpsLiveSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class TripPerformanceTelemetrySmoothingTest {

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
