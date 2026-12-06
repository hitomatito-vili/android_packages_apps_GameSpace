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
package io.chaldeaprjkt.gamespace.widget

import android.content.Context
import android.content.pm.PackageManager
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.WindowInsets
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.doOnLayout
import io.chaldeaprjkt.gamespace.R
import io.chaldeaprjkt.gamespace.utils.dp
import io.chaldeaprjkt.gamespace.utils.di.ServiceViewEntryPoint
import io.chaldeaprjkt.gamespace.utils.entryPointOf

class PanelView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private var defaultY: Float? = null
    var relativeY = 0

    init {
        LayoutInflater.from(context).inflate(R.layout.panel_view, this, true)
        isClickable = true
        isFocusable = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyRelativeLocation()
        bindGameInfo()
        applyTilePreferences()
    }

    private fun applyTilePreferences() {
        val container = findViewById<GridLayout>(R.id.panel_tiles) ?: return
        val appSettings = context.entryPointOf<ServiceViewEntryPoint>().appSettings()
        val disabled = appSettings.panelDisabledTiles
        val order = appSettings.panelTileOrder

        val children = (0 until container.childCount).map { container.getChildAt(it) }
        val byKey = children.associateBy { it.javaClass.simpleName }

        // Reorder if a custom order exists.
        if (order.isNotEmpty()) {
            container.removeAllViews()
            val added = mutableSetOf<String>()
            order.forEach { key ->
                val view = byKey[key] ?: return@forEach
                container.addView(view)
                added.add(key)
            }
            // Append any tiles not present in saved order (new tiles / upgrades).
            children.forEach { view ->
                val key = view.javaClass.simpleName
                if (key !in added) container.addView(view)
            }
        }

        // Apply visibility.
        for (i in 0 until container.childCount) {
            val view = container.getChildAt(i)
            val key = view.javaClass.simpleName
            view.visibility = if (key in disabled) View.GONE else View.VISIBLE
        }
    }

    private fun bindGameInfo() {
        val gameName = findViewById<TextView>(R.id.panel_game_name) ?: return
        val gameModeUtils = context.entryPointOf<ServiceViewEntryPoint>().gameModeUtils()
        val pkg = gameModeUtils.activeGame?.packageName
        val label = pkg?.let {
            runCatching {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(it, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrNull()
        }
        gameName.text = label ?: context.getString(R.string.settings_title)
        gameName.visibility = VISIBLE
    }

    private fun applyRelativeLocation() {
        doOnLayout {
            if (defaultY == null) defaultY = y

            val insets = rootWindowInsets?.getInsets(WindowInsets.Type.systemBars())
            val parentHeight = (parent as? View)?.height ?: return@doOnLayout
            val topInset = insets?.top ?: 0
            val bottomInset = insets?.bottom ?: 0
            val minY = topInset + 16.dp
            val maxY = topInset + parentHeight - bottomInset - height - 16.dp
            y = if (minY > maxY) {
                minY.toFloat()
            } else {
                relativeY.coerceIn(minY, maxY).toFloat()
            }
        }
    }
}
