// File: MenuIcons.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Line icons for the 3-dot menu (same drawings as the SVG preview)

package com.sora.browser.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object MenuIcons {
    private fun line(name: String, vararg paths: String, filled: Boolean = false): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    fill = if (filled) SolidColor(Color.Black) else null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }.build()

    val Plus: ImageVector = line(
        "plus",
        "M12 5v14M5 12h14"
    )

    val Incognito: ImageVector = line(
        "incognito",
        "M5 12l2.3-7h9.4L19 12",
        "M3 12h18",
        "M5.4 17a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0",
        "M13.4 17a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0",
        "M10.6 16.6q1.4-.8 2.8 0"
    )

    val Group: ImageVector = line(
        "group",
        "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
        "M12 10.5v4.5M9.75 12.75h4.5"
    )

    val History: ImageVector = line(
        "history",
        "M3.5 12a8.5 8.5 0 1 0 2.6-6.1L3.5 8.5",
        "M3.5 3.5v5h5",
        "M12 7.5V12l3 2"
    )

    val Copy: ImageVector = line(
        "copy",
        "M9 9h10.5v11H9z",
        "M6 15.5V4h10.5"
    )

    val Folder: ImageVector = line(
        "folder",
        "M3.5 6.5h6l2 2.5h9v9.5h-17z"
    )

    val Trash: ImageVector = line(
        "trash",
        "M4 6.5h16M9 6.5V4h6v2.5M6.5 6.5l.9 13h9.2l.9-13M10 10.5v6M14 10.5v6"
    )

    val Download: ImageVector = line(
        "download",
        "M12 4v11M7.5 10.5L12 15l4.5-4.5M5 20h14"
    )

    val Bookmark: ImageVector = line(
        "bookmark",
        "M6.5 3.5h11v17L12 16.5l-5.5 4z"
    )

    val Star: ImageVector = line(
        "star",
        "M12 3.5l2.7 5.5 6 .9-4.4 4.2 1 6L12 17.3 6.7 20.1l1-6L3.3 9.9l6-.9z"
    )

    val Recent: ImageVector = line(
        "recent",
        "M4.5 5h9a2 2 0 0 1 2 2v6a2 2 0 0 1 -2 2h-9a2 2 0 0 1 -2 -2v-6a2 2 0 0 1 2 -2z",
        "M6 19h6M9 15v4",
        "M18.2 9h2.1a1.2 1.2 0 0 1 1.2 1.2v6.6a1.2 1.2 0 0 1 -1.2 1.2h-2.1a1.2 1.2 0 0 1 -1.2 -1.2v-6.6a1.2 1.2 0 0 1 1.2 -1.2z"
    )

    val Settings: ImageVector = line(
        "settings",
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0"
    )

    val SiteControls: ImageVector = line(
        "sitecontrols",
        "M4 7h9M17 7h3M4 17h3M11 17h9",
        "M13 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
        "M7 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0"
    )

    val Share: ImageVector = line(
        "share",
        "M12 15V3.5M8 7.5l4-4 4 4M5 12v7.5h14V12"
    )

    val Find: ImageVector = line(
        "find",
        "M4.5 10.5a6 6 0 1 0 12 0a6 6 0 1 0 -12 0",
        "M15 15l5 5"
    )

    val Translate: ImageVector = line(
        "translate",
        "M4 6h9M8.5 4v2M6 6c.4 3.2 2.8 5.8 6 7M11.5 6c-.6 3.6-3.2 6.2-7 8",
        "M12.5 20l4-9.5 4 9.5M14 16.7h5"
    )

    val Install: ImageVector = line(
        "install",
        "M8.5 2.8h7a2.5 2.5 0 0 1 2.5 2.5v13.4a2.5 2.5 0 0 1 -2.5 2.5h-7a2.5 2.5 0 0 1 -2.5 -2.5v-13.4a2.5 2.5 0 0 1 2.5 -2.5z",
        "M12 8.5v6M9 11.5h6"
    )

    val Desktop: ImageVector = line(
        "desktop",
        "M5 4h14a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z",
        "M8.5 20h7M12 16v4"
    )

    val StarFilled: ImageVector = line(
        "starFilled",
        "M12 3.5l2.7 5.5 6 .9-4.4 4.2 1 6L12 17.3 6.7 20.1l1-6L3.3 9.9l6-.9z",
        filled = true
    )

    val Edit: ImageVector = line(
        "edit",
        "M4 20h4L19 9a2.1 2.1 0 0 0 -4 -4L4 16z",
        "M13.5 6.5l4 4"
    )

    val Split: ImageVector = line(
        "split",
        "M5 3.5h14a2 2 0 0 1 2 2v13a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-13a2 2 0 0 1 2 -2z",
        "M3 12h18"
    )

    val Close: ImageVector = line(
        "close",
        "M6 6l12 12M18 6L6 18"
    )

    val Back: ImageVector = line(
        "back",
        "M15 5l-7 7 7 7"
    )

    val Flashlight: ImageVector = line(
        "flashlight",
        "M8.5 9h7l-1.2 3.2v7.3a1.5 1.5 0 0 1 -1.5 1.5h-1.6a1.5 1.5 0 0 1 -1.5 -1.5v-7.3z",
        "M12 3.2v2.3M8 4.4l1.1 1.9M16 4.4l-1.1 1.9",
        "M12 14.2v1.8"
    )

    val Gallery: ImageVector = line(
        "gallery",
        "M5.5 4h13a2.5 2.5 0 0 1 2.5 2.5v11a2.5 2.5 0 0 1 -2.5 2.5h-13a2.5 2.5 0 0 1 -2.5 -2.5v-11a2.5 2.5 0 0 1 2.5 -2.5z",
        "M3.5 17.5l5-5 4 4 2.5-2.5 5.5 5.5",
        "M14.6 8.6a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0"
    )

    val ChevronUp: ImageVector = line("chevronUp", "M6 15l6-6 6 6")
    val ChevronDown: ImageVector = line("chevronDown", "M6 9l6 6 6-6")
    val ChevronRight: ImageVector = line("chevronRight", "M9 6l6 6-6 6")

    val Lock: ImageVector = line(
        "lock",
        "M6.5 11h11a1.5 1.5 0 0 1 1.5 1.5v7a1.5 1.5 0 0 1 -1.5 1.5h-11a1.5 1.5 0 0 1 -1.5 -1.5v-7a1.5 1.5 0 0 1 1.5 -1.5z",
        "M8 11V8a4 4 0 0 1 8 0v3"
    )

    val LockOpen: ImageVector = line(
        "lockOpen",
        "M6.5 11h11a1.5 1.5 0 0 1 1.5 1.5v7a1.5 1.5 0 0 1 -1.5 1.5h-11a1.5 1.5 0 0 1 -1.5 -1.5v-7a1.5 1.5 0 0 1 1.5 -1.5z",
        "M8 11V8a4 4 0 0 1 7.6 -1.7"
    )

    val Cookie: ImageVector = line(
        "cookie",
        "M12 3a9 9 0 1 0 9 9a4 4 0 0 1 -4 -4a4 4 0 0 1 -5 -5z",
        "M8.5 10.5h.01M12 15.5h.01M15.5 14h.01M9 15h.01"
    )

    val Globe: ImageVector = line(
        "globe",
        "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0",
        "M3 12h18",
        "M12 3c2.6 2.4 3.9 5.4 3.9 9s-1.3 6.6 -3.9 9c-2.6 -2.4 -3.9 -5.4 -3.9 -9s1.3 -6.6 3.9 -9z"
    )

    val Person: ImageVector = line(
        "person",
        "M8.5 8a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0",
        "M5 20a7 7 0 0 1 14 0"
    )

    val ArrowUpLeft: ImageVector = line("arrowUpLeft", "M17 17L7 7M7 15V7h8")

    val Check: ImageVector = line("check", "M5 12.5l4.5 4.5L19 7.5")

    val Refresh: ImageVector = line(
        "refresh",
        "M19.5 12a7.5 7.5 0 1 1 -2.2 -5.3",
        "M19.5 4.5v4h-4"
    )

    val Moon: ImageVector = line("moon", "M20 14.5A8 8 0 1 1 9.5 4 6.5 6.5 0 0 0 20 14.5z")

    val Sun: ImageVector = line(
        "sun",
        "M8.5 12a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0",
        "M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6l1.4 1.4M17 17l1.4 1.4M5.6 18.4L7 17M17 7l1.4 -1.4"
    )

    val Code: ImageVector = line("code", "M8 7l-5 5 5 5M16 7l5 5-5 5")

    val Grid: ImageVector = line(
        "grid",
        "M4 4h6v6h-6z", "M14 4h6v6h-6z", "M4 14h6v6h-6z", "M14 14h6v6h-6z"
    )

    val Android: ImageVector = line(
        "android",
        "M6 10h12v7a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2z",
        "M6.5 10a5.5 5.5 0 0 1 11 0",
        "M9 5.5l-1.2 -1.7M15 5.5l1.2 -1.7",
        "M9.5 7.6h.01M14.5 7.6h.01"
    )

    val Archive: ImageVector = line(
        "archive",
        "M4 8h16v11a1.5 1.5 0 0 1 -1.5 1.5h-13a1.5 1.5 0 0 1 -1.5 -1.5z",
        "M3.5 4h17v4h-17z",
        "M10 12.5h4"
    )

    val Document: ImageVector = line(
        "document",
        "M7 3.5h7l4.5 4.5v11a1.5 1.5 0 0 1 -1.5 1.5h-10a1.5 1.5 0 0 1 -1.5 -1.5v-14a1.5 1.5 0 0 1 1.5 -1.5z",
        "M14 3.5V8h4.5",
        "M8.5 13h7M8.5 16.5h5"
    )

    val Movie: ImageVector = line(
        "movie",
        "M4.5 5h15a1.5 1.5 0 0 1 1.5 1.5v11a1.5 1.5 0 0 1 -1.5 1.5h-15a1.5 1.5 0 0 1 -1.5 -1.5v-11a1.5 1.5 0 0 1 1.5 -1.5z",
        "M10.5 9.5l4 2.5-4 2.5z"
    )

    val Audio: ImageVector = line(
        "audio",
        "M9 17V6l10-2v11",
        "M9 17a2.5 2.5 0 1 1 -5 0a2.5 2.5 0 0 1 5 0z",
        "M19 15a2.5 2.5 0 1 1 -5 0a2.5 2.5 0 0 1 5 0z"
    )

    val Attach: ImageVector = line(
        "attach",
        "M20 11.5l-7.5 7.5a5 5 0 0 1 -7 -7L13 4.5a3.3 3.3 0 0 1 4.7 4.7l-7.6 7.6a1.7 1.7 0 0 1 -2.4 -2.4l7 -7"
    )

    val Pause: ImageVector = line(
        "pause",
        "M8.5 5.5v13M15.5 5.5v13"
    )

    val Play: ImageVector = line(
        "play",
        "M7.5 5.2v13.6L18.5 12z"
    )

    val Clock: ImageVector = line(
        "clock",
        "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0",
        "M12 7v5l3 2"
    )

    val Hourglass: ImageVector = line(
        "hourglass",
        "M7 3.5h10M7 20.5h10",
        "M8 3.5v3.2a4 4 0 0 0 1.2 2.8L12 12l-2.8 2.5A4 4 0 0 0 8 17.3v3.2",
        "M16 3.5v3.2a4 4 0 0 1 -1.2 2.8L12 12l2.8 2.5a4 4 0 0 1 1.2 2.8v3.2"
    )

    val Speed: ImageVector = line(
        "speed",
        "M4.5 17a8.5 8.5 0 1 1 15 0",
        "M12 14.5l3.5-4.5",
        "M11 15.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
        "M12 6.5v1.2M6.8 9l.9.9M17.2 9l-.9.9"
    )

    val Warning: ImageVector = line(
        "warning",
        "M12 4l9 16H3z",
        "M12 10v4M12 17.2h.01"
    )

    val CheckCircle: ImageVector = line(
        "checkCircle",
        "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0",
        "M8 12.5l2.8 2.8L16 9.5"
    )

    val Storage: ImageVector = line(
        "storage",
        "M4 6.5a8 3 0 1 0 16 0a8 3 0 1 0 -16 0",
        "M4 6.5v11c0 1.7 3.6 3 8 3s8-1.3 8-3v-11",
        "M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3"
    )

    val ListView: ImageVector = line(
        "listView",
        "M4 6.5h16M4 12h16M4 17.5h16"
    )
}
