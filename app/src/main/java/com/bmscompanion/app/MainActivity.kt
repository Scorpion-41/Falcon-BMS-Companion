package com.bmscompanion.app

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import com.bmscompanion.app.data.ImageAction
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.bmscompanion.app.ui.AppRoot
import com.bmscompanion.app.ui.theme.BmsTheme

class BmsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
    }
}

/** Media actions on Android: the system share sheet, and downloading to Pictures/BMS Companion. */
private fun imageActions(activity: android.app.Activity): List<ImageAction> = buildList {
    add(ImageAction("Share", "share") { name, load ->
        val bytes = load() ?: return@ImageAction "Could not download the screenshot"
        val uri = withContext(Dispatchers.IO) {
            val dir = java.io.File(activity.cacheDir, "shared").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val file = java.io.File(dir, name).apply { writeBytes(bytes) }
            androidx.core.content.FileProvider.getUriForFile(activity, activity.packageName + ".files", file)
        }
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = if (name.endsWith(".png", true)) "image/png" else "image/jpeg"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(android.content.Intent.createChooser(send, name))
        null
    })
    add(ImageAction("Download to this device", "download") { name, load ->
        val bytes = load() ?: return@ImageAction "Could not download the screenshot"
        withContext(Dispatchers.IO) {
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return@withContext runCatching {
                // before Android 10 there is no permission-free public folder: keep it in the app's own Pictures folder
                val dir = activity.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)!!
                java.io.File(dir, name).writeBytes(bytes)
                "Saved to ${dir.path}"
            }.getOrElse { "Could not save: ${it.message}" }
            runCatching {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, if (name.endsWith(".png", true)) "image/png" else "image/jpeg")
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BMS Companion")
                }
                val resolver = activity.contentResolver
                val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
                resolver.openOutputStream(uri)!!.use { it.write(bytes) }
                "Saved to Pictures/BMS Companion"
            }.getOrElse { "Could not save: ${it.message}" }
        }
    })
}

/**
 * A page the app drew, as PNG bytes (Platform.encodePng: the Planner's Upd Kneeboard). A picture captured from
 * a graphics layer may be a hardware bitmap, whose pixels only the GPU holds, so it is copied into memory first.
 */
private fun pngOf(image: androidx.compose.ui.graphics.ImageBitmap): ByteArray? = runCatching {
    var bmp = image.asAndroidBitmap()
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && bmp.config == android.graphics.Bitmap.Config.HARDWARE) {
        bmp = bmp.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
    }
    val out = java.io.ByteArrayOutputStream()
    if (!bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)) null else out.toByteArray()
}.getOrNull()

/** A picture as JPEG bytes (Platform.encodeJpeg: the Planner's Save Map and the airport schedule, as WDP saves them). */
private fun jpegOf(image: androidx.compose.ui.graphics.ImageBitmap, quality: Int): ByteArray? = runCatching {
    var bmp = image.asAndroidBitmap()
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && bmp.config == android.graphics.Bitmap.Config.HARDWARE) {
        bmp = bmp.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
    }
    val out = java.io.ByteArrayOutputStream()
    if (!bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality.coerceIn(0, 100), out)) null else out.toByteArray()
}.getOrNull()

/** A picture file's bytes as a picture (Platform.decodeImage: a plan picture picked on the BMS PC). */
private fun imageOf(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

/**
 * `Platform.drawMesh` on Android (the Hangar's 3-D view): the Canvas's own `drawVertices`, the texture through a
 * [android.graphics.BitmapShader] with bitmap filtering, the vertex colours multiplied with it. A hardware canvas draws
 * vertices only from Android 10 (API 29); below that the triangles go into a software bitmap the size of what they
 * cover, which is then drawn as a picture. Android counts `vertexCount` in floats (two a vertex).
 */
private object AndroidMesh {
    private var heldTexture: androidx.compose.ui.graphics.ImageBitmap? = null
    private var shader: android.graphics.BitmapShader? = null
    // white: with no texture the vertex colours are modulated with the paint's colour, black by default
    private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply { color = android.graphics.Color.WHITE }
    private var soft: android.graphics.Bitmap? = null

    /** `Platform.releaseMesh`: the texture and the software picture let go (the Hangar was left). */
    fun release() { heldTexture = null; shader = null; soft = null; paint.shader = null }

    private fun shaderOf(t: androidx.compose.ui.graphics.ImageBitmap): android.graphics.BitmapShader? {
        if (t === heldTexture) return shader
        val bmp = runCatching { t.asAndroidBitmap() }.getOrNull() ?: return null
        val src = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && bmp.config == android.graphics.Bitmap.Config.HARDWARE)
            bmp.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else bmp
        shader = android.graphics.BitmapShader(src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
        heldTexture = t
        return shader
    }

    fun draw(
        canvas: androidx.compose.ui.graphics.Canvas, positions: FloatArray, texCoords: FloatArray?, colors: IntArray,
        vertexCount: Int, texture: androidx.compose.ui.graphics.ImageBitmap?,
    ) {
        val n = (vertexCount / 3) * 3
        if (n <= 0) return
        val nc = canvas.nativeCanvas
        val sh = if (texCoords != null) texture?.let { shaderOf(it) } else null
        paint.shader = sh
        val tex = if (sh != null) texCoords else null
        if (android.os.Build.VERSION.SDK_INT >= 29 || !nc.isHardwareAccelerated) {
            nc.drawVertices(android.graphics.Canvas.VertexMode.TRIANGLES, n * 2, positions, 0, tex, 0, colors, 0, null, 0, 0, paint)
            return
        }
        var maxX = 1f; var maxY = 1f
        for (i in 0 until n) { maxX = maxOf(maxX, positions[i * 2]); maxY = maxOf(maxY, positions[i * 2 + 1]) }
        val w = kotlin.math.ceil(maxX).toInt().coerceIn(1, 4096)
        val h = kotlin.math.ceil(maxY).toInt().coerceIn(1, 4096)
        val b = soft?.takeIf { it.width >= w && it.height >= h }
            ?: android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { soft?.recycle(); soft = it }
        b.eraseColor(android.graphics.Color.TRANSPARENT)
        android.graphics.Canvas(b).drawVertices(android.graphics.Canvas.VertexMode.TRIANGLES, n * 2, positions, 0, tex, 0, colors, 0, null, 0, 0, paint)
        nc.drawBitmap(b, 0f, 0f, null)
    }
}

class MainActivity : ComponentActivity() {
    /** Old tablets run out of heap quickly: hand the cached images back when Android asks for memory. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // the app left the screen, or Android is short of memory: everything that only saves time goes back
        if (level >= TRIM_MEMORY_UI_HIDDEN) com.bmscompanion.app.data.MemoryCare.trim("Android asked ($level)")
        else if (level >= TRIM_MEMORY_RUNNING_LOW) Repo.trimBitmaps()
    }

    override fun onStart() { super.onStart(); com.bmscompanion.app.data.AppVisible.set(true) }
    override fun onStop() { com.bmscompanion.app.data.AppVisible.set(false); super.onStop() }

    /** Setup › Display's text size as this activity was made with it (1 = the device's own density). */
    private var densityFactor = 1f

    /**
     * The text size goes into the activity's own density, so that menus and dialogs, which take their context's density
     * and not the app's, are drawn at it too. Read from the prefs file itself: the app's data is not open yet.
     */
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(base)
        runCatching {
            val key = com.bmscompanion.app.ui.theme.TextSize.PREF
            val pct = base.getSharedPreferences("bmscompanion", MODE_PRIVATE).getInt(key, 100)
                .coerceIn(com.bmscompanion.app.ui.theme.TextSize.MIN, com.bmscompanion.app.ui.theme.TextSize.MAX)
            if (pct == 100) return
            applyOverrideConfiguration(android.content.res.Configuration().apply {
                densityDpi = base.resources.configuration.densityDpi * pct / 100
            })
            densityFactor = pct / 100f
        }
    }

    /** The system bars' icons and the window behind the first frame, for the dark or the light look (Setup's Appearance). */
    private fun applyLook(light: Boolean) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) runCatching {
            splashScreen.setSplashScreenTheme(when {
                com.bmscompanion.app.ui.theme.HudSkin.olive -> R.style.Theme_BMSCompanion_Olive
                !light -> R.style.Theme_BMSCompanion
                com.bmscompanion.app.ui.theme.HudSkin.sand -> R.style.Theme_BMSCompanion_Sand
                else -> R.style.Theme_BMSCompanion_Light
            })
        }
        val clear = android.graphics.Color.TRANSPARENT
        if (light) {
            enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(clear, clear), navigationBarStyle = SystemBarStyle.light(clear, clear))
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(com.bmscompanion.app.ui.theme.AppLook.ground))
        } else {
            enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(clear), navigationBarStyle = SystemBarStyle.dark(clear))
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(com.bmscompanion.app.ui.theme.AppLook.ground))
        }
    }

    private fun systemLight(c: android.content.res.Configuration) =
        (c.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_NO

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        com.bmscompanion.app.ui.theme.AppLook.systemChanged(systemLight(newConfig))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // dark, light or as Android is set, before the first frame
        com.bmscompanion.app.ui.theme.AppLook.systemChanged(systemLight(resources.configuration))
        com.bmscompanion.app.ui.theme.AppLook.load()
        applyLook(com.bmscompanion.app.ui.theme.AppLook.light)
        super.onCreate(savedInstanceState)
        // the look on screen: dark, or a light look's ground (Light and Sand each their own)
        fun ground(light: Boolean) = if (light) com.bmscompanion.app.ui.theme.AppLook.ground else 0
        var shown = ground(com.bmscompanion.app.ui.theme.AppLook.light)
        com.bmscompanion.app.ui.theme.AppLook.onApplied = { light ->
            if (ground(light) != shown) {
                shown = ground(light)
                runOnUiThread {
                    applyLook(light)
                    if (!light) window.setBackgroundDrawableResource(R.color.bg)
                    goFullscreen()
                }
            }
        }
        Platform.imageActions = imageActions(this)
        Platform.openUrl = { url ->
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
        }
        Platform.fetchText = { url -> fetchTextFromWeb(url) }
        Platform.installer = AndroidInstaller(this)
        Platform.nowMillis = { System.currentTimeMillis() }
        Platform.encodePng = ::pngOf
        Platform.encodeJpeg = ::jpegOf
        Platform.decodeImage = ::imageOf
        Platform.drawMesh = AndroidMesh::draw
        Platform.releaseMesh = AndroidMesh::release
        com.bmscompanion.app.data.MemoryCare.onTrim("labels") { com.bmscompanion.app.ui.components.TextSprites.clear() }
        com.bmscompanion.app.data.MemoryCare.after = { Runtime.getRuntime().gc() } // the pictures' memory is freed with their Java halves
        Platform.imageFromArgb = { argb, w, h ->
            runCatching { android.graphics.Bitmap.createBitmap(argb, w, h, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap() }.getOrNull()
        }
        Platform.touchFirst = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN)
        // an installer left behind by an update that has already happened is a few hundred megabytes of nothing
        com.bmscompanion.app.data.update.Updates.tidyCache()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        goFullscreen()
        val start = if (BuildConfig.DEBUG) intent?.getStringExtra("route") else null
        loadHudFonts()
        com.bmscompanion.app.ui.theme.TextSize.load()
        // the text size is in the activity's density (attachBaseContext): made again when another is chosen
        com.bmscompanion.app.ui.theme.TextSize.onChosen = { runOnUiThread { recreate() } }
        setContent {
            // the layouts go by the width in dp, which Android gives at the device's own density
            val c = androidx.compose.ui.platform.LocalConfiguration.current
            val f = densityFactor
            val scaled = androidx.compose.runtime.remember(c, f) {
                if (f == 1f) c else android.content.res.Configuration(c).apply {
                    screenWidthDp = (c.screenWidthDp / f).toInt()
                    screenHeightDp = (c.screenHeightDp / f).toInt()
                    smallestScreenWidthDp = (c.smallestScreenWidthDp / f).toInt()
                }
            }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalConfiguration provides scaled) {
                BmsTheme { AppRoot(start) }
            }
        }
    }

    /** The screen's faces from the app's assets (`fonts/`, Barlow, SIL Open Font Licence); a face that fails stays the platform's. */
    private fun loadHudFonts() {
        fun family(vararg faces: Pair<String, androidx.compose.ui.text.font.FontWeight>) = runCatching {
            androidx.compose.ui.text.font.FontFamily(faces.map { (file, w) -> androidx.compose.ui.text.font.Font("fonts/$file.ttf", assets, w) })
        }.getOrNull()
        val w = androidx.compose.ui.text.font.FontWeight
        com.bmscompanion.app.ui.theme.HudFonts.text = family("Barlow-Regular" to w.Normal, "Barlow-Medium" to w.Medium, "Barlow-SemiBold" to w.SemiBold)
        com.bmscompanion.app.ui.theme.HudFonts.title = family("BarlowSemiCondensed-SemiBold" to w.SemiBold)
        com.bmscompanion.app.ui.theme.HudFonts.legend = family("BarlowCondensed-Medium" to w.Medium, "BarlowCondensed-SemiBold" to w.SemiBold)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goFullscreen() // re-hide after dialogs, keyboard or a transient swipe
    }

    /** Immersive fullscreen: status + navigation bars hidden, swipe from an edge shows them briefly. */
    private fun goFullscreen() {
        val c = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
    }
}
