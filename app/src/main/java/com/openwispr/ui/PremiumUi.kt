package com.openwispr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val PremiumInk = Color(0xFFE8EAED)
internal val PremiumMuted = Color(0xFF9AA0A6)
internal val PremiumSubtle = Color(0xFF70757D)
internal val PremiumAccent = Color(0xFF8AB4F8)
internal val PremiumPanelTop = Color(0xFF1E1E1E)
internal val PremiumPanelBottom = PremiumPanelTop
internal val PremiumBorder = Color(0xFF3C4043)

/** A plain, high-readability surface used by the app screens. */
@Composable
internal fun PremiumPanel(
    modifier: Modifier = Modifier,
    accent: Color = PremiumAccent,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .background(PremiumPanelTop, shape)
            .border(1.dp, PremiumBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        content()
    }
}

/** Standard Material icon button with the platform ripple and touch target. */
@Composable
internal fun PremiumIconButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PremiumMuted,
    accent: Boolean = false
) {
    IconButton(onClick = onClick, modifier = modifier.size(40.dp)) {
        Icon(
            painter = icon,
            contentDescription = contentDescription,
            tint = if (accent) PremiumAccent else tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
internal fun PremiumSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = PremiumMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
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
        fontSize = 12.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
internal fun PremiumStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .background(
                if (active) PremiumAccent.copy(alpha = 0.16f) else PremiumPanelTop,
                shape
            )
            .border(1.dp, if (active) PremiumAccent else PremiumBorder, shape)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = if (active) PremiumAccent else PremiumMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
