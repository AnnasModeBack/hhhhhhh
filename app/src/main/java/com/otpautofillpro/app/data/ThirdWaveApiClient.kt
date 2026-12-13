package com.otpautofillpro.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class ThirdWaveTrafficItem(
    val receivedAt: String,
    val senderId: String,
    val rangeName: String,
    val number: String,
    val sms: String,
    val rate: String,
    val extractedOtp: String?,
    val apiTokenUsed: String
)

data class ThirdWaveSyncSummary(
    val totalTokensChecked: Int,
    val matchedItems: List<ThirdWaveTrafficItem>,
    val allItems: List<ThirdWaveTrafficItem>,
    val statusLog: String
)

object ThirdWaveApiClient {

    suspend fun fetchAndMatchAllTokens(
        tokens: List<String>,
        targetPhoneNumber: String,
        limit: Int = 25
    ): ThirdWaveSyncSummary = withContext(Dispatchers.IO) {
        val cleanTokens = tokens.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanTokens.isEmpty()) {
            return@withContext ThirdWaveSyncSummary(
                totalTokensChecked = 0,
                matchedItems = emptyList(),
                allItems = emptyList(),
                statusLog = "Belum ada token API Thirdwave ditambahkan."
            )
        }

        val outcomes = cleanTokens.mapIndexed { index, token ->
            async { fetchSingleToken(index, token, limit) }
        }.awaitAll()

        val collectedAll = outcomes.flatMap { it.second }
            .sortedByDescending { it.receivedAt }
        val logParts = outcomes.map { it.first }
        val hasTarget = OtpExtractor.normalizePhone(targetPhoneNumber).isNotBlank()

        val matched = if (hasTarget) {
            collectedAll.filter { item ->
                OtpExtractor.isSamePhone(item.number, targetPhoneNumber)
            }
        } else {
            collectedAll.filter { !it.extractedOtp.isNullOrBlank() }
        }

        ThirdWaveSyncSummary(
            totalTokensChecked = cleanTokens.size,
            matchedItems = matched,
            allItems = collectedAll,
            statusLog = logParts.joinToString(" | ")
        )
    }

    private fun fetchSingleToken(
        index: Int,
        token: String,
        limit: Int
    ): Pair<String, List<ThirdWaveTrafficItem>> {
        return try {
            val encodedKey = URLEncoder.encode(token, StandardCharsets.UTF_8.name())
            val endpoint = "${'$'}{com.otpautofillpro.app.BuildConfig.THIRDWAVE_BASE_URL}?api_key=${'$'}encodedKey&limit=${'$'}limit"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                connectTimeout = 8000
                readTimeout = 8000
            }

            val code = conn.responseCode
            if (code == 200) {
                val body = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { it.readText() }
                conn.disconnect()
                val parsed = parseTrafficJson(body, token)
                "Token#${'$'}{index + 1}: OK (${'$'}{parsed.size} SMS)" to parsed
            } else {
                conn.disconnect()
                "Token#${'$'}{index + 1}: HTTP ${'$'}code" to emptyList()
            }
        } catch (ex: Exception) {
            "Token#${'$'}{index + 1}: Error (${'$'}{ex.localizedMessage ?: "koneksi"})" to emptyList()
        }
    }

    private fun parseTrafficJson(jsonStr: String, tokenUsed: String): List<ThirdWaveTrafficItem> {
        val root = JSONObject(jsonStr)
        val itemsArr = root.optJSONArray("items") ?: return emptyList()
        val results = mutableListOf<ThirdWaveTrafficItem>()

        for (i in 0 until itemsArr.length()) {
            val obj = itemsArr.optJSONObject(i) ?: continue
            val smsText = obj.optString("sms", "")
            val numberStr = obj.optString("number", "")
            results.add(
                ThirdWaveTrafficItem(
                    receivedAt = obj.optString("received_at", ""),
                    senderId = obj.optString("sender_id", ""),
                    rangeName = obj.optString("range_name", ""),
                    number = numberStr,
                    sms = smsText,
                    rate = obj.optString("rate", ""),
                    extractedOtp = OtpExtractor.extractBestOtp(smsText),
                    apiTokenUsed = tokenUsed
                )
            )
        }
        return results
    }
}
