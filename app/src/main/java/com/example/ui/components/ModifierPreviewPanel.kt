package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.core.ParameterItem

@Composable
fun ModifierPreviewPanel(parameters: List<ParameterItem>) {
    var scene by remember { mutableStateOf("Urban") }
    var original by remember { mutableStateOf(false) }
    val values = remember(parameters, original) {
        parameters.associate { p ->
            p.tagName.lowercase() to ((if (original) p.initialTokens else p.tokens).firstOrNull()?.toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f)
        }
    }
    val fogColor = Color((values["fog_col_r"] ?: 0.72f).coerceIn(0f, 1f), (values["fog_col_g"] ?: 0.76f).coerceIn(0f, 1f), (values["fog_col_b"] ?: 0.80f).coerceIn(0f, 1f))
    fun fogAt(distance: Float, height: Float) = fogColor.copy(alpha = com.example.core.ModifierFogPreview.opacity(values, distance, height))
    val exposure = (values["postfx_exposure"] ?: 0f).coerceIn(-1f, 1f)
    val screenBlur = (values["screen_blur_intensity"] ?: 0f).coerceIn(0f, 1f) * 24f
    val environmentBlur = (values["environmental_blur_size"] ?: 0f).coerceIn(0f, 10f) * 2.4f
    val nativeBlur = Build.VERSION.SDK_INT >= 31
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Modifier Preview", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Urban", "Rural", "Night").forEach { name ->
                FilterChip(selected = scene == name, onClick = { scene = name }, label = { Text(name) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(selected = original, onClick = { original = true }, label = { Text("Before") })
            FilterChip(selected = !original, onClick = { original = false }, label = { Text("After") })
        }
        Box(Modifier.fillMaxWidth().height(180.dp).clipToBounds().then(if (nativeBlur) Modifier.blur(screenBlur.dp) else Modifier)) {
        Canvas(Modifier.fillMaxSize().then(if (nativeBlur) Modifier.blur(environmentBlur.dp) else Modifier)) {
            val w = size.width
            val h = size.height
            val night = scene == "Night"
            drawRect(Brush.verticalGradient(listOf(if (night) Color(0xFF101B38) else Color(0xFF508CC4), if (night) Color(0xFF46536B) else Color(0xFFD1DCE4))))
            drawRect(if (night) Color(0xFF20252B) else Color(0xFF64705B), Offset(0f,h*.65f), Size(w,h*.35f))
            drawRect(Brush.verticalGradient(listOf(fogAt(1000f, 300f), fogAt(1000f, 0f))), size = Size(w, h*.65f))
            drawRect(Brush.verticalGradient(listOf(fogAt(350f, 0f), fogAt(10f, 0f)), startY = h*.65f, endY = h), Offset(0f,h*.65f), Size(w,h*.35f))
        }
        for (layer in 0..2) {
            val distance = listOf(120f, 360f, 660f)[layer]
            val radius = com.example.core.ModifierDofPreview.radius(values, distance)
            Canvas(Modifier.fillMaxSize().then(if (nativeBlur) Modifier.blur((radius + environmentBlur).coerceAtMost(24f).dp) else Modifier)) {
                val w = size.width
                val h = size.height
                val night = scene == "Night"
            for (i in 0..8) {
                if (i % 3 != layer) continue
                val x = w * i / 9f
                val bh = h * (0.12f + (i % 4) * 0.065f)
                val color = if (scene == "Rural") Color(0xFF354F38) else Color(0xFF414A55)
                drawRect(color, Offset(x,h*.65f-bh), Size(w*.085f,bh))
                if (night) drawRect(Color(0xFFFFD68A), Offset(x+w*.025f,h*.65f-bh*.7f), Size(w*.015f,h*.025f))
                drawRect(fogAt(distance, 30f), Offset(x,h*.65f-bh), Size(w*.085f,bh))
            }

            }
        }
        if (exposure != 0f) Canvas(Modifier.fillMaxSize()) {
            drawRect((if (exposure > 0f) Color.White else Color.Black).copy(alpha = kotlin.math.abs(exposure)*.25f))
        }
        }
        Text("Screen blur: ${"%.2f".format(java.util.Locale.US, screenBlur)} dp | Environment: ${"%.2f".format(java.util.Locale.US, environmentBlur)} dp", style = MaterialTheme.typography.bodySmall)
        if (!nativeBlur) Text("Blur preview requires Android 12 or newer. XML editing remains available.", style = MaterialTheme.typography.bodySmall)
        Text("Approximate scene simulation • Fog / haze / exposure / blur / DOF", style = MaterialTheme.typography.bodySmall)
    }
}
