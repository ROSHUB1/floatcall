package com.floatcall

import android.animation.ValueAnimator
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlin.math.abs

data class Act(val title: String, val pi: PendingIntent?)
data class CallInfo(
    val key: String,
    val pkg: String,
    val title: String,
    val whenMs: Long,
    val open: PendingIntent?,
    val acts: List<Act>
)

object Bubble {
    const val PREVIEW_KEY = "floatcall.preview"

    private val BG = 0xFF182234.toInt()
    private val NEUTRAL = 0xFF2A3850.toInt()
    private val ACCENT = 0xFF6C8CFF.toInt()
    private val DANGER_BG = 0xFFC0392B.toInt()
    private val GREEN = 0xFF3DDC97.toInt()
    private val DANGER = Regex("hang ?up|\\bend\\b|decline|reject|leave|disconnect", RegexOption.IGNORE_CASE)

    private var root: LinearLayout? = null
    private var lp: WindowManager.LayoutParams? = null
    private var titleView: TextView? = null
    private var timerView: TextView? = null
    private var panelView: LinearLayout? = null
    private var row1: LinearLayout? = null
    private var row2: LinearLayout? = null
    private var info: CallInfo? = null
    private var expanded = false
    private var startedAt = 0L

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            updateTimer()
            handler.postDelayed(this, 1000)
        }
    }

    val isShown: Boolean get() = root != null
    fun isPreview(): Boolean = info?.key == PREVIEW_KEY

    fun previewInfo(ctx: Context) = CallInfo(
        PREVIEW_KEY, ctx.packageName, ctx.getString(R.string.preview_name), System.currentTimeMillis(), null,
        listOf(
            Act(ctx.getString(R.string.act_mute), null),
            Act(ctx.getString(R.string.act_speaker), null),
            Act(ctx.getString(R.string.act_hangup), null)
        )
    )

    // ---------- public API ----------

    fun show(ctx: Context, i: CallInfo) {
        val app = ctx.applicationContext
        if (!Settings.canDrawOverlays(app)) return
        val same = root != null && info?.key == i.key
        if (!same) {
            if (root != null) removeView(app)
            val now = System.currentTimeMillis()
            startedAt = if (i.whenMs in 1..now) i.whenMs else now
            expanded = Prefs.startExpanded(app)
        }
        info = i
        if (root == null) build(app) else refreshPanel(app)
        updateTimer()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    fun hide(ctx: Context) {
        handler.removeCallbacks(ticker)
        removeView(ctx.applicationContext)
        info = null
    }

    /** Re-create the bubble (after a settings change) without losing the call timer. */
    fun rebuild(ctx: Context) {
        val app = ctx.applicationContext
        if (root == null || info == null) return
        removeView(app)
        build(app)
        updateTimer()
    }

    fun reclamp(ctx: Context) {
        val app = ctx.applicationContext
        handler.postDelayed({ clampSnap(app, snap = true, animate = true, save = false) }, 300)
    }

    /** Called by the accessibility service when another app comes to the front. */
    fun onForeground(ctx: Context, pkg: String) {
        val r = root ?: return
        val i = info ?: return
        r.visibility = if (Prefs.autoHide(ctx) && pkg == i.pkg) View.GONE else View.VISIBLE
    }

    // ---------- building ----------

    private fun wm(ctx: Context) = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private fun px(ctx: Context, v: Float): Int =
        (v * ctx.resources.displayMetrics.density * Prefs.scale(ctx)).toInt()

    private fun build(ctx: Context) {
        val s = Prefs.scale(ctx)
        val dm = ctx.resources.displayMetrics
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val savedY = Prefs.posY(ctx)
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (Prefs.sideRight(ctx)) dm.widthPixels else 0
            y = if (savedY < 0) (220 * dm.density).toInt() else savedY
        }

        val r = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(BG); cornerRadius = px(ctx, 26f).toFloat() }
            alpha = Prefs.alpha(ctx)
        }

        val icon = ImageView(ctx).apply {
            setImageDrawable(tinted(ctx, R.drawable.ic_call, GREEN))
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val pad = px(ctx, 13f)
            setPadding(pad, pad, pad, pad)
            layoutParams = LinearLayout.LayoutParams(px(ctx, 48f), px(ctx, 48f))
        }
        val timer = TextView(ctx).apply {
            setTextColor(GREEN); textSize = 13f * s; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, px(ctx, 14f), 0)
        }
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(icon); addView(timer)
        }

        val title = TextView(ctx).apply {
            setTextColor(Color.WHITE); textSize = 14f * s; typeface = Typeface.DEFAULT_BOLD
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END; maxWidth = px(ctx, 230f)
            setPadding(0, 0, 0, px(ctx, 8f))
        }
        val rowMain = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val rowActs = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, px(ctx, 6f), 0, 0)
        }
        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(ctx, 14f), 0, px(ctx, 14f), px(ctx, 12f))
            visibility = if (expanded) View.VISIBLE else View.GONE
            addView(title); addView(rowMain); addView(rowActs)
        }
        r.addView(head); r.addView(panel)

        // drag + tap on the head
        val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        var sx = 0; var sy = 0; var dx = 0f; var dy = 0f; var moved = false
        head.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = p.x; sy = p.y; dx = e.rawX; dy = e.rawY; moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = e.rawX - dx
                    val my = e.rawY - dy
                    if (!moved && (abs(mx) > slop || abs(my) > slop)) moved = true
                    if (moved) {
                        p.x = sx + mx.toInt(); p.y = sy + my.toInt()
                        upd(ctx)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) clampSnap(ctx, snap = true, animate = true, save = true) else toggle(ctx)
                }
            }
            true
        }

        try { wm(ctx).addView(r, p) } catch (e: Exception) { return }
        root = r; lp = p
        titleView = title; timerView = timer; panelView = panel; row1 = rowMain; row2 = rowActs
        refreshPanel(ctx)
        clampSnap(ctx, snap = true, animate = false, save = false)
    }

    private fun tinted(ctx: Context, res: Int, color: Int) =
        ContextCompat.getDrawable(ctx, res)?.mutate()?.also { it.setTint(color) }

    private fun btn(ctx: Context, label: String, tint: Int, icon: Int = 0, onClick: () -> Unit): TextView {
        val s = Prefs.scale(ctx)
        return TextView(ctx).apply {
            text = label; textSize = 12f * s; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(px(ctx, 11f), px(ctx, 8f), px(ctx, 11f), px(ctx, 8f))
            background = GradientDrawable().apply { setColor(tint); cornerRadius = px(ctx, 14f).toFloat() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = px(ctx, 6f) }
            if (icon != 0) {
                val d = tinted(ctx, icon, Color.WHITE)
                val sz = px(ctx, 14f)
                d?.setBounds(0, 0, sz, sz)
                setCompoundDrawablesRelative(d, null, null, null)
                compoundDrawablePadding = px(ctx, 6f)
            }
            setOnClickListener { haptic(ctx, this); onClick() }
        }
    }

    private fun refreshPanel(ctx: Context) {
        val i = info ?: return
        titleView?.text = i.title
        val a = row1 ?: return
        val b = row2 ?: return
        a.removeAllViews(); b.removeAllViews()
        a.addView(btn(ctx, ctx.getString(R.string.bubble_open), NEUTRAL, R.drawable.ic_call) { openCall(ctx) })
        a.addView(btn(ctx, ctx.getString(R.string.bubble_split), ACCENT, R.drawable.ic_split) { SplitService.toggle(ctx, i.pkg) })
        val acts = i.acts.filter { it.title.isNotBlank() }.take(3)
        b.visibility = if (acts.isEmpty()) View.GONE else View.VISIBLE
        acts.forEach { act ->
            val bg = if (DANGER.containsMatchIn(act.title)) DANGER_BG else NEUTRAL
            b.addView(btn(ctx, act.title.take(10), bg) { fire(ctx, act.pi) })
        }
    }

    // ---------- behaviour ----------

    private fun toggle(ctx: Context) {
        expanded = !expanded
        panelView?.visibility = if (expanded) View.VISIBLE else View.GONE
        haptic(ctx, root)
        clampSnap(ctx, snap = true, animate = true, save = true)
    }

    private fun upd(ctx: Context) {
        val r = root ?: return
        val p = lp ?: return
        try { wm(ctx).updateViewLayout(r, p) } catch (e: Exception) { }
    }

    private fun clampSnap(ctx: Context, snap: Boolean, animate: Boolean, save: Boolean) {
        val r = root ?: return
        val p = lp ?: return
        val dm = ctx.resources.displayMetrics
        val spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        r.measure(spec, spec)
        val w = r.measuredWidth
        val h = r.measuredHeight
        val maxX = (dm.widthPixels - w).coerceAtLeast(0)
        val maxY = (dm.heightPixels - h).coerceAtLeast(0)
        p.y = p.y.coerceIn(0, maxY)
        val right = p.x + w / 2 >= dm.widthPixels / 2
        val target = if (snap) (if (right) maxX else 0) else p.x.coerceIn(0, maxX)
        if (save) { Prefs.setSide(ctx, right); Prefs.setPosY(ctx, p.y) }
        val from = p.x
        if (!animate || from == target) {
            p.x = target
            upd(ctx)
            return
        }
        ValueAnimator.ofInt(from, target).apply {
            duration = 160
            addUpdateListener { a -> p.x = a.animatedValue as Int; upd(ctx) }
            start()
        }
    }

    private fun updateTimer() {
        val sec = ((System.currentTimeMillis() - startedAt) / 1000).coerceAtLeast(0)
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        timerView?.text = if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    private fun removeView(ctx: Context) {
        val r = root
        if (r != null) { try { wm(ctx).removeView(r) } catch (e: Exception) { } }
        root = null; lp = null
        titleView = null; timerView = null; panelView = null; row1 = null; row2 = null
    }

    private fun haptic(ctx: Context, v: View?) {
        if (Prefs.haptics(ctx)) v?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun openCall(ctx: Context) {
        val i = info ?: return
        if (fire(ctx, i.open)) return
        val launch = ctx.packageManager.getLaunchIntentForPackage(i.pkg) ?: return
        try { ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { }
    }

    /** Sends a notification PendingIntent (call screen, Mute, Hang up...). Returns true if sent. */
    private fun fire(ctx: Context, pi: PendingIntent?): Boolean {
        if (pi == null) return false
        return try {
            if (Build.VERSION.SDK_INT >= 34) {
                val o = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
                pi.send(ctx, 0, null, null, null, null, o)
            } else {
                pi.send()
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
