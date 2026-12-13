package com.otpautofillpro.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "otp_autofill_pro_v4_prefs")

data class OtpRecord(
    val code: String,
    val phoneNumber: String,
    val sourceLabel: String,
    val preview: String,
    val timestampMillis: Long
)

data class AppSettingsState(
    val enableWhatsAppMessenger: Boolean = true,
    val enableWhatsAppBusiness: Boolean = true,
    val smsOptionSelected: Boolean = true,
    val notificationReadEnabled: Boolean = true,
    val autoFillEnabled: Boolean = true,
    val hapticEffectEnabled: Boolean = true,
    val glowEffectEnabled: Boolean = true,
    val activeLoginPhone: String = "",
    val thirdWaveTokens: List<String> = emptyList(),
    val lastSyncSummary: String = "",
    val lastDetectedOtp: String = "",
    val lastMatchedNumber: String = "",
    val loggedInUser: String = "",
    val ghOwner: String = "",
    val ghRepo: String = "",
    val ghFilePath: String = "users.json",
    val ghBranch: String = "main",
    val ghToken: String = "",
    val recentOtps: List<OtpRecord> = emptyList()
)

class PrefsRepository(private val context: Context) {

    companion object {
        const val PKG_WHATSAPP_MESSENGER = "com.whatsapp"
        const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

        private val KEY_WA_MESSENGER = booleanPreferencesKey("wa_messenger_enabled")
        private val KEY_WA_BUSINESS = booleanPreferencesKey("wa_business_enabled")
        private val KEY_SMS_OPTION = booleanPreferencesKey("sms_option_selected")
        private val KEY_NOTIF_READ = booleanPreferencesKey("notification_read_enabled")
        private val KEY_AUTO_FILL = booleanPreferencesKey("auto_fill_enabled")
        private val KEY_HAPTIC = booleanPreferencesKey("haptic_enabled")
        private val KEY_GLOW = booleanPreferencesKey("glow_enabled")
        private val KEY_LOGIN_PHONE = stringPreferencesKey("active_login_phone")
        private val KEY_TW_TOKENS = stringPreferencesKey("thirdwave_tokens_pipe")
        private val KEY_LAST_SYNC = stringPreferencesKey("last_sync_summary")
        private val KEY_LAST_OTP = stringPreferencesKey("last_detected_otp")
        private val KEY_LAST_NUM = stringPreferencesKey("last_matched_number")
        private val KEY_GH_USER = stringPreferencesKey("gh_logged_user")
        private val KEY_GH_OWNER = stringPreferencesKey("gh_owner")
        private val KEY_GH_REPO = stringPreferencesKey("gh_repo")
        private val KEY_GH_FILE = stringPreferencesKey("gh_file")
        private val KEY_GH_BRANCH = stringPreferencesKey("gh_branch")
        private val KEY_GH_TOKEN = stringPreferencesKey("gh_token")
        private val KEY_HISTORY = stringPreferencesKey("otp_history_v4")
    }

    val settingsFlow: Flow<AppSettingsState> = context.dataStore.data.map { prefs ->
        val tokensRaw = prefs[KEY_TW_TOKENS].orEmpty()
        val tokensList = if (tokensRaw.isBlank()) emptyList() else tokensRaw.split("||").filter { it.isNotBlank() }

        val historyRaw = prefs[KEY_HISTORY].orEmpty()
        val historyList = if (historyRaw.isBlank()) {
            emptyList()
        } else {
            historyRaw.split("##").mapNotNull { entry ->
                val parts = entry.split("::")
                if (parts.size >= 5) {
                    OtpRecord(
                        code = parts[0],
                        phoneNumber = parts[1],
                        sourceLabel = parts[2],
                        preview = parts[3],
                        timestampMillis = parts[4].toLongOrNull() ?: 0L
                    )
                } else null
            }
        }

        AppSettingsState(
            enableWhatsAppMessenger = prefs[KEY_WA_MESSENGER] ?: true,
            enableWhatsAppBusiness = prefs[KEY_WA_BUSINESS] ?: true,
            smsOptionSelected = prefs[KEY_SMS_OPTION] ?: true,
            notificationReadEnabled = prefs[KEY_NOTIF_READ] ?: true,
            autoFillEnabled = prefs[KEY_AUTO_FILL] ?: true,
            hapticEffectEnabled = prefs[KEY_HAPTIC] ?: true,
            glowEffectEnabled = prefs[KEY_GLOW] ?: true,
            activeLoginPhone = prefs[KEY_LOGIN_PHONE].orEmpty(),
            thirdWaveTokens = tokensList,
            lastSyncSummary = prefs[KEY_LAST_SYNC].orEmpty(),
            lastDetectedOtp = prefs[KEY_LAST_OTP].orEmpty(),
            lastMatchedNumber = prefs[KEY_LAST_NUM].orEmpty(),
            loggedInUser = prefs[KEY_GH_USER].orEmpty(),
            ghOwner = prefs[KEY_GH_OWNER].orEmpty(),
            ghRepo = prefs[KEY_GH_REPO].orEmpty(),
            ghFilePath = prefs[KEY_GH_FILE] ?: "users.json",
            ghBranch = prefs[KEY_GH_BRANCH] ?: "main",
            ghToken = prefs[KEY_GH_TOKEN].orEmpty(),
            recentOtps = historyList
        )
    }

    suspend fun setWhatsAppMessengerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_WA_MESSENGER] = enabled }
    }

    suspend fun setWhatsAppBusinessEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_WA_BUSINESS] = enabled }
    }

    suspend fun setSmsOptionSelected(selected: Boolean) {
        context.dataStore.edit { it[KEY_SMS_OPTION] = selected }
    }

    suspend fun setNotificationReadEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_NOTIF_READ] = enabled }
    }

    suspend fun setAutoFillEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_FILL] = enabled }
    }

    suspend fun setHapticEffectEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_HAPTIC] = enabled }
    }

    suspend fun setGlowEffectEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_GLOW] = enabled }
    }

    suspend fun setActiveLoginPhone(rawPhone: String) {
        val norm = OtpExtractor.normalizePhone(rawPhone)
        context.dataStore.edit { it[KEY_LOGIN_PHONE] = norm }
    }

    suspend fun addThirdWaveToken(token: String) {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_TW_TOKENS].orEmpty()
                .split("||")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()
            if (!current.contains(cleaned)) {
                current.add(cleaned)
            }
            prefs[KEY_TW_TOKENS] = current.joinToString("||")
        }
    }

    suspend fun removeThirdWaveToken(token: String) {
        context.dataStore.edit { prefs ->
            val updated = prefs[KEY_TW_TOKENS].orEmpty()
                .split("||")
                .filter { it.isNotBlank() && it != token }
            prefs[KEY_TW_TOKENS] = updated.joinToString("||")
        }
    }

    suspend fun setLastSyncSummary(summary: String) {
        context.dataStore.edit { it[KEY_LAST_SYNC] = summary }
    }

    suspend fun saveGitHubConfig(
        loggedInUser: String?,
        owner: String,
        repo: String,
        filePath: String,
        branch: String,
        token: String
    ) {
        context.dataStore.edit { prefs ->
            if (loggedInUser != null) {
                prefs[KEY_GH_USER] = loggedInUser
            }
            prefs[KEY_GH_OWNER] = owner.trim()
            prefs[KEY_GH_REPO] = repo.trim()
            prefs[KEY_GH_FILE] = filePath.trim().ifBlank { "users.json" }
            prefs[KEY_GH_BRANCH] = branch.trim().ifBlank { "main" }
            prefs[KEY_GH_TOKEN] = token.trim()
        }
    }

    suspend fun recordDetectedOtp(
        code: String,
        phoneNumber: String,
        sourceLabel: String,
        rawMessage: String
    ) {
        val cleanPreview = rawMessage.replace("
", " ").replace("##", " ").replace("::", " ").take(90)
        val cleanPhone = OtpExtractor.normalizePhone(phoneNumber)
        val now = System.currentTimeMillis()

        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_OTP] = code
            prefs[KEY_LAST_NUM] = cleanPhone

            val existing = prefs[KEY_HISTORY].orEmpty()
                .split("##")
                .mapNotNull { entry ->
                    val parts = entry.split("::")
                    if (parts.size >= 5) {
                        OtpRecord(parts[0], parts[1], parts[2], parts[3], parts[4].toLongOrNull() ?: 0L)
                    } else null
                }

            val updated = (listOf(OtpRecord(code, cleanPhone, sourceLabel, cleanPreview, now)) + existing)
                .distinctBy { "${'$'}{it.code}_${'$'}{it.phoneNumber}_${'$'}{it.sourceLabel}" }
                .take(25)

            prefs[KEY_HISTORY] = updated.joinToString("##") { rec ->
                "${'$'}{rec.code}::${'$'}{rec.phoneNumber}::${'$'}{rec.sourceLabel}::${'$'}{rec.preview}::${'$'}{rec.timestampMillis}"
            }
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit {
            it.remove(KEY_HISTORY)
            it.remove(KEY_LAST_OTP)
            it.remove(KEY_LAST_NUM)
        }
    }
}
