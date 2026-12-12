package com.floatcall

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private fun sp(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("floatcall", Context.MODE_PRIVATE)

    fun scale(c: Context) = sp(c).getFloat("scale", 1f)
    fun setScale(c: Context, v: Float) { sp(c).edit().putFloat("scale", v).apply() }

    fun alpha(c: Context) = sp(c).getFloat("alpha", 0.95f)
    fun setAlpha(c: Context, v: Float) { sp(c).edit().putFloat("alpha", v).apply() }

    fun autoHide(c: Context) = sp(c).getBoolean("autoHide", true)
    fun setAutoHide(c: Context, v: Boolean) { sp(c).edit().putBoolean("autoHide", v).apply() }

    fun haptics(c: Context) = sp(c).getBoolean("haptics", true)
    fun setHaptics(c: Context, v: Boolean) { sp(c).edit().putBoolean("haptics", v).apply() }

    fun splitOpensCall(c: Context) = sp(c).getBoolean("splitOpens", true)
    fun setSplitOpensCall(c: Context, v: Boolean) { sp(c).edit().putBoolean("splitOpens", v).apply() }

    fun startExpanded(c: Context) = sp(c).getBoolean("startExpanded", false)
    fun setStartExpanded(c: Context, v: Boolean) { sp(c).edit().putBoolean("startExpanded", v).apply() }

    fun sideRight(c: Context) = sp(c).getBoolean("sideRight", true)
    fun setSide(c: Context, right: Boolean) { sp(c).edit().putBoolean("sideRight", right).apply() }

    fun posY(c: Context) = sp(c).getInt("posY", -1)
    fun setPosY(c: Context, y: Int) { sp(c).edit().putInt("posY", y).apply() }

    fun enabled(c: Context) = sp(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) { sp(c).edit().putBoolean("enabled", v).apply() }

    fun resetPos(c: Context) { sp(c).edit().remove("sideRight").remove("posY").apply() }
}
