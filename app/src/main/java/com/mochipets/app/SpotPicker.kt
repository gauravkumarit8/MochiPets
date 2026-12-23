package com.mochipets.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * A see-through layer over the whole screen. The user touches straight below a status bar icon;
 * a guide line follows the finger and the position is saved when the finger lifts. The status
 * bar itself cannot be touched by apps, so the line is how the user lines it up with the icon.
 */
class SpotPicker(
    context: Context,
    private val onPick: (Float) -> Unit,
    private val onCancel: () -> Unit,
    title: String = "Touch the screen straight below the status bar icon your pet should visit",
    hint: String = "A dotted line follows your finger. Line it up with the icon, then lift."
) : FrameLayout(context) {

    private val density = resources.displayMetrics.density
    private val card: LinearLayout
    private var touchX = -1f
    private val guide = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF8FB1")
        strokeWidth = 3f * density
        style = Paint.Style.STROKE
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(14f * density, 8f * density), 0f)
    }

    init {
        setWillNotDraw(false)
        val pad = (16 * density).toInt()
        card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                cornerRadius = 20 * density
                setColor(Color.WHITE)
                setStroke((2 * density).toInt(), Color.parseColor("#FF8FB1"))
            }
            addView(TextView(context).apply {
                text = title
                textSize = 16f
                setTextColor(Color.parseColor("#3A2A33"))
                gravity = Gravity.CENTER
            })
            addView(TextView(context).apply {
                text = hint
                textSize = 13f
                setTextColor(Color.parseColor("#7A6A73"))
                gravity = Gravity.CENTER
                setPadding(0, (4 * density).toInt(), 0, (6 * density).toInt())
            })
            addView(Button(context).apply {
                text = "Cancel"
                setOnClickListener { onCancel() }
            })
        }
        val lp = LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        lp.marginStart = (24 * density).toInt()
        lp.marginEnd = (24 * density).toInt()
        addView(card, lp)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                touchX = e.rawX
                card.visibility = INVISIBLE
                invalidate()
            }
            MotionEvent.ACTION_UP -> onPick((e.rawX / width.coerceAtLeast(1)).coerceIn(0f, 1f))
            MotionEvent.ACTION_CANCEL -> {
                card.visibility = VISIBLE
                touchX = -1f
                invalidate()
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        if (touchX >= 0f) canvas.drawLine(touchX, 0f, touchX, height.toFloat(), guide)
    }
}
