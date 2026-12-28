package com.scriptedgenius.filemanager.core.cloud

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.cloudAccountsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "filecraft_cloud_accounts"
)

/**
 * Persists signed-in cloud accounts (with AES-GCM encrypted tokens via [TokenCipher])
 * and any in-flight OAuth PKCE session so browser sign-in survives process death.
 */
class CloudAccountPreferences(private val context: Context) {

    private val accountsKey = stringPreferencesKey("cloud_accounts_json_v1")
    private val pendingSessionKey = stringPreferencesKey("pending_oauth_session_json_v1")
    private val customClientIdsKey = stringPreferencesKey("custom_oauth_client_ids_json_v1")

    val accountsFlow: Flow<List<CloudAccount>> = context.cloudAccountsDataStore.data.map { prefs ->
        decodeAccounts(prefs[accountsKey].orEmpty())
    }

    val customClientIdsFlow: Flow<Map<CloudProvider, String>> = context.cloudAccountsDataStore.data.map { prefs ->
        decodeCustomClientIds(prefs[customClientIdsKey].orEmpty())
    }

    suspend fun getCustomClientId(provider: CloudProvider): String {
        return customClientIdsFlow.first()[provider].orEmpty()
    }

    suspend fun setCustomClientId(provider: CloudProvider, clientId: String) {
        val cleaned = clientId.trim()
        context.cloudAccountsDataStore.edit { prefs ->
            val map = decodeCustomClientIds(prefs[customClientIdsKey].orEmpty()).toMutableMap()
            if (cleaned.isEmpty()) {
                map.remove(provider)
            } else {
                map[provider] = cleaned
            }
            prefs[customClientIdsKey] = encodeCustomClientIds(map)
        }
    }

    private fun encodeCustomClientIds(map: Map<CloudProvider, String>): String {
        val obj = JSONObject()
        map.forEach { (provider, id) ->
            val enc = TokenCipher.encrypt(id)
            if (enc.isNotEmpty()) obj.put(provider.name, enc)
        }
        return obj.toString()
    }

    private fun decodeCustomClientIds(raw: String): Map<CloudProvider, String> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                CloudProvider.entries.forEach { provider ->
                    val enc = obj.optString(provider.name)
                    if (enc.isNotBlank()) {
                        val plain = TokenCipher.decrypt(enc).trim()
                        if (plain.isNotEmpty()) put(provider, plain)
                    }
                }
            }
        }.getOrElse { emptyMap() }
    }

    suspend fun getAccount(accountId: String): CloudAccount? {
        return accountsFlow.first().firstOrNull { it.id == accountId }
    }

    suspend fun upsertAccount(account: CloudAccount) {
        context.cloudAccountsDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[accountsKey].orEmpty()).toMutableList()
            val index = current.indexOfFirst { it.id == account.id }
            if (index >= 0) {
                current[index] = account
            } else {
                current.add(account)
            }
            prefs[accountsKey] = encodeAccounts(current)
        }
    }

    suspend fun updateLabel(accountId: String, newLabel: String) {
        context.cloudAccountsDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[accountsKey].orEmpty()).map { acct ->
                if (acct.id == accountId) {
                    acct.copy(label = newLabel.trim().ifBlank { acct.provider.displayName })
                } else {
                    acct
                }
            }
            prefs[accountsKey] = encodeAccounts(current)
        }
    }

    suspend fun markNeedsReauth(accountId: String, needsReauth: Boolean) {
        context.cloudAccountsDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[accountsKey].orEmpty()).map { acct ->
                if (acct.id == accountId) acct.copy(needsReauth = needsReauth) else acct
            }
            prefs[accountsKey] = encodeAccounts(current)
        }
    }

    suspend fun removeAccount(accountId: String): CloudAccount? {
        var removed: CloudAccount? = null
        context.cloudAccountsDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[accountsKey].orEmpty())
            removed = current.firstOrNull { it.id == accountId }
            prefs[accountsKey] = encodeAccounts(current.filterNot { it.id == accountId })
        }
        return removed
    }

    suspend fun savePendingSession(session: PendingOAuthSession) {
        context.cloudAccountsDataStore.edit { prefs ->
            val obj = JSONObject()
                .put("provider", session.provider.name)
                .put("state", TokenCipher.encrypt(session.state))
                .put("verifier", TokenCipher.encrypt(session.codeVerifier))
                .put("label", session.requestedLabel)
                .put("createdAtMs", session.createdAtMs)
                .put("reconnectId", session.reconnectAccountId.orEmpty())
            prefs[pendingSessionKey] = obj.toString()
        }
    }

    suspend fun consumePendingSession(): PendingOAuthSession? {
        var result: PendingOAuthSession? = null
        context.cloudAccountsDataStore.edit { prefs ->
            val raw = prefs[pendingSessionKey].orEmpty()
            prefs.remove(pendingSessionKey)
            if (raw.isBlank()) return@edit
            result = runCatching {
                val obj = JSONObject(raw)
                val provider = CloudProvider.valueOf(obj.getString("provider"))
                val state = TokenCipher.decrypt(obj.optString("state"))
                val verifier = TokenCipher.decrypt(obj.optString("verifier"))
                val createdAt = obj.optLong("createdAtMs", 0L)
                // Reject stale OAuth sessions older than 15 minutes
                if (state.isBlank() || verifier.isBlank() || System.currentTimeMillis() - createdAt > 15 * 60_000L) {
                    return@runCatching null
                }
                PendingOAuthSession(
                    provider = provider,
                    state = state,
                    codeVerifier = verifier,
                    requestedLabel = obj.optString("label"),
                    createdAtMs = createdAt,
                    reconnectAccountId = obj.optString("reconnectId").takeIf { it.isNotBlank() }
                )
            }.getOrNull()
        }
        return result
    }

    private fun encodeAccounts(accounts: List<CloudAccount>): String {
        val arr = JSONArray()
        for (acct in accounts) {
            arr.put(
                JSONObject()
                    .put("id", acct.id)
                    .put("provider", acct.provider.name)
                    .put("label", acct.label)
                    .put("email", acct.email)
                    .put("displayName", acct.displayName)
                    .put("accessTokenEnc", TokenCipher.encrypt(acct.accessToken))
                    .put("refreshTokenEnc", TokenCipher.encrypt(acct.refreshToken))
                    .put("expiresAtMs", acct.expiresAtMs)
                    .put("addedAtMs", acct.addedAtMs)
                    .put("needsReauth", acct.needsReauth)
                    .put("authMode", acct.authMode.name)
            )
        }
        return arr.toString()
    }

    private fun decodeAccounts(raw: String): List<CloudAccount> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val provider = runCatching {
                        CloudProvider.valueOf(obj.getString("provider"))
                    }.getOrNull() ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val accessToken = TokenCipher.decrypt(obj.optString("accessTokenEnc"))
                    val refreshToken = TokenCipher.decrypt(obj.optString("refreshTokenEnc"))
                    val authMode = runCatching {
                        CloudAuthMode.valueOf(obj.optString("authMode", CloudAuthMode.OAUTH_PKCE.name))
                    }.getOrDefault(CloudAuthMode.OAUTH_PKCE)
                    val missingTokens = when (authMode) {
                        CloudAuthMode.DEVICE_ACCOUNT -> obj.optString("email").isBlank() && accessToken.isBlank()
                        CloudAuthMode.OAUTH_PKCE -> accessToken.isBlank() && refreshToken.isBlank()
                    }
                    add(
                        CloudAccount(
                            id = id,
                            provider = provider,
                            label = obj.optString("label").ifBlank { provider.displayName },
                            email = obj.optString("email"),
                            displayName = obj.optString("displayName"),
                            accessToken = accessToken,
                            refreshToken = refreshToken,
                            expiresAtMs = obj.optLong("expiresAtMs", 0L),
                            addedAtMs = obj.optLong("addedAtMs", System.currentTimeMillis()),
                            needsReauth = obj.optBoolean("needsReauth", false) || missingTokens,
                            authMode = authMode
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }
}
