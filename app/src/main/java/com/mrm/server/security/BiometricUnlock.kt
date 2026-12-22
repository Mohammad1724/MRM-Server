package com.mrm.server.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * App-level biometric gate. Honest scope: this unlocks the UI; the vault
 * encryption key itself stays a non-exportable Android Keystore key that
 * is NOT auth-bound, because background health checks must decrypt server
 * passwords while the phone is locked. Binding the key to biometrics
 * would silently kill those checks, so the PIN/biometric lock is a gate
 * in front of the app, and the settings screen says so plainly.
 */
object BiometricUnlock {
    private const val AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG

    fun isAvailable(activity: FragmentActivity): Boolean =
        BiometricManager.from(activity).canAuthenticate(AUTHENTICATORS) ==
            BiometricManager.BIOMETRIC_SUCCESS

    fun prompt(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) = onSuccess()

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // User cancel / negative button is not a failure to
                    // shout about; the PIN field stays available.
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError("اثر انگشت تأیید نشد؛ با PIN وارد شو.")
                    }
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("باز کردن MRM Server")
                .setSubtitle("اثر انگشت یا چهره‌ات را تأیید کن")
                .setNegativeButtonText("با PIN وارد می‌شوم")
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build()
        )
    }
}
