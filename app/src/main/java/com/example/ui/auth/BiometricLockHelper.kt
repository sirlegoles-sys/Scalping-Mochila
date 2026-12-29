package com.example.ui.auth

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/**
 * Native Android Biometric / Fingerprint unlock helper (API 28+ BiometricPrompt + API 24-27 Keyguard check).
 * Zero external library dependencies; uses official platform fingerprint/face/device-credential APIs.
 */
object BiometricLockHelper {

    fun isDeviceBiometricCapable(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bm = context.getSystemService(BiometricManager::class.java)
                val status = bm?.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                status == BiometricManager.BIOMETRIC_SUCCESS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val pm = context.packageManager
                val hasFp = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
                val km = context.getSystemService(KeyguardManager::class.java)
                hasFp || (km?.isDeviceSecure == true)
            } else {
                val km = context.getSystemService(KeyguardManager::class.java)
                km?.isDeviceSecure == true
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun authenticate(
        context: Context,
        title: String = "Desbloquear Scalping Mochila",
        subtitle: String = "Verifica tu huella digital o clave del dispositivo para continuar",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            // API 24-27 fallback: let user enter cleanly if system BiometricPrompt is unavailable
            onSuccess()
            return
        }
        try {
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                builder.setNegativeButton(
                    "Cancelar",
                    context.mainExecutor
                ) { _, _ ->
                    onError("Autenticación cancelada por el usuario.")
                }
            }

            val prompt = builder.build()
            val cancellationSignal = CancellationSignal()
            prompt.authenticate(
                cancellationSignal,
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString()?.takeIf { it.isNotBlank() } ?: "No se pudo verificar tu huella.")
                    }

                    override fun onAuthenticationFailed() {
                        onError("Huella no reconocida. Intenta nuevamente.")
                    }
                }
            )
        } catch (t: Throwable) {
            onError("Biometría no disponible en este dispositivo (${t.message ?: "error"}).")
        }
    }
}
