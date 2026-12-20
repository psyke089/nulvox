package app.nulvox

import android.content.Context
import android.graphics.*
import android.view.View
import android.opengl.Matrix
import kotlin.math.roundToInt
import kotlin.math.min

internal val acid = Color.rgb(244, 255, 34)
internal val cyan = Color.rgb(49, 247, 255)
internal val red = Color.rgb(255, 54, 93)
internal val ink = Color.rgb(8, 11, 18)
internal val muted = Color.rgb(163, 187, 208)

private fun Paint.gradient(x: Float, y: Float, endX: Float, endY: Float, start: Int, end: Int) {
    shader = LinearGradient(x, y, endX, endY, start, end, Shader.TileMode.CLAMP)
}

private fun Canvas.poly(pen: Paint, vararg points: Int) {
    val shape = Path()
    shape.moveTo(points[0].toFloat(), points[1].toFloat())
    for (i in 2 until points.size step 2) shape.lineTo(points[i].toFloat(), points[i+1].toFloat())
    shape.close()
    drawPath(shape, pen)
}

// The opening illustration uses the same three faces and colors as the launcher.
internal class Assembly(context: Context) : View(context) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val halo = RadialGradient(0f, 4f, 153f, 0x5120DDFB, 0x0000ABC8, Shader.TileMode.CLAMP)
    private val logo = context.getDrawable(R.drawable.wordmark)!!

    override fun onDraw(canvas: Canvas) = with(canvas) {
        val scale = min(width / 352f, height / 350f)
        translate(width / 2f, height / 2f)
        scale(scale, scale)
        translate(0f, -39f)
        pen.style = Paint.Style.FILL
        pen.shader = halo
        drawCircle(0f, 4f, 153f, pen)
        pen.shader = null
        pen.style = Paint.Style.STROKE
        pen.strokeWidth = 0.7f
        pen.color = 0x6358BCC7
        drawCircle(0f, 0f, 118f, pen)
        drawCircle(0f, 0f, 126f, pen)
        repeat(96) {
            val major = it % 8 == 0
            pen.color = if (major) cyan else 0x77568B9D
            drawLine(0f, 121f, 0f, if (major) 131f else 124f, pen)
            rotate(3.75f)
        }
        pen.strokeWidth = 2f
        repeat(2) {
            pen.color = red
            drawArc(-126f,-126f,126f,126f, 202f, 29f, false, pen)
            pen.color = cyan
            drawArc(-118f,-118f,118f,118f, 143f, 20f, false, pen)
            rotate(180f)
        }
        for (side in listOf(-1f, 1f)) {
            save()
            scale(side, 1f)
            pen.style = Paint.Style.FILL
            pen.color = red
            poly(pen, 139,-5, 147,0, 139,5)
            pen.color = 0x7BFF365D
            drawRect(152f,-0.5f,172f,0.5f,pen)
            pen.color = 0x8B30DBEF.toInt()
            for (i in -5..5) {
                val y = i*10f
                drawRect(86f, y, 87f, y+5, pen)
            }
            restore()
        }
        // Three plates, with a luminous wire core between them.
        plate(51f, red, 0xFF691633.toInt(), 0xFF310E24.toInt())
        plate(-6f, cyan, 0xFF095974.toInt(), 0xFF062C42.toInt())
        plate(-63f, acid, 0xFFC1A817.toInt(), 0xFF746815.toInt())
        pen.color = ink
        save()
        translate(0f, -63f)
        scale(1f, 0.51f)
        rotate(45f)
        poly(pen, -33,31,-33,-31,-14,-31,15,1,15,-31,33,-31,33,31,15,31,-15,-1,-15,31)
        restore()
        // Offset slices give the custom wordmark a subtle registration effect.
        logo.setBounds(-144, 164, 144, 204)
        save()
        clipRect(-152, 187, 152, 194)
        translate(-5f, 1f)
        logo.setTint(red)
        logo.draw(this)
        restore()
        save()
        clipRect(-152, 173, 152, 177)
        translate(4f, 0f)
        logo.setTint(cyan)
        logo.draw(this)
        restore()
        logo.setTint(acid)
        logo.draw(this)
    }

    private fun Canvas.plate(y: Float, edge: Int, left: Int, right: Int) {
        save()
        translate(0f, y)
        pen.style = Paint.Style.FILL
        pen.gradient(0f, 0f, 0f, 59f, left, ink)
        poly(pen, -88,0, 0,45, 0,63, -88,18)
        pen.gradient(0f, 0f, 0f, 61f, ink, right)
        poly(pen, 0,45, 88,0, 88,18, 0,63)
        pen.gradient(-70f, -25f, 55f, 35f, if (edge == acid) Color.WHITE else left,
            if (edge == acid) acid else right)
        poly(pen, -88,0, 0,-45, 88,0, 0,45)
        pen.shader = null
        pen.color = edge
        pen.style = Paint.Style.STROKE
        pen.strokeWidth = 1.4f
        poly(pen, -88,0, 0,-45, 88,0, 0,45)
        pen.strokeWidth = 0.8f
        drawLine(-88f, 0f, -88f, 18f, pen)
        drawLine(88f, 0f, 88f, 18f, pen)
        drawLine(0f, 45f, 0f, 63f, pen)
        drawLine(-88f,18f,0f,63f,pen)
        drawLine(88f,18f,0f,63f,pen)
        pen.style = Paint.Style.FILL
        poly(pen, -79,11, -53,24, -53,27, -79,14)
        repeat(5) {
            val x = 52 + it * 5
            val h = 50 - x / 2
            poly(pen, x,h, x+3,h-2, x+3,h+4, x,h+6)
        }
        if (edge != acid) {
            pen.style = Paint.Style.STROKE
            pen.strokeWidth = 0.7f
            poly(pen, -72,0, 0,-37, 72,0, 0,37)
            pen.style = Paint.Style.FILL
            pen.shader = RadialGradient(0f, 0f, 52f, edge, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            drawCircle(0f,0f,52f,pen)
            pen.shader = null
        }
        restore()
    }
}

// Screen-space registration marks are views, so they never enter the PNG.
internal class Guides @JvmOverloads constructor(context: Context, private val home: Boolean = false) : View(context) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)

    private var sky: Shader? = null
    private var floor: Shader? = null

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        if (!home || width == 0 || height == 0) return
        val w = width / resources.displayMetrics.density
        val h = height / resources.displayMetrics.density
        sky = RadialGradient(w*.9f, h*.14f, w*.86f, 0x29EB1F4F, 0x00EB1F4F, Shader.TileMode.CLAMP)
        floor = LinearGradient(0f, h*.77f, 0f, h, 0x0000E9FF, 0x2700E9FF, Shader.TileMode.CLAMP)
    }

    var camera = Camera()
        set(value) {
            field = value
            invalidate()
        }
    private val axes = FloatArray(16)
    private val colors = intArrayOf(red, acid, cyan)

    private fun Canvas.orientation(w: Float, h: Float) {
        if (h < 220f) return
        val font = 11 * resources.configuration.fontScale.coerceAtMost(1.6f)
        pen.typeface = Typeface.MONOSPACE
        pen.textSize = font
        pen.color = muted
        pen.textAlign = Paint.Align.RIGHT
        drawText("${(camera.zoom*100).roundToInt()}%", w-16, 29+font, pen)
        pen.textAlign = Paint.Align.CENTER
        Matrix.setRotateM(axes, 0, camera.pitch, 1f, 0f, 0f)
        Matrix.rotateM(axes, 0, camera.yaw, 0f, 0f, 1f)
        val y = h-60f
        pen.strokeWidth = 1.2f
        for (i in 0..2) {
            val xAxis = axes[i*4]
            val yAxis = -axes[i*4+1]
            if (xAxis*xAxis + yAxis*yAxis < 0.09f) continue
            pen.color = colors[i]
            drawLine(45f,y,45+17*xAxis,y+17*yAxis,pen)
            drawText("XYZ",i,i+1,45+26*xAxis,y+26*yAxis+font*.33f,pen)
        }
        pen.color = Color.WHITE
        drawCircle(45f,y,2.1f,pen)
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        val d = resources.displayMetrics.density
        scale(d,d)
        val w = width / d
        val h = height / d
        if (home) {
            drawColor(ink)
            pen.shader = sky
            drawRect(0f,0f,w,h,pen)
            pen.shader = floor
            for (i in -12..12) drawLine(w/2+i*9f,h*.77f,w/2+i*65f,h,pen)
            for (i in 0..12) {
                val y = h*(.77f+.23f*i*i/144)
                drawLine(0f,y,w,y,pen)
            }
            pen.shader = null
            pen.color = 0x4431687E
            var y = 52f
            while (y < h*.75f) {
                var x = 18f
                while (x < w) {
                    drawCircle(x,y,.8f,pen)
                    x += 22
                }
                y += 22
            }
        }
        pen.strokeWidth = 0.8f
        repeat(2) { side ->
            val corner = if (home) 22f else 14f
            pen.color = if (side == 0) red else cyan
            drawRect(corner,corner,corner+44,corner+2f,pen)
            drawRect(corner,corner,corner+2,corner+13f,pen)
            repeat(8) { i ->
                val x = corner + 50 + 5*i
                drawLine(x,corner+3,x+3,corner-1,pen)
            }
            pen.color = if (home) 0xBAFE385B.toInt() else 0x52587C95
            val a = corner+96f
            drawLine(a,corner+1,w*.62f,corner+1,pen)
            drawLine(w*.62f,corner+1,w*.62f+8,corner+9,pen)
            drawLine(w*.62f+8,corner+9,w-corner,corner+9,pen)
            if (home) {
                for (i in 0..25) {
                    val x = w-corner-3*i
                    drawRect(x,corner-4,x+if(i%3==0) 2f else 1f,corner+4,pen)
                }
            }
            pen.color = if (side == 0) cyan else red
            drawRect(corner-1,h/2-5,corner+1,h/2+5,pen)
            drawRect(corner-5,h/2-1,corner+5,h/2+1,pen)
            rotate(180f, w/2, h/2)
        }
        if (!home) orientation(w,h)
    }
}
