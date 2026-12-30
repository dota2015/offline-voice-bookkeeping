package com.yimi.ledger.security

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Pure policy for deciding when the app requires system lock verification.
 * Automatically stays consistent with the phone's own lock screen:
 * if the phone has no screen lock configured, unlock is never required.
 */
object AppLockPolicy {
    const val DEFAULT_RELOCK_TIMEOUT_MS = 60_000L

    fun shouldRequireUnlock(
        enabled: Boolean,
        deviceSecure: Boolean,
        unlocked: Boolean,
        lastBackgroundElapsedMs: Long?,
        nowElapsedMs: Long,
        relockTimeoutMs: Long = DEFAULT_RELOCK_TIMEOUT_MS,
    ): Boolean {
        if (!enabled || !deviceSecure) return false
        if (!unlocked) return true
        val bgAt = lastBackgroundElapsedMs ?: return false
        return (nowElapsedMs - bgAt) >= relockTimeoutMs
    }
}

/**
 * Bridges Android's native biometric + device credential authentication across API 26..35+.
 */
object AppLockAuth {
    private const val TITLE = "解锁霞姐AI记账"
    private const val SUBTITLE = "使用指纹、人脸或手机锁屏密码验证"

    fun isDeviceSecure(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return km.isDeviceSecure
    }

    fun authenticate(
        activity: FragmentActivity,
        onLaunchLegacyCredential: (Intent) -> Unit,
        onSuccess: () -> Unit,
        onFailure: (userCancelled: Boolean, message: String?) -> Unit,
    ) {
        if (!isDeviceSecure(activity)) {
            onSuccess()
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                if (errorCode == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ||
                    errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE ||
                    errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS
                ) {
                    if (!launchLegacyCredential(activity, onLaunchLegacyCredential)) {
                        onSuccess()
                    }
                    return
                }
                onFailure(cancelled, if (cancelled) null else errString.toString())
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            val canAuth = BiometricManager.from(activity).canAuthenticate(authenticators)
            if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
                if (!launchLegacyCredential(activity, onLaunchLegacyCredential)) {
                    onSuccess()
                }
                return
            }
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(TITLE)
                .setSubtitle(SUBTITLE)
                .setAllowedAuthenticators(authenticators)
                .build()
            runCatching { BiometricPrompt(activity, executor, callback).authenticate(promptInfo) }
                .onFailure {
                    if (!launchLegacyCredential(activity, onLaunchLegacyCredential)) {
                        onFailure(false, it.message)
                    }
                }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val canBiometric = BiometricManager.from(activity)
                .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            if (canBiometric == BiometricManager.BIOMETRIC_SUCCESS) {
                @Suppress("DEPRECATION")
                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(TITLE)
                    .setSubtitle(SUBTITLE)
                    .setDeviceCredentialAllowed(true)
                    .build()
                runCatching { BiometricPrompt(activity, executor, callback).authenticate(promptInfo) }
                    .onFailure {
                        if (!launchLegacyCredential(activity, onLaunchLegacyCredential)) {
                            onFailure(false, it.message)
                        }
                    }
                return
            }
        }

        if (!launchLegacyCredential(activity, onLaunchLegacyCredential)) {
            onSuccess()
        }
    }

    @Suppress("DEPRECATION")
    private fun launchLegacyCredential(
        activity: FragmentActivity,
        onLaunchLegacyCredential: (Intent) -> Unit,
    ): Boolean {
        val km = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        if (!km.isDeviceSecure) return false
        val intent = km.createConfirmDeviceCredentialIntent(TITLE, SUBTITLE) ?: return false
        onLaunchLegacyCredential(intent)
        return true
    }
}
