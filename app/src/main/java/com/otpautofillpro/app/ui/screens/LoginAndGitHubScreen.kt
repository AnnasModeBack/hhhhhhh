package com.otpautofillpro.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.otpautofillpro.app.data.AppSettingsState
import com.otpautofillpro.app.data.GitHubAuthClient
import com.otpautofillpro.app.data.PrefsRepository
import kotlinx.coroutines.launch

@Composable
fun LoginAndGitHubScreen(
    state: AppSettingsState,
    prefsRepo: PrefsRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var username by remember(state.loggedInUser) { mutableStateOf(state.loggedInUser) }
    var password by remember { mutableStateOf("") }
    var ghOwner by remember(state.ghOwner) { mutableStateOf(state.ghOwner) }
    var ghRepo by remember(state.ghRepo) { mutableStateOf(state.ghRepo) }
    var ghFile by remember(state.ghFilePath) { mutableStateOf(state.ghFilePath) }
    var ghBranch by remember(state.ghBranch) { mutableStateOf(state.ghBranch) }
    var ghToken by remember(state.ghToken) { mutableStateOf(state.ghToken) }
    var feedback by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun submitAuth(registerMode: Boolean) {
        scope.launch {
            busy = true
            prefsRepo.saveGitHubConfig(null, ghOwner, ghRepo, ghFile, ghBranch, ghToken)
            val (ok, msg) = GitHubAuthClient.loginOrRegister(
                context = context,
                username = username,
                password = password,
                repoOwner = ghOwner,
                repoName = ghRepo,
                filePath = ghFile,
                branch = ghBranch,
                token = ghToken,
                registerMode = registerMode
            )
            if (ok) {
                prefsRepo.saveGitHubConfig(username.trim(), ghOwner, ghRepo, ghFile, ghBranch, ghToken)
                password = ""
            }
            feedback = msg
            busy = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Login & Buat Akun GitHub", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }

                    if (state.loggedInUser.isNotBlank()) {
                        Text(
                            text = "Akun aktif: ${state.loggedInUser}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Username") },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Kata Sandi") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { submitAuth(registerMode = false) }, enabled = !busy) {
                            Text("Masuk")
                        }
                        OutlinedButton(onClick = { submitAuth(registerMode = true) }, enabled = !busy) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Daftar Akun")
                        }
                    }

                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/signup")))
                    }) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buat Akun GitHub Baru di Browser")
                    }

                    if (feedback.isNotBlank()) {
                        Text(text = feedback, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Konfigurasi Repository GitHub", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = ghOwner,
                        onValueChange = { ghOwner = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("GitHub Owner / Username") },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = ghRepo,
                        onValueChange = { ghRepo = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nama Repository") },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = ghFile,
                        onValueChange = { ghFile = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Path File JSON (contoh: users.json)") },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = ghBranch,
                        onValueChange = { ghBranch = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Branch (contoh: main)") },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = ghToken,
                        onValueChange = { ghToken = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("GitHub Token (Opsional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )

                    Button(onClick = {
                        scope.launch {
                            prefsRepo.saveGitHubConfig(null, ghOwner, ghRepo, ghFile, ghBranch, ghToken)
                            feedback = "Konfigurasi repository GitHub tersimpan."
                        }
                    }) {
                        Text("Simpan Konfigurasi GitHub")
                    }
                }
            }
        }
    }
}
