package app.nulvox

import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.*
import java.io.FileNotFoundException
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var viewport: Viewport
    private lateinit var overlay: ScrollView
    private lateinit var header: LinearLayout
    private lateinit var filename: TextView
    private lateinit var dock: LinearLayout
    private lateinit var message: TextView
    private lateinit var open: Button
    private lateinit var progress: ProgressBar
    private var model: Model? = null
    private var step: StepImporter? = null
    private var panel: Dialog? = null
    private var image: Uri? = null
    private var sharing = false

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        state()
        if (intent.action == Intent.ACTION_VIEW || intent.action == Intent.ACTION_SEND) {
            val uri = runCatching {
                if (intent.action == Intent.ACTION_VIEW) intent.data
                else intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: intent.clipData?.getItemAt(0)?.uri
            }.getOrNull()
            if (uri != null) load(uri) else state(R.string.unreadable)
        }
    }

    @Suppress("DEPRECATION")
    private fun buildUi() {
        val root = FrameLayout(this).apply {
            setBackgroundColor(ink)
            setOnApplyWindowInsetsListener { v, insets ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    v.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                } else {
                    v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                        insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
                }
                insets
            }
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(4), dp(20), dp(4))
            minimumHeight = dp(48)
            addView(ImageView(context).apply {
                setImageResource(R.drawable.wordmark)
                contentDescription = getString(R.string.app_name)
            }, dp(106), dp(22))
        }
        filename = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.END
            setTextColor(muted)
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.MIDDLE
            setPadding(dp(12), 0, 0, 0)
        }
        header.addView(filename, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        column.addView(header, MATCH_PARENT, WRAP_CONTENT)
        viewport = Viewport(this).apply { onFailure = { state(R.string.render_failed) } }
        val stage = FrameLayout(this).apply {
            addView(viewport)
            val marks = Guides(context, home = false)
            viewport.onCameraChange = { marks.camera = viewport.camera }
            addView(marks)
        }
        column.addView(stage, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        dock = toolbar(::pick, viewport::reset, {
            model?.let { value ->
                panel = showParts(value.parts, viewport).apply { setOnDismissListener { panel = null } }
            }
        }, ::share)
        column.addView(dock, LinearLayout.LayoutParams(dp(312), WRAP_CONTENT).apply {
            setMargins(dp(8), dp(8), dp(8), dp(16))
        })
        root.addView(column)
        val art = Assembly(this).apply { contentDescription = getString(R.string.app_name) }
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(36), dp(18), dp(36))
            addView(art, dp(352), dp(350))
            addView(actions, WRAP_CONTENT, WRAP_CONTENT)
        }
        message = TextView(this).apply {
            setTextColor(muted)
            gravity = Gravity.CENTER
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            typeface = Typeface.MONOSPACE
            textSize = 14f
            setPadding(0, dp(14), 0, dp(42))
        }
        actions.addView(message)
        open = openButton(::pick)
        actions.addView(open, WRAP_CONTENT, WRAP_CONTENT)
        progress = ProgressBar(this)
        actions.addView(progress, dp(48), dp(48))
        actions.addView(TextView(this).apply {
            text = "v" + packageManager.getPackageInfo(packageName, 0).versionName
            textSize = 10f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        }, WRAP_CONTENT, WRAP_CONTENT)
        val home = FrameLayout(this).apply {
            addView(Guides(context, home = true))
            addView(center)
        }
        overlay = ScrollView(this).apply {
            isFillViewport = true
            addView(home, MATCH_PARENT, WRAP_CONTENT)
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                val wide = width >= dp(600) && width > height
                center.orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
                val side = if (wide) minOf((width - dp(36)) / 2, height - dp(72))
                    else minOf(width - dp(36), height - dp(240))
                val size = side.coerceIn(dp(140), dp(352))
                if (art.layoutParams.width != size) {
                    art.layoutParams = LinearLayout.LayoutParams(size, size)
                }
                val actionWidth = if (wide) minOf(width - dp(36) - size, dp(340)) else WRAP_CONTENT
                if (actions.layoutParams.width != actionWidth) {
                    actions.layoutParams = LinearLayout.LayoutParams(actionWidth, WRAP_CONTENT)
                }
            }
        }
        root.addView(overlay)
        setContentView(root)
    }

    private fun state(label: Int = R.string.formats) {
        model = null
        viewport.display(null)
        header.visibility = View.GONE
        dock.visibility = View.GONE
        overlay.animate().cancel()
        overlay.alpha = 1f
        overlay.visibility = View.VISIBLE
        val busy = label == R.string.loading
        progress.visibility = if (busy) View.VISIBLE else View.GONE
        open.visibility = if (busy) View.GONE else View.VISIBLE
        message.setText(label)
        message.letterSpacing = if (label == R.string.formats) .11f else 0f
        message.setTextColor(if (busy || label == R.string.formats) cyan else 0xFFFF89A3.toInt())
    }

    private fun display(value: Model, name: String) {
        model = value
        filename.text = name
        header.visibility = View.VISIBLE
        dock.visibility = View.VISIBLE
        viewport.display(value)
        overlay.animate().alpha(0f).setDuration(180).withEndAction {
            overlay.visibility = View.GONE
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun pick() {
        try {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }, 1)
        } catch (_: ActivityNotFoundException) {
            toast(R.string.picker_failed)
        }
    }

    @Deprecated("Platform activity result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) data?.data?.let(::load)
    }

    private fun load(uri: Uri) {
        if (uri.scheme != "content") return state(R.string.unreadable)
        state(R.string.loading)
        worker.execute {
            try {
                val name = runCatching {
                    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { if (it.moveToFirst()) it.getString(0)?.take(256) else null }
                }.getOrNull().orEmpty()
                val value = (contentResolver.openInputStream(uri) ?: throw FileNotFoundException()).use {
                    readModel(it) { source -> ui { importStep(source, name) } }
                }
                if (value != null) ui { display(value, name) }
            } catch (_: OutOfMemoryError) {
                ui { state(R.string.too_large) }
            } catch (e: Exception) {
                ui { state(when (e) {
                    is UnsupportedModel -> R.string.unsupported
                    is ModelLimit -> R.string.too_large
                    is FileNotFoundException, is SecurityException -> R.string.unreadable
                    else -> R.string.invalid
                }) }
            }
        }
    }

    private fun ui(block: () -> Unit) = runOnUiThread {
        if (!isFinishing && !isDestroyed) block()
    }

    private fun importStep(source: StepData, name: String) {
        try {
            step = StepImporter(this, source) { value, limit ->
                step = null
                if (value != null) display(value, name)
                else state(if (limit) R.string.too_large else R.string.step_failed)
            }
            step?.start()
        } catch (_: RuntimeException) {
            step?.close()
            step = null
            state(R.string.step_failed)
        }
    }

    private fun share() {
        if (sharing) return
        sharing = true
        viewport.capture { png ->
            sharing = false
            if (isFinishing || isDestroyed) return@capture
            if (png == null) return@capture toast(R.string.share_failed)
            val uri = ImageProvider.publish(png)
            image = uri
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("Nulvox.png", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(Intent.createChooser(send, getString(R.string.share)))
            } catch (_: ActivityNotFoundException) {
                ImageProvider.discard(uri)
                toast(R.string.share_failed)
            }
        }
    }

    private fun toast(text: Int) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    override fun onResume() {
        super.onResume()
        viewport.onResume()
    }

    override fun onPause() {
        viewport.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        panel?.dismiss()
        step?.close()
        worker.shutdownNow()
        ImageProvider.discard(image)
        super.onDestroy()
    }
}
