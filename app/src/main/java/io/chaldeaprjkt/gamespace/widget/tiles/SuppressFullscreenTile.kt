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

class SuppressFullscreenTile @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : BaseTile(context, attrs) {

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        title?.text = context.getString(R.string.suppress_fullscreen_intent_title)
        icon?.setImageResource(R.drawable.ic_fullscreen_block)
        sync()
    }

    private fun sync() {
        val enabled = systemSettings.suppressFullscreenIntent
        isSelected = enabled
        summary?.text = context.getString(
            if (enabled) R.string.state_enabled else R.string.state_disabled
        )
    }

    override fun onClick(v: View?) {
        super.onClick(v)
        systemSettings.suppressFullscreenIntent = !systemSettings.suppressFullscreenIntent
        sync()
    }
}
