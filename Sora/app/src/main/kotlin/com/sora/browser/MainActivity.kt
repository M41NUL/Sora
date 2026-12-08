// File: MainActivity.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Sora Browser entry activity

package com.sora.browser

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.sora.browser.browser.TabManager
import com.sora.browser.data.Repository
import com.sora.browser.data.SettingsStore
import com.sora.browser.data.SoraDatabase
import com.sora.browser.data.ThemeMode
import com.sora.browser.ui.BrowserScreen
import com.sora.browser.ui.theme.SoraTheme
import com.sora.browser.util.DownloadEngine
import com.sora.browser.util.DownloadNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

open class MainActivity : AppCompatActivity() {

    /** True for extra windows (WindowActivity): they start fresh and never overwrite saved tabs. */
    protected open val secondaryWindow: Boolean = false

    private lateinit var tabs: TabManager
    private lateinit var settings: SettingsStore
    private lateinit var repo: Repository
    private var pendingChooser: ValueCallback<Array<Uri>>? = null

    private val chooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        pendingChooser?.onReceiveValue(
            WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        )
        pendingChooser = null
    }

    private val storagePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private var askedNotifications = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        settings = SettingsStore(applicationContext)
        repo = Repository(SoraDatabase.get(this))
        tabs = TabManager(this, repo, lifecycleScope)
        DownloadEngine.init(this)
        tabs.askNotifications = {
            // Android 13+: download notifications (progress, Pause, Open...) need this permission. Ask once.
            if (Build.VERSION.SDK_INT >= 33 && !askedNotifications &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                askedNotifications = true
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        tabs.fileChooser = { callback, intent ->
            pendingChooser?.onReceiveValue(null)
            pendingChooser = callback
            chooser.launch(intent)
        }

        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }

        lifecycleScope.launch {
            settings.prefs.collect { prefs ->
                tabs.prefs = prefs
                AppCompatDelegate.setDefaultNightMode(
                    when (prefs.theme) {
                        ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                        ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                        ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                    }
                )
            }
        }

        lifecycleScope.launch {
            if (secondaryWindow) {
                tabs.newTab(intent?.dataString.orEmpty())
            } else {
                val (urls, selected) = settings.loadTabs()
                if (urls.isEmpty()) tabs.newTab() else tabs.restore(urls, selected)
                handleIntent(intent)
            }
        }

        setContent {
            SoraTheme {
                BrowserScreen(tabs = tabs, repo = repo, settings = settings)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        tabs.resume()
    }

    override fun onPause() {
        tabs.pause()
        super.onPause()
    }

    override fun onStop() {
        val saved = tabs.tabs.filter { !it.incognito }
        val urls = saved.map { it.url }
        val selected = saved.indexOfFirst { it.id == tabs.currentId }.coerceAtLeast(0)
        if (!secondaryWindow && urls.isNotEmpty()) {
            CoroutineScope(Dispatchers.IO).launch { settings.saveTabs(urls, selected) }
        }
        super.onStop()
    }

    override fun onDestroy() {
        tabs.destroyAll()
        super.onDestroy()
    }

    private fun handleIntent(intent: Intent?) {
        val launched = intent ?: return
        if (launched.getBooleanExtra(DownloadNotifier.EXTRA_OPEN_DOWNLOADS, false)) {
            launched.removeExtra(DownloadNotifier.EXTRA_OPEN_DOWNLOADS)
            tabs.showDownloads()
            return
        }
        val data = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString ?: return
        tabs.newTab(data)
    }
}
