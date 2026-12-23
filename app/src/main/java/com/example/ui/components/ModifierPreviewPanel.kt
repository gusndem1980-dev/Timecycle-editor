package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
    val fog = (values["fog_density"] ?: 0f).coerceIn(0f, 1f)
    val alpha = (values["fog_alpha"] ?: 1f).coerceIn(0f, 1f)
    val exposure = (values["postfx_exposure"] ?: 0f).coerceIn(-1f, 1f)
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
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            val w = size.width
            val h = size.height
            val night = scene == "Night"
            drawRect(Brush.verticalGradient(listOf(if (night) Color(0xFF101B38) else Color(0xFF508CC4), if (night) Color(0xFF46536B) else Color(0xFFD1DCE4))))
            drawRect(if (night) Color(0xFF20252B) else Color(0xFF64705B), Offset(0f,h*.65f), Size(w,h*.35f))
            for (i in 0..8) {
                val x = w * i / 9f
                val bh = h * (0.12f + (i % 4) * 0.065f)
                val color = if (scene == "Rural") Color(0xFF354F38) else Color(0xFF414A55)
                drawRect(color, Offset(x,h*.65f-bh), Size(w*.085f,bh))
                if (night) drawRect(Color(0xFFFFD68A), Offset(x+w*.025f,h*.65f-bh*.7f), Size(w*.015f,h*.025f))
            }
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFB9C3CB).copy(alpha = fog * alpha), Color.Transparent)))
            if (exposure != 0f) drawRect((if (exposure > 0f) Color.White else Color.Black).copy(alpha = kotlin.math.abs(exposure)*.25f))
        }
        Text("Approximate scene simulation • Fog / exposure only", style = MaterialTheme.typography.bodySmall)
    }
}
