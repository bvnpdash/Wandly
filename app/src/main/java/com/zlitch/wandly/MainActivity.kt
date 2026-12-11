package com.zlitch.wandly

import android.Manifest
import android.app.AlertDialog
import android.app.DownloadManager
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.graphics.Color
import androidx.webkit.*
import org.json.JSONTokener
import android.content.Intent
import android.graphics.Bitmap
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.net.http.SslError
import android.provider.MediaStore
import androidx.compose.ui.text.style.TextAlign
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.webkit.*
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.focus.onFocusChanged
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon as SysIcon
import android.widget.ImageView
import android.widget.LinearLayout
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray

class Tab(val web: WebView, val private: Boolean) {
  var url by mutableStateOf(""); var title by mutableStateOf("New page")
  var home by mutableStateOf(true); var progress by mutableStateOf(100)
  var group by mutableStateOf(""); var back by mutableStateOf(false); var fwd by mutableStateOf(false); var err by mutableStateOf("")
}
data class Page(val url: String, val title: String, val folder: String = "")

class MainActivity : ComponentActivity() {
  private val tabs = mutableStateListOf<Tab>()
  private var current by mutableStateOf(0)
  private var panel by mutableStateOf("")
  private val marks = mutableStateListOf<Page>()
  private val history = mutableStateListOf<Page>()
  private val prefs by lazy { getSharedPreferences("wandly", MODE_PRIVATE) }
  private var upload: ValueCallback<Array<Uri>>? = null
  private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
    upload?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(it.resultCode, it.data)); upload = null
  }
  private val tab get() = tabs[current]
  private val cfg = mutableStateMapOf<String, Int>()
  private val closed = mutableListOf<String>()
  private var article by mutableStateOf("")
  private var feel by mutableStateOf("idle")
  private var full: View? = null
  private var fullCb: WebChromeClient.CustomViewCallback? = null
  private var pending: ((Map<String, Boolean>) -> Unit)? = null
  private val perms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { pending?.invoke(it); pending = null }
  private val engines = listOf("DuckDuckGo" to "https://duckduckgo.com/?q=", "Google" to "https://www.google.com/search?q=", "Bing" to "https://www.bing.com/search?q=")
  private val furs = listOf("Orange" to 0xFFFFB878, "Cream" to 0xFFFFE6C7, "Strawberry" to 0xFFFFC1CF, "Lavender" to 0xFFD3C2F5, "Mint" to 0xFFBEE8D3)
  private val walls = listOf("Paper" to 0x00000000L, "Rose" to 0x33FF8FABL, "Sage" to 0x33A4B49AL, "Butter" to 0x44E9D58DL, "Sky" to 0x338EC5FFL)
  private fun share(text: String) = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share"))
  private val glyphs = listOf("+ New tab" to "plus", "+ New private" to "lockbox", "Reopen" to "undo", "Bookmarks" to "mark", "History" to "clock",
    "Downloads" to "down", "Downloader" to "down", "Settings" to "gear", "Paste" to "paste", "Find" to "find", "Reader" to "book", "Copy" to "copy",
    "Screenshot" to "camera", "Full-page" to "camera", "QR" to "qr", "Translate" to "globe", "Share" to "share", "Add to home" to "home",
    "Use " to "screen", "Clear" to "trash", "Search" to "find", "Cat " to "paw", "Theme" to "gear", "Home wallpaper" to "home", "Recent" to "clock",
    "Third-party" to "lockbox", "JavaScript" to "gear", "Navigation" to "menu", "Toolbar" to "menu", "Text size" to "book", "Next" to "forward", "Enter" to "forward", "Skip" to "forward", "Try again" to "reload")
  private fun glyph(text: String) = glyphs.firstOrNull { text.startsWith(it.first) }?.second ?: if (panel == "downloads") "down" else if (panel == "tabs") "tabs" else "globe"
  private val tools = listOf("back", "forward", "home", "tabs", "menu", "reload", "share", "plus", "mark")
  private val toolNames = listOf("Back", "Forward", "Home", "Tabs", "Menu", "Reload", "Share", "New tab", "Bookmarks")
  private var bar by mutableStateOf(listOf("back", "forward", "home", "tabs", "menu"))
  private fun saveBar(v: List<String>) { bar = v; prefs.edit().putString("bar", v.joinToString(",")).apply() }
  private fun opt(k: String) = cfg[k] ?: 0
  private fun set(k: String, v: Int) { cfg[k] = v; prefs.edit().putInt(k, v).apply() }

  private fun ask(origin: String, what: String, names: Array<String>, done: (Map<String, Boolean>) -> Unit) {
    AlertDialog.Builder(this).setMessage("Let $origin use your $what?").setCancelable(false)
      .setPositiveButton("Allow") { _, _ -> pending?.invoke(emptyMap()); pending = done; perms.launch(names) }
      .setNegativeButton("Block") { _, _ -> done(emptyMap()) }.show()
  }
  private fun hideFull() { full?.let { (window.decorView as ViewGroup).removeView(it) }; full = null }
  private fun find() {
    val web = tab.web; val box = EditText(this)
    val d = AlertDialog.Builder(this).setTitle("Find in page").setView(box).setPositiveButton("Next", null)
      .setNegativeButton("Done") { _, _ -> web.clearMatches() }.setOnCancelListener { web.clearMatches() }.show()
    var last = ""
    d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { val q = box.text.toString(); if (q != last) { last = q; web.findAllAsync(q) } else web.findNext(true) }
    panel = ""
  }
  private fun read() = tab.web.evaluateJavascript("(document.querySelector('article')||document.querySelector('main')||document.body).innerText") {
    article = JSONTokener(it).nextValue() as? String ?: ""; panel = "reader"
  }

  private fun load(key: String) = prefs.getString(key, "")!!.lines().filter { '\t' in it }.map { val a = it.split('\t'); Page(a[0], a[1], a.getOrElse(2) { "" }) }
  private fun save() = prefs.edit()
    .putString("marks", marks.joinToString("\n") { "${it.url}\t${clean(it.title)}\t${clean(it.folder)}" })
    .putString("history", history.joinToString("\n") { "${it.url}\t${clean(it.title)}" }).apply()
  private fun clean(s: String) = s.replace(Regex("[\\t\\r\\n]"), " ").trim()

  private fun edit(x: Page) {
    val name = EditText(this).apply { setText(x.title); hint = "Name"; setSingleLine() }
    val folder = EditText(this).apply { setText(x.folder); hint = "Folder (optional)"; setSingleLine() }
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 16, 48, 0); addView(name); addView(folder) }
    AlertDialog.Builder(this).setTitle("Edit bookmark").setView(box).setNegativeButton("Cancel", null).setNeutralButton("Move up") { _, _ -> moveUp(x) }
      .setPositiveButton("Save") { _, _ ->
        val i = marks.indexOf(x)
        if (i >= 0) { marks[i] = x.copy(title = clean(name.text.toString()).ifEmpty { x.url }, folder = clean(folder.text.toString())); save() }
      }.show()
  }
  private fun groupDialog(t: Tab) {
    val box = EditText(this).apply { setText(t.group); hint = "Group name (empty to remove)"; setSingleLine() }
    AlertDialog.Builder(this).setTitle("Tab group").setView(box).setNegativeButton("Cancel", null)
      .setPositiveButton("Save") { _, _ -> t.group = clean(box.text.toString()) }.show()
  }
  private fun moveUp(x: Page) {
    val i = marks.indexOf(x); if (i < 0) return
    val j = (i - 1 downTo 0).firstOrNull { marks[it].folder == x.folder } ?: return
    marks[i] = marks[j]; marks[j] = x; save()
  }
  private data class Dl(val id: Long, val name: String, val status: Int, val done: Long, val total: Long)
  private fun downloads(): List<Dl> {
    val out = mutableListOf<Dl>()
    getSystemService(DownloadManager::class.java).query(DownloadManager.Query())?.use { c ->
      fun col(n: String) = c.getColumnIndexOrThrow(n)
      while (c.moveToNext()) out.add(Dl(c.getLong(col(DownloadManager.COLUMN_ID)), c.getString(col(DownloadManager.COLUMN_TITLE)) ?: "File",
        c.getInt(col(DownloadManager.COLUMN_STATUS)), c.getLong(col(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)), c.getLong(col(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))))
    }
    return out.sortedByDescending { it.id }
  }
  private fun fileAction(d: Dl, share: Boolean) {
    val dm = getSystemService(DownloadManager::class.java)
    val uri = dm.getUriForDownloadedFile(d.id) ?: run { toast("File isn’t ready or was removed"); return }
    val type = dm.getMimeTypeForDownloadedFile(d.id) ?: "*/*"
    val i = if (share) Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri) else Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try { startActivity(if (share) Intent.createChooser(i, "Share") else i) } catch (e: Exception) { toast("No app can open this file") }
  }
  private fun deleteDialog(d: Dl) {
    AlertDialog.Builder(this).setMessage("Remove ${d.name}? The file is deleted too.").setNegativeButton("Keep", null)
      .setPositiveButton("Delete") { _, _ -> getSystemService(DownloadManager::class.java).remove(d.id) }.show()
  }

  private fun qr(url: String) {
    try {
      val m = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 640, 640)
      val px = IntArray(640 * 640) { if (m[it % 640, it / 640]) -16777216 else -1 }
      val img = ImageView(this).apply { setImageBitmap(Bitmap.createBitmap(px, 640, 640, Bitmap.Config.ARGB_8888)); adjustViewBounds = true; contentDescription = "QR code for this page" }
      AlertDialog.Builder(this).setTitle("Scan to open").setView(img).setPositiveButton("Done", null).show()
    } catch (e: Exception) { toast("This link is too long for a QR code") }
  }
  private fun pin(url: String, title: String) {
    val sm = getSystemService(ShortcutManager::class.java)
    if (!sm.isRequestPinShortcutSupported) { toast("Your home screen doesn’t support shortcuts"); return }
    sm.requestPinShortcut(ShortcutInfo.Builder(this, url).setShortLabel(title.ifBlank { url }.take(24))
      .setIcon(SysIcon.createWithResource(this, R.drawable.icon))
      .setIntent(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse(url))).build(), null)
  }
  private fun suggest(q: String): List<String> = try {
    val c = java.net.URL("https://duckduckgo.com/ac/?type=list&q=" + Uri.encode(q)).openConnection()
    c.connectTimeout = 2000; c.readTimeout = 2000
    val a = JSONArray(c.getInputStream().bufferedReader().use { it.readText() }).getJSONArray(1)
    List(minOf(a.length(), 4)) { a.getString(it) }
  } catch (e: Exception) { emptyList() }

  private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
  private fun cheer(m: String) { feel = m; window.decorView.postDelayed({ feel = "idle" }, 3500) }
  private fun applyPrivacy(w: WebView) {
    w.settings.javaScriptEnabled = opt("nojs") == 0; w.settings.safeBrowsingEnabled = true
    CookieManager.getInstance().setAcceptThirdPartyCookies(w, opt("allow3p") == 1)
  }
  private fun shot(whole: Boolean = false) {
    val w = tab.web; if (w.width == 0 || w.height == 0) { toast("Couldn’t take a screenshot"); return }
    @Suppress("DEPRECATION") val tall = if (whole) (w.contentHeight * w.scale).toInt().coerceIn(w.height, 12000) else w.height
    val bmp = try { Bitmap.createBitmap(w.width, tall, Bitmap.Config.RGB_565) } catch (e: OutOfMemoryError) { toast("This page is too big to capture"); return }
    val canvas = android.graphics.Canvas(bmp); if (!whole) canvas.translate(-w.scrollX.toFloat(), -w.scrollY.toFloat()); w.draw(canvas)
    val v = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, "wandly-${System.currentTimeMillis()}.png"); put(MediaStore.Images.Media.MIME_TYPE, "image/png"); put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Wandly") }
    val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)
    if (uri == null) toast("Couldn’t save the screenshot") else { contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }; toast("Saved to Pictures/Wandly"); cheer("happy") }
  }

  private fun open(input: String) {
    val q = input.trim(); if (q.isEmpty()) return
    val url = when {
      q.startsWith("http://") || q.startsWith("https://") -> q
      '.' in q && ' ' !in q -> "https://$q"
      else -> engines[opt("engine")].second + Uri.encode(q)
    }
    tab.home = false; tab.err = ""; tab.url = url; tab.web.loadUrl(url); panel = ""
  }

  private fun newTab(private: Boolean = false) {
    if (private && !WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) { toast("Update Android System WebView to use private tabs"); return }
    val web = WebView(this); if (private) WebViewCompat.setProfile(web, "private")
    val t = Tab(web, private); web.settings.textZoom = 100 + 25 * opt("zoom")
    web.settings.apply {
      javaScriptEnabled = true; domStorageEnabled = true; useWideViewPort = true; loadWithOverviewMode = true
      builtInZoomControls = true; displayZoomControls = false; allowFileAccess = false
    }; applyPrivacy(web)
    web.webViewClient = object : WebViewClient() {
      override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) { if (r.isForMainFrame) t.err = "I couldn’t reach this page. Is your connection okay?" }
      override fun onReceivedSslError(v: WebView, h: SslErrorHandler, e: SslError) { h.cancel(); t.err = "This site’s security certificate isn’t trusted, so I stopped." }
      override fun onPageStarted(v: WebView, url: String, f: Bitmap?) { t.url = url; t.err = "" }
      override fun doUpdateVisitedHistory(v: WebView, url: String, reload: Boolean) { t.url = url; t.back = v.canGoBack(); t.fwd = v.canGoForward() }
      override fun onPageFinished(v: WebView, url: String) {
        if (t.private) return
        history.removeAll { it.url == url }; history.add(0, Page(url, v.title ?: url))
        if (history.size > 300) history.removeAt(history.lastIndex); save()
      }
      override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
        if (r.url.scheme in listOf("http", "https")) return false
        if (r.hasGesture()) try {
          startActivity(Intent.parseUri(r.url.toString(), Intent.URI_INTENT_SCHEME).apply { addCategory(Intent.CATEGORY_BROWSABLE); component = null; selector = null })
        } catch (e: Exception) { toast("No app can open this link") }
        return true
      }
    }
    web.webChromeClient = object : WebChromeClient() {
      override fun onShowCustomView(v: View, cb: CustomViewCallback) { hideFull(); full = v; fullCb = cb; v.setBackgroundColor(-16777216); (window.decorView as ViewGroup).addView(v, ViewGroup.LayoutParams(-1, -1)) }
      override fun onHideCustomView() = hideFull()
      override fun onGeolocationPermissionsShowPrompt(origin: String, cb: GeolocationPermissions.Callback) =
        ask(origin, "location", arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) { r -> cb.invoke(origin, r.values.any { it }, false) }
      override fun onPermissionRequest(r: PermissionRequest) {
        val map = mapOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE to Manifest.permission.CAMERA, PermissionRequest.RESOURCE_AUDIO_CAPTURE to Manifest.permission.RECORD_AUDIO)
        val want = r.resources.filter { it in map }
        if (want.isEmpty()) r.deny() else ask(r.origin.toString(), "camera or microphone", want.map { map.getValue(it) }.toTypedArray()) { res ->
          val ok = want.filter { res[map[it]] == true }; if (ok.isEmpty()) r.deny() else r.grant(ok.toTypedArray()) }
      }
      override fun onProgressChanged(v: WebView, p: Int) { t.progress = p }
      override fun onReceivedTitle(v: WebView, s: String) { t.title = s }
      override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
        upload?.onReceiveValue(null); upload = cb; picker.launch(p.createIntent()); return true
      }
    }
    web.setDownloadListener { url, agent, disposition, mime, _ ->
      if (!url.startsWith("http")) toast("This download type isn’t supported yet") else if (opt("grab") == 1) {
        val jar = if (t.private) WebViewCompat.getProfile(web).cookieManager else CookieManager.getInstance()
        val g = Grab(this, url, URLUtil.guessFileName(url, disposition, mime), agent, jar.getCookie(url) ?: "")
        Grab.all.add(0, g); g.start(); toast("Downloading ${g.name}"); cheer("package")
      } else {
        val name = URLUtil.guessFileName(url, disposition, mime)
        getSystemService(DownloadManager::class.java).enqueue(DownloadManager.Request(Uri.parse(url))
          .addRequestHeader("User-Agent", agent).addRequestHeader("Cookie", (if (t.private) WebViewCompat.getProfile(web).cookieManager else CookieManager.getInstance()).getCookie(url) ?: "")
          .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
          .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name))
        toast("Downloading $name"); cheer("package")
      }
    }
    tabs.add(t); current = tabs.lastIndex; panel = ""
  }

  private fun closeTab(i: Int) {
    val t = tabs.removeAt(i); (t.web.parent as? FrameLayout)?.removeView(t.web)
    if (!t.private && !t.home) closed.add(t.url)
    if (t.private && tabs.none { it.private }) WebViewCompat.getProfile(t.web).let { it.cookieManager.removeAllCookies(null); it.webStorage.deleteAllData(); it.geolocationPermissions.clearAll(); t.web.clearCache(true) }
    t.web.destroy()
    if (tabs.isEmpty()) newTab() else if (i < current || current > tabs.lastIndex) current--
  }

  override fun onStop() { super.onStop(); prefs.edit().putString("open", tabs.filter { !it.private && !it.home }.joinToString("\n") { "${it.url}\t${clean(it.group)}" }).apply() }

  override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); intent.dataString?.let { newTab(); open(it) } }

  override fun onCreate(state: Bundle?) {
    super.onCreate(state)
    WebView.enableSlowWholeDocumentDraw()
    listOf("engine", "fur", "theme", "still", "nocat", "zoom", "seen", "nojs", "allow3p", "suggest", "wall", "navtop", "norecent", "grab", "gap").forEach { cfg[it] = prefs.getInt(it, 0) }
    prefs.getString("bar", null)?.let { v -> bar = v.split(",").filter { it in tools }.let { if ("menu" in it) it else it + "menu" } }
    if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) ProfileStore.getInstance().deleteProfile("private")
    marks.addAll(load("marks")); history.addAll(load("history")); prefs.getString("open", "")!!.lines().filter { it.isNotBlank() }.takeLast(6).forEach { val a = it.split('\t'); newTab(); open(a[0]); tab.group = a.getOrElse(1) { "" } }
    if (tabs.isEmpty()) newTab(); intent.dataString?.let { newTab(); open(it) }
    setContent {
      val dark = tab.private || opt("theme") == 2 || (opt("theme") == 0 && isSystemInDarkTheme())
      CompositionLocalProvider(LocalPal provides if (dark) Dark else Light) { if (opt("seen") == 0) Welcome() else Browser() }
    }
  }

  @Composable private fun Welcome() {
    var page by remember { mutableStateOf(0) }
    val lines = listOf("Hi! I’m your Wandly cat.", "A browser drawn like a sketchbook.", "Private tabs keep history off this phone.")
    Column(Modifier.fillMaxSize().background(LocalPal.current.paper).safeDrawingPadding().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
      Cat(true, Color(furs[opt("fur")].second), listOf("happy", "search", "private")[page]); Ink(lines[page], 20); Spacer(Modifier.height(24.dp))
      Row1(if (page < 2) "Next" else "Enter Wandly", { if (page < 2) page++ else set("seen", 1) })
      Row1("Skip", { set("seen", 1) })
    }
  }

  @OptIn(ExperimentalFoundationApi::class)
  @Composable private fun Row1(text: String, onClick: () -> Unit, onRemove: (() -> Unit)? = null, onHold: (() -> Unit)? = null) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).sketch(p.ink, p.card).combinedClickable(onClick = onClick, onLongClick = onHold).heightIn(min = 52.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
      Doodle(glyph(text), LocalPal.current.ink, Modifier.padding(end = 12.dp).size(24.dp)); Ink(text, 19, Modifier.weight(1f)); if (onRemove != null) Icon("close", "Remove", onClick = onRemove)
    }
  }

  @Composable private fun Browser() {
    val p = LocalPal.current; val t = tab; val focus = LocalFocusManager.current
    var text by remember(t, t.url, t.home) { mutableStateOf(if (t.home) "" else t.url) }
    val marked = marks.any { it.url == t.url }
    var typing by remember(t) { mutableStateOf(false) }
    var remote by remember(t) { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(text, typing) {
      remote = emptyList()
      if (typing && !t.private && opt("suggest") == 1 && text.isNotBlank() && "://" !in text) { delay(250); remote = withContext(Dispatchers.IO) { suggest(text) } }
    }
    val fur = Color(furs[opt("fur")].second); val anim = opt("still") == 0 && android.animation.ValueAnimator.areAnimatorsEnabled()
    val mood = if (feel != "idle") feel else if (!t.home && t.err == "" && t.progress < 100) "read" else "idle"
    BackHandler(panel != "" || !t.home) {
      if (full != null) { fullCb?.onCustomViewHidden(); hideFull() } else if (panel != "") panel = "" else if (t.web.canGoBack()) t.web.goBack() else t.home = true
    }
    val nav: @Composable () -> Unit = {
      Row(Modifier.fillMaxWidth().padding(8.dp).sketch(p.ink, p.card).horizontalScroll(rememberScrollState()), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        bar.forEach { id ->
          when (id) {
            "back" -> Icon("back", "Back", !t.home && t.back) { panel = ""; t.web.goBack() }
            "forward" -> Icon("forward", "Forward", !t.home && t.fwd) { panel = ""; t.web.goForward() }
            "home" -> Icon("home", "Home") { t.web.stopLoading(); t.home = true; panel = "" }
            "tabs" -> Ink("Tabs ${tabs.size}", 18, Modifier.clickable { panel = if (panel == "tabs") "" else "tabs" }.padding(12.dp))
            "menu" -> Icon("menu", "Menu") { panel = if (panel == "menu") "" else "menu" }
            "reload" -> Icon("reload", "Reload", !t.home) { t.web.reload() }
            "share" -> Icon("share", "Share", !t.home) { share(t.url) }
            "plus" -> Icon("plus", "New tab") { newTab() }
            "mark" -> Icon("mark", "Bookmarks") { panel = "bookmarks" }
          }
        }
      }
    }
    Column(Modifier.fillMaxSize().background(p.paper).safeDrawingPadding()) {
      if (opt("navtop") == 1) nav()
      Row(Modifier.padding(8.dp).sketch(p.ink, p.card).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (mood != "idle" && !t.home) Cat(anim, fur, mood, 38)
        if (!t.home) { if (t.url.startsWith("https://")) Icon("lock", "Secure connection, HTTPS") { toast("Encrypted connection (HTTPS)") } else Icon("warn", "Not secure") { toast("Not secure: don’t enter passwords here") } }
        BasicTextField(text, { text = it }, Modifier.weight(1f).onFocusChanged { typing = it.isFocused }, singleLine = true,
          textStyle = TextStyle(color = p.ink, fontSize = 16.sp), cursorBrush = SolidColor(Terra),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
          keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); open(text) }),
          decorationBox = { field -> if (text.isEmpty()) Ink("Search or type an address"); field() })
        if (!t.home) {
          Icon(if (marked) "marked" else "mark", "Bookmark") { if (marked) marks.removeAll { it.url == t.url } else { marks.add(0, Page(t.url, t.title)); cheer("happy") }; save() }
          Icon(if (t.progress < 100) "close" else "reload", "Reload or stop") { if (t.progress < 100) t.web.stopLoading() else t.web.reload() }
        }
      }
      Box(Modifier.fillMaxWidth().height(3.dp)) { if (!t.home && t.progress < 100) Box(Modifier.fillMaxWidth(t.progress / 100f).fillMaxHeight().background(Terra)) }
      if (typing && text.isNotBlank() && text != t.url) {
        val local = if (t.private) emptyList() else (marks + history).filter { it.url.contains(text, true) || it.title.contains(text, true) }.map { it.url }.distinct().take(3)
        Column(Modifier.padding(horizontal = 12.dp)) { (local + remote).distinct().forEach { x -> Row1(x, { focus.clearFocus(); open(x) }) } }
      }
      Box(Modifier.weight(1f).fillMaxWidth()) {
        when {
          panel == "tabs" -> LazyColumn(Modifier.padding(12.dp)) {
            item { Row1("+ New tab", { newTab() }); Row1("+ New private tab", { newTab(true) })
              if (closed.isNotEmpty()) Row1("Reopen closed tab", { newTab(); open(closed.removeAt(closed.lastIndex)) }) }
            tabs.groupBy { it.group }.toSortedMap().forEach { (g, list) ->
              item { Ink(g.ifEmpty { "Tabs (hold one to group)" }, 20) }
              items(list) { x -> Row1((if (x === tab) "• " else "") + (if (x.private) "Private: " else "") + if (x.home) "New page" else x.title,
                { current = tabs.indexOf(x); panel = "" }, { closeTab(tabs.indexOf(x)) }, { groupDialog(x) }) }
            }
          }
          panel == "bookmarks" || panel == "history" -> {
            val list = if (panel == "history") history else marks
            LazyColumn(Modifier.padding(12.dp)) {
              item { Ink(if (list.isEmpty()) "No $panel yet. Pages you ${if (panel == "history") "visit" else "save"} appear here." else if (panel == "bookmarks") "Bookmarks (hold one to edit)" else panel.replaceFirstChar { it.uppercase() }, 20); if (list.isEmpty()) Cat(anim, fur, "sleep", 120) }
              if (panel == "history") items(list.toList()) { x -> Row1(x.title, { open(x.url) }, { list.remove(x); save() }) }
              else marks.groupBy { it.folder }.toSortedMap().forEach { (folder, group) ->
                if (folder.isNotEmpty()) item { Ink(folder, 22) }
                items(group) { x -> Row1(x.title, { open(x.url) }, { marks.remove(x); save() }, { edit(x) }) }
              }
            }
          }
          panel == "downloads" -> {
            var files by remember { mutableStateOf(emptyList<Dl>()) }
            LaunchedEffect(Unit) { while (true) { files = withContext(Dispatchers.IO) { downloads() }; delay(1000) } }
            LazyColumn(Modifier.padding(12.dp)) {
              item { Ink(if (files.isEmpty()) "No downloads yet." else "Downloads (hold to share)", 20) }
              items(Grab.all.toList()) { g ->
                Row1("${g.name} · ${g.state} ${g.done / 1024} KB", { if (g.state == "Downloading") g.pause() else g.start() }, { g.cancel(); Grab.all.remove(g) })
              }
              items(files) { d ->
                val state = when (d.status) {
                  DownloadManager.STATUS_SUCCESSFUL -> "${d.total / 1024} KB"
                  DownloadManager.STATUS_FAILED -> "Failed"
                  DownloadManager.STATUS_PAUSED -> "Waiting"
                  else -> if (d.total > 0) "${d.done * 100 / d.total}%" else "Starting"
                }
                Row1("${d.name} · $state", { fileAction(d, false) }, { deleteDialog(d) }, { fileAction(d, true) })
              }
            }
          }
          panel == "toolbar" -> LazyColumn(Modifier.padding(12.dp)) {
            item { Ink("Tap to show or hide, hold to move left", 18) }
            items(bar + tools.filter { it !in bar }) { id ->
              Row1("${toolNames[tools.indexOf(id)]}: ${if (id in bar) "shown" else "hidden"}",
                { if (id != "menu") saveBar(if (id in bar) bar - id else bar + id) }, null,
                { val i = bar.indexOf(id); if (i > 0) saveBar(bar.toMutableList().also { it[i] = it[i - 1]; it[i - 1] = id }) })
            }
          }
          panel == "reader" -> LazyColumn(Modifier.padding(20.dp)) {
            item { Ink("${article.split(Regex("\\s+")).size / 200 + 1} min read", 16)
              SelectionContainer { BasicText(article, style = TextStyle(color = p.ink, fontSize = (18 + 4 * opt("zoom")).sp, lineHeight = (30 + 6 * opt("zoom") + 8 * opt("gap")).sp)) }
              Row1("Copy text", { getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("article", article)); toast("Copied") })
              Row1("Share article link", { share(t.url) }) }
          }
          panel == "settings" -> LazyColumn(Modifier.padding(12.dp)) {
            item {
              Row1("Search suggestions: ${if (opt("suggest") == 1) "On (DuckDuckGo)" else "Off"}", { set("suggest", 1 - opt("suggest")) })
              Row1("Home wallpaper: ${walls[opt("wall")].first}", { set("wall", (opt("wall") + 1) % walls.size) })
              Row1("Navigation bar: ${if (opt("navtop") == 1) "Top" else "Bottom"}", { set("navtop", 1 - opt("navtop")) })
              Row1("Recent pages on home: ${if (opt("norecent") == 0) "Shown" else "Hidden"}", { set("norecent", 1 - opt("norecent")) })
              Row1("Downloader: ${if (opt("grab") == 1) "Wandly (tap to pause, app must stay open)" else "Android"}", { set("grab", 1 - opt("grab")) })
              Row1("Toolbar buttons", { panel = "toolbar" })
              Row1("Reader line spacing: ${listOf("Normal", "Roomy", "Airy")[opt("gap")]}", { set("gap", (opt("gap") + 1) % 3) })
              Row1("Cat colour: ${furs[opt("fur")].first}", { set("fur", (opt("fur") + 1) % furs.size) })
              Row1("Search with ${engines[opt("engine")].first}", { set("engine", (opt("engine") + 1) % 3) })
              Row1("Theme: ${listOf("System", "Light", "Dark")[opt("theme")]}", { set("theme", (opt("theme") + 1) % 3) })
              Row1("Text size: ${100 + 25 * opt("zoom")}%", { set("zoom", (opt("zoom") + 1) % 3); tabs.forEach { it.web.settings.textZoom = 100 + 25 * opt("zoom") } })
              Row1("Cat animation: ${if (opt("still") == 0) "On" else "Off"}", { set("still", 1 - opt("still")) })
              Row1("Cat on home: ${if (opt("nocat") == 0) "Shown" else "Hidden"}", { set("nocat", 1 - opt("nocat")) })
              Row1("Third-party cookies: ${if (opt("allow3p") == 0) "Blocked" else "Allowed"}", { set("allow3p", 1 - opt("allow3p")); tabs.forEach { applyPrivacy(it.web) } })
              Row1("JavaScript: ${if (opt("nojs") == 0) "On" else "Off"}", { set("nojs", 1 - opt("nojs")); tabs.forEach { applyPrivacy(it.web); it.web.reload() } })
            }
          }
          panel == "menu" -> LazyColumn(Modifier.padding(12.dp)) {
            item {
              Row1("Bookmarks", { panel = "bookmarks" }); Row1("History", { panel = "history" })
              Row1("Downloads", { panel = "downloads" })
              Row1("Settings", { panel = "settings" })
              Row1("Paste & go", { val c = getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString(); if (c.isNullOrBlank()) toast("Nothing to paste") else open(c) })
              if (!t.home) {
                Row1("Find in page", { find() }); Row1("Reader mode", { read() })
                Row1("Copy link", { getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("link", t.url)); toast("Link copied") })
                Row1("Screenshot", { panel = ""; window.decorView.postDelayed({ shot() }, 400) })
                Row1("Full-page screenshot", { panel = ""; window.decorView.postDelayed({ shot(true) }, 400) })
                Row1("QR code", { qr(t.url) })
                Row1("Add to home screen", { pin(t.url, t.title) })
                Row1("Translate to English", { open("https://translate.google.com/translate?sl=auto&tl=en&u=" + Uri.encode(t.url)) })
                Row1("Share page", { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.url), "Share")) })
                val desktop = "X11" in t.web.settings.userAgentString
                Row1(if (desktop) "Use mobile site" else "Use desktop site", {
                  t.web.settings.userAgentString = if (desktop) null else WebSettings.getDefaultUserAgent(this@MainActivity).replace(Regex("\\(.*?\\)"), "(X11; Linux x86_64)").replace("Mobile ", "")
                  t.web.reload(); panel = "" })
              }
              Row1("Clear history, cookies and site data", {
                history.clear(); save(); CookieManager.getInstance().removeAllCookies(null); WebStorage.getInstance().deleteAllData()
                tabs.forEach { it.web.clearCache(true); it.web.clearHistory(); it.back = false; it.fwd = false }; toast("Cleared") })
            }
          }
          t.home -> Column(Modifier.fillMaxSize().background(Color(walls[opt("wall")].second)).verticalScroll(rememberScrollState()), Arrangement.Top, Alignment.CenterHorizontally) {
            Ink("Wandly", 52); Ink("A little world beyond the web."); Sky()
            if (opt("nocat") == 0) Cat(anim, fur, if (t.private) "private" else mood, 160)
            marks.take(4).forEach { x -> Box(Modifier.padding(horizontal = 32.dp)) { Row1(x.title, { open(x.url) }) } }
            if (opt("norecent") == 0 && !t.private) history.take(3).forEach { x -> Box(Modifier.padding(horizontal = 32.dp)) { Row1("Recent: ${x.title}", { open(x.url) }) } }
            Ink("by Zlitch", 14)
          }
          t.err != "" -> Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Cat(anim, fur, "confused", 130); Ink("Oops!", 28)
            BasicText(t.err, style = TextStyle(color = p.ink, fontSize = 18.sp, fontFamily = Hand, textAlign = TextAlign.Center))
            Spacer(Modifier.height(16.dp)); Row1("Try again", { t.err = ""; t.web.reload() })
          }
          else -> AndroidView({ FrameLayout(it) }, Modifier.fillMaxSize()) { box ->
            if (t.web.parent !== box) { box.removeAllViews(); (t.web.parent as? FrameLayout)?.removeView(t.web); box.addView(t.web) }
          }
        }
      }
      if (opt("navtop") == 0) nav()
    }
  }
}
