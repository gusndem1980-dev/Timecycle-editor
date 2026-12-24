package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import android.os.Build
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.dp
import com.example.core.ParameterItem

private fun previewImageLimit(quality: String): Int = when (quality) {
    "Low" -> 960
    "Balanced" -> 1280
    else -> 1600
}

private fun decodePreviewBitmap(limit: Int, open: () -> java.io.InputStream?): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0)
    var sample = 1
    while ((maxOf(bounds.outWidth, bounds.outHeight).toLong() + sample - 1) / sample > limit) sample *= 2
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        inScaled = false
    }
    return open()?.use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
}

@Composable
fun ModifierPreviewPanel(parameters: List<ParameterItem>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { context.getSharedPreferences("modifier_preview", 0) }
    var quality by remember { mutableStateOf(prefs.getString("quality", "Auto") ?: "Auto") }
    val activityManager = remember(context) {
        context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
    }
    var memoryPressure by remember(activityManager) {
        mutableStateOf(android.app.ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }.lowMemory)
    }
    LaunchedEffect(activityManager, quality) {
        if (quality == "Auto") {
            val info = android.app.ActivityManager.MemoryInfo()
            while (true) {
                activityManager.getMemoryInfo(info)
                memoryPressure = info.lowMemory
                delay(5000L)
            }
        }
    }
    val powerManager = remember(context) {
        context.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
    }
    var thermalStatus by remember { mutableStateOf(0) }
    LaunchedEffect(powerManager, quality) {
        if (quality == "Auto" && Build.VERSION.SDK_INT >= 29) {
            var recoverySamples = 0
            while (true) {
                val observed = powerManager.currentThermalStatus
                if (observed >= thermalStatus) {
                    thermalStatus = observed
                    recoverySamples = 0
                } else if (++recoverySamples >= 6) {
                    thermalStatus = observed
                    recoverySamples = 0
                }
                delay(5000L)
            }
        }
    }
    val effectiveQuality = if (quality == "Auto") {
        if (memoryPressure || thermalStatus >= 3 || activityManager.isLowRamDevice || Build.VERSION.SDK_INT < 31) "Low"
        else if (thermalStatus >= 2 || activityManager.memoryClass < 256 || Build.VERSION.SDK_INT < 33) "Balanced"
        else "High"
    } else quality
    var qualityMenu by remember { mutableStateOf(false) }
    var screenshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var depthProfile by remember { mutableStateOf("Outdoor") }
    var loading by remember { mutableStateOf(false) }
    var imageError by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            loading = true
            imageError = false
            scope.launch {
                try {
                    val decoded = withContext(Dispatchers.IO) {
                        decodePreviewBitmap(previewImageLimit(effectiveQuality)) {
                            context.contentResolver.openInputStream(uri)
                        }
                    }
                    if (decoded != null) { screenshot = decoded; depthProfile = "Outdoor" } else imageError = true
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { imageError = true }
                finally { loading = false }
            }
        }
    }
    var presetMenu by remember { mutableStateOf(false) }
    val presets = remember {
        listOf("Outdoor" to "lossantos_day", "Outdoor" to "maze_bank_day", "Outdoor" to "mount_chiliad", "Outdoor" to "paleto_forest", "Outdoor" to "paleto_day", "Outdoor" to "vinewood", "Night" to "lossantos_night", "Night" to "maze_bank_night", "Night" to "paleto_night", "Indoor" to "ammunation", "Indoor" to "house", "Indoor" to "tunnel", "Water" to "beach", "Water" to "underwater", "Vehicle" to "highway")
    }
    val availablePresets = remember(context) { context.assets.list("modifier_scenes")?.toSet().orEmpty() }
    var scene by remember { mutableStateOf("Urban") }
    var fullscreen by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(true) }
    var moving by remember { mutableStateOf(false) }
    val phase = remember { mutableStateOf(0.5f) }
    LaunchedEffect(moving, effectiveQuality, screenshot != null, expanded, fullscreen, loading) {
        if (moving && screenshot == null && expanded && !fullscreen && !loading) while (true) {
            delay(if (effectiveQuality == "Low") 67L else 33L)
            phase.value = (phase.value + 0.012f) % 1f
        }
    }
    Column(modifier = Modifier.fillMaxWidth().clipToBounds().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Before / After", style = MaterialTheme.typography.titleMedium, color = com.example.ui.theme.TextPrimary, modifier = Modifier.weight(1f))
            Row {
                TextButton(onClick = { fullscreen = true; moving = false }) { Text("Fullscreen") }
                TextButton(onClick = { expanded = !expanded; if (!expanded) moving = false }) { Text(if (expanded) "Collapse" else "Expand") }
            }
        }
        if (expanded) {
            Row {
                TextButton(enabled = !loading, onClick = { picker.launch("image/*") }) { Text(if (loading) "Loading..." else "Import screenshot") }
                Box {
                    TextButton(enabled = !loading, onClick = { presetMenu = true }) { Text("Presets") }
                    DropdownMenu(expanded = presetMenu, onDismissRequest = { presetMenu = false }) {
                        presets.forEach { (category, name) ->
                            DropdownMenuItem(
                                text = { Text("$category / ${name.replace('_', ' ')}") },
                                enabled = "$name.jpg" in availablePresets,
                                onClick = {
                                    presetMenu = false
                                    loading = true
                                    moving = false
                                    scope.launch {
                                        try {
                                            val decoded = withContext(Dispatchers.IO) {
                                                decodePreviewBitmap(previewImageLimit(effectiveQuality)) {
                                                    context.assets.open("modifier_scenes/$name.jpg")
                                                }
                                            }
                                            if (decoded != null) { screenshot = decoded; depthProfile = if (name == "underwater") "Underwater" else category; imageError = false } else imageError = true
                                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                        catch (e: Exception) { imageError = true }
                                        finally { loading = false }
                                    }
                                }
                            )
                        }
                        if (availablePresets.isEmpty()) Text("Preset assets not installed", modifier = Modifier.padding(12.dp))
                    }
                }
                if (screenshot != null) TextButton(enabled = !loading, onClick = { screenshot = null; imageError = false }) { Text("Reset scene") }
            }
            Box {
                TextButton(onClick = { qualityMenu = true }) { Text("Quality: $quality" + if (quality == "Auto") " ($effectiveQuality)" else "") }
                DropdownMenu(expanded = qualityMenu, onDismissRequest = { qualityMenu = false }) {
                    listOf("Auto", "Low", "Balanced", "High").forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = {
                            quality = option
                            prefs.edit().putString("quality", option).apply()
                            qualityMenu = false
                        })
                    }
                }
            }
            if (imageError) Text("Unable to decode image", color = MaterialTheme.colorScheme.error)
            if (screenshot != null) {
                var depthMenu by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick = { depthMenu = true }) { Text("Depth profile: $depthProfile") }
                    DropdownMenu(expanded = depthMenu, onDismissRequest = { depthMenu = false }) {
                        listOf("Outdoor", "Night", "Indoor", "Water", "Underwater", "Vehicle").forEach { profile ->
                            DropdownMenuItem(text = { Text(profile) }, onClick = { depthProfile = profile; depthMenu = false })
                        }
                    }
                }
            }
            if (screenshot == null) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Urban", "Rural", "Night").forEach { name ->
                    FilterChip(selected = scene == name, onClick = { scene = name }, label = { Text(name) })
                }
                TextButton(onClick = { moving = !moving }) { Text(if (moving) "Pause" else "Motion") }
            }
            // Keep only one comparison renderer composed while fullscreen is open.
            if (!fullscreen) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Original", style = MaterialTheme.typography.labelMedium, color = com.example.ui.theme.TextPrimary)
                    if (screenshot != null) ScreenshotComparison(screenshot!!, parameters, true, depthProfile, quality = effectiveQuality) else ModifierScene(parameters, true, scene, moving, phase, Modifier.fillMaxWidth().height(100.dp).clipToBounds(), effectiveQuality)
                }
                Column(Modifier.weight(1f)) {
                    Text("Modified", style = MaterialTheme.typography.labelMedium, color = com.example.ui.theme.TextPrimary)
                    if (screenshot != null) ScreenshotComparison(screenshot!!, parameters, false, depthProfile, quality = effectiveQuality) else ModifierScene(parameters, false, scene, moving, phase, Modifier.fillMaxWidth().height(100.dp).clipToBounds(), effectiveQuality)
                }
            }
        }
    }
    if (fullscreen) {
        Dialog(onDismissRequest = { fullscreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                var mode by remember { mutableStateOf("Both") }
                var zoom by remember { mutableStateOf(1f) }
                var pan by remember { mutableStateOf(Offset.Zero) }
                Column(Modifier.fillMaxSize().padding(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { fullscreen = false }) { Text("Close") }
                        TextButton(onClick = { zoom = 1f; pan = Offset.Zero }) { Text("Reset zoom") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Both", "Original", "Modified").forEach { item ->
                            FilterChip(selected = mode == item, onClick = { mode = item; pan = Offset.Zero }, label = { Text(item) })
                        }
                    }
                    Text("Pinch to zoom • Drag to pan", style = MaterialTheme.typography.labelSmall)
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds().pointerInput(mode) {
                        detectTransformGestures { _, movement, scale, _ ->
                            zoom = (zoom * scale).coerceIn(1f,4f)
                            val maxX = size.width * (zoom-1f)/2f
                            val maxY = size.height * (zoom-1f)/2f
                            pan = Offset((pan.x+movement.x).coerceIn(-maxX,maxX), (pan.y+movement.y).coerceIn(-maxY,maxY))
                        }
                    }) {
                        val previewHeight = (maxHeight - 28.dp).coerceAtLeast(1.dp)
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val sides = if (mode == "Both") listOf(true,false) else listOf(mode == "Original")
                            sides.forEach { original ->
                                Column(Modifier.weight(1f)) {
                                    Text(if (original) "Original" else "Modified", color = MaterialTheme.colorScheme.onSurface)
                                    Box(Modifier.fillMaxWidth().height(previewHeight).clipToBounds()) {
                                        Box(Modifier.fillMaxSize().graphicsLayer {
                                            scaleX = zoom; scaleY = zoom
                                            translationX = pan.x; translationY = pan.y
                                        }) {
                                            val image = screenshot
                                            if (image != null) ScreenshotComparison(image, parameters, original, depthProfile, previewHeight, effectiveQuality)
                                            else ModifierScene(parameters, original, scene, false, phase, Modifier.fillMaxSize(), effectiveQuality)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModifierScene(parameters: List<ParameterItem>, original: Boolean, scene: String, moving: Boolean, phase: State<Float>, modifier: Modifier, quality: String = "High") {
    val values = remember(parameters, original) {
        parameters.associate { p ->
            p.tagName.lowercase() to ((if (original) p.initialTokens else p.tokens).firstOrNull()?.toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f)
        }
    }
    val fogColor = Color((values["fog_col_r"] ?: 0.72f).coerceIn(0f, 1f), (values["fog_col_g"] ?: 0.76f).coerceIn(0f, 1f), (values["fog_col_b"] ?: 0.80f).coerceIn(0f, 1f))
    fun fogAt(distance: Float, height: Float) = fogColor.copy(alpha = com.example.core.ModifierFogPreview.opacity(values, distance, height))
    val exposure = (values["postfx_exposure"] ?: 0f).coerceIn(-2f, 2f)
    val contrast = ((values["postfx_correct_contrast"] ?: 1f) * (values["postfx_contrast"] ?: 1f)).coerceIn(0f, 3f)
    val saturation = ((values["postfx_saturation"] ?: 1f) * (1f - (values["postfx_desaturation"] ?: 0f).coerceIn(0f, 1f))).coerceIn(0f, 3f)
    val bloom = (values["postfx_intensity_bloom"] ?: 0f).coerceIn(0f, 3f)
    val filter = remember(contrast, saturation, exposure) {
        val matrix = ColorMatrix()
        matrix.setToSaturation(saturation)
        val gain = contrast * Math.pow(2.0, exposure.toDouble()).toFloat()
        val offset = (1f - contrast) * 127.5f
        val tone = ColorMatrix(floatArrayOf(gain,0f,0f,0f,offset, 0f,gain,0f,0f,offset, 0f,0f,gain,0f,offset, 0f,0f,0f,1f,0f))
        tone *= matrix
        ColorFilter.colorMatrix(tone)
    }
    val runtimeShader = remember(quality) {
        if (quality == "High" && Build.VERSION.SDK_INT >= 33)
            runCatching { ModifierPostFxShader.createShader() }.getOrNull()
        else null
    }
    val shaderEffect = remember(contrast, saturation, exposure, bloom, quality, runtimeShader) {
        if (runtimeShader != null && Build.VERSION.SDK_INT >= 33 && (contrast != 1f || saturation != 1f || exposure != 0f || bloom > 0f)) {
            runCatching { ModifierPostFxShader.effect(contrast, saturation, exposure, bloom, runtimeShader) }.getOrNull()
        } else null
    }
    val screenBlur = (values["screen_blur_intensity"] ?: 0f).coerceIn(0f, 1f) * 24f
    val environmentBlur = (values["environmental_blur_size"] ?: 0f).coerceIn(0f, 10f) * 2.4f
    val motionBlur = (values["postfx_motionblurlength"] ?: 0f).coerceIn(0f, 10f) / 10f
    val lighting = com.example.core.ModifierLightingPreview
    val lightIntensity = lighting.intensity(values, scene == "Night")
    fun lit(color: Color): Color = Color(
        (color.red * lightIntensity * lighting.channel(values, "r")).coerceIn(0f, 1f),
        (color.green * lightIntensity * lighting.channel(values, "g")).coerceIn(0f, 1f),
        (color.blue * lightIntensity * lighting.channel(values, "b")).coerceIn(0f, 1f),
        color.alpha
    )
    val nativeBlur = quality != "Low" && Build.VERSION.SDK_INT >= 31
        Box(modifier.clipToBounds().then(if (shaderEffect != null) Modifier.graphicsLayer { renderEffect = shaderEffect } else Modifier).drawWithContent {
            if (shaderEffect != null || (contrast == 1f && saturation == 1f && exposure == 0f)) drawContent() else {
                val paint = Paint().apply { colorFilter = filter }
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(Rect(Offset.Zero, size), paint)
                    try { drawContent() } finally { canvas.restore() }
                }
            }
        }.then(if (nativeBlur && screenBlur > .05f) Modifier.blur(screenBlur.dp) else Modifier)) {
        Canvas(Modifier.fillMaxSize().then(if (nativeBlur && environmentBlur > .05f) Modifier.blur(environmentBlur.dp) else Modifier)) {
            val w = size.width
            val h = size.height
            val night = scene == "Night"
            drawRect(Brush.verticalGradient(listOf(if (night) Color(0xFF101B38) else Color(0xFF508CC4), if (night) Color(0xFF46536B) else Color(0xFFD1DCE4))))
            drawRect(lit(if (night) Color(0xFF20252B) else Color(0xFF64705B)), Offset(0f,h*.65f), Size(w,h*.35f))
            drawRect(Brush.verticalGradient(listOf(fogAt(1000f, 300f), fogAt(1000f, 0f))), size = Size(w, h*.65f))
            drawRect(Brush.verticalGradient(listOf(fogAt(350f, 0f), fogAt(10f, 0f)), startY = h*.65f, endY = h), Offset(0f,h*.65f), Size(w,h*.35f))
        }
        for (layer in 0..2) {
            val distance = listOf(120f, 360f, 660f)[layer]
            val radius = com.example.core.ModifierDofPreview.radius(values, distance)
            Canvas(Modifier.fillMaxSize().then(if (nativeBlur && radius + environmentBlur > .05f) Modifier.blur((radius + environmentBlur).coerceAtMost(24f).dp) else Modifier)) {
                val w = size.width
                val h = size.height
                val night = scene == "Night"
            for (i in 0..8) {
                if (i % 3 != layer) continue
                val x = w * i / 9f
                val bh = h * (0.12f + (i % 4) * 0.065f)
                val color = if (scene == "Rural") Color(0xFF354F38) else Color(0xFF414A55)
                drawRect(Color.Black.copy(alpha = lighting.shadow(values)*.22f), Offset(x+w*.025f,h*.65f), Size(w*.12f,h*.025f))
                drawRect(lit(color), Offset(x,h*.65f-bh), Size(w*.085f,bh))
                drawRect(lit(color).copy(alpha = .7f), Offset(x+w*.065f,h*.65f-bh), Size(w*.02f,bh))
                if (night) drawRect(Color(0xFFFFD68A).copy(alpha = lighting.artificial(values).coerceIn(0f,1f)), Offset(x+w*.025f,h*.65f-bh*.7f), Size(w*.015f,h*.025f))
                drawRect(fogAt(distance, 30f), Offset(x,h*.65f-bh), Size(w*.085f,bh))
            }

            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val x = phase.value * w
            val y = h * .80f
            val carWidth = w * .13f
            val carHeight = h * .09f
            val carColor = lit(Color(0xFFD07838))
            if (moving && motionBlur > 0f) {
                for (sample in 8 downTo 1) {
                    val shift = w * .18f * motionBlur * sample / 8f
                    drawRect(carColor.copy(alpha = .12f * (1f - sample / 9f)), Offset(x-shift,y), Size(carWidth,carHeight))
                }
            }
            drawRect(carColor, Offset(x,y), Size(carWidth,carHeight))
            drawRect(Color(0xFF35465B), Offset(x+carWidth*.25f,y-carHeight*.4f), Size(carWidth*.5f,carHeight*.4f))
            drawCircle(Color(0xFF202020), carHeight*.28f, Offset(x+carWidth*.22f,y+carHeight))
            drawCircle(Color(0xFF202020), carHeight*.28f, Offset(x+carWidth*.78f,y+carHeight))
        }
        if (quality != "Low" && bloom > 0f && shaderEffect == null) Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * .72f, size.height * .20f)
            val radius = size.minDimension * .45f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE6AD).copy(alpha = bloom * .12f), Color.Transparent), center, radius), radius, center)
        }
        }
}

@Composable
private fun ScreenshotComparison(image: ImageBitmap, parameters: List<ParameterItem>, original: Boolean, depthProfile: String, previewHeight: Dp = 100.dp, quality: String = "High") {
    if (original) {
        Image(image, contentDescription = "Original screenshot",
            modifier = Modifier.fillMaxWidth().height(previewHeight).clipToBounds(),
            contentScale = ContentScale.Fit)
        return
    }
    val delta = remember(parameters, original) {
        parameters.associate { p ->
            val before = p.initialTokens.firstOrNull()?.toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f
            val after = p.tokens.firstOrNull()?.toFloatOrNull()?.takeIf { it.isFinite() } ?: before
            p.tagName.lowercase() to if (original) 0f else (after-before).coerceIn(-10f,10f)
        }
    }
    val fogProfiles = remember(parameters) {
        fun profile(initial: Boolean): Map<String, Float> = parameters.mapNotNull { p ->
            (if (initial) p.initialTokens else p.tokens).firstOrNull()?.toFloatOrNull()?.takeIf { it.isFinite() }?.let { p.tagName.lowercase() to it }
        }.toMap()
        profile(true) to profile(false)
    }
    val distances = when (depthProfile) {
        "Indoor" -> listOf(18f, 35f, 3f)
        "Underwater" -> listOf(30f, 60f, 5f)
        "Vehicle" -> listOf(250f, 450f, 8f)
        "Water" -> listOf(900f, 1400f, 15f)
        "Night" -> listOf(500f, 800f, 15f)
        else -> listOf(800f, 1000f, 20f)
    }
    val heights = if (depthProfile == "Indoor" || depthProfile == "Underwater") listOf(3f, 1f, 0f) else listOf(250f, 30f, 0f)
    val fogColor = Color((fogProfiles.second["fog_col_r"] ?: .72f).coerceIn(0f,1f),
        (fogProfiles.second["fog_col_g"] ?: .76f).coerceIn(0f,1f),
        (fogProfiles.second["fog_col_b"] ?: .80f).coerceIn(0f,1f))
    fun extraFog(distance: Float, height: Float): Float {
        val model = com.example.core.ModifierFogPreview
        return (model.opacity(fogProfiles.second,distance,height) - model.opacity(fogProfiles.first,distance,height)).coerceIn(0f, .85f)
    }
    val contrast = (1f + (delta["postfx_contrast"] ?: 0f) + (delta["postfx_correct_contrast"] ?: 0f)).coerceIn(0f,3f)
    val saturation = (1f + (delta["postfx_saturation"] ?: 0f) - (delta["postfx_desaturation"] ?: 0f)).coerceIn(0f,3f)
    val exposure = (delta["postfx_exposure"] ?: 0f).coerceIn(-2f,2f)
    val bloom = (delta["postfx_intensity_bloom"] ?: 0f).coerceIn(0f,3f)
    val blur = ((delta["screen_blur_intensity"] ?: 0f)*24f + (delta["environmental_blur_size"] ?: 0f)*2.4f).coerceIn(0f,24f)
    val depthBlur = remember(fogProfiles, distances, original) {
        distances.map { distance ->
            if (original) 0f else (com.example.core.ModifierDofPreview.radius(fogProfiles.second, distance) -
                com.example.core.ModifierDofPreview.radius(fogProfiles.first, distance)).coerceIn(0f,18f)
        }
    }
    val runtimeShader = remember(quality) {
        if (quality == "High" && Build.VERSION.SDK_INT >= 33)
            runCatching { ModifierPostFxShader.createShader() }.getOrNull()
        else null
    }
    val effect = remember(contrast,saturation,exposure,bloom,quality, runtimeShader) {
        if (runtimeShader != null && Build.VERSION.SDK_INT >= 33 && (contrast != 1f || saturation != 1f || exposure != 0f || bloom > 0f))
            runCatching { ModifierPostFxShader.effect(contrast,saturation,exposure,bloom,runtimeShader) }.getOrNull()
        else null
    }
    val filter = remember(contrast,saturation,exposure) {
        val matrix = ColorMatrix().apply { setToSaturation(saturation) }
        val gain = contrast * Math.pow(2.0,exposure.toDouble()).toFloat()
        val offset = (1f-contrast)*127.5f
        val tone = ColorMatrix(floatArrayOf(gain,0f,0f,0f,offset,0f,gain,0f,0f,offset,0f,0f,gain,0f,offset,0f,0f,0f,1f,0f))
        tone *= matrix
        ColorFilter.colorMatrix(tone)
    }
    Box(Modifier.fillMaxWidth().height(previewHeight).clipToBounds().then(if (effect != null) Modifier.graphicsLayer { renderEffect = effect } else Modifier)) {
        Image(image, contentDescription = if (original) "Original screenshot" else "Modified screenshot",
            modifier = Modifier.fillMaxSize().then(if (quality != "Low" && Build.VERSION.SDK_INT >= 31 && blur > 0f) Modifier.blur(blur.dp) else Modifier),
            contentScale = ContentScale.Fit, colorFilter = if (effect == null && (contrast != 1f || saturation != 1f || exposure != 0f)) filter else null)
        if (!original && quality == "High" && Build.VERSION.SDK_INT >= 31) {
            val edges = listOf(0f, .30f, .65f, 1f)
            val radii = depthBlur.map { if (it > .05f) (it + blur).coerceAtMost(24f) else blur }
            var index = 0
            while (index < radii.size) {
                val start = index
                val radius = radii[start]
                var end = start + 1
                while (end < radii.size && radii[end] == radius) end++
                val topEdge = edges[start]
                val bottomEdge = edges[end]
                if (radius > blur) {
                    Box(Modifier.fillMaxSize().drawWithContent {
                        val scale = minOf(size.width / image.width, size.height / image.height)
                        val w = image.width * scale
                        val h = image.height * scale
                        val left = (size.width-w)/2f
                        val top = (size.height-h)/2f
                        clipRect(left, top+h*topEdge, left+w, top+h*bottomEdge) {
                            this@drawWithContent.drawContent()
                        }
                    }) {
                        Image(image, contentDescription = null,
                            modifier = Modifier.fillMaxSize().blur(radius.dp),
                            contentScale = ContentScale.Fit,
                            colorFilter = if (effect == null && (contrast != 1f || saturation != 1f || exposure != 0f)) filter else null)
                    }
                }
                index = end
            }
        }
        if (!original) Canvas(Modifier.fillMaxSize()) {
            val scale = minOf(size.width / image.width, size.height / image.height)
            val w = image.width * scale
            val h = image.height * scale
            val left = (size.width-w)/2f
            val top = (size.height-h)/2f
            drawRect(
                Brush.verticalGradient(
                    0f to fogColor.copy(alpha = extraFog(distances[0],heights[0])),
                    .45f to fogColor.copy(alpha = extraFog(distances[1],heights[1])),
                    1f to fogColor.copy(alpha = extraFog(distances[2],heights[2])),
                    startY = top, endY = top+h
                ), Offset(left,top), Size(w,h)
            )
        }
    }
}
