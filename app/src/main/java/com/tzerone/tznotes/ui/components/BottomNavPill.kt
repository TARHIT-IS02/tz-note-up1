package com.tzerone.tznotes.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.FooterTabItem
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors

@Composable
fun FooterNavigationBar(
    enabledTabs: List<FooterTabItem>,
    activeTabId: String,
    showLabels: Boolean = false,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (enabledTabs.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(TzColors.BgElevated)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = TzColors.RowDivider)

        val useScrollable = enabledTabs.size > 5
        if (useScrollable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = if (showLabels) 6.dp else 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                enabledTabs.forEach { tab ->
                    FooterNavItem(
                        tab = tab,
                        isActive = tab.id == activeTabId,
                        showLabel = showLabels,
                        onClick = { onSelectTab(tab.id) },
                        modifier = Modifier.width(78.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = if (showLabels) 6.dp else 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                enabledTabs.forEach { tab ->
                    FooterNavItem(
                        tab = tab,
                        isActive = tab.id == activeTabId,
                        showLabel = showLabels,
                        onClick = { onSelectTab(tab.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FooterNavItem(
    tab: FooterTabItem,
    isActive: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = tab.title.ifBlank { "Section" }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "footerTabScale"
    )
    val pillBg by animateColorAsState(
        targetValue = if (isActive) TzColors.AccentWash else Color.Transparent,
        animationSpec = tween(110),
        label = "footerTabBg"
    )
    val contentTint by animateColorAsState(
        targetValue = if (isActive) TzColors.AccentStrong else TzColors.TextMuted,
        animationSpec = tween(110),
        label = "footerTabTint"
    )

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics { contentDescription = label }
            .padding(vertical = if (showLabel) 4.dp else 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .height(if (showLabel) 30.dp else 32.dp)
                .width(52.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(pillBg),
            contentAlignment = Alignment.Center
        ) {
            TzIcons.FooterTabIcon(
                tab = tab,
                modifier = Modifier.size(if (showLabel) 18.dp else 20.dp),
                tint = contentTint
            )
        }
        AnimatedVisibility(
            visible = showLabel,
            enter = fadeIn(tween(150)) + expandVertically(tween(150)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(120))
        ) {
            Text(
                text = label,
                color = contentTint,
                fontSize = 11.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
