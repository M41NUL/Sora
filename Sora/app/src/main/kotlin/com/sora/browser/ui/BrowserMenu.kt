// File: BrowserMenu.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: 3-dot menu card - opens right above the 3-dot button (no gap), compact, light rounded.
//              Home page shows a short list, an open page the full list; Settings is last.

package com.sora.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Height of the bottom bar pill + its bottom padding. The card sits directly on top of it. */
private val NAV_BAR_TOP = 68.dp

@Composable
fun BrowserMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isHome: Boolean,
    bookmarked: Boolean,
    desktop: Boolean,
    incognito: Boolean,
    onNewTab: () -> Unit,
    onNewIncognito: () -> Unit,
    onBookmark: () -> Unit,
    onHistory: () -> Unit,
    onDeleteData: () -> Unit,
    onSiteControls: () -> Unit,
    onDownloads: () -> Unit,
    onBookmarks: () -> Unit,
    onShare: () -> Unit,
    onFind: () -> Unit,
    onInstall: () -> Unit,
    onDesktop: () -> Unit,
    onSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "browserMenuIn"
    )
    BackHandler(enabled = expanded) { onDismiss() }
    if (!expanded && progress <= 0.001f) return

    fun act(action: () -> Unit): () -> Unit = { onDismiss(); action() }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(expanded) { detectTapGestures { if (expanded) onDismiss() } }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress }
                .background(Color.Black.copy(alpha = 0.38f))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = NAV_BAR_TOP),
            contentAlignment = Alignment.BottomEnd
        ) {
            Surface(
                modifier = Modifier
                    .width(252.dp)
                    .graphicsLayer {
                        val scale = 0.94f + 0.06f * progress
                        scaleX = scale
                        scaleY = scale
                        alpha = progress
                        transformOrigin = TransformOrigin(1f, 1f)
                    }
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(0.5.dp, colors.outline),
                shadowElevation = 10.dp
            ) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp)
                ) {
                    MenuRow(MenuIcons.Plus, "New tab", act(onNewTab))
                    MenuRow(MenuIcons.Incognito, "New Incognito tab", act(onNewIncognito))
                    if (incognito) {
                        if (!isHome) {
                            SoraMenuDivider()
                            MenuRow(MenuIcons.Share, "Share...", act(onShare))
                            MenuRow(MenuIcons.Find, "Find in page", act(onFind))
                            MenuRow(
                                icon = MenuIcons.Desktop,
                                label = "Desktop Site",
                                onClick = act(onDesktop),
                                trailing = { if (desktop) SoraMenuCheck() }
                            )
                        }
                    } else if (isHome) {
                        SoraMenuDivider()
                        MenuRow(MenuIcons.History, "History", act(onHistory))
                        MenuRow(MenuIcons.Trash, "Delete browsing data", act(onDeleteData))
                        MenuRow(MenuIcons.Download, "Downloads", act(onDownloads))
                        MenuRow(MenuIcons.Bookmark, "Bookmarks", act(onBookmarks))
                    } else {
                        SoraMenuDivider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            QuickAction(
                                if (bookmarked) MenuIcons.StarFilled else MenuIcons.Star,
                                if (bookmarked) "Saved" else "Bookmark",
                                act(onBookmark),
                                Modifier.weight(1f)
                            )
                            QuickAction(MenuIcons.Download, "Downloads", act(onDownloads), Modifier.weight(1f))
                            QuickAction(MenuIcons.Share, "Share", act(onShare), Modifier.weight(1f))
                            QuickAction(MenuIcons.Find, "Find", act(onFind), Modifier.weight(1f))
                        }
                        SoraMenuDivider()
                        MenuRow(MenuIcons.History, "History", act(onHistory))
                        MenuRow(MenuIcons.Trash, "Delete browsing data", act(onDeleteData))
                        MenuRow(MenuIcons.SiteControls, "Site controls", act(onSiteControls))
                        MenuRow(MenuIcons.Bookmark, "Bookmarks", act(onBookmarks))
                        SoraMenuDivider()
                        MenuRow(MenuIcons.Install, "Add to Home screen", act(onInstall))
                        MenuRow(
                            icon = MenuIcons.Desktop,
                            label = "Desktop Site",
                            onClick = act(onDesktop),
                            trailing = { if (desktop) SoraMenuCheck() }
                        )
                    }
                    SoraMenuDivider()
                    MenuRow(MenuIcons.Settings, "Settings", act(onSettings))
                }
            }
        }
    }
}

/** One row: line icon + label. Every row has the same height, icon size and font so the list reads evenly. */
@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed && enabled) colors.onSurface.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = colors.onSurface)
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = colors.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = colors.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(label, color = colors.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
