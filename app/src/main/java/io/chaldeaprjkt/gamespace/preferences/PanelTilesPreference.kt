package io.chaldeaprjkt.gamespace.preferences

import android.content.Context
import android.util.AttributeSet
import androidx.preference.DialogPreference
import io.chaldeaprjkt.gamespace.R

class PanelTilesPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : DialogPreference(context, attrs) {

    init {
        summary = context.getString(R.string.panel_tiles_summary)
    }

    companion object {
        @JvmField
        val DEFAULT_TILES: List<String> = listOf(
            "GameModeTile",
            "FPSInfoTile",
            "StayAwakeTile",
            "LockGestureTile",
            "NotificationTile",
            "RingerModeTile",
            "AutoBrightnessTile",
            "SuppressFullscreenTile",
        )
    }
}
