/*
 * Copyright (C) 2020 The exTHmUI Open Source Project
 * Copyright (C) 2021 AOSP-Krypton Project
 * Copyright (C) 2022 Nameless-AOSP Project
 * Copyright (C) 2023 the risingOS android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.chaldeaprjkt.gamespace.gamebar

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * System-bound notification listener (declared in manifest). It only forwards
 * notifications to the active [DanmakuService] controller owned by GameBarService.
 */
class DanmakuServiceListener : NotificationListenerService() {

    private val postedNotifications = linkedMapOf<String, Long>()
    private val appLabelsCache = mutableMapOf<String, String?>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        val active = getActiveNotifications() ?: return
        synchronized(postedNotifications) {
            postedNotifications.clear()
            active.forEach { sbn ->
                if (sbn.isClearable && !sbn.isOngoing) {
                    val danmakuText = extractDanmakuText(sbn)
                    if (danmakuText.isNotBlank()) {
                        rememberLocked(danmakuText)
                    }
                }
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val controller = DanmakuService.active ?: return
        if (!controller.danmakuNotificationMode || !sbn.isClearable || sbn.isOngoing) return

        val danmakuText = extractDanmakuText(sbn)
        if (danmakuText.isBlank()) return

        synchronized(postedNotifications) {
            if (postedNotifications.containsKey(danmakuText)) return
            rememberLocked(danmakuText)
        }
        controller.showNotificationAsOverlay(danmakuText)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val danmakuText = extractDanmakuText(sbn)
        if (danmakuText.isBlank()) return
        synchronized(postedNotifications) {
            postedNotifications.remove(danmakuText)
        }
    }

    private fun rememberLocked(text: String) {
        postedNotifications[text] = System.currentTimeMillis()
        while (postedNotifications.size > NOTIFICATIONS_MAX_CACHED) {
            val eldest = postedNotifications.entries.firstOrNull()?.key ?: break
            postedNotifications.remove(eldest)
        }
    }

    private fun extractDanmakuText(sbn: StatusBarNotification): String {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

        val appLabel = appLabelsCache.getOrPut(sbn.packageName) {
            DanmakuService.active?.getApplabel(sbn.packageName) ?: runCatching {
                val appInfo = applicationContext.packageManager.getApplicationInfo(sbn.packageName, 0)
                applicationContext.packageManager.getApplicationLabel(appInfo).toString()
            }.getOrDefault("")
        } ?: ""

        // Skip annoying notification headers
        if (!title.isNullOrBlank() && appLabel.isNotBlank() && sbn.isGroup &&
            title.contains(appLabel, ignoreCase = true)
        ) return ""

        return buildDanmakuText(title, text)
    }

    private fun buildDanmakuText(title: String?, text: String?): String {
        val sb = StringBuilder()
        if (!title.isNullOrBlank()) {
            sb.append("[").append(title).append("]")
        }
        if (!text.isNullOrBlank()) {
            if (sb.isNotEmpty()) sb.append(" ")
            sb.append(text)
        }
        return sb.toString().trim()
    }

    companion object {
        private const val NOTIFICATIONS_MAX_CACHED = 99
    }
}
