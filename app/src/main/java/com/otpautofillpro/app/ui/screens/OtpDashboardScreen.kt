package com.otpautofillpro.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.otpautofillpro.app.data.AppSettingsState
import com.otpautofillpro.app.data.PrefsRepository
import com.otpautofillpro.app.data.ThirdWaveApiClient
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OtpDashboardScreen(
    state: AppSettingsState,
    prefsRepo: PrefsRepository,
    isAccessibilityEnabled: Boolean,
    isNotificationListenerEnabled: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var phoneInput by remember(state.activeLoginPhone) { mutableStateOf(state.activeLoginPhone) }
    var newTokenInput by remember { mutableStateOf("") }
    var isSyncingApi by remember { mutableStateOf(false) }
    var autoFillBox by remember(state.lastDetectedOtp) { mutableStateOf(state.lastDetectedOtp) }

    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "glowAlpha"
    )

    val allReady = isAccessibilityEnabled && isNotificationListenerEnabled
    val statusDotColor by animateColorAsState(
        targetValue = if (allReady) Color(0xFF10B981) else Color(0xFFF59E0B),
        label = "dotColor"
    )

    fun haptic() {
        if (!state.hapticEffectEnabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            @Suppress("DEPRECATION")
            vib?.vibrate(40)
        }
    }

    fun runAllTokensNow() {
        scope.launch {
            isSyncingApi = true
            val effectiveNum = phoneInput.ifBlank { state.activeLoginPhone }
            if (effectiveNum.isNotBlank()) {
                prefsRepo.setActiveLoginPhone(effectiveNum)
            }
            val summary = ThirdWaveApiClient.fetchAndMatchAllTokens(
                tokens = state.thirdWaveTokens,
                targetPhoneNumber = effectiveNum
            )
            prefsRepo.setLastSyncSummary(summary.statusLog)
            val best = summary.matchedItems.firstOrNull { !it.extractedOtp.isNullOrBlank() }
            if (best != null && !best.extractedOtp.isNullOrBlank()) {
                autoFillBox = best.extractedOtp
                prefsRepo.recordDetectedOtp(
                    code = best.extractedOtp,
                    phoneNumber = best.number,
                    sourceLabel = "Thirdwave SMS (${best.senderId.ifBlank { "API" }})",
                    rawMessage = best.sms
                )
            }
            isSyncingApi = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val borderBrush = if (state.glowEffectEnabled) {
                Brush.linearGradient(
                    listOf(
                        Color(0xFF10B981).copy(alpha = glowAlpha),
                        Color(0xFF06B6D4).copy(alpha = glowAlpha)
                    )
                )
            } else {
                Brush.linearGradient(listOf(Color.Gray.copy(alpha = 0.25f), Color.Gray.copy(alpha = 0.25f)))
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, borderBrush, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (allReady) "Siap Penuh • Aksesibilitas & Notifikasi Aktif" else "Lengkapi Izin Aksesibilitas & Notifikasi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "Aksesibilitas: ${if (isAccessibilityEnabled) "Aktif" else "Nonaktif"} • Notifikasi: ${if (isNotificationListenerEnabled) "Aktif" else "Nonaktif"} • Token Thirdwave: ${state.thirdWaveTokens.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                haptic()
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Aksesibilitas", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                haptic()
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Notifikasi", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            haptic()
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.showInputMethodPicker()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pilih Keyboard Bawahan / OTPAutoFillPro Keyboard")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Nomor Login WhatsApp & Opsi SMS",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nomor Login (Contoh: 6281255512345)") },
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            haptic()
                            scope.launch { prefsRepo.setActiveLoginPhone(phoneInput) }
                        }) {
                            Text("Simpan Nomor")
                        }
                        OutlinedButton(onClick = {
                            haptic()
                            runAllTokensNow()
                        }, enabled = !isSyncingApi) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isSyncingApi) "Mencari..." else "Cari SMS OTP")
                        }
                    }

                    ToggleRow(
                        icon = Icons.Default.Sms,
                        title = "Opsi SMS Aktif (Cocokkan Nomor ke API)",
                        subtitle = "Saat opsi SMS dipilih pada login nomor, cari pesan sesuai nomor",
                        checked = state.smsOptionSelected,
                        onCheckedChange = { scope.launch { prefsRepo.setSmsOptionSelected(it) } }
                    )

                    ToggleRow(
                        icon = Icons.Default.ChatBubble,
                        title = "WhatsApp Messenger (com.whatsapp)",
                        subtitle = "Pantau layar & notifikasi WhatsApp Messenger",
                        checked = state.enableWhatsAppMessenger,
                        onCheckedChange = { scope.launch { prefsRepo.setWhatsAppMessengerEnabled(it) } }
                    )

                    ToggleRow(
                        icon = Icons.Default.BusinessCenter,
                        title = "WhatsApp Bisnis (com.whatsapp.w4b)",
                        subtitle = "Pantau layar & notifikasi WhatsApp Bisnis",
                        checked = state.enableWhatsAppBusiness,
                        onCheckedChange = { scope.launch { prefsRepo.setWhatsAppBusinessEnabled(it) } }
                    )

                    ToggleRow(
                        icon = Icons.Default.NotificationsActive,
                        title = "Baca Notifikasi Akurat",
                        subtitle = "Ekstrak OTP notifikasi sesuai nomor login aktif",
                        checked = state.notificationReadEnabled,
                        onCheckedChange = { scope.launch { prefsRepo.setNotificationReadEnabled(it) } }
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Token API Thirdwave (${state.thirdWaveTokens.size} Token Aktif)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = newTokenInput,
                        onValueChange = { newTokenInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Tambah Token API Thirdwave (Bebas Berapa Saja)") },
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            haptic()
                            if (newTokenInput.isNotBlank()) {
                                scope.launch {
                                    prefsRepo.addThirdWaveToken(newTokenInput)
                                    newTokenInput = ""
                                }
                            }
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah Token")
                        }

                        OutlinedButton(onClick = {
                            haptic()
                            runAllTokensNow()
                        }, enabled = !isSyncingApi) {
                            Text("Jalankan Semua API")
                        }
                    }

                    if (state.lastSyncSummary.isNotBlank()) {
                        Text(
                            text = state.lastSyncSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    state.thirdWaveTokens.forEach { tok ->
                        val masked = if (tok.length > 8) "${tok.take(4)}...${tok.takeLast(4)}" else tok
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Token: $masked", style = MaterialTheme.typography.bodySmall)
                            IconButton(onClick = { scope.launch { prefsRepo.removeThirdWaveToken(tok) } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus Token")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Isi Otomatis OTP & Efek",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = autoFillBox,
                        onValueChange = { autoFillBox = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Kode OTP Terisi Otomatis") },
                        singleLine = true
                    )

                    if (state.lastDetectedOtp.isNotBlank()) {
                        OutlinedButton(onClick = {
                            haptic()
                            autoFillBox = state.lastDetectedOtp
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("OTP", state.lastDetectedOtp))
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Salin & Isi ${state.lastDetectedOtp}")
                        }
                    }

                    ToggleRow(
                        icon = Icons.Default.AutoAwesome,
                        title = "Efek Glow & Getar Haptic",
                        subtitle = "Animasi border halus dan getaran responsif",
                        checked = state.glowEffectEnabled && state.hapticEffectEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                prefsRepo.setGlowEffectEnabled(enabled)
                                prefsRepo.setHapticEffectEnabled(enabled)
                            }
                        }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Riwayat OTP (${state.recentOtps.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (state.recentOtps.isNotEmpty()) {
                    IconButton(onClick = { scope.launch { prefsRepo.clearHistory() } }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Bersihkan")
                    }
                }
            }
        }

        items(state.recentOtps, key = { "${it.code}_${it.phoneNumber}_${it.timestampMillis}" }) { rec ->
            val timeStr = remember(rec.timestampMillis) {
                SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(rec.timestampMillis))
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${rec.code} • ${rec.sourceLabel} • ${rec.phoneNumber.ifBlank { "Tanpa Nomor" }}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(text = rec.preview, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Text(text = timeStr, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
