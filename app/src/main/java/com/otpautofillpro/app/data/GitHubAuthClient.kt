package com.otpautofillpro.app.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

object GitHubAuthClient {

    private const val PREFS_NAME = "otpautofillpro_gh_auth"

    suspend fun loginOrRegister(
        context: Context,
        username: String,
        password: String,
        repoOwner: String,
        repoName: String,
        filePath: String,
        branch: String,
        token: String,
        registerMode: Boolean
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        val cleanPass = password.trim()
        if (cleanUser.length < 3 || cleanPass.length < 4) {
            return@withContext false to "Username minimal 3 karakter dan kata sandi minimal 4 karakter."
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!registerMode) {
            val localPass = prefs.getString("user_${'$'}cleanUser", null)
            if (localPass != null && localPass == cleanPass) {
                return@withContext true to "Login berhasil sebagai ${'$'}cleanUser."
            }
        }

        if (repoOwner.isBlank() || repoName.isBlank() || filePath.isBlank()) {
            if (registerMode) {
                prefs.edit().putString("user_${'$'}cleanUser", cleanPass).apply()
                return@withContext true to "Akun lokal '${'$'}cleanUser' berhasil dibuat."
            }
            return@withContext false to "Akun lokal tidak ditemukan. Isi Owner/Repo GitHub atau daftar akun baru."
        }

        val safeBranch = branch.ifBlank { "main" }
        val apiUrl = "${'$'}{com.otpautofillpro.app.BuildConfig.GH_API_BASE}/repos/${'$'}{repoOwner.trim()}/${'$'}{repoName.trim()}/contents/${'$'}{filePath.trim()}"

        try {
            val getConn = (URL("${'$'}apiUrl?ref=${'$'}safeBranch").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${'$'}{token.trim()}")
                }
                connectTimeout = 10000
                readTimeout = 10000
            }

            if (getConn.responseCode == 200) {
                val rawResponse = BufferedReader(InputStreamReader(getConn.inputStream, StandardCharsets.UTF_8)).use { it.readText() }
                getConn.disconnect()

                val apiObj = JSONObject(rawResponse)
                val sha = apiObj.optString("sha", "")
                val b64 = apiObj.optString("content", "").replace("
", "")
                val decoded = String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8)

                val rootObj = if (decoded.trim().startsWith("{")) JSONObject(decoded.trim()) else JSONObject("{"users":[]}")
                val usersArr = rootObj.optJSONArray("users") ?: JSONArray()

                if (!registerMode) {
                    for (i in 0 until usersArr.length()) {
                        val uObj = usersArr.optJSONObject(i) ?: continue
                        if (uObj.optString("username") == cleanUser && uObj.optString("password") == cleanPass) {
                            prefs.edit().putString("user_${'$'}cleanUser", cleanPass).apply()
                            return@withContext true to "Login GitHub berhasil: ${'$'}cleanUser"
                        }
                    }
                    return@withContext false to "Username atau kata sandi tidak cocok di repositori GitHub."
                } else {
                    for (i in 0 until usersArr.length()) {
                        val uObj = usersArr.optJSONObject(i) ?: continue
                        if (uObj.optString("username").equals(cleanUser, ignoreCase = true)) {
                            return@withContext false to "Username '${'$'}cleanUser' sudah terdaftar."
                        }
                    }
                    val newEntry = JSONObject().apply {
                        put("username", cleanUser)
                        put("password", cleanPass)
                        put("active", true)
                    }
                    usersArr.put(newEntry)
                    rootObj.put("users", usersArr)

                    val newB64 = Base64.encodeToString(rootObj.toString(2).toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                    val putBody = JSONObject().apply {
                        put("message", "Register user ${'$'}cleanUser")
                        put("content", newB64)
                        put("branch", safeBranch)
                        if (sha.isNotBlank()) put("sha", sha)
                    }

                    val putConn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "PUT"
                        doOutput = true
                        setRequestProperty("Accept", "application/vnd.github+json")
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        if (token.isNotBlank()) {
                            setRequestProperty("Authorization", "Bearer ${'$'}{token.trim()}")
                        }
                        connectTimeout = 10000
                        readTimeout = 10000
                    }
                    OutputStreamWriter(putConn.outputStream, StandardCharsets.UTF_8).use { it.write(putBody.toString()) }
                    val putCode = putConn.responseCode
                    putConn.disconnect()

                    prefs.edit().putString("user_${'$'}cleanUser", cleanPass).apply()
                    return@withContext if (putCode in 200..201) {
                        true to "Akun '${'$'}cleanUser' berhasil dibuat & disinkronkan ke GitHub!"
                    } else {
                        true to "Akun lokal '${'$'}cleanUser' dibuat (HTTP GitHub: ${'$'}putCode)."
                    }
                }
            } else {
                val errCode = getConn.responseCode
                getConn.disconnect()
                if (registerMode) {
                    prefs.edit().putString("user_${'$'}cleanUser", cleanPass).apply()
                    return@withContext true to "Akun '${'$'}cleanUser' tersimpan lokal (status GitHub HTTP ${'$'}errCode)."
                }
                return@withContext false to "Gagal mengambil data GitHub (HTTP ${'$'}errCode)."
            }
        } catch (e: Exception) {
            if (registerMode) {
                prefs.edit().putString("user_${'$'}cleanUser", cleanPass).apply()
                return@withContext true to "Akun '${'$'}cleanUser' disimpan lokal (${'$'}{e.localizedMessage ?: "offline"})."
            }
            return@withContext false to "Terjadi kendala koneksi: ${'$'}{e.localizedMessage ?: "unknown"}."
        }
    }
}
