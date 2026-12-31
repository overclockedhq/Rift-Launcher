package com.overclocked.launcher.volume

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.controlcenter.RiftBodyFont
import com.overclocked.launcher.controlcenter.RiftMonoFont
import com.overclocked.launcher.controlcenter.RiftTitleFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Ease = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val Accent = Color(0xFFE05C5C)
private val Ink = Color(0xFFF2F1F5)
private val Muted = Color(0xFF8F8D99)
private val Soft = Color(0xFFC9C6D2)
private val Line = Color(0x14FFFFFF)

@Composable
internal fun VolumePermissionPrompt(
    uiScale: Float,
    onFinished: (allowed: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val reduced = VolumeSession.reducedMotion()
    val scope = rememberCoroutineScope()
    val scrim = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        VolumeSession.hideNow()
        if (reduced) scrim.snapTo(1f) else scrim.animateTo(1f, tween(350, easing = Ease))
    }
    fun close(allowed: Boolean) {
        if (closing) return
        closing = true
        scope.launch {
            if (!reduced) scrim.animateTo(0f, tween(220))
            onFinished(allowed)
        }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF121116).copy(alpha = 0.66f * scrim.value)),
    ) {
        val scale = overlayScale(constraints.maxWidth, constraints.maxHeight, uiScale)
        CompositionLocalProvider(LocalDensity provides Density(scale, 1f)) {
            Box(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 520.dp, top = 155.dp)
                        .width(880.dp)
                        .graphicsLayer { alpha = scrim.value },
                ) {
                    Rise(0, reduced) {
                        VolumeGlyph(VolumeStream.MEDIA, muted = false, percent = 80, color = Accent, size = 64f)
                    }
                    Spacer(Modifier.height(30.dp))
                    Rise(1, reduced) {
                        Text(
                            "RIFT VOLUME CONTROLS",
                            style = TextStyle(
                                fontFamily = RiftMonoFont,
                                fontSize = 16.sp,
                                letterSpacing = 1.92.sp,
                                color = Muted,
                            ),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Rise(2, reduced) {
                        Text(
                            "Make volume feel\nlike part of Rift.",
                            style = TextStyle(
                                fontFamily = RiftTitleFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 76.sp,
                                lineHeight = 79.sp,
                                letterSpacing = (-3.04).sp,
                                color = Ink,
                            ),
                        )
                    }
                    Spacer(Modifier.height(26.dp))
                    Rise(3, reduced) {
                        Text(
                            "Show Rift's volume controls whenever you press the volume buttons. Your buttons will still change the normal Android volume.",
                            style = TextStyle(
                                fontFamily = RiftBodyFont,
                                fontSize = 27.sp,
                                lineHeight = 40.5.sp,
                                color = Soft,
                            ),
                            modifier = Modifier.width(840.dp),
                        )
                    }
                    Spacer(Modifier.height(42.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    Rise(4, reduced) {
                        ReasonRow(
                            title = "Respond to the volume buttons",
                            body = "Allow Rift to detect Volume up and Volume down, even during a game.",
                            phone = true,
                        )
                    }
                    Rise(5, reduced) {
                        ReasonRow(
                            title = "Show controls over other apps",
                            body = "Display the volume overlay without leaving what you're playing.",
                            phone = false,
                        )
                    }
                    Spacer(Modifier.height(25.dp))
                    Rise(6, reduced) {
                        Text(
                            permissionNote(),
                            style = TextStyle(
                                fontFamily = RiftBodyFont,
                                fontSize = 20.sp,
                                lineHeight = 28.sp,
                                color = Muted,
                            ),
                        )
                    }
                    Spacer(Modifier.height(40.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Rise(7, reduced) {
                            Row(
                                Modifier
                                    .width(240.dp)
                                    .height(68.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Accent)
                                    .pointerInput(Unit) {
                                        detectTapGestures {
                                            VolumePrefs.markPromptSeen(context)
                                            VolumePrefs.setEnabled(context, true)
                                            openVolumeAccessSettings(context)
                                            close(true)
                                        }
                                    }
                                    .padding(horizontal = 26.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Allow",
                                    style = TextStyle(
                                        fontFamily = RiftTitleFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 25.sp,
                                        color = Color(0xFF181217),
                                    ),
                                )
                                Text(
                                    "→",
                                    style = TextStyle(
                                        fontFamily = RiftTitleFont,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 25.sp,
                                        color = Color(0xFF181217),
                                    ),
                                )
                            }
                        }
                        Spacer(Modifier.width(48.dp))
                        Rise(8, reduced) {
                            Text(
                                "Not now",
                                modifier = Modifier
                                    .padding(vertical = 12.dp)
                                    .pointerInput(Unit) {
                                        detectTapGestures {
                                            VolumePrefs.markPromptSeen(context)
                                            VolumePrefs.setEnabled(context, false)
                                            close(false)
                                        }
                                    },
                                style = TextStyle(
                                    fontFamily = RiftTitleFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 25.sp,
                                    color = Muted,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Rise(index: Int, reduced: Boolean, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    val y = remember { Animatable(20f) }
    LaunchedEffect(Unit) {
        if (reduced) {
            a.snapTo(1f)
            y.snapTo(0f)
        } else {
            delay(index * 32L)
            launch { y.animateTo(0f, tween(480, easing = Ease)) }
            a.animateTo(1f, tween(480, easing = Ease))
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = a.value
            translationY = y.value
        },
    ) { content() }
}

@Composable
private fun ReasonRow(title: String, body: String, phone: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(94.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(34.dp)) {
            val stroke = Stroke(width = 1.6.dp.toPx())
            if (phone) {
                drawRoundRect(
                    Accent,
                    topLeft = Offset(size.width * 0.30f, size.height * 0.10f),
                    size = Size(size.width * 0.40f, size.height * 0.80f),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = stroke,
                )
                drawLine(Accent, Offset(size.width * 0.50f, size.height * 0.30f), Offset(size.width * 0.50f, size.height * 0.46f), strokeWidth = stroke.width)
                drawLine(Accent, Offset(size.width * 0.50f, size.height * 0.54f), Offset(size.width * 0.50f, size.height * 0.70f), strokeWidth = stroke.width)
                drawLine(Accent, Offset(size.width * 0.72f, size.height * 0.30f), Offset(size.width * 0.82f, size.height * 0.30f), strokeWidth = stroke.width)
            } else {
                drawRoundRect(
                    Accent,
                    topLeft = Offset(size.width * 0.10f, size.height * 0.22f),
                    size = Size(size.width * 0.80f, size.height * 0.56f),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = stroke,
                )
                drawLine(Accent, Offset(size.width * 0.72f, size.height * 0.38f), Offset(size.width * 0.72f, size.height * 0.62f), strokeWidth = stroke.width)
            }
        }
        Spacer(Modifier.width(26.dp))
        Column {
            Text(
                title,
                style = TextStyle(
                    fontFamily = RiftTitleFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 27.sp,
                    color = Ink,
                ),
            )
            Spacer(Modifier.height(5.dp))
            Text(
                body,
                style = TextStyle(
                    fontFamily = RiftBodyFont,
                    fontSize = 20.sp,
                    lineHeight = 28.sp,
                    color = Muted,
                ),
            )
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
}

private fun permissionNote(): String {
    val restricted = if (Build.VERSION.SDK_INT >= 33) {
        " If this install was sideloaded, open App info and choose Allow restricted settings if Android asks."
    } else {
        ""
    }
    return "Android Settings will open. Turn on Rift volume controls.$restricted You can turn this off anytime in Rift Settings."
}

internal fun openVolumeAccessSettings(context: android.content.Context) {
    val accessibility = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { context.startActivity(accessibility) }.isSuccess
    if (!opened && Build.VERSION.SDK_INT >= 33) {
        val info = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(info) }
    }
}
