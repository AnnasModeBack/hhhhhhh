package com.otpautofillpro.app

import android.app.Application
import com.otpautofillpro.app.data.PrefsRepository

class OtpAutoFillApplication : Application() {
    lateinit var prefsRepository: PrefsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        prefsRepository = PrefsRepository(this)
    }
}
