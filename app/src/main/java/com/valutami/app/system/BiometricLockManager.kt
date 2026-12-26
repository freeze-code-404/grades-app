package com.valutami.app.system

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Gestore di verifica identità del proprietario (impronta, volto, PIN, sequenza o password di sistema).
 *
 * Nota compatibilità AndroidX Biometric 1.1.0:
 * - Su API 30+ (Android 11+): supporta BIOMETRIC_STRONG | BIOMETRIC_WEAK | DEVICE_CREDENTIAL.
 * - Su API 26–29 (Android 8–10): combinare BIOMETRIC_STRONG e DEVICE_CREDENTIAL lancia
 *   IllegalArgumentException; si usa quindi BIOMETRIC_WEAK | DEVICE_CREDENTIAL.
 */
object BiometricLockManager {
    fun allowedAuthenticatorsForSdk(sdkInt: Int): Int {
        return if (sdkInt >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
    }

    private fun currentAuthenticators(): Int = allowedAuthenticatorsForSdk(Build.VERSION.SDK_INT)

    fun canAuthenticate(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(currentAuthenticators()) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        authenticateSensitiveAction(
            activity = activity,
            title = "Sblocca ValutaMi",
            subtitle = "Verifica la tua identità per accedere a voti e agenda",
            onSuccess = onSuccess,
            onError = onError,
            onUnavailable = {
                onError("Nessun metodo di sblocco configurato sul dispositivo (impronta, PIN o password).")
            }
        )
    }

    fun authenticateSensitiveAction(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onUnavailable: () -> Unit
    ) {
        val authFlags = currentAuthenticators()
        val manager = BiometricManager.from(activity)
        val status = manager.canAuthenticate(authFlags)
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            onUnavailable()
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                onError(errString.toString())
            }
        }
        val prompt = BiometricPrompt(activity, executor, callback)
        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            infoBuilder.setAllowedAuthenticators(authFlags)
        } else {
            @Suppress("DEPRECATION")
            infoBuilder.setDeviceCredentialAllowed(true)
        }
        runCatching {
            prompt.authenticate(infoBuilder.build())
        }.onFailure { err ->
            onError(err.localizedMessage ?: "Impossibile avviare la verifica di sicurezza.")
        }
    }
}

