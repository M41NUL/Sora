// File: SettingsScreen.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Appearance, privacy and data settings - grey page, rounded grouped cards, searchable (Chrome-style)

package com.sora.browser.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.ColumnScope
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.sora.browser.data.AccentColor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sora.browser.browser.TabManager
import com.sora.browser.data.Prefs
import com.sora.browser.data.Repository
import com.sora.browser.data.SearchEngine
import com.sora.browser.data.SettingsStore
import com.sora.browser.data.ThemeMode
import com.sora.browser.util.DownloadEngine
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    prefs: Prefs,
    settings: SettingsStore,
    repo: Repository,
    tabs: TabManager,
    onClose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    var nameDialog by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    fun show(vararg keys: String) = query.isBlank() || keys.any { it.contains(query.trim(), true) }

    if (nameDialog) {
        NameDialog(
            initial = prefs.userName,
            onSave = { scope.launch { settings.setUserName(it) }; nameDialog = false },
            onDismiss = { nameDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg())
            .blockTouches()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.CenterStart
            ) {
                Icon(MenuIcons.Back, "Back", Modifier.size(26.dp), tint = colors.onBackground)
            }
            Text(
                text = "Settings",
                modifier = Modifier.padding(start = 12.dp),
                color = colors.onBackground,
                fontSize = 26.sp
            )
        }
        SettingsSearch(query) { query = it }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
            if (show("appearance", "theme", "dark pages", "light", "dark")) {
                Section("Appearance")
                SettingsCard {
                    ChipSetting(MenuIcons.Sun, "Theme") {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.theme == mode,
                                onClick = { scope.launch { settings.setTheme(mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    CardDivider()
                    SwitchRow(
                        icon = MenuIcons.Moon,
                        title = "Dark pages",
                        subtitle = "Darken web pages when the app is in dark mode",
                        checked = prefs.darkPages,
                        onChecked = { scope.launch { settings.setDarkPages(it) } }
                    )
                }
            }

            if (show("home", "accent color", "greeting", "bookmarks on home", "shortcuts", "continue browsing", "most visited", "your name")) {
                Section("Home")
                SettingsCard {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(MenuIcons.SiteControls, null, Modifier.size(20.dp), tint = colors.onSurface)
                            Spacer(Modifier.width(14.dp))
                            Text("Accent color", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.padding(start = 34.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AccentColor.entries.forEach { option ->
                                val selected = prefs.accent == option
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(option.argb))
                                        .then(
                                            if (selected) Modifier.border(3.dp, colors.onBackground, CircleShape)
                                            else Modifier
                                        )
                                        .clickable { scope.launch { settings.setAccent(option) } }
                                )
                            }
                        }
                    }
                    CardDivider()
                    SwitchRow(
                        icon = MenuIcons.Sun,
                        title = "Greeting and date",
                        subtitle = "Show under the logo",
                        checked = prefs.showGreeting,
                        onChecked = { scope.launch { settings.setShowGreeting(it) } }
                    )
                    CardDivider()
                    SwitchRow(
                        icon = MenuIcons.Bookmark,
                        title = "Bookmarks on home",
                        subtitle = "Show saved sites on the start page",
                        checked = prefs.showBookmarks,
                        onChecked = { scope.launch { settings.setShowBookmarks(it) } }
                    )
                    CardDivider()
                    SwitchRow(
                        icon = MenuIcons.Grid,
                        title = "Shortcuts",
                        subtitle = "One swipeable row, up to 10. Long-press a tile to edit",
                        checked = prefs.showPopular,
                        onChecked = { scope.launch { settings.setShowPopular(it) } }
                    )
                    CardDivider()
                    SwitchRow(
                        icon = MenuIcons.Recent,
                        title = "Continue browsing",
                        subtitle = "Show recently visited sites",
                        checked = prefs.showRecent,
                        onChecked = { scope.launch { settings.setShowRecent(it) } }
                    )
                    CardDivider()
                    SwitchRow(
                        icon = MenuIcons.Grid,
                        title = "Most visited",
                        subtitle = "Show the sites you open most often",
                        checked = prefs.showMostVisited,
                        onChecked = { scope.launch { settings.setShowMostVisited(it) } }
                    )
                    CardDivider()
                    SettingRow(
                        icon = MenuIcons.Person,
                        title = "Your name",
                        subtitle = prefs.userName.ifBlank { "Shown in the greeting" },
                        onClick = { nameDialog = true },
                        trailing = { Icon(MenuIcons.ChevronRight, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant) }
                    )
                }
            }

            if (show("search", "search engine")) {
                Section("Search")
                SettingsCard {
                    ChipSetting(MenuIcons.Find, "Search engine") {
                        SearchEngine.entries.forEach { engine ->
                            FilterChip(
                                selected = prefs.engine == engine,
                                onClick = { scope.launch { settings.setEngine(engine) } },
                                label = { Text(engine.label) }
                            )
                        }
                    }
                }
            }

            if (show("privacy", "content", "cookies", "javascript", "tracking")) {
                Section("Privacy and content")
                SettingsCard {
                    SwitchRow(
                        icon = MenuIcons.Cookie,
                        title = "Block third-party cookies",
                        subtitle = "Limit cross-site tracking",
                        checked = prefs.blockThirdPartyCookies,
                        onChecked = { scope.launch { settings.setBlockThirdParty(it) } }
                    )
                    CardDivider()
                    SwitchRow(
                        icon = MenuIcons.Code,
                        title = "JavaScript",
                        subtitle = "Required by most modern sites",
                        checked = prefs.javascript,
                        onChecked = { scope.launch { settings.setJavascript(it) } }
                    )
                }
            }

            if (show("downloads", "wi-fi only", "organise", "same time")) {
                Section("Downloads")
                SettingsCard {
                    var wifiOnly by remember { mutableStateOf(DownloadEngine.wifiOnly(context)) }
                    var byType by remember { mutableStateOf(DownloadEngine.byType(context)) }
                    var maxParallel by remember { mutableStateOf(DownloadEngine.maxParallel(context)) }
                    SwitchRow(
                        icon = MenuIcons.Download,
                        title = "Wi-Fi only",
                        subtitle = "Wait for Wi-Fi instead of using mobile data",
                        checked = wifiOnly,
                        onChecked = { wifiOnly = it; DownloadEngine.setWifiOnly(context, it) }
                    )
                    CardDivider()
                    SwitchRow(
                        icon = MenuIcons.Archive,
                        title = "Organise by type",
                        subtitle = "Save into Download/Sora/Images, Video, APK...",
                        checked = byType,
                        onChecked = { byType = it; DownloadEngine.setByType(context, it) }
                    )
                    CardDivider()
                    ChipSetting(MenuIcons.Clock, "Downloads at the same time") {
                        listOf(1, 2, 3, 5).forEach { n ->
                            FilterChip(
                                selected = maxParallel == n,
                                onClick = { maxParallel = n; DownloadEngine.setMaxParallel(context, n) },
                                label = { Text("$n") }
                            )
                        }
                    }
                }
            }

            if (show("data", "clear", "history", "cache", "cookies")) {
                Section("Data")
                SettingsCard {
                    SettingRow(MenuIcons.History, "Clear browsing history", onClick = {
                        scope.launch { repo.clearHistory() }
                        toast("History cleared")
                    })
                    CardDivider()
                    SettingRow(MenuIcons.Cookie, "Clear cookies and site data", onClick = {
                        tabs.clearSiteData()
                        toast("Site data cleared")
                    })
                    CardDivider()
                    SettingRow(MenuIcons.Trash, "Clear cache", onClick = {
                        tabs.clearCache()
                        toast("Cache cleared")
                    })
                }
            }

            if (show("about", "version", "sora")) {
                Section("About")
                SettingsCard {
                    SettingRow(MenuIcons.Globe, "Sora Browser 1.0.0", subtitle = "com.sora.browser")
                }
            }
        }
    }
}

@Composable
private fun pageBg(): Color {
    val colors = MaterialTheme.colorScheme
    return if (colors.background.luminance() < 0.5f) colors.background else colors.surfaceVariant
}

@Composable
private fun cardBg(): Color {
    val colors = MaterialTheme.colorScheme
    return if (colors.background.luminance() < 0.5f) colors.surfaceVariant else colors.surface
}

@Composable
private fun Section(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(start = 32.dp, end = 20.dp, top = 22.dp, bottom = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(cardBg()),
        content = content
    )
}

@Composable
private fun CardDivider() {
    Box(Modifier.fillMaxWidth().height(2.dp).background(pageBg()))
}

@Composable
private fun SettingsSearch(value: String, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .height(56.dp)
            .clip(CircleShape)
            .background(cardBg())
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(MenuIcons.Find, null, Modifier.size(22.dp), tint = colors.onBackground)
        Spacer(Modifier.width(16.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text("Search settings", color = colors.onSurfaceVariant, fontSize = 16.sp)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(colors.onSurface)
            )
        }
        if (value.isNotEmpty()) {
            Box(Modifier.size(28.dp).clip(CircleShape).clickable { onChange("") }, contentAlignment = Alignment.Center) {
                Icon(MenuIcons.Close, "Clear", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = colors.onSurface)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.5.sp)
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun ChipSetting(icon: ImageVector, title: String, chips: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = colors.onSurface)
            Spacer(Modifier.width(14.dp))
            Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(start = 50.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) { chips() }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    SettingRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        onClick = { onChecked(!checked) },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onChecked,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onPrimary,
                    checkedTrackColor = colors.primary,
                    uncheckedThumbColor = colors.onSurfaceVariant,
                    uncheckedTrackColor = colors.surfaceVariant,
                    uncheckedBorderColor = colors.outline
                )
            )
        }
    )
}

/** Name prompt shared by Settings and the first-run welcome. */
@Composable
fun NameDialog(
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    hint: String? = null
) {
    val colors = MaterialTheme.colorScheme
    var draft by remember { mutableStateOf(initial) }
    SoraDialog(
        title = "Your name",
        icon = MenuIcons.Person,
        onDismiss = onDismiss,
        confirmLabel = "Save",
        confirmIcon = MenuIcons.Check,
        dismissLabel = dismissLabel,
        onConfirm = { onSave(draft) }
    ) {
        if (hint != null) {
            Text(hint, color = colors.onSurfaceVariant, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
        }
        TextField(
            value = draft,
            onValueChange = { draft = it.take(24) },
            singleLine = true,
            placeholder = { Text("Name") },
            shape = RoundedCornerShape(16.dp),
            colors = soraFieldColors(),
            leadingIcon = { Icon(MenuIcons.Person, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
