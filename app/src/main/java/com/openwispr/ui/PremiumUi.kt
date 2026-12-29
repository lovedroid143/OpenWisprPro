package com.openwispr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState

internal val PremiumInk = Color(0xFFF5F7FA)
internal val PremiumMuted = Color(0xFF8B93A3)
internal val PremiumSubtle = Color(0xFF596273)
internal val PremiumAccent = Color(0xFFFF4D5E)
internal val PremiumPanelTop = Color(0xFF14161E)
internal val PremiumPanelBottom = Color(0xFF090A0F)
internal val PremiumBorder = Color(0xFF272B36)

/** A restrained, layered surface used by the compact dashboard. */
@Composable
internal fun PremiumPanel(
    modifier: Modifier = Modifier,
    accent: Color = PremiumAccent,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(PremiumPanelTop, PremiumPanelBottom)
                )
            )
            .border(1.dp, PremiumBorder, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp)
                .background(accent.copy(alpha = 0.65f))
                .padding(top = 0.5.dp)
        )
        content()
    }
}

/** Small touch target with a subtle pressed-state orchestration cue. */
@Composable
internal fun PremiumIconButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PremiumMuted,
    accent: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        label = "iconPress"
    )
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (accent) PremiumAccent.copy(alpha = 0.14f) else Color(0xFF171A22))
            .border(1.dp, if (accent) PremiumAccent.copy(alpha = 0.55f) else PremiumBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = icon,
            contentDescription = contentDescription,
            tint = if (accent) PremiumAccent else tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun PremiumSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = PremiumMuted,
        fontSize = 8.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
internal fun PremiumValue(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = PremiumInk,
    fontSize: Int = 22
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
internal fun PremiumCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = PremiumMuted,
        fontSize = 9.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
internal fun PremiumStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) PremiumAccent.copy(alpha = 0.14f) else Color(0xFF171A22))
            .border(
                1.dp,
                if (active) PremiumAccent.copy(alpha = 0.55f) else PremiumBorder,
                RoundedCornerShape(50)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(if (active) PremiumAccent else PremiumSubtle, RoundedCornerShape(50))
        )
        Text(
            text = text,
            color = if (active) PremiumAccent else PremiumMuted,
            fontSize = 7.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            maxLines = 1
        )
    }
}
