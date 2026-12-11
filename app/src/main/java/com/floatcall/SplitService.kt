package com.floatcall

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class SplitService : AccessibilityService() {
    override fun onServiceConnected() { inst = this }

    override fun onUnbind(intent: Intent?): Boolean { inst = null; return super.onUnbind(intent) }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null || e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui" || pkg.contains("inputmethod")) return
        Bubble.onForeground(applicationContext, pkg)
    }

    override fun onInterrupt() {}

    companion object {
        var inst: SplitService? = null

        fun toggle(ctx: Context, callPkg: String) {
            val s = inst
            if (s == null) {
                Toast.makeText(ctx, R.string.toast_enable_split, Toast.LENGTH_LONG).show()
                try {
                    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) { }
                return
            }
            s.performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            if (Prefs.splitOpensCall(ctx)) {
                Handler(Looper.getMainLooper()).postDelayed({ launchAdjacent(ctx, callPkg) }, 700)
            }
        }

        private fun launchAdjacent(ctx: Context, pkg: String) {
            val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
            try { ctx.startActivity(i) } catch (e: Exception) { }
        }
    }
}
