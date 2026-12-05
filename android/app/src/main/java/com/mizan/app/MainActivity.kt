package com.mizan.app

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.mizan.app.ui.navigation.MizanNavHost
import com.mizan.app.ui.theme.MizanTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val appContainer: MizanAppContainer
        get() = (application as MizanApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIncomingIntent(intent)

        setContent {
            MizanTheme {
                MizanNavHost(
                    repository = appContainer.repository,
                    importCoordinator = appContainer.importCoordinator,
                    appUpdateChecker = appContainer.appUpdateChecker,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        // If user just granted "Install unknown apps" permission for an in-app update, resume automatically
        appContainer.appUpdateChecker.resumePendingInstallIfPermitted()
        // Automatically scan the user's watched folder (e.g. Downloads/Mizan) for new Gemini exports
        lifecycleScope.launch {
            appContainer.importCoordinator.scanWatchedFolder()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            checkClipboardForGeminiExport()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!sharedText.isNullOrBlank()) {
                    appContainer.importCoordinator.offerRawText(
                        rawText = sharedText,
                        sourceLabel = "Paylaşılan Gemini Çıktısı",
                        requireFormatMarker = false,
                        checkProcessed = false,
                    )
                    return
                }
                val streamUri = extractExtraStreamUri(intent)
                if (streamUri != null) {
                    lifecycleScope.launch {
                        appContainer.importCoordinator.offerFileUri(streamUri)
                    }
                }
            }
            Intent.ACTION_VIEW -> {
                val dataUri = intent.data ?: return
                lifecycleScope.launch {
                    appContainer.importCoordinator.offerFileUri(dataUri)
                }
            }
        }
    }

    private fun extractExtraStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }

    private fun checkClipboardForGeminiExport() {
        val coordinator = appContainer.importCoordinator
        if (coordinator.pendingBatch.value != null) return

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = clipboard.primaryClip ?: return
        if (clip.itemCount <= 0) return
        val text = clip.getItemAt(0)?.coerceToText(this)?.toString() ?: return

        coordinator.offerRawText(
            rawText = text,
            sourceLabel = "Panodan Algılandı",
            requireFormatMarker = true,
            checkProcessed = true,
        )
    }
}
