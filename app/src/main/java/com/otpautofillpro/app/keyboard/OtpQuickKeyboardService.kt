package com.otpautofillpro.app.keyboard

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.otpautofillpro.app.OtpAutoFillApplication
import com.otpautofillpro.app.data.ThirdWaveApiClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class OtpQuickKeyboardService : InputMethodService() {

    private var bannerView: TextView? = null
    private var currentOtp: String = ""
    private var currentNum: String = ""

    override fun onCreateInputView(): View {
        syncFromPrefsAndApi()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#090D16"))
            setPadding(18, 14, 18, 18)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 2, 4, 10)
        }

        val titleTv = TextView(this).apply {
            text = "OTPAutoFillPro Keyboard"
            setTextColor(Color.parseColor("#10B981"))
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val syncBtn = Button(this).apply {
            text = "Cek API"
            textSize = 11f
            setOnClickListener {
                syncFromPrefsAndApi()
                refreshBannerText()
            }
        }

        topBar.addView(titleTv)
        topBar.addView(syncBtn)
        root.addView(topBar)

        val otpCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#131C31"))
                cornerRadius = 24f
            }
            setPadding(18, 12, 18, 12)
        }

        val tv = TextView(this).apply {
            text = formatBanner()
            setTextColor(Color.WHITE)
            textSize = 14f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        bannerView = tv

        val fillBtn = Button(this).apply {
            text = "Isi OTP"
            textSize = 13f
            setOnClickListener {
                syncFromPrefsAndApi()
                refreshBannerText()
                if (currentOtp.isNotBlank()) {
                    currentInputConnection?.commitText(currentOtp, 1)
                }
            }
        }

        otpCard.addView(tv)
        otpCard.addView(fillBtn)
        root.addView(otpCard)

        val pad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
        }

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("⌫", "0", "↵")
        )

        for (r in rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = 3f
            }
            for (k in r) {
                val keyBtn = Button(this).apply {
                    text = k
                    textSize = 18f
                    setTextColor(Color.WHITE)
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#131C31"))
                        cornerRadius = 18f
                    }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(5, 5, 5, 5)
                    }
                    setOnClickListener { onKey(k) }
                }
                rowLayout.addView(keyBtn)
            }
            pad.addView(rowLayout)
        }

        root.addView(pad)
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        syncFromPrefsAndApi()
        refreshBannerText()
    }

    private fun syncFromPrefsAndApi() {
        val repo = (application as OtpAutoFillApplication).prefsRepository
        val state = runBlocking { repo.settingsFlow.first() }
        currentOtp = state.lastDetectedOtp
        currentNum = state.activeLoginPhone.ifBlank { state.lastMatchedNumber }

        if (state.thirdWaveTokens.isNotEmpty()) {
            val summary = runBlocking {
                ThirdWaveApiClient.fetchAndMatchAllTokens(state.thirdWaveTokens, state.activeLoginPhone)
            }
            val match = summary.matchedItems.firstOrNull { !it.extractedOtp.isNullOrBlank() }
            if (match != null && !match.extractedOtp.isNullOrBlank()) {
                currentOtp = match.extractedOtp
                currentNum = match.number
                runBlocking {
                    repo.recordDetectedOtp(
                        code = match.extractedOtp,
                        phoneNumber = match.number,
                        sourceLabel = "Keyboard Thirdwave",
                        rawMessage = match.sms
                    )
                }
            }
        }
    }

    private fun formatBanner(): String {
        return if (currentOtp.isNotBlank()) {
            val suffix = if (currentNum.isNotBlank()) " (${'$'}currentNum)" else ""
            "OTP: ${'$'}currentOtp${'$'}suffix"
        } else {
            "Menunggu OTP Nomor / WA / SMS"
        }
    }

    private fun refreshBannerText() {
        bannerView?.text = formatBanner()
    }

    private fun onKey(key: String) {
        val ic = currentInputConnection ?: return
        when (key) {
            "⌫" -> ic.deleteSurroundingText(1, 0)
            "↵" -> ic.performEditorAction(EditorInfo.IME_ACTION_DONE)
            else -> ic.commitText(key, 1)
        }
    }
}
