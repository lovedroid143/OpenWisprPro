package com.openwispr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openwispr.NavTab
import com.openwispr.R

private val DrawerBackground = Color(0xFF121212)
private val DrawerCard = Color(0xFF1E1E1E)
private val DrawerSelected = Color(0xFF263238)
private val DrawerBorder = Color(0xFF3C4043)
private val DrawerText = Color(0xFFE8EAED)
private val DrawerMuted = Color(0xFF9AA0A6)
private val DrawerAccent = Color(0xFF8AB4F8)

/** Standard, readable navigation drawer without decorative animations. */
@Composable
fun SideNavDrawer(
    currentTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    onClose: () -> Unit,
    isAccessibilityActive: Boolean,
    hasMicPermission: Boolean,
    isOpen: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DrawerBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "OpenWispr",
                    color = DrawerText,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Dictation controls",
                    color = DrawerMuted,
                    fontSize = 14.sp
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Close menu",
                    tint = DrawerText
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Navigation",
            color = DrawerMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        SideNavCardItem(
            title = "Home",
            subtitle = "Dictation summary",
            iconRes = R.drawable.ic_home,
            isSelected = currentTab == NavTab.Home,
            onClick = { onSelectTab(NavTab.Home) }
        )
        SideNavCardItem(
            title = "Prompts",
            subtitle = "Tone and prompt rules",
            iconRes = R.drawable.ic_prompt,
            isSelected = currentTab == NavTab.Persona,
            onClick = { onSelectTab(NavTab.Persona) }
        )
        SideNavCardItem(
            title = "Translate",
            subtitle = "Multilingual speech",
            iconRes = R.drawable.ic_translate,
            isSelected = currentTab == NavTab.Translation,
            onClick = { onSelectTab(NavTab.Translation) }
        )
        SideNavCardItem(
            title = "History",
            subtitle = "Saved dictations",
            iconRes = R.drawable.ic_history,
            isSelected = currentTab == NavTab.History,
            onClick = { onSelectTab(NavTab.History) }
        )
        SideNavCardItem(
            title = "Settings",
            subtitle = "Providers and permissions",
            iconRes = R.drawable.ic_settings,
            isSelected = currentTab == NavTab.Settings,
            onClick = { onSelectTab(NavTab.Settings) }
        )

        Spacer(modifier = Modifier.height(24.dp))
        DrawerTelemetryCard(
            isAccessibilityActive = isAccessibilityActive,
            hasMicPermission = hasMicPermission,
            isOpen = isOpen
        )
    }
}

@Composable
private fun SideNavCardItem(
    title: String,
    subtitle: String,
    iconRes: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(if (isSelected) DrawerSelected else DrawerCard, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (isSelected) DrawerAccent else DrawerMuted
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                color = if (isSelected) DrawerAccent else DrawerText,
                fontSize = 16.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = DrawerMuted,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun DrawerTelemetryCard(
    isAccessibilityActive: Boolean,
    hasMicPermission: Boolean,
    isOpen: Boolean = true,
    modifier: Modifier = Modifier
) {
    PremiumPanel(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "System status",
            color = DrawerText,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isOpen) "Dictation services" else "Services paused",
            color = DrawerMuted,
            fontSize = 13.sp
        )
        StatusRow(
            label = "Accessibility",
            value = if (isAccessibilityActive) "Enabled" else "Not enabled"
        )
        StatusRow(
            label = "Microphone",
            value = if (hasMicPermission) "Granted" else "Not granted"
        )
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = DrawerMuted,
            fontSize = 14.sp
        )
        Text(
            text = value,
            color = if (value == "Enabled" || value == "Granted") DrawerAccent else DrawerText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
