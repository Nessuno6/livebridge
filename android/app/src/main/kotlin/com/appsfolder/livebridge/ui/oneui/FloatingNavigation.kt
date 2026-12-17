package com.appsfolder.livebridge.ui.oneui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

data class OneUiNavItem(
    val label: String,
    val icon: Painter,
    val selectedIcon: Painter = icon
)

data class OneUiAction(
    val icon: Painter,
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

@Composable
fun OneUiFloatingBottomBar(
    items: List<OneUiNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    iconOnly: Boolean = false,
    itemWidth: Dp = if (iconOnly) OneUiDimens.BottomNavItemIconOnly else OneUiDimens.BottomNavItemTypical,
) {
    val c = OneUi.colors
    val pad = if (items.size >= 5) 2.dp else OneUiDimens.BottomNavPadding
    Row(
        modifier
            .widthIn(max = OneUiDimens.BottomNavMaxWidth)
            .height(OneUiDimens.BottomNavHeight)
            .oneUiGlass(hazeState, CircleShape)
            .padding(horizontal = pad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { i, item ->
            val selected = i == selectedIndex
            val pulse = remember { Animatable(0f) }
            LaunchedEffect(selected) {
                if (selected) {
                    pulse.snapTo(1f)
                    pulse.animateTo(0f, tween(OneUiDuration.RecoilRelease, easing = OneUiEasing.Default))
                }
            }
            Box(
                Modifier
                    .width(itemWidth.coerceIn(OneUiDimens.BottomNavItemMin, OneUiDimens.BottomNavItemMax))
                    .height(OneUiDimens.BottomNavHeight)
                    .padding(vertical = OneUiDimens.SelectedInset)
                    .recoilClickable(RecoilKind.Button, CircleShape, role = Role.Tab, hapticOnTap = true) {
                        onSelect(i)
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = 1f - 0.04f * pulse.value
                                scaleX = s
                                scaleY = s
                            }
                            .background(
                                c.selectedCapsule.copy(alpha = c.selectedCapsule.alpha * (1f + 1.6f * pulse.value)),
                                CircleShape
                            )
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(
                        painter = if (selected) item.selectedIcon else item.icon,
                        contentDescription = if (iconOnly) item.label else null,
                        tint = c.onSurface,
                        modifier = Modifier.size(OneUiDimens.IconSize)
                    )
                    if (!iconOnly) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.label,
                            style = OneUi.type.navLabel.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = c.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OneUiAdaptiveNavRail(
    items: List<OneUiNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    compactRail: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = OneUi.colors
    val railWidth = if (compactRail) 80.dp else 220.dp
    Column(
        modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            val bg = if (selected) c.selectedCapsule else Color.Transparent
            if (compactRail) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(OneUiShapes.TileSmall)
                        .background(bg)
                        .recoilClickable(RecoilKind.Button, OneUiShapes.TileSmall, role = Role.Tab, hapticOnTap = true) {
                            onSelect(index)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            painter = if (selected) item.selectedIcon else item.icon,
                            contentDescription = item.label,
                            tint = c.onSurface,
                            modifier = Modifier.size(OneUiDimens.IconSize)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.label,
                            style = OneUi.type.navLabel.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = c.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(vertical = 2.dp)
                        .clip(OneUiShapes.TileSmall)
                        .background(bg)
                        .recoilClickable(RecoilKind.Button, OneUiShapes.TileSmall, role = Role.Tab, hapticOnTap = true) {
                            onSelect(index)
                        }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = if (selected) item.selectedIcon else item.icon,
                        contentDescription = null,
                        tint = c.onSurface,
                        modifier = Modifier.size(OneUiDimens.IconSize)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        item.label,
                        style = OneUi.type.body.copy(
                            fontSize = OneUi.type.listPrimary.fontSize * 0.94f,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = c.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun OneUiTopActionPill(
    actions: List<OneUiAction>,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .height(OneUiDimens.TopPillHeight)
            .oneUiGlass(hazeState, CircleShape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { a ->
            Box(
                Modifier
                    .size(OneUiDimens.ActionSlot)
                    .recoilClickable(
                        RecoilKind.Button,
                        CircleShape,
                        enabled = a.enabled,
                        hapticOnTap = true,
                        onClick = a.onClick
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    a.icon,
                    a.label,
                    tint = OneUi.colors.onSurface.copy(alpha = if (a.enabled) 1f else 0.4f),
                    modifier = Modifier.size(OneUiDimens.IconSize)
                )
            }
        }
    }
}

@Composable
fun OneUiTopBackPill(
    backIcon: Painter,
    contentDescription: String,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    Box(
        modifier
            .size(OneUiDimens.TopPillHeight)
            .oneUiGlass(hazeState, CircleShape)
            .recoilClickable(RecoilKind.Button, CircleShape, hapticOnTap = true, onClick = onBack),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = backIcon,
            contentDescription = contentDescription,
            tint = OneUi.colors.onSurface,
            modifier = Modifier.size(OneUiDimens.IconSize)
        )
    }
}

@Composable
fun OneUiGoToTop(
    visible: Boolean,
    icon: Painter,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible,
        modifier,
        enter = fadeIn(tween(OneUiDuration.GoToTop, easing = OneUiEasing.Default)) +
            scaleIn(tween(OneUiDuration.GoToTop, easing = OneUiEasing.Default), 0.8f),
        exit = fadeOut(tween(OneUiDuration.Short)) +
            scaleOut(tween(OneUiDuration.Short), 0.8f),
    ) {
        Box(
            Modifier
                .size(OneUiDimens.GoToTop)
                .oneUiGlass(hazeState, CircleShape)
                .recoilClickable(RecoilKind.Button, CircleShape, hapticOnTap = true, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, "Scroll to top", tint = OneUi.colors.onSurface, modifier = Modifier.size(20.dp))
        }
    }
}
