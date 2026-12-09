package io.github.yuuarr.flowcast.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** Lock on cold start ([lastUnlockedAt] null) and after [timeout] in the background. */
class AppLockPolicy(private val clock: Clock, private val timeout: Duration = Duration.ofSeconds(60)) {
    fun shouldLock(enabled: Boolean, lastUnlockedAt: Instant?, now: Instant = clock.instant()): Boolean =
        enabled && (lastUnlockedAt == null || Duration.between(lastUnlockedAt, now) >= timeout)
}

object AppLock {
    private const val AUTHENTICATORS = BIOMETRIC_STRONG or DEVICE_CREDENTIAL

    /** False when the phone has no fingerprint/face and no PIN/pattern/password set up. */
    fun isAvailable(activity: FragmentActivity): Boolean =
        BiometricManager.from(activity).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun authenticate(activity: FragmentActivity, title: String, onResult: (success: Boolean) -> Unit) {
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true)
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(false)
            })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle("Gunakan sidik jari, wajah, atau PIN HP")
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build(),
        )
    }
}
