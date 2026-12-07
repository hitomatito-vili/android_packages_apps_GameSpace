/*
 * SPDX-FileCopyrightText: DerpFest AOSP
 * SPDX-FileCopyrightText: Chaldeaprjkt
 * SPDX-FileCopyrightText: risingOS Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package io.chaldeaprjkt.gamespace.data

import android.content.Context
import android.media.AudioManager
import com.google.gson.Gson
import javax.inject.Inject
import vendor.lineage.health.FastChargeMode

class GameSession @Inject constructor(
    private val context: Context,
    private val appSettings: AppSettings,
    private val systemSettings: SystemSettings,
    private val gson: Gson,
) {

    private val db by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    private val audioManager by lazy { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    private var state
        get() = db.getString(KEY_SAVED_SESSION, "")
            .takeIf { !it.isNullOrEmpty() }
            ?.let {
                try {
                    gson.fromJson(it, SessionState::class.java)
                } catch (e: RuntimeException) {
                    null
                }
            }
        set(value) = db.edit()
            .putString(KEY_SAVED_SESSION, value?.let {
                try {
                    gson.toJson(value)
                } catch (e: RuntimeException) {
                    ""
                }
            } ?: "")
            .apply()

    fun register(sessionName: String) {
        if (state?.packageName != sessionName) unregister()

        val snapshot = SessionState(
            packageName = sessionName,
            autoBrightness = systemSettings.autoBrightness,
            statusbarBrightness = systemSettings.statusbarBrightness,
            headsup = systemSettings.headsup,
            threeScreenshot = systemSettings.threeScreenshot,
            ringerMode = audioManager.ringerModeInternal,
            doubleTapToSleep = systemSettings.doubleTapToSleep,
            edgeCutout = systemSettings.edgeCutout,
            pulseHaptics = systemSettings.pulseHaptics,
            fastChargeMode = if (systemSettings.isFastChargeSupported) {
                systemSettings.fastChargeMode
            } else {
                null
            },
            highTouchPollingRate = systemSettings.highTouchPollingRate,
            displayAutoOutdoor = systemSettings.displayAutoOutdoor,
            adbEnabled = systemSettings.adbEnabled,
        )

        if (appSettings.noHeadsUp) {
            systemSettings.headsup = false
            snapshot.appliedHeadsup = true
        }
        if (appSettings.noAutoBrightness) {
            systemSettings.autoBrightness = false
            systemSettings.statusbarBrightness = false
            snapshot.appliedAutoBrightness = true
        }
        if (appSettings.danmakuNotification) {
            systemSettings.headsup = false
            snapshot.appliedHeadsup = true
        }
        if (appSettings.noThreeScreenshot) {
            systemSettings.threeScreenshot = false
            snapshot.appliedThreeScreenshot = true
        }
        if (appSettings.doubleTaptoSleep) {
            systemSettings.doubleTapToSleep = false
            snapshot.appliedDoubleTapToSleep = true
        }
        if (appSettings.edgeCutout) {
            systemSettings.edgeCutout = true
            snapshot.appliedEdgeCutout = true
        }
        if (appSettings.ringerMode != 3) {
            audioManager.ringerModeInternal = appSettings.ringerMode
            snapshot.appliedRingerMode = true
        }
        if (appSettings.noPulseBassHaptics) {
            systemSettings.pulseHaptics = 0
            snapshot.appliedPulseHaptics = true
        }
        if (systemSettings.isFastChargeSupported) {
            val saved = snapshot.fastChargeMode ?: FastChargeMode.NONE
            systemSettings.fastChargeMode = if (appSettings.fastChargeEnabler) {
                if (saved == FastChargeMode.NONE) FastChargeMode.FAST_CHARGE else saved
            } else {
                FastChargeMode.NONE
            }
            snapshot.appliedFastCharge = true
        }
        if (appSettings.highTouchPollingRate) {
            systemSettings.highTouchPollingRate = false
            snapshot.appliedHighTouchPollingRate = true
        }
        if (appSettings.displayAutoOutdoor) {
            systemSettings.displayAutoOutdoor = false
            snapshot.appliedDisplayAutoOutdoor = true
        }
        if (appSettings.noAdbEnabled) {
            systemSettings.adbEnabled = false
            snapshot.appliedAdb = true
        }

        state = snapshot
    }

    fun unregister() {
        val orig = state?.copy() ?: return
        if (orig.appliedHeadsup) {
            orig.headsup?.let { systemSettings.headsup = it }
        }
        if (orig.appliedAutoBrightness) {
            orig.autoBrightness?.let { systemSettings.autoBrightness = it }
            orig.statusbarBrightness?.let { systemSettings.statusbarBrightness = it }
        }
        if (orig.appliedThreeScreenshot) {
            orig.threeScreenshot?.let { systemSettings.threeScreenshot = it }
        }
        if (orig.appliedDoubleTapToSleep) {
            orig.doubleTapToSleep?.let { systemSettings.doubleTapToSleep = it }
        }
        if (orig.appliedEdgeCutout) {
            orig.edgeCutout?.let { systemSettings.edgeCutout = it }
        }
        if (orig.appliedRingerMode) {
            audioManager.ringerModeInternal = orig.ringerMode
        }
        if (orig.appliedPulseHaptics) {
            systemSettings.pulseHaptics = orig.pulseHaptics
        }
        if (orig.appliedFastCharge) {
            orig.fastChargeMode?.let { systemSettings.fastChargeMode = it }
        }
        if (orig.appliedHighTouchPollingRate) {
            orig.highTouchPollingRate?.let { systemSettings.highTouchPollingRate = it }
        }
        if (orig.appliedDisplayAutoOutdoor) {
            orig.displayAutoOutdoor?.let { systemSettings.displayAutoOutdoor = it }
        }
        if (orig.appliedAdb) {
            orig.adbEnabled?.let { systemSettings.adbEnabled = it }
        }
        state = null
    }

    fun markApplied(update: SessionState.() -> Unit) {
        val current = state?.copy() ?: return
        current.update()
        state = current
    }

    fun originalRingerMode(): Int? = state?.ringerMode

    fun originalAutoBrightness(): Boolean? = state?.autoBrightness

    fun originalStatusbarBrightness(): Boolean? = state?.statusbarBrightness

    fun finalize() {
        unregister()
    }

    companion object {
        const val PREFS_NAME = "persisted_session"
        const val KEY_SAVED_SESSION = "session"
    }
}
