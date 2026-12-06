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
package io.chaldeaprjkt.gamespace.gamebar

import android.annotation.SuppressLint
import android.app.ActivityTaskManager
import android.app.GameManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.RemoteException
import android.os.UserHandle
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import io.chaldeaprjkt.gamespace.data.AppSettings
import io.chaldeaprjkt.gamespace.data.GameOptimizationManager
import io.chaldeaprjkt.gamespace.data.GameSession
import io.chaldeaprjkt.gamespace.data.SystemSettings
import io.chaldeaprjkt.gamespace.utils.GameModeUtils
import io.chaldeaprjkt.gamespace.utils.ScreenUtils
import io.chaldeaprjkt.gamespace.utils.isServiceRunning
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint(Service::class)
class SessionService : Hilt_SessionService() {

    private enum class State { IDLE, STARTING, ACTIVE, STOPPING }
    @Inject
    lateinit var appSettings: AppSettings

    @Inject
    lateinit var settings: SystemSettings

    @Inject
    lateinit var session: GameSession

    @Inject
    lateinit var gameOptimization: GameOptimizationManager

    @Inject
    lateinit var screenUtils: ScreenUtils

    @Inject
    lateinit var gameModeUtils: GameModeUtils

    @Inject
    lateinit var callListener: CallListener

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val gameBarConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isBarBinding = false
            isBarConnected = true
            gameBar = (service as GameBarService.GameBarBinder).getService()
            onGameBarReady()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBarBinding = false
            isBarConnected = false
            stopSelf()
        }
    }

    private lateinit var gameBar: GameBarService
    private lateinit var gameManager: GameManager
    private var isBarConnected = false
    private var isBarBinding = false
    private var commandIntent: Intent? = null
    private var state = State.IDLE

    @SuppressLint("WrongConstant")
    override fun onCreate() {
        super.onCreate()
        try {
            screenUtils.bind()
        } catch (e: RemoteException) {
            Log.d(TAG, e.toString())
        }
        gameManager = getSystemService(Context.GAME_SERVICE) as GameManager
        gameModeUtils.bind(gameManager)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.let { commandIntent = it }
        super.onStartCommand(intent, flags, startId)
        if (intent == null && flags == 0 && startId > 1) {
            return tryStartFromDeath()
        }

        return when (intent?.action) {
            START -> {
                startGameBar()
                START_STICKY
            }
            STOP -> {
                stopSelf()
                START_NOT_STICKY
            }
            else -> START_STICKY
        }
    }

    private fun startGameBar() {
        if (state == State.STOPPING) return
        if (isBarConnected) {
            onGameBarReady()
            return
        }
        if (isBarBinding) return
        state = State.STARTING
        isBarBinding = bindServiceAsUser(
            Intent(this, GameBarService::class.java),
            gameBarConnection,
            Context.BIND_AUTO_CREATE,
            UserHandle.CURRENT
        )
        if (!isBarBinding) {
            Log.e(TAG, "Failed to bind GameBarService")
            state = State.IDLE
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        state = State.STOPPING
        scope.cancel()
        callListener.destroy()

        if (isBarConnected) {
            gameBar.onGameLeave()
            unbindService(gameBarConnection)
            isBarConnected = false
        }
        session.unregister()
        gameModeUtils.unbind()
        screenUtils.unbind()
        state = State.IDLE
        super.onDestroy()
    }

    private fun onGameBarReady() {
        if (!isBarConnected) {
            startGameBar()
            return
        }
        if (state == State.STOPPING) return

        try {
            val intent = commandIntent ?: run {
                Log.e(TAG, "Command Intent is uninitialized. Stopping service.")
                stopSelf()
                return
            }
            val app = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: run {
                Log.e(TAG, "App package name missing in intent. Stopping service.")
                stopSelf()
                return
            }
            session.unregister()
            session.register(app)
            val mode = applyGameModeConfig(app)
            gameBar.onGameStart(mode)
            scope.launch { gameOptimization.optimizeGameLaunch(app) }
            screenUtils.stayAwake = appSettings.stayAwake
            screenUtils.lockGesture = appSettings.lockGesture
            callListener.init()
            state = State.ACTIVE
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start game session", e)
            state = State.IDLE
        }
    }

    private fun tryStartFromDeath(): Int {
        val game = ActivityTaskManager.getService()
            ?.focusedRootTaskInfo
            ?.topActivity?.packageName
            ?: return START_NOT_STICKY

        if (!settings.userGames.any { it.packageName == game }) {
            return START_NOT_STICKY
        }

        commandIntent = Intent(START).putExtra(EXTRA_PACKAGE_NAME, game)
        startGameBar()
        return START_STICKY
    }

    private fun applyGameModeConfig(app: String): Int {
        val preferred = settings.userGames.firstOrNull { it.packageName == app }
            ?.mode ?: GameModeUtils.defaultPreferredMode
        gameModeUtils.activeGame = settings.userGames.firstOrNull { it.packageName == app }
        scope.launch {
            gameManager.getAvailableGameModes(app)
                .takeIf { it.contains(preferred) }
                ?.run { gameManager.setGameMode(app, preferred) }
        }
        return preferred
    }

    companion object {
        const val TAG = "SessionService"
        const val START = "game_start"
        const val STOP = "game_stop"
        const val EXTRA_PACKAGE_NAME = "package_name"

        fun start(context: Context, app: String?) {
            val intent = Intent(context, SessionService::class.java).apply {
                action = START
                putExtra(EXTRA_PACKAGE_NAME, app)
            }
            context.startServiceAsUser(intent, UserHandle.CURRENT)
        }

        fun stop(context: Context) {
            if (!context.isServiceRunning(SessionService::class.java)) return
            val intent = Intent(context, SessionService::class.java).apply { action = STOP }
            context.startServiceAsUser(intent, UserHandle.CURRENT)
        }
    }
}
