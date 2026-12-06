/*
 * SPDX-FileCopyrightText: DerpFest AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package io.chaldeaprjkt.gamespace.data

import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Process
import android.os.storage.StorageManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GameOptimizationManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences = context.getSharedPreferences(
        "game_optimization_settings",
        Context.MODE_PRIVATE
    )

    var isMemoryManagementEnabled: Boolean
        get() = prefs.getBoolean(KEY_MEMORY_MANAGEMENT, false)
        set(value) = prefs.edit().putBoolean(KEY_MEMORY_MANAGEMENT, value).apply()

    var isCacheManagementEnabled: Boolean
        get() = prefs.getBoolean(KEY_CACHE_MANAGEMENT, true)
        set(value) = prefs.edit().putBoolean(KEY_CACHE_MANAGEMENT, value).apply()

    fun optimizeGameLaunch(packageName: String) {
        Log.d(
            TAG,
            "optimizeGameLaunch: pkg=$packageName memory=$isMemoryManagementEnabled " +
                "cache=$isCacheManagementEnabled"
        )
        if (isMemoryManagementEnabled) {
            clearBackgroundProcesses(packageName)
        }

        if (isCacheManagementEnabled) {
            optimizeGameCache(packageName)
        }
    }

    private fun clearBackgroundProcesses(activePackage: String) {
        val activityManager: ActivityManager = context.getSystemService(ActivityManager::class.java)
        val runningApps = activityManager.runningAppProcesses ?: return
        val skipPackages = setOf(activePackage, context.packageName)
        var killedPackages = 0

        runningApps.forEach { processInfo ->
            // Only evict cached/background processes. Do not touch foreground,
            // perceptible, service, or top-sleeping app processes.
            if (processInfo.importance <
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
            ) {
                return@forEach
            }
            // Only touch regular third-party apps: system, root and isolated processes
            // (including GameSpace itself) are not safe to kill.
            if (processInfo.uid < Process.FIRST_APPLICATION_UID ||
                processInfo.uid > Process.LAST_APPLICATION_UID
            ) {
                return@forEach
            }
            processInfo.pkgList
                ?.firstOrNull { it !in skipPackages }
                ?.let { packageName ->
                    try {
                        activityManager.killBackgroundProcesses(packageName)
                        killedPackages++
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to kill background processes of $packageName", e)
                    }
                }
        }
        Log.d(TAG, "Cleared background processes of $killedPackages package(s)")
    }

    private fun optimizeGameCache(packageName: String) {
        try {
            val cacheSize = queryCacheSize(packageName)
            if (cacheSize <= CACHE_THRESHOLD) {
                Log.d(TAG, "Cache of $packageName is ${cacheSize / MB} MB, skipping")
                return
            }

            val pm = context.packageManager
            val observerClass = Class.forName("android.content.pm.IPackageDataObserver")
            val deleteCache = PackageManager::class.java.getMethod(
                "deleteApplicationCacheFiles",
                String::class.java,
                observerClass
            )
            deleteCache.invoke(pm, packageName, null)
            Log.d(TAG, "Cleared cache of $packageName (${cacheSize / MB} MB)")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to optimize cache of $packageName", e)
        }
    }

    private fun queryCacheSize(packageName: String): Long {
        return runCatching {
            val storageStatsManager = context.getSystemService(StorageStatsManager::class.java)
            storageStatsManager.queryStatsForPackage(
                StorageManager.UUID_DEFAULT,
                packageName,
                Process.myUserHandle()
            ).cacheBytes
        }.getOrDefault(0L)
    }

    companion object {
        private const val TAG = "GameOptimization"
        private const val KEY_MEMORY_MANAGEMENT = "memory_management"
        private const val KEY_CACHE_MANAGEMENT = "cache_management"
        private const val CACHE_THRESHOLD = 100 * 1024 * 1024L // 100MB
        private const val MB = 1024 * 1024L
    }
}
