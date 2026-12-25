package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

enum class BottomTab { HOME, CART, PROFILE }

private val BottomBarAccent = Color(0xFFD71935)
private val BottomBarText = Color(0xFF212121)

// One bar for every customer screen. The three tabs share the width equally, so
// the bar keeps the same shape on small phones, large phones and in landscape.
@Composable
fun AppBottomBar(
    selected: BottomTab,
    onHome: () -> Unit,
    onCart: () -> Unit,
    onProfile: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding()
            .padding(
                horizontal = responsiveSidePadding(AppLayout.BottomBarMaxWidth, 12.dp),
                vertical = 8.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BottomBarItem("Home", selected == BottomTab.HOME, onHome, Modifier.weight(1f))
        BottomBarItem("Cart", selected == BottomTab.CART, onCart, Modifier.weight(1f))
        BottomBarItem("Profile", selected == BottomTab.PROFILE, onProfile, Modifier.weight(1f))
    }
}

@Composable
private fun RowScope.BottomBarItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(35.dp))
            .background(if (selected) BottomBarAccent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else BottomBarText,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
