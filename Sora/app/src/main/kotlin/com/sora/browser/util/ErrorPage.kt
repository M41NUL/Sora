// File: ErrorPage.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Themed offline and error page rendered in WebView. Offline shows a hub with shortcuts that
//              still work without internet (Downloads, Bookmarks, History) via sora:// links.

package com.sora.browser.util

import android.text.TextUtils

const val ERROR_TITLE = "Page unavailable"

/** Links on the error page that the app handles itself (see TabManager.shouldOverrideUrlLoading). */
const val APP_SCHEME = "sora"

/** True for failures caused by having no connection (as opposed to a broken site). */
fun isOfflineError(errorCode: Int): Boolean = when (errorCode) {
    android.webkit.WebViewClient.ERROR_HOST_LOOKUP,
    android.webkit.WebViewClient.ERROR_CONNECT,
    android.webkit.WebViewClient.ERROR_TIMEOUT -> true
    else -> false
}

private const val STYLE = """
:root { color-scheme: light dark; --bg:#ffffff; --fg:#111111; --muted:#6b6b6b; --line:#e4e4e4; --card:#f6f6f6; --red:#d93025; }
@media (prefers-color-scheme: dark) { :root { --bg:#000000; --fg:#f2f2f2; --muted:#a0a0a0; --line:#2a2a2a; --card:#141414; --red:#f28b82; } }
* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
body { margin: 0; min-height: 100vh; padding: 56px 24px 28px; font-family: sans-serif; background: var(--bg); color: var(--fg); }
.art { display: block; width: 100%; max-width: 280px; margin: 0 0 28px; }
h1 { font-size: 24px; font-weight: 600; margin: 0 0 14px; }
.hint { color: var(--muted); font-size: 15px; margin: 0 0 6px; }
ul { margin: 0 0 16px; padding-left: 20px; color: var(--muted); font-size: 15px; line-height: 1.7; }
.code { color: var(--muted); font-size: 12px; margin: 0 0 28px; letter-spacing: 0.3px; }
.pk { fill: var(--fg); opacity: 0; animation: pk 2.4s cubic-bezier(.45,0,.55,1) infinite; }
.pk.b { animation-delay: .8s; } .pk.c { animation-delay: 1.6s; }
@keyframes pk { 0% { transform: translateX(0); opacity: 0; } 15%, 70% { opacity: 1; } 100% { transform: translateX(44px); opacity: 0; } }
.w { stroke: var(--fg); stroke-width: 2.2; opacity: .2; animation: wf 2.4s ease-in-out infinite; }
.w2 { animation-delay: .2s; } .w3 { animation-delay: .4s; }
@keyframes wf { 0%, 100% { opacity: .2; } 30% { opacity: 1; } 60% { opacity: .2; } }
.slash { stroke: var(--red); stroke-width: 2.4; stroke-dasharray: 46; animation: sl 2.4s ease-in-out infinite; }
@keyframes sl { 0% { stroke-dashoffset: 46; } 35%, 85% { stroke-dashoffset: 0; } 100% { stroke-dashoffset: -46; } }
.m { stroke: var(--muted); stroke-width: 1.4; transform-box: fill-box; transform-origin: center; animation: spin 5s ease-in-out infinite; }
.m2 { animation-delay: -2.5s; }
@keyframes spin { 0%, 100% { transform: scaleX(1); } 50% { transform: scaleX(.05); } }
.sk { fill: var(--line); animation: sh 1.6s ease-in-out infinite; }
.sk2 { animation-delay: .25s; } .sk3 { animation-delay: .5s; }
@keyframes sh { 0%, 100% { opacity: .35; } 50% { opacity: 1; } }
.dead { stroke: var(--muted); stroke-width: 1.4; stroke-dasharray: 2 5; animation: dd 2.4s ease-in-out infinite; }
@keyframes dd { 0%, 100% { opacity: .25; } 50% { opacity: .6; } }
@media (prefers-reduced-motion: reduce) { .pk, .w, .slash, .m, .sk, .dead { animation: none; } .w { opacity: .6; } .slash { stroke-dashoffset: 0; } }
.links { display: flex; flex-wrap: wrap; gap: 8px 18px; margin-bottom: 28px; }
.links a { color: var(--fg); text-decoration: none; font-size: 14px; font-weight: 500; }
.retry { display: inline-block; padding: 9px 22px; border-radius: 20px; background: var(--fg); color: var(--bg); text-decoration: none; font-size: 14px; font-weight: 600; }
.url { color: var(--muted); font-size: 13px; margin: 18px 0 0; word-break: break-all; }
.plain { padding-top: 30vh; }
.plain a { display: inline-block; padding: 12px 24px; border-radius: 24px; background: var(--fg); color: var(--bg); text-decoration: none; font-weight: 600; }
.plain p { color: var(--muted); margin: 0 0 24px; word-break: break-word; }
"""

private const val ART = """<svg class="art" viewBox="0 0 280 100" fill="none" stroke-linecap="round" stroke-linejoin="round"><rect x="20" y="16" width="34" height="62" rx="8" fill="var(--card)" stroke="var(--fg)" stroke-width="1.5"/><rect x="26" y="24" width="22" height="38" rx="3" stroke="var(--line)"/><rect class="sk" x="30" y="30" width="14" height="4" rx="2"/><rect class="sk sk2" x="30" y="39" width="10" height="4" rx="2"/><rect class="sk sk3" x="30" y="48" width="12" height="4" rx="2"/><circle cx="37" cy="69" r="1.5" fill="var(--fg)"/><path d="M62 49H112" stroke="var(--line)" stroke-width="1.4"/><circle class="pk" cx="64" cy="49" r="2.6"/><circle class="pk b" cx="64" cy="49" r="2.6"/><circle class="pk c" cx="64" cy="49" r="2.6"/><g transform="translate(140,50)"><path class="w w3" d="M-17 -6A24 24 0 0 1 17 -6"/><path class="w w2" d="M-11 0A15 15 0 0 1 11 0"/><path class="w" d="M-5 6A7 7 0 0 1 5 6"/><circle cx="0" cy="13" r="2" fill="var(--fg)"/><path class="slash" d="M-17 -17L17 19"/></g><path class="dead" d="M168 49H218"/><circle cx="244" cy="49" r="22" fill="var(--card)" stroke="var(--fg)" stroke-width="1.5"/><ellipse class="m" cx="244" cy="49" rx="9" ry="22"/><ellipse class="m m2" cx="244" cy="49" rx="9" ry="22"/><path d="M222 49h44M227 38h34M227 60h34" stroke="var(--muted)" stroke-width="1.2" opacity=".6"/></svg>"""

fun errorPage(url: String, reason: String, offline: Boolean = false, code: String = "ERR_INTERNET_DISCONNECTED"): String {
    val safeCode = TextUtils.htmlEncode(code)
    val safeUrl = TextUtils.htmlEncode(url)
    val safeReason = TextUtils.htmlEncode(reason)
    val body = if (offline) {
        """
$ART
<h1>No internet</h1>
<p class="hint">Try:</p>
<ul>
  <li>Turning off airplane mode</li>
  <li>Turning on mobile data or Wi-Fi</li>
  <li>Checking the signal in your area</li>
</ul>
<p class="code">$safeCode</p>
<div class="links">
  <a href="$APP_SCHEME://downloads">Downloads</a>
  <a href="$APP_SCHEME://bookmarks">Bookmarks</a>
  <a href="$APP_SCHEME://history">History</a>
</div>
<a class="retry" href="$safeUrl">Try again</a>
<p class="url">$safeUrl</p>
<script>window.addEventListener('online', function () { location.replace(location.href); });</script>
"""
    } else {
        """
<div class="plain">
<h1>$ERROR_TITLE</h1>
<p>$safeUrl<br>$safeReason</p>
<a href="$safeUrl">Try again</a>
</div>
"""
    }
    return """
<!doctype html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>$ERROR_TITLE</title>
<style>$STYLE</style>
</head>
<body>
$body
</body>
</html>
""".trimIndent()
}
