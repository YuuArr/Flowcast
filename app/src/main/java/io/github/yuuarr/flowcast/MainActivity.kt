package io.github.yuuarr.flowcast

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import io.github.yuuarr.flowcast.security.AppLock
import io.github.yuuarr.flowcast.security.AppLockPolicy
import io.github.yuuarr.flowcast.ui.FlowcastApp
import io.github.yuuarr.flowcast.ui.settings.LockSetting
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : FragmentActivity() {
    private val app get() = application as FlowcastApplication
    private val policy by lazy { AppLockPolicy(app.clock) }
    private var locked by mutableStateOf(false)
    private var authenticating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                if (locked) LockedScreen(::unlock)
                else FlowcastApp(app) { LockSetting(app.settings, this@MainActivity) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (locked || authenticating) return
        // A tiny preferences read; must finish before any data is shown.
        val enabled = runBlocking { app.settings.lockEnabled.first() }
        if (policy.shouldLock(enabled, app.lastUnlockedAt) && AppLock.isAvailable(this)) {
            locked = true
            unlock()
        } else if (!enabled) {
            app.lastUnlockedAt = app.clock.instant()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!locked && !authenticating) app.lastUnlockedAt = app.clock.instant()
    }

    private fun unlock() {
        if (authenticating) return
        authenticating = true
        AppLock.authenticate(this, "Buka Flowcast") { ok ->
            authenticating = false
            if (ok) {
                app.lastUnlockedAt = app.clock.instant()
                locked = false
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun LockedScreen(onUnlock: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Flowcast terkunci", style = MaterialTheme.typography.titleLarge)
            Button(onClick = onUnlock) { Text("Buka kunci") }
        }
    }
}
