/*
 * Copyright (C) 2021 Chaldeaprjkt
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.chaldeaprjkt.gamespace.widget.tiles

import android.content.Context
import android.media.AudioManager
import android.util.AttributeSet
import android.view.View
import io.chaldeaprjkt.gamespace.R
import io.chaldeaprjkt.gamespace.utils.di.ServiceViewEntryPoint
import io.chaldeaprjkt.gamespace.utils.entryPointOf

class RingerModeTile @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : BaseTile(context, attrs) {

    private val audioManager by lazy { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val session by lazy { context.entryPointOf<ServiceViewEntryPoint>().gameSession() }

    private val modes = listOf(
        AudioManager.RINGER_MODE_SILENT,
        AudioManager.RINGER_MODE_VIBRATE,
        AudioManager.RINGER_MODE_NORMAL,
        3 // no change
    )

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        title?.text = context.getString(R.string.ringer_mode_title)
        icon?.setImageResource(R.drawable.ic_ringer)
        sync()
    }

    private fun sync() {
        val mode = appSettings.ringerMode
        val labels = resources.getStringArray(R.array.ringer_mode_entries)
        val idx = modes.indexOf(mode).takeIf { it >= 0 } ?: modes.lastIndex
        summary?.text = labels.getOrNull(idx) ?: mode.toString()
        isSelected = mode != 3
    }

    override fun onClick(v: View?) {
        super.onClick(v)
        val current = modes.indexOf(appSettings.ringerMode).takeIf { it >= 0 } ?: modes.lastIndex
        val next = modes[(current + 1) % modes.size]
        appSettings.ringerMode = next
        if (next != 3) {
            audioManager.ringerModeInternal = next
            session.markApplied { appliedRingerMode = true }
        } else {
            session.originalRingerMode()?.let { audioManager.ringerModeInternal = it }
        }
        sync()
    }
}
