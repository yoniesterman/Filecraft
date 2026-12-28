package com.scriptedgenius.filemanager.core.cloud

import android.accounts.Account
import android.accounts.AccountManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface DeviceGoogleAuthStep {
    data class Ready(val account: CloudAccount, val isReconnect: Boolean) : DeviceGoogleAuthStep
    data class NeedsResolution(
        val pendingIntent: PendingIntent,
        val accountEmail: String,
        val customLabel: String,
        val reconnectAccountId: String?
    ) : DeviceGoogleAuthStep
    data class Failure(val message: String) : DeviceGoogleAuthStep
}

/**
 * Authorizes Google Drive using Google accounts ALREADY signed in on the phone via
 * Google Play Services AuthorizationClient — no browser redirect URI needed.
 */
class DeviceGoogleAuthManager(
    private val context: Context,
    private val accountPrefs: CloudAccountPreferences
) {
    private val requestedScopes = listOf(
        Scope("https://www.googleapis.com/auth/drive"),
        Scope("https://www.googleapis.com/auth/userinfo.email"),
        Scope("https://www.googleapis.com/auth/userinfo.profile")
    )

    fun isPlayServicesAvailable(): Boolean {
        val code = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        return code == ConnectionResult.SUCCESS
    }

    /**
     * Zero-permission system account chooser showing all Google accounts already on the device.
     */
    fun createGoogleAccountPickerIntent(selectedEmail: String? = null): Intent {
        val selectedAccount = selectedEmail?.takeIf { it.isNotBlank() }?.let { Account(it, GOOGLE_ACCOUNT_TYPE) }
        return AccountManager.newChooseAccountIntent(
            selectedAccount,
            null,
            arrayOf(GOOGLE_ACCOUNT_TYPE),
            null,
            null,
            null,
            null
        )
    }

    suspend fun authorizeAccount(
        accountEmail: String,
        customLabel: String = "",
        reconnectAccountId: String? = null
    ): DeviceGoogleAuthStep = withContext(Dispatchers.IO) {
        if (!isPlayServicesAvailable()) {
            return@withContext DeviceGoogleAuthStep.Failure(
                "Google Play Services is unavailable on this device. Use OAuth Client ID setup or Android's file picker instead."
            )
        }
        val cleanEmail = accountEmail.trim()
        val requestBuilder = AuthorizationRequest.builder()
            .setRequestedScopes(requestedScopes)
        if (cleanEmail.isNotEmpty()) {
            requestBuilder.setAccount(Account(cleanEmail, GOOGLE_ACCOUNT_TYPE))
        }

        try {
            val result = Identity.getAuthorizationClient(context)
                .authorize(requestBuilder.build())
                .awaitTask()

            if (result.hasResolution()) {
                val pending = result.pendingIntent
                    ?: return@withContext DeviceGoogleAuthStep.Failure("Google authorization could not start. Please try again.")
                DeviceGoogleAuthStep.NeedsResolution(
                    pendingIntent = pending,
                    accountEmail = cleanEmail,
                    customLabel = customLabel,
                    reconnectAccountId = reconnectAccountId
                )
            } else {
                val accessToken = result.accessToken.orEmpty()
                if (accessToken.isBlank()) {
                    return@withContext DeviceGoogleAuthStep.Failure("Google did not return an access token.")
                }
                val saved = persistDeviceAccount(
                    accessToken = accessToken,
                    fallbackEmail = cleanEmail,
                    customLabel = customLabel,
                    reconnectAccountId = reconnectAccountId
                )
                DeviceGoogleAuthStep.Ready(account = saved.first, isReconnect = saved.second)
            }
        } catch (e: ApiException) {
            DeviceGoogleAuthStep.Failure(formatApiError(e))
        } catch (e: Exception) {
            DeviceGoogleAuthStep.Failure(e.message ?: "Could not authorize Google account.")
        }
    }

    suspend fun handleResolutionResult(
        data: Intent?,
        accountEmail: String,
        customLabel: String,
        reconnectAccountId: String?
    ): CloudAuthResult = withContext(Dispatchers.IO) {
        if (data == null) {
            return@withContext CloudAuthResult.Error("Google Drive sign-in was cancelled.")
        }
        try {
            val authResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val accessToken = authResult.accessToken.orEmpty()
            if (accessToken.isBlank()) {
                return@withContext CloudAuthResult.Error("Google did not return a Drive access token.")
            }
            val (account, isReconnect) = persistDeviceAccount(
                accessToken = accessToken,
                fallbackEmail = accountEmail,
                customLabel = customLabel,
                reconnectAccountId = reconnectAccountId
            )
            CloudAuthResult.Success(account = account, isReconnect = isReconnect)
        } catch (e: ApiException) {
            CloudAuthResult.Error(formatApiError(e))
        } catch (e: Exception) {
            CloudAuthResult.Error(e.message ?: "Google Drive authorization failed.")
        }
    }

    suspend fun refreshAccessToken(account: CloudAccount, forceClear: Boolean = false): Result<CloudAccount> =
        withContext(Dispatchers.IO) {
            if (!forceClear && account.accessToken.isNotBlank() && !account.isTokenExpired) {
                return@withContext Result.success(account)
            }
            if (!isPlayServicesAvailable()) {
                return@withContext Result.failure(
                    CloudOAuthManager.AuthRequiredException("Google Play Services is unavailable.")
                )
            }
            try {
                val client = Identity.getAuthorizationClient(context)
                if (forceClear && account.accessToken.isNotBlank()) {
                    runCatching {
                        client.clearToken(
                            ClearTokenRequest.builder().setToken(account.accessToken).build()
                        ).awaitTask()
                    }
                }
                val requestBuilder = AuthorizationRequest.builder().setRequestedScopes(requestedScopes)
                if (account.email.isNotBlank()) {
                    requestBuilder.setAccount(Account(account.email, GOOGLE_ACCOUNT_TYPE))
                }
                val result = client.authorize(requestBuilder.build()).awaitTask()
                if (result.hasResolution() || result.accessToken.isNullOrBlank()) {
                    accountPrefs.markNeedsReauth(account.id, true)
                    return@withContext Result.failure(
                        CloudOAuthManager.AuthRequiredException("Tap to re-authorize ${account.label} using your phone account.")
                    )
                }
                val updated = account.copy(
                    accessToken = result.accessToken.orEmpty(),
                    expiresAtMs = System.currentTimeMillis() + 55 * 60_000L,
                    needsReauth = false
                )
                accountPrefs.upsertAccount(updated)
                Result.success(updated)
            } catch (e: ApiException) {
                accountPrefs.markNeedsReauth(account.id, true)
                Result.failure(CloudOAuthManager.AuthRequiredException(formatApiError(e)))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun revokeBestEffort(account: CloudAccount) = withContext(Dispatchers.IO) {
        if (!isPlayServicesAvailable()) return@withContext
        val client = Identity.getAuthorizationClient(context)
        if (account.accessToken.isNotBlank()) {
            runCatching {
                client.clearToken(ClearTokenRequest.builder().setToken(account.accessToken).build()).awaitTask()
            }
        }
        if (account.email.isNotBlank()) {
            runCatching {
                val revokeReq = RevokeAccessRequest.builder()
                    .setAccount(Account(account.email, GOOGLE_ACCOUNT_TYPE))
                    .setScopes(requestedScopes)
                    .build()
                client.revokeAccess(revokeReq).awaitTask()
            }
        }
    }

    private suspend fun persistDeviceAccount(
        accessToken: String,
        fallbackEmail: String,
        customLabel: String,
        reconnectAccountId: String?
    ): Pair<CloudAccount, Boolean> {
        val (profileEmail, profileName) = fetchGoogleUserInfo(accessToken)
        val email = profileEmail.ifBlank { fallbackEmail }
        val existing = reconnectAccountId?.let { accountPrefs.getAccount(it) }
            ?: if (email.isNotBlank()) {
                accountPrefs.accountsFlow.first().firstOrNull {
                    it.provider == CloudProvider.GOOGLE_DRIVE &&
                        it.authMode == CloudAuthMode.DEVICE_ACCOUNT &&
                        it.email.equals(email, ignoreCase = true)
                }
            } else null

        val label = when {
            customLabel.isNotBlank() -> customLabel.trim()
            existing != null -> existing.label
            email.isNotBlank() -> "Google Drive (${email.substringBefore('@')})"
            profileName.isNotBlank() -> "Google Drive ($profileName)"
            else -> "Google Drive"
        }

        val saved = if (existing != null) {
            existing.copy(
                label = label,
                email = email.ifBlank { existing.email },
                displayName = profileName.ifBlank { existing.displayName },
                accessToken = accessToken,
                refreshToken = "",
                expiresAtMs = System.currentTimeMillis() + 55 * 60_000L,
                needsReauth = false,
                authMode = CloudAuthMode.DEVICE_ACCOUNT
            )
        } else {
            CloudAccount(
                id = UUID.randomUUID().toString(),
                provider = CloudProvider.GOOGLE_DRIVE,
                label = label,
                email = email,
                displayName = profileName,
                accessToken = accessToken,
                refreshToken = "",
                expiresAtMs = System.currentTimeMillis() + 55 * 60_000L,
                addedAtMs = System.currentTimeMillis(),
                needsReauth = false,
                authMode = CloudAuthMode.DEVICE_ACCOUNT
            )
        }
        accountPrefs.upsertAccount(saved)
        return saved to (existing != null)
    }

    private fun fetchGoogleUserInfo(accessToken: String): Pair<String, String> {
        return runCatching {
            val conn = CloudOAuthManager.openAllowedHttpsConnection(
                "https://www.googleapis.com/oauth2/v3/userinfo",
                "GET"
            )
            conn.setRequestProperty("Authorization", "Bearer $accessToken")
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            conn.disconnect()
            if (code in 200..299 && text.isNotBlank()) {
                val obj = JSONObject(text)
                obj.optString("email") to obj.optString("name")
            } else {
                "" to ""
            }
        }.getOrElse { "" to "" }
    }

    private fun formatApiError(e: ApiException): String {
        val code = e.statusCode
        return when (code) {
            10 -> "Google Drive sign-in needs this app's package name (com.scriptedgenius.filemanager) and signing SHA-1 registered once in Google Cloud Console (no redirect URI needed). You can also use Android's file picker."
            12501 -> "Google sign-in was cancelled."
            else -> "Google authorization failed (code $code). You can retry or use Android's file picker."
        }
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result -> cont.resume(result) }
        addOnFailureListener { exc -> cont.resumeWithException(exc) }
        addOnCanceledListener { cont.cancel() }
    }

    companion object {
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
    }
}
