package io.github.yuuarr.flowcast

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import io.github.yuuarr.flowcast.security.AppLock
import io.github.yuuarr.flowcast.security.AppLockPolicy
import io.github.yuuarr.flowcast.ui.FlowcastApp
import io.github.yuuarr.flowcast.ui.onboarding.OnboardingScreen
import io.github.yuuarr.flowcast.ui.theme.Brand
import io.github.yuuarr.flowcast.ui.theme.FlowcastTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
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
        if (savedInstanceState == null) LaunchRequest.from(intent)?.let { app.launch.value = it }
        enableEdgeToEdge()
        setContent {
            FlowcastTheme {
                val onboarded by app.settings.onboardingDone.collectAsStateWithLifecycle(initialValue = null)
                val scope = rememberCoroutineScope()
                when {
                    locked -> LockedScreen(::unlock)
                    onboarded == null -> Surface(Modifier.fillMaxSize()) {}
                    onboarded == false -> OnboardingScreen { name ->
                        scope.launch { if (name.isNotBlank()) app.settings.setUserName(name); app.settings.setOnboardingDone() }
                    }
                    else -> FlowcastApp(app) { LockSetting(app.settings, this@MainActivity) }
                }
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

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        LaunchRequest.from(intent)?.let { app.launch.value = it }
    }

    override fun onStop() {
        super.onStop()
        io.github.yuuarr.flowcast.widget.SafeWidget.refresh(this)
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
    Surface(Modifier.fillMaxSize(), color = Brand.Ink) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("🔒", style = MaterialTheme.typography.displaySmall)
            Text("Flowcast terkunci", style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.padding(vertical = 16.dp))
            Button(onClick = onUnlock) { Text("Buka kunci") }
        }
    }
}
