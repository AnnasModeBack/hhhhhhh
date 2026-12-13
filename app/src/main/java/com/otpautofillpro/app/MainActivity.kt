package com.otpautofillpro.app

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.otpautofillpro.app.data.AppSettingsState
import com.otpautofillpro.app.data.PrefsRepository
import com.otpautofillpro.app.service.OtpNotificationListenerService
import com.otpautofillpro.app.service.WhatsAppOtpAccessibilityService
import com.otpautofillpro.app.ui.screens.LoginAndGitHubScreen
import com.otpautofillpro.app.ui.screens.OtpDashboardScreen
import com.otpautofillpro.app.ui.theme.OTPAutoFillProTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val app = application as OtpAutoFillApplication
            val state by app.prefsRepository.settingsFlow.collectAsState(initial = AppSettingsState())
            val context = LocalContext.current

            OTPAutoFillProTheme {
                MainShell(
                    state = state,
                    prefsRepo = app.prefsRepository,
                    isAccessibilityEnabled = isAccessibilityEnabled(context),
                    isNotificationListenerEnabled = isNotificationListenerEnabled(context)
                )
            }
        }
    }

    private fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val full = "${context.packageName}/${WhatsAppOtpAccessibilityService::class.java.canonicalName}"
        val short = "${context.packageName}/.service.WhatsAppOtpAccessibilityService"
        return enabled.split(":").any { it.equals(full, true) || it.equals(short, true) }
    }

    private fun isNotificationListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val target = ComponentName(context, OtpNotificationListenerService::class.java).flattenToString()
        return flat.split(":").any { it.equals(target, true) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(
    state: AppSettingsState,
    prefsRepo: PrefsRepository,
    isAccessibilityEnabled: Boolean,
    isNotificationListenerEnabled: Boolean
) {
    var tab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("OTPAutoFillPro", fontWeight = FontWeight.Bold) })
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.VerifiedUser, contentDescription = "OTP & API") },
                    label = { Text("OTP & API") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.AccountCircle, contentDescription = "Login & GitHub") },
                    label = { Text("Login & GitHub") }
                )
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            if (tab == 0) {
                OtpDashboardScreen(
                    state = state,
                    prefsRepo = prefsRepo,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    isNotificationListenerEnabled = isNotificationListenerEnabled
                )
            } else {
                LoginAndGitHubScreen(
                    state = state,
                    prefsRepo = prefsRepo
                )
            }
        }
    }
}
