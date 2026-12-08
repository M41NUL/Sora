// File: FaviconTile.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Website tile with favicon and letter fallback

package com.sora.browser.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest

/**
 * The tile is always white so favicons that ship with their own white square
 * (WhatsApp, Telegram, GitHub, ChatGPT, Wikipedia...) blend in instead of
 * showing a box. Light mode gets a hairline border + soft shadow for depth.
 */
@Composable
fun FaviconTile(title: String, domain: String, modifier: Modifier = Modifier, size: Dp = 60.dp) {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(size * 0.3f)
    val letter = title.firstOrNull()?.uppercase() ?: "?"
    val context = LocalContext.current

    @Composable
    fun Fallback() {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = letter,
                color = Color(0xFF111111),
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.Medium
            )
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .shadow(if (dark) 0.dp else 2.dp, shape, clip = false)
            .clip(shape)
            .background(Color.White)
            .border(
                1.dp,
                if (dark) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                shape
            ),
        contentAlignment = Alignment.Center
    ) {
        val request = remember(domain) {
            ImageRequest.Builder(context)
                .data("https://www.google.com/s2/favicons?domain=$domain&sz=128")
                .size(128)
                .crossfade(false)
                .build()
        }
        val painter = rememberAsyncImagePainter(request)
        if (painter.state is AsyncImagePainter.State.Success) {
            Image(
                painter = painter,
                contentDescription = title,
                modifier = Modifier
                    .size(size * 0.56f)
                    .clip(RoundedCornerShape(size * 0.12f)),
                contentScale = ContentScale.Fit
            )
        } else {
            Fallback()
        }
    }
}
