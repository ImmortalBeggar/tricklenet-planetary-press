package com.tricklenet.press

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import com.tricklenet.press.data.PressRepository
import com.tricklenet.press.ui.PressApp
import com.tricklenet.press.ui.theme.PressTheme
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    private val pendingAddUrl = mutableStateOf<String?>(null)
    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        // Attach the persistent log first so this session's entries append to the previous session's log.
        runCatching { com.tricklenet.press.data.PressLog.attach(applicationContext) }
        runCatching {
            val pi = packageManager.getPackageInfo(packageName, 0)
            val name = pi.versionName ?: "?"
            com.tricklenet.press.data.PressLog.i("app", "Launched Planetary Press $name")
            com.tricklenet.press.data.PressLog.i("app", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        enableEdgeToEdge()
        val repo = PressRepository(applicationContext)
        setContent {
            val settings by repo.settingsFlow.collectAsState(initial = com.tricklenet.press.data.PressSettings())
            LaunchedEffect(Unit) { repo.ensureSeeded() }
            PressTheme(mode = settings.themeMode) {
                PressApp(
                    repo = repo,
                    initialAddUrl = pendingAddUrl.value,
                    onConsumedAddUrl = { pendingAddUrl.value = null },
                )
            }
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val data = intent.dataString
        if (data != null && (data.startsWith("http://") || data.startsWith("https://"))) { pendingAddUrl.value = data; return }
        if (intent.action == Intent.ACTION_SEND) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            val url = Regex("https?://\\S+").find(text)?.value
            if (url != null) pendingAddUrl.value = url
        }
    }
}
