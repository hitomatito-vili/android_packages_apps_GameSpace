/*
 * SPDX-FileCopyrightText: DerpFest AOSP
 * SPDX-FileCopyrightText: Chaldeaprjkt
 * SPDX-License-Identifier: Apache-2.0
 */
package io.chaldeaprjkt.gamespace.data

import android.media.AudioManager
import androidx.annotation.Keep

@Keep
data class SessionState(
    var packageName: String,
    var autoBrightness: Boolean? = null,
    var statusbarBrightness: Boolean? = null,
    var headsup: Boolean? = null,
    var threeScreenshot: Boolean? = null,
    var ringerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    var doubleTapToSleep: Boolean? = null,
    var edgeCutout: Boolean? = null,
    var pulseHaptics: Int = 0,
    var fastChargeMode: Int? = null,
    var highTouchPollingRate: Boolean? = null,
    var displayAutoOutdoor: Boolean? = null,
    var adbEnabled: Boolean? = null,
    // Tracks which overrides were actually applied so restore is deterministic.
    var appliedAutoBrightness: Boolean = false,
    var appliedHeadsup: Boolean = false,
    var appliedThreeScreenshot: Boolean = false,
    var appliedRingerMode: Boolean = false,
    var appliedDoubleTapToSleep: Boolean = false,
    var appliedEdgeCutout: Boolean = false,
    var appliedPulseHaptics: Boolean = false,
    var appliedFastCharge: Boolean = false,
    var appliedHighTouchPollingRate: Boolean = false,
    var appliedDisplayAutoOutdoor: Boolean = false,
    var appliedAdb: Boolean = false,
)
