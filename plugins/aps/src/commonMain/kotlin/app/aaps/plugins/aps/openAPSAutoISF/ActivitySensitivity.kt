package app.aaps.plugins.aps.openAPSAutoISF

import app.aaps.core.data.configuration.Constants
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * The sensitivity ratio used for the basal and iobTH calculations of one AutoISF run.
 *
 * A temp target that sets the sensitivity (exercise mode or low temp target lowers sensitivity) takes
 * precedence over the activity monitor. Otherwise detected activity or inactivity adjusts autosens, and
 * a neutral run keeps the autosens ratio.
 */
internal fun autoIsfSensitivityRatio(
    autosensRatio: Double,
    activityRatio: Double,
    activityDetected: Boolean,
    inactivityDetected: Boolean,
    exerciseModeActive: Boolean,
    resistanceModeActive: Boolean,
    targetBg: Double,
    halfBasalExerciseTarget: Double,
    autosensMax: Double,
    normalTarget: Double = Constants.NORMAL_TARGET_MGDL.toDouble()
): Double =
    when {
        exerciseModeActive || resistanceModeActive -> {
            val resistanceMax = min(1.5, autosensMax)
            val c = halfBasalExerciseTarget - normalTarget
            val ratio = if (c * (c + targetBg - normalTarget) <= 0.0) resistanceMax
            else min(c / (c + targetBg - normalTarget), resistanceMax)
            roundSensitivityRatio(ratio)
        }

        activityDetected || inactivityDetected ->
            activitySensitivityRatio(autosensRatio, activityRatio, activityDetected, autosensMax)

        else -> autosensRatio
    }

private fun roundSensitivityRatio(value: Double): Double =
    if (!value.isFinite()) value else (value * 100.0).roundToLong() / 100.0

/**
 * Sensitivity ratio to use while the activity monitor reports activity or inactivity.
 *
 * - Activity: the smaller of the autosens ratio and the activity ratio. A ratio below 1 means less
 *   insulin, so detected movement can never give more insulin than autosens alone would.
 * - Inactivity (issue #2 on blaqone/AAPS-autoISF, option C): when autosens says "more sensitive" (below
 *   1), autosens wins, so inactivity can never give more insulin than autosens then. Otherwise the larger
 *   of the two, never above [autosensMax]. AutoISF 3.2.1 used the activity ratio alone, which could turn
 *   autosens 0.7 into 1.2. With autosens switched off the ratio is 1.0, so inactivity works as before.
 *
 * Used by the plugin (iobTH and autoISF) and by `DetermineBasalAutoISF`, so all three agree.
 */
internal fun activitySensitivityRatio(autosensRatio: Double, activityRatio: Double, activityDetected: Boolean, autosensMax: Double): Double =
    when {
        activityDetected  -> minOf(autosensRatio, activityRatio)
        autosensRatio < 1 -> autosensRatio
        else              -> minOf(maxOf(autosensRatio, activityRatio), autosensMax)
    }

/**
 * What the activity monitor found in one loop run. Handed directly from the
 * plugin to `autoISF` and `determine_basal`, so a value of an earlier run can never be used. The default is
 * "nothing detected".
 */
data class ActivityState(val ratio: Double = 1.0, val activityDetected: Boolean = false, val inactivityDetected: Boolean = false)
