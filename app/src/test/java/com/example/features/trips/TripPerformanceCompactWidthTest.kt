package com.example.features.trips

import android.app.Application
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.ui.theme.AutovexTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h640dp")
class TripPerformanceCompactWidthTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun clusterKeepsBothTelemetryColumnsAndCoreMetricsAtMotoE20Width() {
        // Keep animations paused so this layout regression stays deterministic on CI.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                TripPerformanceCluster(
                    telemetry = TripPerformanceLiveTelemetry(),
                    isDemoMode = true,
                    demoState = TripPerformanceDemoState(),
                    nowMillis = 1_750_000_000_000L
                )
            }
        }

        composeRule.onNodeWithTag("cluster_left_vehicle_status").assertExists()
        composeRule.onNodeWithTag("cluster_right_telemetry").assertExists()
        composeRule.onNodeWithTag("cluster_metric_odometer").assertExists()
        composeRule.onNodeWithTag("cluster_model_badge").assertExists()
    }
}
