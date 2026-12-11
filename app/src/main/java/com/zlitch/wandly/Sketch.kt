package com.zlitch.wandly

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

data class Pal(val paper: Color, val card: Color, val ink: Color)
val Light = Pal(Color(0xFFFFF4EC), Color(0xFFFFE4D6), Color(0xFF4A3340))
val Dark = Pal(Color(0xFF2A2233), Color(0xFF3A2F45), Color(0xFFFBEAF2))
val Terra = Color(0xFFFF8FA3) // accent: rose
val LocalPal = staticCompositionLocalOf { Light }
val Hand = FontFamily(Font(R.font.patrick))

@Composable fun Ink(text: String, size: Int = 18, modifier: Modifier = Modifier) =
  BasicText(text, modifier, TextStyle(color = LocalPal.current.ink, fontSize = size.sp, fontFamily = Hand), maxLines = 1, overflow = TextOverflow.Ellipsis)

fun Modifier.sketch(ink: Color, fill: Color) = drawBehind {
  val w = size.width; val h = size.height; val d = 2.dp.toPx(); val r = 10.dp.toPx()
  val p = Path().apply {
    moveTo(r, d); quadraticBezierTo(w / 2, -d / 2, w - r, d); quadraticBezierTo(w, 0f, w - d, r)
    quadraticBezierTo(w + d / 2, h / 2, w - d, h - r); quadraticBezierTo(w, h, w - r, h - d)
    quadraticBezierTo(w / 2, h + d / 2, r, h - d); quadraticBezierTo(0f, h, d, h - r)
    quadraticBezierTo(-d / 2, h / 2, d, r); quadraticBezierTo(0f, 0f, r, d); close()
  }
  drawPath(p, fill); drawPath(p, ink, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
}

private val icons = mapOf(
  "back" to "15,5 8,12 15,19", "forward" to "9,5 16,12 9,19",
  "home" to "3,11 12,4 21,11;6,10 6,20 18,19 18,10",
  "reload" to "18,8 14,5 8,6 5,11 7,17 12,19 17,17 19,13;18,3 18,8 13,9",
  "close" to "6,6 18,18;18,6 6,18",
  "mark" to "7,4 17,4 17,20 12,16 7,20 7,4",
  "marked" to "7,4 17,4 17,20 12,16 7,20 7,4;9,10 11,12 15,8",
  "menu" to "4,7 20,6;4,12 20,12;4,18 20,17",
  "plus" to "12,5 12,19;5,12 19,12",
  "lockbox" to "7,11 17,11 17,19 7,19 7,11;9,11 9,7 12,5 15,7 15,11",
  "undo" to "9,5 4,10 9,15;4,10 15,10 19,13 18,18 13,19",
  "tabs" to "8,4 20,4 20,16;4,8 16,8 16,20 4,20 4,8",
  "clock" to "12,3 19,6 21,12 18,19 12,21 5,18 3,12 6,5 12,3;12,7 12,12 16,14",
  "down" to "12,4 12,15;7,11 12,16 17,11;5,20 19,20",
  "gear" to "12,8 16,12 12,16 8,12 12,8;12,3 12,5;12,19 12,21;3,12 5,12;19,12 21,12;6,6 7,7;17,17 18,18;18,6 17,7;7,17 6,18",
  "paste" to "6,5 18,5 18,21 6,21 6,5;9,3 15,3 15,7 9,7 9,3",
  "find" to "10,4 15,6 16,11 13,15 8,15 5,11 6,6 10,4;14,14 20,20",
  "book" to "12,6 4,4 4,18 12,20 20,18 20,4 12,6 12,20",
  "copy" to "9,8 19,8 19,20 9,20 9,8;6,16 5,16 5,4 15,4 15,5",
  "camera" to "3,8 8,8 10,5 14,5 16,8 21,8 21,19 3,19 3,8;12,10 15,13 12,16 9,13 12,10",
  "qr" to "4,4 10,4 10,10 4,10 4,4;14,4 20,4 20,10 14,10 14,4;4,14 10,14 10,20 4,20 4,14;14,14 17,17;20,14 20,20 15,20",
  "globe" to "12,3 19,6 21,12 18,19 12,21 5,18 3,12 6,5 12,3;3,12 21,12;12,3 8,9 8,15 12,21 16,15 16,9 12,3",
  "share" to "12,15 12,4;8,8 12,4 16,8;6,12 5,20 19,20 18,12",
  "screen" to "3,5 21,5 21,16 3,16 3,5;8,20 16,20;12,16 12,20",
  "trash" to "5,7 19,7;9,7 10,4 14,4 15,7;7,7 8,20 16,20 17,7",
  "paw" to "8,14 12,11 16,14 17,18 12,17 7,18 8,14;5,9 6,11;10,5 10,7;14,5 14,7;19,9 18,11",
  "lock" to "7,11 17,11 17,19 7,19 7,11;9,11 9,7 12,5 15,7 15,11", "warn" to "12,4 21,20 3,20 12,4;12,10 12,14")

@Composable fun Icon(name: String, label: String, enabled: Boolean = true, onClick: () -> Unit) {
  val ink = LocalPal.current.ink.copy(alpha = if (enabled) 1f else .3f)
  Doodle(name, ink, Modifier.size(48.dp).semantics { contentDescription = label }.clickable(enabled, onClick = onClick).padding(11.dp))
}

@Composable fun Doodle(name: String, ink: Color, modifier: Modifier) {
  Canvas(modifier) {
    val u = size.width / 24
    icons.getValue(name).split(";").forEach { line ->
      val pts = line.split(" ").map { val (x, y) = it.split(","); Offset(x.toFloat() * u, y.toFloat() * u) }
      pts.zipWithNext().forEach { (a, b) ->
        drawLine(ink, a, b, 2 * u, StrokeCap.Round)
        drawLine(ink, a + Offset(u * .5f, 0f), b + Offset(0f, u * .4f), u * .6f, StrokeCap.Round)
      }
    }
  }
}

@Composable fun Cat(animate: Boolean, fur: Color, mood: String = "idle", box: Int = 150) {
  val line = Color(0xFF5B3A3A); val pink = Color(0xFFFF9DB5); val cream = Color(0xFFFFF8EE); val gold = Color(0xFFFFD66B)
  val t = if (animate) rememberInfiniteTransition(label = "cat").animateFloat(0f, 1f, infiniteRepeatable(tween(3200)), label = "t").value else 0f
  Canvas(Modifier.size(box.dp).semantics { contentDescription = "Wandly cat, $mood" }) {
    val u = size.width / 100; val s = Stroke(1.8f * u, cap = StrokeCap.Round)
    val br = kotlin.math.sin(t * 6.283f)
    fun shape(p: Path, c: Color) { drawPath(p, c); drawPath(p, line, style = s) }
    fun oval(x: Float, y: Float, w: Float, h: Float, c: Color) = drawOval(c, Offset(x * u, y * u), Size(w * u, h * u))
    fun blob(x1: Float, y1: Float, x2: Float, y2: Float, c: Color) = shape(Path().apply { addOval(Rect(x1 * u, y1 * u, x2 * u, y2 * u)) }, c)
    fun arc(x: Float, y: Float, w: Float, h: Float, a: Float, sw: Float) = drawArc(line, a, sw, false, Offset(x * u, y * u), Size(w * u, h * u), style = s)
    fun seg(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(line, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 1.4f * u, StrokeCap.Round)
    fun ear(v: FloatArray) = Path().apply { moveTo(v[0] * u, v[1] * u); quadraticBezierTo(v[2] * u, v[3] * u, v[4] * u, v[5] * u); quadraticBezierTo(v[6] * u, v[7] * u, v[8] * u, v[9] * u); close() }
    // tail
    val wag = if (mood == "sleep") 0f else br * 7 * u
    val tail = Path().apply { moveTo(66 * u, 92 * u); cubicTo(97 * u, 96 * u, 100 * u, 64 * u, 86 * u + wag, 60 * u) }
    drawPath(tail, line, style = Stroke(10.5f * u, cap = StrokeCap.Round)); drawPath(tail, fur, style = Stroke(8 * u, cap = StrokeCap.Round))
    // body, belly
    blob(31f, 70f, 69f, 96f + br, fur); oval(40f, 83f, 20f, 11f, cream)
    // ears
    shape(ear(floatArrayOf(15f, 48f, 9f, 8f, 26f, 14f, 36f, 18f, 42f, 30f)), fur); shape(ear(floatArrayOf(85f, 48f, 91f, 8f, 74f, 14f, 64f, 18f, 58f, 30f)), fur)
    drawPath(ear(floatArrayOf(19f, 40f, 16f, 18f, 26f, 21f, 31f, 24f, 34f, 31f)), pink); drawPath(ear(floatArrayOf(81f, 40f, 84f, 18f, 74f, 21f, 69f, 24f, 66f, 31f)), pink)
    // big round head, forehead stripes, cheeks
    blob(10f, 26f, 90f, 82f, fur)
    seg(44f, 31f, 45f, 37f); seg(50f, 30f, 50f, 37f); seg(56f, 31f, 55f, 37f)
    oval(14f, 62f, 13f, 7f, pink.copy(alpha = .6f)); oval(73f, 62f, 13f, 7f, pink.copy(alpha = .6f))
    // eyes
    val shut = mood == "sleep" || (t > .94f && mood != "happy")
    when {
      mood == "private" -> { drawRoundRect(Color(0xFF2E2433), Offset(20 * u, 46 * u), Size(60 * u, 16 * u), CornerRadius(7 * u)); oval(28f, 49f, 8f, 3f, Color.White.copy(alpha = .5f)); oval(62f, 49f, 8f, 3f, Color.White.copy(alpha = .5f)) }
      shut -> { arc(25f, 50f, 15f, 9f, 0f, 180f); arc(60f, 50f, 15f, 9f, 0f, 180f) }
      mood == "happy" -> { arc(25f, 50f, 15f, 10f, 180f, 180f); arc(60f, 50f, 15f, 10f, 180f, 180f) }
      else -> { val eh = if (mood == "confused") 13f else 19f
        listOf(26f, 60f).forEach { x -> val y = 54f - eh / 2
          oval(x, y, 14f, eh, line); oval(x + 7f, y + 2f, 5.5f, 6f, Color.White); oval(x + 3f, y + eh - 6f, 3f, 3f, Color.White) } }
    }
    // nose, mouth, whiskers
    oval(47f, 60f, 6f, 4f, pink)
    when (mood) {
      "happy" -> blob(45.5f, 63f, 54.5f, 70f, Color(0xFFE5687F))
      "confused" -> { seg(44f, 66f, 50f, 64f); seg(50f, 64f, 56f, 66f) }
      else -> { arc(43.5f, 62f, 7f, 6f, 0f, 180f); arc(49.5f, 62f, 7f, 6f, 0f, 180f) }
    }
    seg(6f, 60f, 19f, 61f); seg(7f, 67f, 19f, 65f); seg(94f, 60f, 81f, 61f); seg(93f, 67f, 81f, 65f)
    // collar with a little bell
    oval(33f, 79f, 34f, 5f, pink); oval(46f, 81f, 8f, 8f, gold); drawOval(line, Offset(46 * u, 81 * u), Size(8 * u, 8 * u), style = Stroke(1.2f * u))
    // paws
    blob(33f, 89f, 47f, 99f, cream); blob(53f, 89f, 67f, 99f, cream)
    // props for each mood
    when (mood) {
      "search" -> { drawCircle(Color.White.copy(alpha = .6f), 8 * u, Offset(79 * u, 80 * u)); drawCircle(line, 8 * u, Offset(79 * u, 80 * u), style = Stroke(2.2f * u)); drawLine(line, Offset(85 * u, 86 * u), Offset(94 * u, 96 * u), 3.4f * u, StrokeCap.Round) }
      "package" -> { shape(Path().apply { addRect(Rect(32 * u, 80 * u, 68 * u, 98 * u)) }, Color(0xFFE2A56B)); seg(50f, 80f, 50f, 98f); seg(32f, 88f, 68f, 88f) }
      "read" -> { shape(Path().apply { addRect(Rect(30 * u, 84 * u, 70 * u, 98 * u)) }, Color.White); seg(50f, 84f, 50f, 98f); seg(36f, 89f, 45f, 89f); seg(55f, 89f, 64f, 89f) }
      "sleep" -> { seg(76f, 14f, 86f, 14f); seg(86f, 14f, 76f, 24f); seg(76f, 24f, 86f, 24f) }
      "confused" -> { oval(82f, 30f, 5f, 8f, Color(0xFF9AD8F5)); arc(74f, 10f, 11f, 10f, 180f, 250f); seg(80f, 19f, 80f, 22f); oval(79f, 24f, 2.4f, 2.4f, line) }
      "happy" -> { seg(11f, 12f, 11f, 22f); seg(6f, 17f, 16f, 17f); seg(89f, 8f, 89f, 16f); seg(85f, 12f, 93f, 12f) }
    }
  }
}

// Soft time-of-day scene (sun, clouds, or moon and stars). Uses the device clock only, no location.
@Composable fun Sky() {
  val h = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
  Canvas(Modifier.fillMaxWidth().height(48.dp).clearAndSetSemantics { }) {
    val u = size.height / 48; val w = size.width; val yellow = Color(0xFFFFD66B)
    when {
      h < 5 || h >= 19 -> { drawCircle(Color(0xFFFFE9A8), 11 * u, Offset(w * .8f, 22 * u))
        listOf(.12f, .3f, .48f, .62f).forEachIndexed { i, x -> drawCircle(Color(0xFFFFE9A8), (1.5f + i % 2) * u, Offset(w * x, (10 + i * 9) * u)) } }
      h < 12 -> { drawCircle(yellow, 11 * u, Offset(w * .2f, 24 * u))
        for (k in 0 until 8) { val a = k * 0.7854f; val c = Offset(w * .2f, 24 * u)
          drawLine(yellow, c + Offset(kotlin.math.cos(a) * 16 * u, kotlin.math.sin(a) * 16 * u), c + Offset(kotlin.math.cos(a) * 21 * u, kotlin.math.sin(a) * 21 * u), 2.2f * u, StrokeCap.Round) } }
      else -> listOf(.25f to 22f, .7f to 30f).forEach { (x, y) -> drawOval(Color.White.copy(alpha = .85f), Offset(w * x - 24 * u, y * u - 8 * u), Size(48 * u, 16 * u)); drawOval(Color.White.copy(alpha = .85f), Offset(w * x - 10 * u, y * u - 15 * u), Size(26 * u, 18 * u)) }
    }
  }
}
