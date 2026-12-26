package com.example.ui.util

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.WindowManager

data class DisplayRefreshRateInfo(
    val currentRefreshRate: Float,
    val maxSupportedRefreshRate: Float,
    val minSupportedRefreshRate: Float,
    val isHighRefreshRateSupported: Boolean,
    val is120HzSupported: Boolean,
    val isAdaptive120HzEnabled: Boolean = true,
)

object DisplayRefreshRateHelper {
    private const val TAG = "DisplayRefreshRateHelper"
    private const val TARGET_MAX_REFRESH_RATE = 120f
    private const val TARGET_MIN_REFRESH_RATE = 60f

    /**
     * Configures the Activity's Window to automatically unlock and dynamically scale
     * display refresh rate up to 120Hz (or the highest rate supported by the hardware, e.g. 90Hz/120Hz),
     * enabling silky smooth scrolling, spring animations, and responsive touch gestures,
     * while retaining power efficiency during static idle states.
     */
    fun applyDynamicHighRefreshRate(activity: Activity, targetMaxFps: Float = TARGET_MAX_REFRESH_RATE) {
        try {
            val window = activity.window ?: return
            val params = window.attributes ?: WindowManager.LayoutParams()

            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }

            val modes = display?.supportedModes ?: emptyArray()
            val maxAvailableRate = modes.map { it.refreshRate }.maxOrNull()
                ?: display?.refreshRate
                ?: 60f

            // Clamp target max rate up to 120Hz (or device's supported upper ceiling)
            val effectiveMaxRate = maxAvailableRate.coerceAtMost(targetMaxFps).coerceAtLeast(60f)

            // API 23+: Signal high refresh rate preference to platform display compositor
            params.preferredRefreshRate = effectiveMaxRate

            // Select the optimal display mode that matches the current physical resolution
            // and highest refresh rate up to effectiveMaxRate + 0.5f tolerance.
            val currentMode = display?.mode
            if (currentMode != null && modes.isNotEmpty()) {
                val resolutionMatchedModes = modes.filter { mode ->
                    mode.physicalWidth == currentMode.physicalWidth &&
                        mode.physicalHeight == currentMode.physicalHeight
                }
                val candidateModes = if (resolutionMatchedModes.isNotEmpty()) resolutionMatchedModes else modes.toList()
                val bestMode = candidateModes
                    .filter { it.refreshRate <= effectiveMaxRate + 0.5f }
                    .maxByOrNull { it.refreshRate }
                    ?: candidateModes.maxByOrNull { it.refreshRate }

                if (bestMode != null) {
                    params.preferredDisplayModeId = bestMode.modeId
                }
            }

            // API 31+ (Android 12+): Safe reflection for OEM min/max display refresh rate attributes
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    params.javaClass.getField("preferredMinDisplayRefreshRate").setFloat(params, TARGET_MIN_REFRESH_RATE)
                    params.javaClass.getField("preferredMaxDisplayRefreshRate").setFloat(params, effectiveMaxRate)
                }
            }

            window.attributes = params

            // Android 15+ (API 35+) Adaptive Refresh Rate (ARR) touch boost & frame rate
            if (Build.VERSION.SDK_INT >= 35) {
                runCatching {
                    window.setFrameRateBoostOnTouchEnabled(true)
                }
                runCatching {
                    window.decorView.setRequestedFrameRate(effectiveMaxRate)
                }
            }

            Log.i(
                TAG,
                "Dynamic refresh rate applied: min=$TARGET_MIN_REFRESH_RATE Hz, max=$effectiveMaxRate Hz, display=${display?.displayId}",
            )
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to apply dynamic high refresh rate: ${e.message}", e)
        }
    }

    /**
     * Inspects the current display refresh rate and hardware capabilities.
     */
    fun getDisplayRefreshRateInfo(context: Context): DisplayRefreshRateInfo {
        return try {
            val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            val currentRate = display?.refreshRate ?: 60f
            val modes = display?.supportedModes ?: emptyArray()
            val rates = modes.map { it.refreshRate }
            val maxRate = rates.maxOrNull() ?: currentRate
            val minRate = rates.minOrNull() ?: 60f
            val isHighSupported = maxRate >= 85f
            val is120Supported = maxRate >= 115f

            DisplayRefreshRateInfo(
                currentRefreshRate = currentRate,
                maxSupportedRefreshRate = maxRate,
                minSupportedRefreshRate = minRate,
                isHighRefreshRateSupported = isHighSupported,
                is120HzSupported = is120Supported,
                isAdaptive120HzEnabled = true,
            )
        } catch (_: Throwable) {
            DisplayRefreshRateInfo(
                currentRefreshRate = 60f,
                maxSupportedRefreshRate = 60f,
                minSupportedRefreshRate = 60f,
                isHighRefreshRateSupported = false,
                is120HzSupported = false,
                isAdaptive120HzEnabled = true,
            )
        }
    }
}
