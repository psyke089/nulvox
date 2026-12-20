package app.nulvox

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

internal data class Camera(
    val yaw: Float = -32f,
    val pitch: Float = -62f,
    val zoom: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f
) {
    // Translation is measured in units of the shorter viewport dimension.
    fun pinch(oldX: Float, oldY: Float, newX: Float, newY: Float, scale: Float): Camera {
        val next = (zoom * scale).coerceIn(0.06f, 80f)
        return copy(zoom = next, x = newX + (x - oldX) * next / zoom,
            y = newY + (y - oldY) * next / zoom)
    }
}

internal class Viewport(context: Context) : GLSurfaceView(context) {
    var onFailure: () -> Unit = {}
    private val scene = Scene { post(onFailure) }
    val camera get() = scene.camera
    var onCameraChange: () -> Unit = {}
    private var lastX = 0f
    private var lastY = 0f
    private var lastSpan = 0f

    init {
        setEGLContextClientVersion(2)
        // Prefer antialiased edges for fine print features. Keep the platform's
        // regular RGB888 + depth configuration as a fallback.
        setEGLConfigChooser { egl, display ->
            val count = IntArray(1)
            fun find(samples: Int): EGLConfig? {
                val config = arrayOfNulls<EGLConfig>(1)
                val attributes = intArrayOf(
                    EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
                    EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_SAMPLES, samples, EGL10.EGL_NONE
                )
                return if (egl.eglChooseConfig(display, attributes, config, 1, count)) config[0] else null
            }
            find(4) ?: find(2) ?: find(0)
        }
        setRenderer(scene)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun display(model: Model?) {
        scene.model = model
        reset()
    }

    fun reset() {
        scene.camera = Camera()
        onCameraChange()
        requestRender()
    }

    fun capture(callback: (ByteArray?) -> Unit) {
        scene.capture = { image -> post { callback(image) } }
        requestRender()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (scene.model == null) return false
        val up = event.actionMasked == MotionEvent.ACTION_POINTER_UP
        val skip = if (up) event.actionIndex else -1
        val first = if (skip == 0) 1 else 0
        val second = if (skip in 0..1) 2 else 1
        val multi = second < event.pointerCount
        val size = min(width, height).coerceAtLeast(1).toFloat()
        var x = event.getX(first)
        var y = event.getY(first)
        var span = 0f
        if (multi) {
            val bx = event.getX(second)
            val by = event.getY(second)
            span = hypot(x - bx, y - by)
            x = (x + bx) / 2
            y = (y + by) / 2
        }
        x = (x - width / 2f) / size
        y = (y - height / 2f) / size
        if (event.actionMasked == MotionEvent.ACTION_MOVE) {
            val c = scene.camera
            scene.camera = if (multi) {
                c.pinch(lastX, lastY, x, y, max(span, 1f) / max(lastSpan, 1f))
            } else {
                c.copy(yaw = (c.yaw + (x - lastX) * 210f) % 360f,
                    pitch = (c.pitch + (y - lastY) * 210f) % 360f)
            }
            onCameraChange()
            requestRender()
        }
        lastX = x
        lastY = y
        lastSpan = span
        return true
    }
}

private class Scene(private val onFailure: () -> Unit) : GLSurfaceView.Renderer {
    @Volatile var model: Model? = null
    @Volatile var camera = Camera()
    @Volatile var capture: ((ByteArray?) -> Unit)? = null
    private val rotation = FloatArray(16)
    private var width = 1
    private var height = 1
    private var program = 0
    private var center = 0
    private var turn = 0
    private var scale = 0
    private var pan = 0

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig) {
        glClearColor(8f/255, 11f/255, 18f/255, 1f)
        glEnable(GL_DEPTH_TEST)
        program = glCreateProgram()
        fun attach(type: Int, code: String) {
            val id = glCreateShader(type)
            glShaderSource(id, code)
            glCompileShader(id)
            glAttachShader(program, id)
            glDeleteShader(id)
        }
        attach(GL_VERTEX_SHADER, """
            attribute vec3 position, normal, color;
            uniform mat4 rotation;
            uniform vec3 center, scale;
            uniform vec2 pan;
            varying lowp vec3 surface;
            varying mediump vec3 direction, point;
            void main() {
                vec3 p = mat3(rotation) * (position - center);
                gl_Position = vec4(p * scale + vec3(pan, 0.0), 1.0);
                direction = mat3(rotation) * normal;
                point = p * (-scale.z);
                surface = color;
            }
        """)
        attach(GL_FRAGMENT_SHADER, """
            precision mediump float;
            varying lowp vec3 surface;
            varying mediump vec3 direction, point;
            void main() {
                vec3 n = normalize(direction);
                if (n.z < 0.0) n = -n;
                vec3 key = normalize(vec3(-0.45, 0.88, 0.76) - point * 0.36);
                vec3 halfVector = normalize(key + vec3(0,0,1));
                float light = max(dot(n, key), 0.0);
                float edge = pow(1.0 - clamp(n.z, 0.0, 1.0), 3.0);
                float gloss = pow(max(dot(n, halfVector), 0.0), 18.0);
                float sky = clamp(0.52 + 0.35*n.y + 0.38*point.y, 0.0, 1.0);
                vec3 fill = mix(vec3(0.13,0.17,0.31), vec3(0.43,0.61,0.69), sky);
                vec3 rim = mix(vec3(0.14,0.85,0.96), vec3(0.91,0.17,0.42), smoothstep(0.0,0.9,n.x));
                vec3 lit = surface * (fill + 0.72*light);
                gl_FragColor = vec4(lit + 0.18*gloss + rim*edge*0.52 + 0.035, 1.0);
            }
        """)
        glBindAttribLocation(program, 0, "position")
        glBindAttribLocation(program, 1, "normal")
        glBindAttribLocation(program, 2, "color")
        glLinkProgram(program)
        val linked = IntArray(1)
        glGetProgramiv(program, GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            program = 0
            onFailure()
            return
        }
        glUseProgram(program)
        for (i in 0..2) glEnableVertexAttribArray(i)
        center = glGetUniformLocation(program, "center")
        turn = glGetUniformLocation(program, "rotation")
        scale = glGetUniformLocation(program, "scale")
        pan = glGetUniformLocation(program, "pan")
    }

    override fun onSurfaceChanged(gl: GL10, w: Int, h: Int) {
        width = max(1, w)
        height = max(1, h)
        glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10) {
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        val m = model ?: return
        if (program == 0) return
        val c = camera
        val sx = min(width, height).toFloat() / width
        val sy = min(width, height).toFloat() / height
        val fit = 0.91f * c.zoom / m.radius
        Matrix.setRotateM(rotation, 0, c.pitch, 1f, 0f, 0f)
        Matrix.rotateM(rotation, 0, c.yaw, 0f, 0f, 1f)
        glUniformMatrix4fv(turn, 1, false, rotation, 0)
        glUniform3fv(center, 1, m.center, 0)
        glUniform3f(scale, sx * fit, sy * fit, -0.95f / m.radius)
        glUniform2f(pan, 2 * sx * c.x, -2 * sy * c.y)
        for (part in m.parts) {
            if (!part.visible) continue
            for (buffer in part.buffers) {
                buffer.position(0)
                glVertexAttribPointer(0, 3, GL_FLOAT, false, STRIDE, buffer)
                buffer.position(12)
                glVertexAttribPointer(1, 3, GL_BYTE, true, STRIDE, buffer)
                buffer.position(16)
                glVertexAttribPointer(2, 3, GL_UNSIGNED_BYTE, true, STRIDE, buffer)
                glDrawArrays(GL_TRIANGLES, 0, buffer.limit() / STRIDE)
            }
        }
        capture?.let { send ->
            capture = null
            send(runCatching { png() }.getOrNull())
        }
    }

    private fun png(): ByteArray {
        val pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        glReadPixels(0, 0, width, height, GL_RGBA, GL_UNSIGNED_BYTE, pixels)
        check(glGetError() == GL_NO_ERROR)
        // Android's native ARGB_8888 buffer is RGBA on little-endian devices.
        val rows = pixels.asIntBuffer()
        val row = IntArray(width)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            for (y in 0 until height) {
                rows.get(row)
                for (i in row.indices) {
                    val p = row[i]
                    row[i] = (p and 0xFF00FF00.toInt()) or ((p and 255) shl 16) or ((p ushr 16) and 255)
                }
                bitmap.setPixels(row, 0, width, 0, height-1-y, width, 1)
            }
            val out = ByteArrayOutputStream()
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
            return out.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }
}
