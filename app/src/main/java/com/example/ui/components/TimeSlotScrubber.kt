package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.GtaTimeSlots
import com.example.ui.theme.ElevatedControl
import com.example.ui.theme.GunmetalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PacificCyan
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.TextSecondary

@Composable
fun TimeSlotScrubber(
    activeSlotIndex: Int,
    isPlaying: Boolean,
    onSelectSlot: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = GunmetalCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.75f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val playBg by animateColorAsState(
                targetValue = if (isPlaying) SunsetAmber else ElevatedControl,
                animationSpec = tween(200),
                label = "play_bg",
            )
            Surface(
                color = playBg,
                shape = CircleShape,
            ) {
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier.testTag("play_cycle_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_cycle),
                        tint = if (isPlaying) ObsidianBg else SunsetAmber,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(GtaTimeSlots.SHORT_LABELS) { index, label ->
                    val selected = index == activeSlotIndex
                    val chipBg by animateColorAsState(
                        targetValue = if (selected) SunsetAmber else Color.Transparent,
                        animationSpec = tween(180),
                        label = "slot_bg_$index",
                    )
                    val dotColor = when {
                        index in GtaTimeSlots.NIGHT_INDICES -> PacificCyan
                        index in GtaTimeSlots.SUNSET_INDICES -> Color(0xFFFF7A3D)
                        index in GtaTimeSlots.DAWN_INDICES -> Color(0xFFFFC15E)
                        else -> Color(0xFF93E1FF)
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(chipBg)
                            .clickable { onSelectSlot(index) }
                            .testTag("time_slot_$index")
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 5.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) ObsidianBg else dotColor.copy(alpha = 0.85f)),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) ObsidianBg else TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
