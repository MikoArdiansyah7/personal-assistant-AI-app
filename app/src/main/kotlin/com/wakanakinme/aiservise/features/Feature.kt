package com.wakanakinme.aiservise.features

import android.content.Context
import android.content.Intent
import android.view.View
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.MenuKit

/** One self-contained capability shown in the floating menu and features screen. */
abstract class Feature {
    class Status private constructor(
        @JvmField val ready: Boolean,
        @JvmField val text: String,
        @JvmField val fixLabel: String?,
        @JvmField val fix: Runnable?
    ) {
        companion object {
            @JvmStatic
            fun ok(text: String): Status = Status(true, text, null, null)

            @JvmStatic
            fun need(text: String, label: String, fix: Runnable): Status =
                Status(false, text, label, fix)

            @JvmStatic
            fun needIntent(c: Context, text: String, label: String, i: Intent): Status =
                Status(false, text, label) { Perms.launch(c, i) }
        }
    }

    abstract fun id(): String
    abstract fun title(): String
    abstract fun description(): String
    abstract fun status(c: Context): Status

    open fun menuPage(): Int = PAGE_SCREEN
    open fun menuOrder(): Int = 100
    open fun menuRows(host: MenuHost): View? = null
    open fun menuTiles(host: MenuHost): List<MenuKit.Tile>? = null
    open fun onMenuClosed() {}
    open fun enabled(c: Context): Boolean = Prefs.get(c).featureEnabled(id())

    companion object {
        const val PAGE_ACTIONS = 0
        const val PAGE_SCREEN = 1
        const val PAGE_TOOLS = 2
        const val PAGE_SOUND = 3
        const val PAGE_INFO = 4
    }
}
