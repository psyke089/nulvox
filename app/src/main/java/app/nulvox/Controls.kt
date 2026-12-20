package app.nulvox

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.Shape
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*
import kotlin.math.min
import kotlin.math.roundToInt

internal fun Context.dp(n: Int) = (n * resources.displayMetrics.density).roundToInt()

// A clipped corner, fine keyline and a second edge for the active surface.
private fun Context.surface(primary: Boolean, panel: Boolean = false): ShapeDrawable {
    val density = resources.displayMetrics.density
    return ShapeDrawable(object : Shape() {
        private val path = Path()
        override fun onResize(width: Float, height: Float) {
            val cut = density * if (panel) 17 else 11
            path.reset()
            path.moveTo(cut, 1f)
            path.lineTo(width-1, 1f)
            path.lineTo(width-1, height-cut)
            path.lineTo(width-cut, height-1)
            path.lineTo(1f, height-1)
            path.lineTo(1f, cut)
            path.close()
        }

        override fun draw(canvas: Canvas, paint: Paint) {
            paint.style = Paint.Style.FILL
            paint.color = when {
                primary -> acid
                panel -> 0xFF101621.toInt()
                else -> 0xFF14212D.toInt()
            }
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = density
            paint.color = when {
                primary -> 0xFFFAFFA7.toInt()
                panel -> red
                else -> 0xFF335468.toInt()
            }
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
            paint.color = when {
                primary -> ink
                panel -> red
                else -> cyan
            }
            canvas.drawRect(width - 18*density, 2f, width-2, 3*density, paint)
        }
    })
}

private fun Context.actionBackground(primary: Boolean) = RippleDrawable(
    ColorStateList.valueOf(if (primary) 0x66515500 else 0x5507EDFF),
    surface(primary), null
)

internal fun Context.icon(image: Int, label: Int, primary: Boolean = false, click: () -> Unit) =
    ImageButton(this).apply {
        setImageResource(image)
        setColorFilter(if (primary) ink else 0xFFBEFCFF.toInt())
        scaleType = ImageView.ScaleType.FIT_CENTER
        setPadding(dp(13), dp(13), dp(13), dp(13))
        background = actionBackground(primary)
        contentDescription = getString(label)
        if (Build.VERSION.SDK_INT >= 26) tooltipText = contentDescription
        setOnClickListener { click() }
        layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
    }

internal fun Context.toolbar(open: () -> Unit, reset: () -> Unit, parts: () -> Unit,
                             share: () -> Unit) = LinearLayout(this).apply {
    val buttons = listOf(
        icon(R.drawable.ic_open, R.string.open_model, true, open),
        icon(R.drawable.ic_reset, R.string.reset, click = reset),
        icon(R.drawable.ic_layers, R.string.parts, click = parts),
        icon(R.drawable.ic_share, R.string.share, click = share)
    )
    buttons.forEach { button ->
        addView(button, LinearLayout.LayoutParams(0, dp(54), 1f).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
    }
}

internal fun Context.openButton(open: () -> Unit) = Button(this).apply {
    setText(R.string.open_model)
    isAllCaps = true
    letterSpacing = 0.06f
    minWidth = dp(268)
    minHeight = dp(58)
    textSize = 16f
    setTextColor(ink)
    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    background = actionBackground(true)
    setCompoundDrawablesRelativeWithIntrinsicBounds(
        getDrawable(R.drawable.ic_open)?.mutate()?.apply { setTint(ink) }, null,
        getDrawable(R.drawable.chevrons), null
    )
    compoundDrawablePadding = dp(12)
    setPadding(dp(24), dp(14), dp(24), dp(14))
    setOnClickListener { open() }
}

internal fun MainActivity.showParts(parts: List<Part>, viewport: Viewport): Dialog {
    val panel = Dialog(this, android.R.style.Theme_Material_Dialog_NoActionBar)
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = surface(primary = false, panel = true)
        setPadding(dp(14), dp(12), dp(14), dp(12))
    }
    val heading = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(TextView(context).apply {
            setText(R.string.parts)
            isAllCaps = true
            letterSpacing = 0.12f
            setTextColor(acid)
            textSize = 19f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        addView(icon(R.drawable.ic_close, R.string.dismiss) { panel.dismiss() })
    }
    content.addView(heading)
    val list = ListView(this).apply {
        adapter = object : BaseAdapter() {
            override fun getCount() = parts.size
            override fun getItem(position: Int) = parts[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convert: View?, parent: ViewGroup): View {
                val part = getItem(position)
                val box = convert as? CheckBox ?: CheckBox(context).apply {
                    setPadding(dp(10), dp(10), dp(4), dp(10))
                    minHeight = dp(56)
                    typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
                    setTextColor(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                        intArrayOf(Color.WHITE, muted)))
                    textSize = 16f
                }
                box.setOnCheckedChangeListener(null)
                box.text = if (part.name == "#${position + 1}") part.name
                    else getString(R.string.part_number, position + 1, part.name)
                box.isChecked = part.visible
                box.setOnCheckedChangeListener { _, visible ->
                    part.visible = visible
                    viewport.requestRender()
                }
                return box
            }
        }
    }
    content.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
    panel.setContentView(content)
    panel.setTitle(R.string.parts)
    panel.setCanceledOnTouchOutside(true)
    panel.window?.apply {
        setBackgroundDrawableResource(android.R.color.transparent)
        setGravity(Gravity.END or Gravity.CENTER_VERTICAL)
        setDimAmount(0.25f)
        setWindowAnimations(R.style.PartsMotion)
        val height = min(560, 88 + parts.size * 70)
        setLayout(min(dp(340), viewport.width * 9 / 10), min(dp(height), viewport.height + dp(40)))
    }
    panel.show()
    return panel
}
