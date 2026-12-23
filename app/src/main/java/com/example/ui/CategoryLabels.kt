package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.core.ParameterCategory

@Composable
fun ParameterCategory.localizedLabel(): String = stringResource(when (this) {
    ParameterCategory.ALL -> R.string.category_all
    ParameterCategory.SKY -> R.string.category_sky
    ParameterCategory.SUN_MOON -> R.string.category_sun_moon
    ParameterCategory.MOON -> R.string.category_moon
    ParameterCategory.LIGHT -> R.string.category_light
    ParameterCategory.FOG_HAZE -> R.string.category_fog_haze
    ParameterCategory.CLOUDS -> R.string.category_clouds
    ParameterCategory.WATER -> R.string.category_water
    ParameterCategory.POSTFX -> R.string.category_postfx
    ParameterCategory.VEGETATION -> R.string.category_vegetation
    ParameterCategory.SHADOWS -> R.string.category_shadows
    ParameterCategory.OTHER -> R.string.category_other
})
