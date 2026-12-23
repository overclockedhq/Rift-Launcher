package com.overclocked.launcher.controlcenter

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothA2dp
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

val LocalCcControllerType = compositionLocalOf { CcControllerType.XBOX_360 }

val GlassFill = Color(0xBC16151B)

val ClusterTuneCardShape: Shape = CcChamferShape(12.dp)
val ClusterTuneChipShape: Shape = CcChamferShape(6.dp)

class CcChamferShape(private val cut: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { cut.toPx() }.coerceAtMost(size.minDimension / 3f)
        val path = Path().apply {
            moveTo(c, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - c)
            lineTo(size.width - c, size.height)
            lineTo(0f, size.height)
            lineTo(0f, c)
            close()
        }
        return Outline.Generic(path)
    }
}

object OverlayDualBus {
    @Volatile var compactControlActive: Boolean = false
    @Volatile var compactControlPage: ((Int) -> Unit)? = null
    @Volatile var bottomControlKeys: ((KeyEvent) -> Boolean)? = null
}

fun controllerKeyLabel(key: String, type: CcControllerType): String? = when (type) {
    CcControllerType.XBOX_360 -> when (key) {
        "L1" -> "LB"; "R1" -> "RB"; "Start" -> "Start"; "Select" -> "Back"; else -> key
    }
    CcControllerType.PLAYSTATION -> when (key) {
        "A", "B", "X", "Y" -> null
        "LB", "L1" -> "L1"; "RB", "R1" -> "R1"; "L2" -> "L2"; "R2" -> "R2"
        "Start" -> "Options"; "Select" -> "Create"
        else -> key
    }
    CcControllerType.NINTENDO -> when (key) {
        "A" -> "B"; "B" -> "A"; "X" -> "Y"; "Y" -> "X"
        "LB", "L1" -> "L"; "RB", "R1" -> "R"; "L2" -> "ZL"; "R2" -> "ZR"
        "Start" -> "+"; "Select" -> "\u2212"
        else -> key
    }
}

fun controllerKeyName(key: String, type: CcControllerType): String = when (type) {
    CcControllerType.PLAYSTATION -> when (key) {
        "A" -> "Cross"; "B" -> "Circle"; "X" -> "Square"; "Y" -> "Triangle"
        else -> controllerKeyLabel(key, type) ?: key
    }
    else -> controllerKeyLabel(key, type) ?: key
}

@Composable
fun CcHintGlyph(key: String, color: Color?, size: Dp = 18.dp, fontSp: Float = 9.5f) {
    val type = LocalCcControllerType.current
    val parts = key.split(' ').filter { it.isNotEmpty() }
    if (parts.size > 1) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            parts.forEach { CcHintGlyph(it, color, size, fontSp) }
        }
        return
    }
    val face = key == "A" || key == "B" || key == "X" || key == "Y"
    if (!face) {
        Box(
            Modifier.height(size).background(Color(0xFF3A3942), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) { Text(controllerKeyLabel(key, type) ?: key, style = mono(fontSp - 0.5f, 700, Color(0xFFE8E6EE))) }
        return
    }
    when (type) {
        CcControllerType.XBOX_360 -> Box(
            Modifier.size(size).background(color ?: Color(0xFF3A3942), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(key, style = mono(fontSp, 700, Color(0xFF121116))) }
        CcControllerType.NINTENDO -> Box(
            Modifier.size(size).background(Color(0xFFE9E7EE), CircleShape).border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(controllerKeyLabel(key, type) ?: key, style = mono(fontSp, 700, Color(0xFF1A1920))) }
        CcControllerType.PLAYSTATION -> Box(
            Modifier.size(size).background(Color(0xFF2A2931), CircleShape).border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { PsSymbol(key, Modifier.size(size * 0.56f)) }
    }
}

@Composable
private fun PsSymbol(key: String, modifier: Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val w = s * 0.17f
        val stroke = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = Offset(size.width / 2f, size.height / 2f)
        when (key) {
            "A" -> drawCircle(Color(0xFF6C9DE0), radius = s * 0.28f, center = c, style = stroke)
            "B" -> {
                drawLine(Color(0xFFE5606A), Offset(c.x - s * 0.22f, c.y - s * 0.22f), Offset(c.x + s * 0.22f, c.y + s * 0.22f), w, StrokeCap.Round)
                drawLine(Color(0xFFE5606A), Offset(c.x + s * 0.22f, c.y - s * 0.22f), Offset(c.x - s * 0.22f, c.y + s * 0.22f), w, StrokeCap.Round)
            }
            "X" -> {
                val p = Path().apply {
                    moveTo(c.x, c.y - s * 0.28f)
                    lineTo(c.x + s * 0.26f, c.y + s * 0.22f)
                    lineTo(c.x - s * 0.26f, c.y + s * 0.22f)
                    close()
                }
                drawPath(p, Color(0xFFD88BBF), style = stroke)
            }
            else -> {
                val p = Path().apply {
                    moveTo(c.x, c.y - s * 0.28f)
                    lineTo(c.x + s * 0.28f, c.y)
                    lineTo(c.x, c.y + s * 0.28f)
                    lineTo(c.x - s * 0.28f, c.y)
                    close()
                }
                drawPath(p, Color(0xFF4FC3A1), style = stroke)
            }
        }
    }
}

@Composable
fun StickNavEffect() {
    val view = LocalView.current
    DisposableEffect(view) {
        val nav = OverlayStickNav(view)
        val root = view.rootView
        view.setOnGenericMotionListener(nav)
        if (root !== view) root.setOnGenericMotionListener(nav)
        onDispose {
            nav.release()
            view.setOnGenericMotionListener(null)
            if (root !== view) root.setOnGenericMotionListener(null)
        }
    }
}

private class OverlayStickNav(private val view: View) : View.OnGenericMotionListener {
    private val handler = Handler(Looper.getMainLooper())
    private var heldKey = 0
    private var rightY = 0f
    private var scrolling = false
    private val repeat = object : Runnable {
        override fun run() {
            if (heldKey == 0) return
            press(heldKey)
            handler.postDelayed(this, 120L)
        }
    }
    private val scrollTick = object : Runnable {
        override fun run() {
            if (abs(rightY) < 0.25f) { scrolling = false; return }
            scroll(rightY)
            handler.postDelayed(this, 16L)
        }
    }

    override fun onGenericMotion(v: View, event: MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK ||
            event.actionMasked != MotionEvent.ACTION_MOVE
        ) return false
        val x = event.getAxisValue(MotionEvent.AXIS_X)
        val y = event.getAxisValue(MotionEvent.AXIS_Y)
        val ry = event.getAxisValue(MotionEvent.AXIS_RY).let {
            if (abs(it) > abs(event.getAxisValue(MotionEvent.AXIS_RZ))) it else event.getAxisValue(MotionEvent.AXIS_RZ)
        }
        updateLeft(x, y)
        rightY = ry
        if (abs(ry) >= 0.25f && !scrolling) { scrolling = true; handler.post(scrollTick) }
        return abs(x) > 0.35f || abs(y) > 0.35f || abs(ry) >= 0.25f || heldKey != 0
    }

    private fun updateLeft(x: Float, y: Float) {
        val ax = abs(x); val ay = abs(y)
        val key = if (heldKey != 0) {
            val horizontal = heldKey == KeyEvent.KEYCODE_DPAD_LEFT || heldKey == KeyEvent.KEYCODE_DPAD_RIGHT
            val own = if (horizontal) ax else ay
            val other = if (horizontal) ay else ax
            if (own > 0.35f && own >= other) heldKey else pick(x, y, ax, ay)
        } else pick(x, y, ax, ay)
        if (key == heldKey) return
        handler.removeCallbacks(repeat)
        heldKey = key
        if (key != 0) {
            press(key)
            handler.postDelayed(repeat, 380L)
        }
    }

    private fun pick(x: Float, y: Float, ax: Float, ay: Float): Int =
        if (ax < 0.55f && ay < 0.55f) 0
        else if (ax > ay) { if (x > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT }
        else { if (y > 0) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP }

    private fun press(code: Int) {
        val now = SystemClock.uptimeMillis()
        runCatching { if (view.isInTouchMode) view.requestFocusFromTouch() }
        runCatching {
            view.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, 0, KeyEvent.KEYCODE_UNKNOWN, 0, 0, InputDevice.SOURCE_DPAD or InputDevice.SOURCE_KEYBOARD))
            view.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, 0, KeyEvent.KEYCODE_UNKNOWN, 0, 0, InputDevice.SOURCE_DPAD or InputDevice.SOURCE_KEYBOARD))
        }
    }

    private fun scroll(stick: Float) {
        runCatching {
            val now = SystemClock.uptimeMillis()
            val props = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE }
            val coords = MotionEvent.PointerCoords().apply {
                x = view.width / 2f; y = view.height / 2f
                setAxisValue(MotionEvent.AXIS_VSCROLL, -stick * 0.35f)
            }
            val ev = MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 1, arrayOf(props), arrayOf(coords), 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0)
            view.dispatchGenericMotionEvent(ev)
            ev.recycle()
        }
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        heldKey = 0; scrolling = false; rightY = 0f
    }
}

@Composable
fun CcStatusBar(accent: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) { tick++ }
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    var battery by remember { mutableIntStateOf(-1) }
    var clock by remember { mutableStateOf("") }
    LaunchedEffect(tick) {
        while (true) {
            battery = withContext(Dispatchers.IO) {
                runCatching {
                    val bm = context.getSystemService(BatteryManager::class.java)
                    bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                }.getOrDefault(-1)
            }
            clock = LocalDateTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
            delay(3_000)
        }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (battery >= 0) {
            Text("$battery%", style = sans(12f, 700, accent))
        }
        Spacer(Modifier.width(4.dp))
        Text(clock, style = sans(12f, 600, Cc.Muted))
    }
}
