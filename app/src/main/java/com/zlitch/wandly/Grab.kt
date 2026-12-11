package com.zlitch.wandly

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import androidx.compose.runtime.*
import java.net.HttpURLConnection
import java.net.URL

// Pausable downloader. Runs only while the app process is alive.
class Grab(ctx: Context, val url: String, val name: String, private val agent: String, private val cookie: String) {
  private val resolver = ctx.applicationContext.contentResolver
  private val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, name) })
  var state by mutableStateOf("Paused"); private set
  var done by mutableStateOf(0L); private set
  private var run = 0

  fun pause() { if (state == "Downloading") { run++; state = "Paused" } }
  fun cancel() { run++; if (state != "Done") uri?.let { resolver.delete(it, null, null) } }
  fun start() {
    if (state == "Done" || state == "Downloading") return
    val target = uri ?: run { state = "Failed"; return }
    val me = ++run; state = "Downloading"
    Thread {
      try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", agent); c.setRequestProperty("Cookie", cookie); c.setRequestProperty("Accept-Encoding", "identity")
        val from = done
        if (from > 0) c.setRequestProperty("Range", "bytes=$from-")
        val code = c.responseCode
        if (code !in listOf(200, 206)) error("HTTP $code")
        val append = code == 206 && from > 0
        val length = c.contentLengthLong
        var n = if (append) from else 0L
        c.inputStream.use { input ->
          resolver.openOutputStream(target, if (append) "wa" else "wt")!!.use { out ->
            val buf = ByteArray(65536)
            while (me == run) {
              val k = input.read(buf); if (k < 0) break
              synchronized(this) { if (me == run) { out.write(buf, 0, k); n += k; done = n } }
            }
          }
        }
        if (me == run) state = if (length >= 0 && done < (if (append) from else 0L) + length) "Failed" else "Done"
      } catch (e: Exception) { if (me == run) state = "Failed" }
    }.start()
  }
  companion object { val all = mutableStateListOf<Grab>() }
}
