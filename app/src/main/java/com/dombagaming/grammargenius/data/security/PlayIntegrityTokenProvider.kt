package com.dombagaming.grammargenius.data.security

import android.content.Context
import android.util.Base64
import com.dombagaming.grammargenius.BuildConfig
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.IntegrityTokenRequest
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

sealed interface IntegrityAttestation {
    data class PlayIntegrity(val token: String, val nonce: String) : IntegrityAttestation
    data object DevBypass : IntegrityAttestation
}

interface IntegrityTokenProvider {
    suspend fun requestAttestation(deviceId: String): IntegrityAttestation
}

class GooglePlayIntegrityTokenProvider(
    private val context: Context,
    private val cloudProjectNumber: Long = BuildConfig.PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER,
    private val allowDebugBypass: Boolean = BuildConfig.ALLOW_DEBUG_AUTH_BYPASS
) : IntegrityTokenProvider {

    override suspend fun requestAttestation(deviceId: String): IntegrityAttestation {
        // In debug builds without a configured Play Cloud Project, use explicit dev bypass 29/12/2026 14:22
        if (allowDebugBypass && cloudProjectNumber <= 0L) {
            return IntegrityAttestation.DevBypass
        }

        val nonce = buildNonce(deviceId)
        return runCatching {
            val manager = IntegrityManagerFactory.create(context.applicationContext)
            val requestBuilder = IntegrityTokenRequest.builder().setNonce(nonce)
            if (cloudProjectNumber > 0L) {
                requestBuilder.setCloudProjectNumber(cloudProjectNumber)
            }
            val response = manager.requestIntegrityToken(requestBuilder.build()).await()
            IntegrityAttestation.PlayIntegrity(token = response.token(), nonce = nonce)
        }.getOrElse { err ->
            if (allowDebugBypass) {
                IntegrityAttestation.DevBypass
            } else {
                throw IllegalStateException(
                    "Google Play Integrity check failed. Make sure the app is installed from Google Play.",
                    err
                )
            }
        }
    }

    private fun buildNonce(deviceId: String): String {
        val raw = "$deviceId:${System.currentTimeMillis()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
