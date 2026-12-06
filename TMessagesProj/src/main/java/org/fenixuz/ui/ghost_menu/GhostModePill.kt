package org.fenixuz.ui.ghost_menu

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.fenixuz.utils.GhostVariable
import org.fenixuz.utils.LanguageCode
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme

/**
 * Ghost-mode on/off pill for the top of the chats list. The action-bar icon it complements is
 * `ghostItem` in DialogsActivity; this one is labelled and animated so the state is unmistakable.
 */
class GhostModePill(context: Context) : LinearLayout(context), Theme.Colorable {

    private val iconView = ImageView(context)
    private val titleView = TextView(context)
    private val stateView = TextView(context)
    private val switchView = Switch(context)
    private val backgroundDrawable = GradientDrawable()

    private var offColor = 0

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val h = AndroidUtilities.dp(11f)
        val v = AndroidUtilities.dp(9f)
        setPadding(h, v, h, v)

        backgroundDrawable.cornerRadius = AndroidUtilities.dp(21f).toFloat()
        background = backgroundDrawable
        foreground = Theme.getSelectorDrawable(false)
        isClickable = true
        isFocusable = true

        iconView.setImageDrawable(ApplicationLoader.applicationContext.getDrawable(R.drawable.ghost_on_for_action_bar))
        addView(iconView, LayoutParams(AndroidUtilities.dp(24f), AndroidUtilities.dp(24f)).apply {
            leftMargin = AndroidUtilities.dp(3f)
            rightMargin = AndroidUtilities.dp(11f)
        })

        val texts = LinearLayout(context).apply { orientation = VERTICAL }
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
        titleView.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        titleView.text = LanguageCode.getMyTitles(32)
        stateView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f)
        texts.addView(titleView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        texts.addView(stateView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        addView(texts, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        addView(switchView, LayoutParams(AndroidUtilities.dp(46f), AndroidUtilities.dp(27f)).apply {
            leftMargin = AndroidUtilities.dp(12f)
        })

        updateColors()
        applyState(GhostVariable.ghostMode, false)
        contentDescription = LanguageCode.getMyTitles(32)
    }

    private fun applyIconTint(on: Boolean) {
        if (on) {
            iconView.clearColorFilter()
        } else {
            iconView.setColorFilter(offColor)
        }
    }

    fun applyState(on: Boolean, animate: Boolean) {
        iconView.setImageDrawable(
            ApplicationLoader.applicationContext.getDrawable(GhostVariable.getGhostBtnIcon())
        )
        applyIconTint(on)
        stateView.text = LanguageCode.getMyTitles(if (on) 575 else 576)
        switchView.setProgress(if (on) 1f else 0f, animate)
    }

    /** Call after GhostVariable.changeGhostMode() from anywhere. */
    fun refresh() = applyState(GhostVariable.ghostMode, true)

    override fun updateColors() {
        backgroundDrawable.setColor(Theme.getColor(Theme.key_windowBackgroundWhite))
        titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText))
        stateView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText))
        offColor = Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon)
        applyIconTint(GhostVariable.ghostMode)
        switchView.invalidate()
    }

    private class Switch(context: Context) : View(context) {
        private val track = Paint(Paint.ANTI_ALIAS_FLAG)
        private val thumb = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private var progress = 0f
        private var animator: ValueAnimator? = null

        fun setProgress(target: Float, animate: Boolean) {
            animator?.cancel()
            if (!animate) {
                progress = target
                invalidate()
                return
            }
            animator = ValueAnimator.ofFloat(progress, target).apply {
                duration = 190
                addUpdateListener {
                    progress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val r = h / 2f
            val on = Theme.getColor(Theme.key_featuredStickers_addButton)
            val off = Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon)
            track.color = blend(off, on, progress)
            track.alpha = (track.alpha * 0.55f).toInt().coerceIn(0, 255)
            rect.set(0f, 0f, w, h)
            canvas.drawRoundRect(rect, r, r, track)

            val pad = AndroidUtilities.dp(3f)
            val radius = r - pad
            val cx = pad + radius + (w - 2f * (pad + radius)) * progress
            thumb.color = blend(off, on, progress)
            canvas.drawCircle(cx, h / 2f, radius, thumb)
        }

        private fun blend(a: Int, b: Int, t: Float): Int {
            fun l(ca: Int, cb: Int) = (ca + (cb - ca) * t).toInt().coerceIn(0, 255)
            return Color.argb(
                l(Color.alpha(a), Color.alpha(b)),
                l(Color.red(a), Color.red(b)),
                l(Color.green(a), Color.green(b)),
                l(Color.blue(a), Color.blue(b))
            )
        }
    }
}
