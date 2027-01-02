package com.bmscompanion.web

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.window.ComposeViewport
import com.bmscompanion.app.AppVersion
import com.bmscompanion.app.data.ImageAction
import com.bmscompanion.app.data.Platform
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.ui.AppRoot
import com.bmscompanion.app.ui.theme.BmsTheme
import kotlinx.browser.document
import kotlinx.browser.window

/** Which version last ran in this browser; a change means everything it kept is from an older app. */
private const val VERSION_KEY = "app_version"

/**
 * BMS Companion in a browser (iPhone, iPad, any phone, tablet or computer). The whole app runs on the device;
 * the PC program that serves this page provides the bundled data (/assets) and the mission API (/api).
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // A browser that has run an older version may still be holding that version's files: they are thrown away the
    // first time a new version runs here. The settings are not — a pilot's Dashboard layouts, map look and the PC
    // they connect to survive an update, the same way they do on the PC and on Android.
    val seen = storageGet(VERSION_KEY)
    if (seen != AppVersion.NAME) {
        clearBrowserCaches()
        storageSet(VERSION_KEY, AppVersion.NAME)
    }
    Repo.init()
    Platform.imageActions = listOf(
        ImageAction("Download to this device", "download") { name, _ ->
            downloadUrl(MissionLink.mediaFileUrl(name), name)
            "Downloading $name"
        },
        ImageAction("Share", "share") { name, _ ->
            if (!canShareFiles()) "Sharing is not supported by this browser: use Download"
            else shareUrl(MissionLink.mediaFileUrl(name), name).ifEmpty { null }
        },
    )
    Platform.openUrl = { openInNewTab(it) }
    // The browser cannot install anything, but it can still say a newer version is out and show its notes:
    // Platform.installer stays null, which is what turns the About card into a link to the release.
    Platform.fetchText = { url -> httpText(url) }
    Platform.nowMillis = { nowMillis().toLong() }
    // the Planner's Upd Kneeboard draws each page here and sends it to the PC as PNG, encoded through Skia
    Platform.encodePng = { img ->
        runCatching {
            val skia = org.jetbrains.skia.Image.makeFromBitmap(img.asSkiaBitmap())
            try { skia.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)?.bytes } finally { skia.close() }
        }.getOrNull()
    }
    // WDP's pictures are JPEG files (Save Map, the airport schedule), and a plan picture is opened from one
    Platform.encodeJpeg = { img, quality ->
        runCatching {
            val skia = org.jetbrains.skia.Image.makeFromBitmap(img.asSkiaBitmap())
            try { skia.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, quality.coerceIn(0, 100))?.bytes } finally { skia.close() }
        }.getOrNull()
    }
    Platform.decodeImage = { bytes ->
        runCatching { org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
    }
    // the Hangar's 3-D view: its triangles in one Skia call
    Platform.drawMesh = SkiaMesh::draw
    Platform.releaseMesh = SkiaMesh::release
    com.bmscompanion.app.data.MemoryCare.onTrim("labels") { com.bmscompanion.app.ui.components.TextSprites.clear() }
    Platform.imageFromArgb = SkiaMesh::imageFromArgb
    // a phone or a tablet: its main pointer is a finger (a laptop with a touch screen has a fine one, a mouse or a pad)
    Platform.touchFirst = touchFirst()
    // the airfield page's divert figures copy on a tap; Compose's own clipboard does not reach the browser's
    Platform.copyText = { copyToClipboard(it) }
    // Compose for Web hands the maps a wheel event's raw deltaY: about 100 a notch in pixels (Chrome, Edge, Safari),
    // 3 in lines (Firefox). The unit is read off each event's deltaMode, so a notch zooms the same in every browser.
    watchWheelMode()
    // two fingers on a map: Compose for Web passes on only the fingers that changed, and drops the rest (fixTouchLists)
    fixTouchLists()
    com.bmscompanion.app.ui.components.ZoomMath.wheelUnit = {
        when (wheelMode()) { 1 -> 3f; 2 -> 1f; else -> 100f }
    }
    // ?route=mission opens a page directly (bookmarks, home-screen shortcuts)
    val query = window.location.search.removePrefix("?").split('&')
    val startRoute = query.firstOrNull { it.startsWith("route=") }?.substringAfter('=')?.let(::decodeUriComponent)
    // The board layout (for a VR kneeboard program such as OpenKneeboard) can be asked for three ways, because a
    // program that is handed a URL may keep only part of it: the address /kneeboard, ?kneeboard=1, or #kneeboard.
    // A path survives everything, which is why it is the one the setup guides give out.
    // The address decides, every time the page loads: the ordinary address is the ordinary site even on a browser
    // that opened the board earlier, and the board's address is the board even if nothing was remembered.
    // /kneeboard/3 is board three; /kneeboard on its own is the board with the menu on it
    val slot = Regex("/kneeboard/(\\d{1,2})$").find(window.location.pathname.trimEnd('/'))?.groupValues?.get(1)?.toIntOrNull()
    com.bmscompanion.app.ui.Kneeboard.useSlot(slot)
    val asked = slot != null ||
        window.location.pathname.trimEnd('/').endsWith("/kneeboard") ||
        window.location.hash.removePrefix("#") == "kneeboard" ||
        query.firstOrNull { it.startsWith("kneeboard=") }?.substringAfter('=')?.let { it != "0" } == true
    com.bmscompanion.app.ui.Kneeboard.set(asked)
    if (asked) {
        // a VR board is no device the pilot works on: it neither gives nor takes the Mission section (MissionSync)
        com.bmscompanion.app.data.mission.MissionSync.enabled = false
        // only a VR board can be reshaped, and only the page can ask: the ☰ menu's shape list appears because of this
        com.bmscompanion.app.ui.Kneeboard.askShape = { w, h -> askBoardPixelSize(w, h) }
        com.bmscompanion.app.ui.Kneeboard.applyShape()
        // and the sections as pages, so the board can be flipped through without a pointer
        com.bmscompanion.app.ui.Kneeboard.publishPages = { slot, want, w, h -> okbPublishPages(slot, want, w, h) }
        com.bmscompanion.app.ui.Kneeboard.takePage = { okbTakePage() }
        com.bmscompanion.app.ui.Kneeboard.setDraw = { on -> okbSetDraw(on) }
        com.bmscompanion.app.ui.Kneeboard.canDraw = { okbCanDraw() }
        com.bmscompanion.app.ui.Kneeboard.setTitle = { t -> setDocumentTitle(t) }
        com.bmscompanion.app.ui.Kneeboard.lastError = { okbLastError() }
        com.bmscompanion.app.ui.Kneeboard.roundCorners = { px -> setBoardCorner(px) }
    } else setDocumentTitle("BMS Companion ${AppVersion.NAME}") // a board's tab is named by the server instead
    // dark, light or as the browser's system is set (Setup's Appearance); index.html has already painted the page so
    com.bmscompanion.app.ui.theme.AppLook.systemChanged(systemPrefersLight())
    if (!asked) com.bmscompanion.app.ui.theme.AppLook.onApplied = { light -> setPageLook(if (com.bmscompanion.app.ui.theme.HudSkin.olive) "olive" else if (!light) "" else if (com.bmscompanion.app.ui.theme.HudSkin.sand) "sand" else "light") } // a kneeboard keeps its page
    com.bmscompanion.app.ui.theme.AppLook.load()
    if (!asked) com.bmscompanion.app.ui.theme.TextSize.load() // a board has its own Print size
    // the Planner's type hinted onto whole pixels, as GDI sets WDP's (WdpType)
    com.bmscompanion.app.ui.screens.wdp.WdpType.platform = crispType()
    ComposeViewport(document.body!!) {
        // The browser has no system fonts to fall back on: the one font Compose for Web draws with lacks the arrows,
        // triangles, squares and ticks the app writes (◀ ▶ ◂ ▸ ▾ ■ ▲ ▼ ✓ ✕ ☰ ⋮ …), which came out as empty boxes.
        // A font holding them is preloaded before the app is shown, and Skia then takes any glyph the first font
        // lacks from it. A font that does not arrive within a few seconds only leaves those boxes, never a blank page.
        val fonts = LocalFontFamilyResolver.current
        var ready by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            withTimeoutOrNull(4_000) { loadFallbackFont(fonts) }
            // the screen's faces (Barlow): a family that does not arrive in time stays the default face
            withTimeoutOrNull(6_000) { loadHudFonts(fonts) }
            ready = true
            hideSplash()
        }
        // the tab shown again or the window focused: the Mission section takes where the pilot was on another device
        // (MissionSync, 1.4.2)
        LaunchedEffect(Unit) {
            if (!hookTabShown()) return@LaunchedEffect
            var seen = tabShownCount()
            while (true) {
                kotlinx.coroutines.delay(300)
                // nobody sees a tab in the background (never a board's page: OpenKneeboard draws it off screen)
                if (!asked) {
                    val seenNow = !tabHidden()
                    if (seenNow != com.bmscompanion.app.data.AppVisible.on) com.bmscompanion.app.data.AppVisible.set(seenNow)
                }
                val n = tabShownCount()
                if (n != seen) { seen = n; com.bmscompanion.app.data.mission.MissionSync.activated() }
            }
        }
        // Follow system: the browser's own choice, looked at now and then while that is the setting
        val lookMode = com.bmscompanion.app.ui.theme.AppLook.mode
        LaunchedEffect(lookMode) {
            while (lookMode == com.bmscompanion.app.ui.theme.LookMode.SYSTEM) {
                com.bmscompanion.app.ui.theme.AppLook.systemChanged(systemPrefersLight())
                kotlinx.coroutines.delay(2_000)
            }
        }
        if (ready) {
            // the text size (Setup › Display) is the density the whole page is drawn at, as in the PC's window
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density * com.bmscompanion.app.ui.theme.TextSize.factor, density.fontScale)) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalConfiguration provides Configuration(maxWidth.value.toInt(), maxHeight.value.toInt())) {
                        BmsTheme { AppRoot(startRoute) }
                    }
                }
            }
        }
    }
}

/**
 * The symbols font (`/fonts/SymbolsFallback.ttf`, a subset of DejaVu Sans: arrows, maths, geometric shapes, block
 * elements, miscellaneous symbols and dingbats), preloaded so that Skia falls back on it for any glyph the default
 * font does not have. Nothing throws: without it the app still runs, with those glyphs as boxes.
 */
/**
 * Whether this browser's main pointer is a finger: `(pointer: coarse)` (a phone, a tablet), or a touch screen with no
 * fine pointer at all. A laptop with a touch screen and a mouse or a pad answers false; a finger there is noticed as
 * it lands (`WdpTouch`).
 */
@JsFun(
    """() => {
    try {
        const m = (q) => !!(window.matchMedia && window.matchMedia(q).matches);
        return m('(pointer: coarse)') || ((navigator.maxTouchPoints || 0) > 0 && !m('(any-pointer: fine)'));
    } catch (e) { return false; }
}""",
)
private external fun touchFirst(): Boolean

/**
 * A line of text onto the clipboard: `navigator.clipboard` where the page may use it (https, localhost), else a hidden
 * text area and the copy command, which a plain http address on the LAN still allows inside a tap. Nothing throws.
 */
@JsFun(
    """(t) => {
    const legacy = () => {
        try {
            const a = document.createElement('textarea');
            a.value = t; a.setAttribute('readonly', ''); a.style.position = 'fixed'; a.style.opacity = '0';
            document.body.appendChild(a); a.select(); document.execCommand('copy'); a.remove();
        } catch (e) { }
    };
    try {
        if (navigator.clipboard && window.isSecureContext) navigator.clipboard.writeText(t).catch(legacy);
        else legacy();
    } catch (e) { legacy(); }
}""",
)
private external fun copyToClipboard(text: String)

/**
 * Notes each wheel event's `deltaMode` before the page's own listener reads its delta (capture phase on the window):
 * 0 pixels, 1 lines, 2 pages. Reading the mode first also keeps Firefox in its line mode for that event, so the delta
 * Compose passes on and the unit [wheelMode] answers always agree.
 */
@JsFun(
    """() => {
    try {
        if (window.__bmscWheelWatch) return;
        window.__bmscWheelWatch = true;
        window.__bmscWheelMode = 0;
        window.addEventListener('wheel', (e) => { try { window.__bmscWheelMode = e.deltaMode | 0; } catch (x) {} }, { capture: true, passive: true });
    } catch (e) {}
}""",
)
private external fun watchWheelMode()

@JsFun("() => { try { return (window.__bmscWheelMode | 0); } catch (e) { return 0; } }")
private external fun wheelMode(): Int

/**
 * Two fingers on a map (a pinch, a two-finger pan, the taxi chart's twist). Compose for Web 1.7 turns each touch event
 * into a pointer event of its `changedTouches` alone, and the scene then takes every finger missing from that list as
 * lifted (`SyntheticEventSender.sendMissingReleases`): the second finger's touchstart released the first, and a
 * touchmove in which one finger held still released it — so no gesture ever saw two fingers down at once, and a pinch
 * was at best a pan. Here, in the capture phase before Compose's own listener on its canvas, a touchstart or touchmove
 * is handed over with `changedTouches` = every finger on the screen (`touches`). A touchend that leaves fingers down
 * releases them all (`changedTouches` = the lifted and the remaining), and the next move of one still down presses it
 * again, so it carries on as a fresh one-finger drag. Not "a touchmove of those that remain": that left the lifted
 * finger to a synthetic release, after which a browser that reuses touch identifiers (Chrome numbers fingers 0, 1, …
 * every time) had that finger ignored in every later pinch — checked headless in Edge, the second pinch only panned.
 * The last finger's touchend and a touchcancel go through as they are. Safari's own page pinch (it ignores
 * `user-scalable=no`) is refused through its gesture events. `window.__bmscNoTouchFix` (set before the page starts)
 * leaves it all out, for a before/after check.
 */
@JsFun(
    """() => {
    try {
        if (window.__bmscTouchFix || window.__bmscNoTouchFix) return;
        window.__bmscTouchFix = true;
        const own = (e, k, v) => Object.defineProperty(e, k, { value: v, configurable: true });
        // a list Compose reads as a TouchList (length, [i], item(i))
        const list = (a) => { const o = Array.from(a); o.item = (i) => o[i] || null; return o; };
        const fix = (e) => {
            try {
                const t = e.target;
                if (!t || t.tagName !== 'CANVAS' || !e.touches) return;
                if (e.type === 'touchstart' || e.type === 'touchmove') own(e, 'changedTouches', e.touches);
                else if (e.type === 'touchend' && e.touches.length > 0) own(e, 'changedTouches', list([...e.changedTouches, ...e.touches]));
            } catch (x) {}
        };
        for (const k of ['touchstart', 'touchmove', 'touchend']) window.addEventListener(k, fix, { capture: true, passive: true });
        const no = (e) => { try { e.preventDefault(); } catch (x) {} };
        for (const k of ['gesturestart', 'gesturechange', 'gestureend']) document.addEventListener(k, no, { passive: false });
    } catch (e) {}
}""",
)
private external fun fixTouchLists()

/**
 * The screen's faces (Barlow, SIL Open Font Licence), served by the PC from the app's assets (`/assets/fonts/`) and
 * set into `HudFonts` before the app is shown. A family whose files do not all arrive is left null (the default face).
 */
private suspend fun loadHudFonts(fonts: FontFamily.Resolver) {
    suspend fun family(vararg faces: Pair<String, androidx.compose.ui.text.font.FontWeight>): FontFamily? {
        val list = faces.map { (file, w) ->
            val bytes = runCatching { httpBytes("/assets/fonts/$file.ttf") }.getOrNull()
            if (bytes == null || bytes.size < 1024) return null
            Font("Hud-$file", bytes, w)
        }
        val f = FontFamily(list)
        return runCatching { fonts.preload(f); f }.getOrNull()
    }
    val w = androidx.compose.ui.text.font.FontWeight
    val theme = com.bmscompanion.app.ui.theme.HudFonts
    theme.text = family("Barlow-Regular" to w.Normal, "Barlow-Medium" to w.Medium, "Barlow-SemiBold" to w.SemiBold)
    theme.title = family("BarlowSemiCondensed-SemiBold" to w.SemiBold)
    theme.legend = family("BarlowCondensed-Medium" to w.Medium, "BarlowCondensed-SemiBold" to w.SemiBold)
}

private suspend fun loadFallbackFont(fonts: FontFamily.Resolver) {
    val bytes = runCatching { httpBytes("/fonts/SymbolsFallback.ttf") }.getOrNull() ?: return
    if (bytes.size < 1024) return
    runCatching { fonts.preload(FontFamily(Font("BMSC Symbols", bytes))) }
}

