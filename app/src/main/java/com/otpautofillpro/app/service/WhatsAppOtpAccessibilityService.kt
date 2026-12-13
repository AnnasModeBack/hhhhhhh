package com.otpautofillpro.app.service

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.otpautofillpro.app.OtpAutoFillApplication
import com.otpautofillpro.app.data.AppSettingsState
import com.otpautofillpro.app.data.OtpExtractor
import com.otpautofillpro.app.data.PrefsRepository
import com.otpautofillpro.app.data.ThirdWaveApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class WhatsAppOtpAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastFilledSignature = ""

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != PrefsRepository.PKG_WHATSAPP_MESSENGER && pkg != PrefsRepository.PKG_WHATSAPP_BUSINESS) {
            return
        }

        val prefsRepo = (application as OtpAutoFillApplication).prefsRepository
        val state: AppSettingsState = runBlocking { prefsRepo.settingsFlow.first() }
        val allowed = (pkg == PrefsRepository.PKG_WHATSAPP_MESSENGER && state.enableWhatsAppMessenger) ||
            (pkg == PrefsRepository.PKG_WHATSAPP_BUSINESS && state.enableWhatsAppBusiness)
        if (!allowed) return

        val root = rootInActiveWindow ?: return
        val texts = mutableListOf<String>()
        val editables = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, texts, editables)

        event.text?.forEach { cs ->
            if (!cs.isNullOrBlank()) texts.add(cs.toString())
        }

        val joined = texts.joinToString(" | ")
        val lowerJoined = joined.lowercase()

        val detectedPhone = OtpExtractor.extractPhoneNumber(joined)
        var effectivePhone = state.activeLoginPhone
        if (!detectedPhone.isNullOrBlank() && detectedPhone != state.activeLoginPhone) {
            effectivePhone = detectedPhone
            scope.launch { prefsRepo.setActiveLoginPhone(detectedPhone) }
        }

        val smsSelected = state.smsOptionSelected ||
            lowerJoined.contains("sms") ||
            lowerJoined.contains("resend sms") ||
            lowerJoined.contains("kirim ulang sms")

        var otpCode = OtpExtractor.extractBestOtp(joined)
        var sourceLabel = if (pkg == PrefsRepository.PKG_WHATSAPP_BUSINESS) "WA Bisnis" else "WhatsApp"
        var matchedNumber = effectivePhone

        if (smsSelected && state.thirdWaveTokens.isNotEmpty()) {
            val summary = runBlocking {
                ThirdWaveApiClient.fetchAndMatchAllTokens(
                    tokens = state.thirdWaveTokens,
                    targetPhoneNumber = effectivePhone
                )
            }
            scope.launch { prefsRepo.setLastSyncSummary(summary.statusLog) }

            val bestMatch = summary.matchedItems.firstOrNull { !it.extractedOtp.isNullOrBlank() }
            if (bestMatch != null && !bestMatch.extractedOtp.isNullOrBlank()) {
                otpCode = bestMatch.extractedOtp
                matchedNumber = bestMatch.number
                sourceLabel = "Thirdwave SMS (${bestMatch.senderId.ifBlank { "API" }})"
                scope.launch {
                    prefsRepo.recordDetectedOtp(
                        code = bestMatch.extractedOtp,
                        phoneNumber = bestMatch.number,
                        sourceLabel = sourceLabel,
                        rawMessage = bestMatch.sms
                    )
                }
            }
        }

        if (otpCode != null) {
            val sig = "${'$'}pkg:${'$'}matchedNumber:${'$'}otpCode"
            if (sig != lastFilledSignature) {
                lastFilledSignature = sig
                scope.launch {
                    prefsRepo.recordDetectedOtp(
                        code = otpCode,
                        phoneNumber = matchedNumber,
                        sourceLabel = sourceLabel,
                        rawMessage = joined
                    )
                }
            }
            if (state.autoFillEnabled) {
                fillEditableField(editables, otpCode)
            }
        }
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo?,
        texts: MutableList<String>,
        editables: MutableList<AccessibilityNodeInfo>
    ) {
        if (node == null) return
        if (node.isEditable) editables.add(node)
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
        for (i in 0 until node.childCount) {
            collectNodes(node.getChild(i), texts, editables)
        }
    }

    private fun fillEditableField(editables: List<AccessibilityNodeInfo>, code: String) {
        if (editables.isEmpty()) return
        val target = editables.firstOrNull { it.isFocused }
            ?: editables.firstOrNull { it.text.isNullOrBlank() }
            ?: return
        val bundle = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, code)
        }
        target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, bundle)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
