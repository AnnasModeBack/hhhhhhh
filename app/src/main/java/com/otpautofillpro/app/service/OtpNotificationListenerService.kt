package com.otpautofillpro.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.otpautofillpro.app.OtpAutoFillApplication
import com.otpautofillpro.app.data.OtpExtractor
import com.otpautofillpro.app.data.PrefsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class OtpNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return

        val prefsRepo = (application as OtpAutoFillApplication).prefsRepository
        val state = runBlocking { prefsRepo.settingsFlow.first() }
        if (!state.notificationReadEnabled) return

        val isWa = (pkg == PrefsRepository.PKG_WHATSAPP_MESSENGER && state.enableWhatsAppMessenger) ||
            (pkg == PrefsRepository.PKG_WHATSAPP_BUSINESS && state.enableWhatsAppBusiness)
        val isSmsApp = pkg.contains("mms") || pkg.contains("messaging") || pkg.contains("messages")

        if (!isWa && !isSmsApp) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val combined = listOf(title, text, bigText).filter { it.isNotBlank() }.joinToString(" - ")

        if (combined.isBlank()) return

        val extractedPhone = OtpExtractor.extractPhoneNumber(combined) ?: state.activeLoginPhone
        val activePhoneNorm = OtpExtractor.normalizePhone(state.activeLoginPhone)
        val extractedPhoneNorm = OtpExtractor.normalizePhone(extractedPhone)

        if (activePhoneNorm.isNotBlank() && extractedPhoneNorm.isNotBlank() &&
            !OtpExtractor.isSamePhone(activePhoneNorm, extractedPhoneNorm)
        ) {
            return
        }

        val otp = OtpExtractor.extractBestOtp(combined) ?: return
        val label = when (pkg) {
            PrefsRepository.PKG_WHATSAPP_BUSINESS -> "Notif WA Bisnis"
            PrefsRepository.PKG_WHATSAPP_MESSENGER -> "Notif WhatsApp"
            else -> "Notif SMS"
        }

        scope.launch {
            prefsRepo.recordDetectedOtp(
                code = otp,
                phoneNumber = extractedPhone,
                sourceLabel = label,
                rawMessage = combined
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
