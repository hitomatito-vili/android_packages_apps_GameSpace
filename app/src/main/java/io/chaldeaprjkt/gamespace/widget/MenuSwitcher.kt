package io.chaldeaprjkt.gamespace.widget

import android.app.ActivityTaskManager
import android.content.Context
import android.graphics.Color
import android.os.SystemClock
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.window.TaskFpsCallback
import io.chaldeaprjkt.gamespace.R
import io.chaldeaprjkt.gamespace.utils.di.ServiceViewEntryPoint
import io.chaldeaprjkt.gamespace.utils.entryPointOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.math.RoundingMode
import java.text.DecimalFormat

class MenuSwitcher @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    init {
        LayoutInflater.from(context).inflate(R.layout.bar_menu_switcher, this, true)
    }

    private val appSettings by lazy { context.entryPointOf<ServiceViewEntryPoint>().appSettings() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val taskManager by lazy { ActivityTaskManager.getService() }
    private var fpsCallbackRegistered = false
    private var boundTaskId = -1
    private var lastFpsUpdateUptimeMs = 0L

    private val taskFpsCallback = object : TaskFpsCallback() {
        override fun onFpsReported(fps: Float) {
            if (isAttachedToWindow) {
                lastFpsUpdateUptimeMs = SystemClock.uptimeMillis()
                onFrameUpdated(fps)
            }
        }
    }

    private val wm: WindowManager
        get() = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val iconView: ImageView?
        get() = findViewById(R.id.menu_icon)

    private val fpsContainer: View?
        get() = findViewById(R.id.fps_container)

    private val fpsValue: TextView?
        get() = findViewById(R.id.fps_value)

    private val fpsRefresh = object : Runnable {
        override fun run() {
            if (!showFps || !isAttachedToWindow) return
            val taskId = taskManager?.focusedRootTaskInfo?.taskId ?: -1
            val stale = SystemClock.uptimeMillis() - lastFpsUpdateUptimeMs > FPS_STALE_MS
            if (stale || taskId != boundTaskId || !fpsCallbackRegistered) {
                updateFrameRateBinding(force = stale || taskId != boundTaskId)
            }
            postDelayed(this, FPS_REFRESH_MS)
        }
    }

    private companion object {
        const val FPS_REFRESH_MS = 2000L
        const val FPS_STALE_MS = 4000L
    }

    var showFps = false
        set(value) {
            field = value
            if (!value) {
                lastFpsUpdateUptimeMs = 0L
                boundTaskId = -1
            } else {
                lastFpsUpdateUptimeMs = SystemClock.uptimeMillis()
            }
            updateFpsVisibility()
            if (value) updateFrameRateBinding()
            scheduleFpsRefresh()
        }

    var isDragged = false
        set(value) {
            field = value
            if (value && !showFps) setMenuIcon(R.drawable.ic_drag)
        }

    fun updateIconState(isExpanded: Boolean, location: Int) {
        showFps = if (isExpanded) false else appSettings.showFps
        when {
            isExpanded -> R.drawable.ic_close
            location > 0 -> R.drawable.ic_arrow_right
            else -> R.drawable.ic_arrow_left
        }.let { setMenuIcon(it) }
        updateFrameRateBinding()
    }

    private fun onFrameUpdated(newValue: Float) = scope.launch {
        val fps = newValue.coerceAtLeast(0f)
        fpsValue?.text = DecimalFormat("#").apply {
            roundingMode = RoundingMode.HALF_UP
        }.format(fps)
        fpsValue?.setTextColor(colorForFps(fps))
    }

    private fun colorForFps(fps: Float): Int = when {
        fps >= 50f -> Color.parseColor("#7EE787") // calm green
        fps >= 30f -> Color.parseColor("#F2CC60") // amber
        else -> Color.parseColor("#FF7B72")        // soft red
    }

    private fun scheduleFpsRefresh() {
        removeCallbacks(fpsRefresh)
        if (showFps && isAttachedToWindow) {
            postDelayed(fpsRefresh, FPS_REFRESH_MS)
        }
    }

    private fun updateFrameRateBinding(force: Boolean = false) {
        if (!showFps) {
            if (fpsCallbackRegistered) {
                runCatching { wm.unregisterTaskFpsCallback(taskFpsCallback) }
                fpsCallbackRegistered = false
            }
            boundTaskId = -1
            return
        }

        val taskId = taskManager?.focusedRootTaskInfo?.taskId ?: run {
            if (fpsCallbackRegistered) {
                runCatching { wm.unregisterTaskFpsCallback(taskFpsCallback) }
                fpsCallbackRegistered = false
            }
            boundTaskId = -1
            return
        }

        if (!force && fpsCallbackRegistered && boundTaskId == taskId) return

        if (fpsCallbackRegistered) {
            runCatching { wm.unregisterTaskFpsCallback(taskFpsCallback) }
            fpsCallbackRegistered = false
        }

        runCatching {
            wm.registerTaskFpsCallback(taskId, Runnable::run, taskFpsCallback)
            fpsCallbackRegistered = true
            boundTaskId = taskId
        }.onFailure {
            fpsCallbackRegistered = false
            boundTaskId = -1
        }
    }

    private fun updateFpsVisibility() {
        fpsContainer?.visibility = if (showFps) View.VISIBLE else View.GONE
        iconView?.visibility = if (showFps) View.GONE else View.VISIBLE
    }

    private fun setMenuIcon(icon: Int?) {
        updateFpsVisibility()
        if (showFps) return
        iconView?.setImageDrawable(
            icon?.let { resources.getDrawable(it, context.theme) }
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateFpsVisibility()
        updateFrameRateBinding()
        scheduleFpsRefresh()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(fpsRefresh)
        if (fpsCallbackRegistered) {
            runCatching { wm.unregisterTaskFpsCallback(taskFpsCallback) }
            fpsCallbackRegistered = false
        }
        scope.cancel()
        super.onDetachedFromWindow()
    }
}
