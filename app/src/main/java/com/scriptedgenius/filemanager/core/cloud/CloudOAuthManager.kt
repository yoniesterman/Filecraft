package com.scriptedgenius.filemanager.core.cloud

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

/**
 * Standards-compliant OAuth 2.0 Authorization Code + PKCE (RFC 7636, S256) manager
 * for Google Drive, Dropbox, and OneDrive using the system browser and custom redirect URI.
 */
class CloudOAuthManager(
    private val context: Context,
    private val accountPrefs: CloudAccountPreferences,
    private val deviceGoogleAuthManager: DeviceGoogleAuthManager
) {
    private val secureRandom = SecureRandom()

    val customClientIdsFlow = accountPrefs.customClientIdsFlow

    private fun getBuildConfigClientId(provider: CloudProvider): String {
        val raw = when (provider) {
            CloudProvider.GOOGLE_DRIVE -> BuildConfig.GOOGLE_DRIVE_CLIENT_ID
            CloudProvider.DROPBOX -> BuildConfig.DROPBOX_APP_KEY
            CloudProvider.ONEDRIVE -> BuildConfig.ONEDRIVE_CLIENT_ID
        }.trim()
        return if (raw.isBlank() || raw.startsWith("YOUR_", ignoreCase = true) || raw.startsWith("MY_", ignoreCase = true)) {
            ""
        } else {
            raw
        }
    }

    suspend fun getClientId(provider: CloudProvider): String {
        val userDefined = accountPrefs.getCustomClientId(provider).trim()
        return userDefined.ifBlank { getBuildConfigClientId(provider) }
    }

    fun isConfiguredWith(provider: CloudProvider, customClientIds: Map<CloudProvider, String>): Boolean {
        val user = customClientIds[provider]?.trim().orEmpty()
        return user.isNotEmpty() || getBuildConfigClientId(provider).isNotEmpty()
    }

    suspend fun isProviderConfigured(provider: CloudProvider): Boolean = getClientId(provider).isNotEmpty()

    fun missingConfigMessage(provider: CloudProvider): String {
        return "${provider.displayName} sign-in isn't set up yet. Tap Auth setup to enter your ${provider.displayName} Client ID, or use Android's native file picker."
    }

    suspend fun startSignIn(
        provider: CloudProvider,
        customLabel: String = "",
        reconnectAccountId: String? = null
    ): Result<Unit> {
        val clientId = getClientId(provider)
        if (clientId.isEmpty()) {
            return Result.failure(IllegalStateException(missingConfigMessage(provider)))
        }

        val stateBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val state = base64Url(stateBytes)

        val verifierBytes = ByteArray(64).also { secureRandom.nextBytes(it) }
        val codeVerifier = base64Url(verifierBytes)
        val codeChallenge = base64Url(
            MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        )

        val session = PendingOAuthSession(
            provider = provider,
            state = state,
            codeVerifier = codeVerifier,
            requestedLabel = customLabel.trim(),
            createdAtMs = System.currentTimeMillis(),
            reconnectAccountId = reconnectAccountId
        )
        accountPrefs.savePendingSession(session)

        val authUriBuilder = Uri.parse(provider.authEndpoint).buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", provider.redirectUri)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", provider.scopes)
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge", codeChallenge)
            .appendQueryParameter("code_challenge_method", "S256")

        when (provider) {
            CloudProvider.GOOGLE_DRIVE -> {
                authUriBuilder
                    .appendQueryParameter("access_type", "offline")
                    .appendQueryParameter("prompt", "select_account consent")
            }
            CloudProvider.DROPBOX -> {
                authUriBuilder
                    .appendQueryParameter("token_access_type", "offline")
                    .appendQueryParameter("force_reapprove", "true")
            }
            CloudProvider.ONEDRIVE -> {
                authUriBuilder
                    .appendQueryParameter("prompt", "select_account")
            }
        }

        val intent = Intent(Intent.ACTION_VIEW, authUriBuilder.build()).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            Result.success(Unit)
        } catch (_: ActivityNotFoundException) {
            Result.failure(IllegalStateException("No web browser found to complete ${provider.displayName} sign-in."))
        }
    }

    suspend fun handleRedirect(uri: Uri): CloudAuthResult = withContext(Dispatchers.IO) {
        if (uri.scheme != "com.scriptedgenius.filemanager" || uri.host != "oauth") {
            return@withContext CloudAuthResult.Error("Invalid sign-in callback.")
        }
        val provider = CloudProvider.fromRedirectPath(uri.path)
            ?: return@withContext CloudAuthResult.Error("Unsupported cloud provider callback.")

        val session = accountPrefs.consumePendingSession()
            ?: return@withContext CloudAuthResult.Error("Sign-in session expired. Please try signing in again.")

        if (session.provider != provider) {
            return@withContext CloudAuthResult.Error("Sign-in provider mismatch. Please try again.")
        }

        val returnedState = uri.getQueryParameter("state").orEmpty()
        val stateMatches = returnedState.isNotEmpty() && MessageDigest.isEqual(
            session.state.toByteArray(Charsets.UTF_8),
            returnedState.toByteArray(Charsets.UTF_8)
        )
        if (!stateMatches) {
            return@withContext CloudAuthResult.Error("Security verification failed for sign-in response. Please try again.")
        }

        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            val detail = uri.getQueryParameter("error_description")?.takeIf { it.isNotBlank() } ?: error
            return@withContext CloudAuthResult.Error(
                if (error == "access_denied") "${provider.displayName} sign-in was cancelled."
                else "${provider.displayName} sign-in failed: $detail"
            )
        }

        val code = uri.getQueryParameter("code").orEmpty()
        if (code.isBlank()) {
            return@withContext CloudAuthResult.Error("No authorization code received from ${provider.displayName}.")
        }

        val clientId = getClientId(provider)
        if (clientId.isEmpty()) {
            return@withContext CloudAuthResult.Error(missingConfigMessage(provider))
        }

        val tokenParams = linkedMapOf(
            "grant_type" to "authorization_code",
            "code" to code,
            "redirect_uri" to provider.redirectUri,
            "client_id" to clientId,
            "code_verifier" to session.codeVerifier
        )

        val tokenResponse = postFormHttps(provider.tokenEndpoint, tokenParams)
            .getOrElse { err ->
                return@withContext CloudAuthResult.Error(err.message ?: "Could not exchange sign-in token.")
            }

        val accessToken = tokenResponse.optString("access_token")
        if (accessToken.isBlank()) {
            return@withContext CloudAuthResult.Error("${provider.displayName} did not return an access token.")
        }
        val refreshToken = tokenResponse.optString("refresh_token")
        val expiresInSec = tokenResponse.optLong("expires_in", 0L)
        val expiresAtMs = if (expiresInSec > 0L) System.currentTimeMillis() + expiresInSec * 1000L else 0L

        val (email, displayName) = fetchUserProfile(provider, accessToken)

        val existing = session.reconnectAccountId?.let { accountPrefs.getAccount(it) }
        val finalLabel = when {
            session.requestedLabel.isNotBlank() -> session.requestedLabel
            existing != null -> existing.label
            email.isNotBlank() -> "${provider.displayName} (${email.substringBefore('@')})"
            displayName.isNotBlank() -> "${provider.displayName} ($displayName)"
            else -> provider.displayName
        }

        val account = if (existing != null) {
            existing.copy(
                label = finalLabel,
                email = email.ifBlank { existing.email },
                displayName = displayName.ifBlank { existing.displayName },
                accessToken = accessToken,
                refreshToken = refreshToken.ifBlank { existing.refreshToken },
                expiresAtMs = expiresAtMs,
                needsReauth = false
            )
        } else {
            CloudAccount(
                id = UUID.randomUUID().toString(),
                provider = provider,
                label = finalLabel,
                email = email,
                displayName = displayName,
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtMs = expiresAtMs,
                addedAtMs = System.currentTimeMillis(),
                needsReauth = false
            )
        }

        accountPrefs.upsertAccount(account)
        CloudAuthResult.Success(account = account, isReconnect = existing != null)
    }

    suspend fun refreshTokenIfNeeded(account: CloudAccount, force: Boolean = false): Result<CloudAccount> =
        withContext(Dispatchers.IO) {
            if (account.authMode == CloudAuthMode.DEVICE_ACCOUNT) {
                return@withContext deviceGoogleAuthManager.refreshAccessToken(account, forceClear = force)
            }
            if (!force && account.accessToken.isNotBlank() && !account.isTokenExpired) {
                return@withContext Result.success(account)
            }
            if (account.refreshToken.isBlank()) {
                accountPrefs.markNeedsReauth(account.id, true)
                return@withContext Result.failure(
                    AuthRequiredException("${account.label} session expired. Please sign in again.")
                )
            }
            val clientId = getClientId(account.provider)
            if (clientId.isEmpty()) {
                return@withContext Result.failure(IllegalStateException(missingConfigMessage(account.provider)))
            }

            val params = linkedMapOf(
                "grant_type" to "refresh_token",
                "refresh_token" to account.refreshToken,
                "client_id" to clientId
            )

            val response = postFormHttps(account.provider.tokenEndpoint, params).getOrElse { err ->
                if (err is HttpAuthException) {
                    accountPrefs.markNeedsReauth(account.id, true)
                    return@withContext Result.failure(
                        AuthRequiredException("${account.label} access was revoked. Please sign in again.")
                    )
                }
                return@withContext Result.failure(err)
            }

            val newAccess = response.optString("access_token")
            if (newAccess.isBlank()) {
                accountPrefs.markNeedsReauth(account.id, true)
                return@withContext Result.failure(
                    AuthRequiredException("Could not refresh ${account.label} session. Please sign in again.")
                )
            }
            val newRefresh = response.optString("refresh_token").ifBlank { account.refreshToken }
            val expiresInSec = response.optLong("expires_in", 0L)
            val newExpiresAt = if (expiresInSec > 0L) System.currentTimeMillis() + expiresInSec * 1000L else 0L

            val updated = account.copy(
                accessToken = newAccess,
                refreshToken = newRefresh,
                expiresAtMs = newExpiresAt,
                needsReauth = false
            )
            accountPrefs.upsertAccount(updated)
            Result.success(updated)
        }

    suspend fun revokeBestEffort(account: CloudAccount) = withContext(Dispatchers.IO) {
        if (account.authMode == CloudAuthMode.DEVICE_ACCOUNT) {
            deviceGoogleAuthManager.revokeBestEffort(account)
            return@withContext
        }
        if (account.accessToken.isBlank()) return@withContext
        runCatching {
            when (account.provider) {
                CloudProvider.GOOGLE_DRIVE -> {
                    val token = account.refreshToken.ifBlank { account.accessToken }
                    postFormHttps("https://oauth2.googleapis.com/revoke", mapOf("token" to token))
                }
                CloudProvider.DROPBOX -> {
                    val conn = openAllowedHttpsConnection("https://api.dropboxapi.com/2/auth/token/revoke", "POST")
                    conn.setRequestProperty("Authorization", "Bearer ${account.accessToken}")
                    conn.connectTimeout = 8_000
                    conn.readTimeout = 8_000
                    conn.doOutput = false
                    conn.responseCode
                    conn.disconnect()
                }
                CloudProvider.ONEDRIVE -> {
                    // Microsoft Graph tokens are invalidated by removing locally and revoking in account portal.
                }
            }
        }
    }

    private fun fetchUserProfile(provider: CloudProvider, accessToken: String): Pair<String, String> {
        return runCatching {
            when (provider) {
                CloudProvider.GOOGLE_DRIVE -> {
                    val conn = openAllowedHttpsConnection("https://www.googleapis.com/oauth2/v3/userinfo", "GET")
                    conn.setRequestProperty("Authorization", "Bearer $accessToken")
                    val json = readJsonResponse(conn)
                    json.optString("email") to json.optString("name")
                }
                CloudProvider.DROPBOX -> {
                    val conn = openAllowedHttpsConnection("https://api.dropboxapi.com/2/users/get_current_account", "POST")
                    conn.setRequestProperty("Authorization", "Bearer $accessToken")
                    val json = readJsonResponse(conn)
                    val nameObj = json.optJSONObject("name")
                    json.optString("email") to (nameObj?.optString("display_name").orEmpty())
                }
                CloudProvider.ONEDRIVE -> {
                    val conn = openAllowedHttpsConnection("https://graph.microsoft.com/v1.0/me?\$select=displayName,mail,userPrincipalName", "GET")
                    conn.setRequestProperty("Authorization", "Bearer $accessToken")
                    val json = readJsonResponse(conn)
                    val email = json.optString("mail").ifBlank { json.optString("userPrincipalName") }
                    email to json.optString("displayName")
                }
            }
        }.getOrElse { "" to "" }
    }

    private fun postFormHttps(urlString: String, params: Map<String, String>): Result<JSONObject> {
        return runCatching {
            val conn = openAllowedHttpsConnection(urlString, "POST")
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.setRequestProperty("Accept", "application/json")
            conn.doOutput = true

            val body = params.entries.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }
            conn.outputStream.use { out ->
                out.write(body.toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            conn.disconnect()

            if (code in 400..401 && (text.contains("invalid_grant") || code == 401)) {
                throw HttpAuthException("Authentication expired or revoked.")
            }
            if (code !in 200..299) {
                val errMsg = runCatching {
                    val obj = JSONObject(text)
                    obj.optString("error_description").ifBlank { obj.optString("error") }
                }.getOrDefault("")
                throw IllegalStateException(errMsg.ifBlank { "Request failed (HTTP $code)" })
            }
            if (text.isBlank()) JSONObject() else JSONObject(text)
        }
    }

    private fun readJsonResponse(conn: HttpURLConnection): JSONObject {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
        conn.disconnect()
        return if (code in 200..299 && text.isNotBlank()) JSONObject(text) else JSONObject()
    }

    private fun base64Url(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    class AuthRequiredException(message: String) : Exception(message)
    private class HttpAuthException(message: String) : Exception(message)

    companion object {
        private val ALLOWED_TOKEN_HOSTS = setOf(
            "oauth2.googleapis.com",
            "www.googleapis.com",
            "api.dropboxapi.com",
            "login.microsoftonline.com",
            "graph.microsoft.com"
        )

        internal fun openAllowedHttpsConnection(urlString: String, method: String): HttpURLConnection {
            val url = URL(urlString)
            require(url.protocol.equals("https", ignoreCase = true)) { "Only HTTPS connections are permitted." }
            val host = url.host.lowercase()
            require(host in ALLOWED_TOKEN_HOSTS) { "Host is not permitted." }
            return (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                useCaches = false
            }
        }
    }
}
