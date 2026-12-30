package com.zenith.focus.accessibility.detector

import com.zenith.focus.accessibility.analyzer.ScreenContext

/**
 * XOS 13 replaces Freezer with a generic "Select App (0/46)" dialog. Keep only the
 * transition time, never the app list. Observe on the service's main thread in event order.
 */
internal class XosFreezerFlow {
    private var folderSeenAt: Long? = null
    private var inPicker = false

    fun reset() {
        folderSeenAt = null
        inPicker = false
    }

    fun observe(screen: ScreenContext, now: Long): Boolean {
        if (!screen.packageName.equals("com.transsion.XOSLauncher", true)) {
            reset()
            return false
        }
        val ids = screen.viewIds
        // Some builds leave the folder visible behind the modal. The picker
        // must win, but only when the folder was already seen in a prior frame.
        val picker = isAppPicker(screen)
        if (!picker && "freezer_title" in ids && "folder_content" in ids) {
            folderSeenAt = now
            inPicker = false
            return false
        }
        val enteredAt = folderSeenAt ?: return false
        if (now - enteredAt !in 0L..(if (inPicker) 120_000L else 4_000L)) {
            reset()
            return false
        }
        if (picker) {
            inPicker = true
            return true
        }
        if ("dialog_container" in ids && "recycler_view" !in ids && "title" in ids) {
            reset()
            return false
        }
        // Ignore a partial frame during the transition but never carry state across Home.
        if ("workspace" in ids || "hotseat" in ids || "folder_content" in ids) reset()
        return false
    }

    companion object {
        fun isAppPicker(screen: ScreenContext): Boolean = screen.packageName.equals("com.transsion.XOSLauncher", true) &&
            screen.viewIds.containsAll(listOf("dialog_container", "recycler_view", "title", "icon", "btn_negative", "btn_positive"))
    }
}
