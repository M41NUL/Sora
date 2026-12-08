// File: IncognitoScreen.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Private browsing start page (dark, Chrome-style info) shown for an empty Incognito tab.

package com.sora.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val IncogBg = Color(0xFF2B2C30)
private val IncogText = Color(0xFFB4B6BD)
private val IncogStrong = Color(0xFFFFFFFF)
private val IncogTile = Color(0xFF383A40)
private val IncogTileBorder = Color(0xFF4A4C54)
private val IncogLogoIcon = Color(0xFFE3E5EA)
private val IncogLogoShape = RoundedCornerShape(28.dp)

/** Dark start page of an Incognito tab. Searching uses the normal address bar. */
@Composable
fun IncognitoScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IncogBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 16.dp)
    ) {
        Spacer(Modifier.height(32.dp))
        // dark rounded tile with a thin outline - fits the dark page instead of a bright white circle
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(88.dp)
                .clip(IncogLogoShape)
                .background(IncogTile)
                .border(1.dp, IncogTileBorder, IncogLogoShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(MenuIcons.Incognito, null, Modifier.size(50.dp), tint = IncogLogoIcon)
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "You've gone Incognito",
            color = IncogStrong,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "Now you can browse privately, and other people who use this device won't see your activity. " +
                "However, downloads and bookmarks will be saved.",
            color = IncogText,
            fontSize = 14.sp,
            lineHeight = 21.sp
        )
        Spacer(Modifier.height(22.dp))
        InfoBlock("Sora", "won't save", "the following information:", listOf(
            "Your browsing history",
            "Cookies and site data",
            "Information entered in forms"
        ))
        Spacer(Modifier.height(22.dp))
        InfoBlock("Your activity", "might still be visible", "to:", listOf(
            "Websites you visit",
            "Your employer or school",
            "Your internet service provider"
        ))
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun InfoBlock(lead: String, strong: String, tail: String, items: List<String>) {
    Text(
        buildAnnotatedString {
            append("$lead ")
            pushStyle(SpanStyle(color = IncogStrong, fontWeight = FontWeight.Medium))
            append(strong)
            pop()
            append(" $tail")
        },
        color = IncogText,
        fontSize = 14.sp,
        lineHeight = 21.sp
    )
    Spacer(Modifier.height(8.dp))
    items.forEach {
        Text("•   $it", color = IncogText, fontSize = 14.sp, lineHeight = 24.sp, modifier = Modifier.padding(start = 4.dp))
    }
}
