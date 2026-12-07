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
import android.util.AttributeSet
import android.view.View
import io.chaldeaprjkt.gamespace.R
import io.chaldeaprjkt.gamespace.utils.di.ServiceViewEntryPoint
import io.chaldeaprjkt.gamespace.utils.entryPointOf

class AutoBrightnessTile @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : BaseTile(context, attrs) {

    private val session by lazy { context.entryPointOf<ServiceViewEntryPoint>().gameSession() }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        title?.text = context.getString(R.string.auto_brightness_disabled_title)
        icon?.setImageResource(R.drawable.ic_brightness_auto)
        isSelected = appSettings.noAutoBrightness
        summary?.text = context.getString(
            if (appSettings.noAutoBrightness) R.string.state_enabled else R.string.state_disabled
        )
    }

    override fun onClick(v: View?) {
        super.onClick(v)
        val newValue = !appSettings.noAutoBrightness
        appSettings.noAutoBrightness = newValue
        isSelected = newValue
        summary?.text = context.getString(
            if (newValue) R.string.state_enabled else R.string.state_disabled
        )
        if (newValue) {
            systemSettings.autoBrightness = false
            systemSettings.statusbarBrightness = false
            session.markApplied { appliedAutoBrightness = true }
        } else {
            session.originalAutoBrightness()?.let { systemSettings.autoBrightness = it }
            session.originalStatusbarBrightness()?.let { systemSettings.statusbarBrightness = it }
        }
    }
}
