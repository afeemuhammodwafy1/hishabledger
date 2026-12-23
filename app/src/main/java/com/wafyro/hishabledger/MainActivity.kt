package com.wafyro.hishabledger

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity

class MainActivity : FragmentActivity() {
    override fun onCreate(state: Bundle?) {
        installSplashScreen()
        super.onCreate(state)
        migrateLegacyStorage(this)
        // Load preferences before the first frame. New installs default to Light Theme (#F7F7F2);
        // existing users' saved "dark" or "system" preferences are strictly preserved.
        AppThemePreference.load(this)
        AppLanguage.load(this)
        LockGate.init(this)
        NotificationCenter.ensureChannels(this)
        LedgerWorkScheduler.ensureScheduled(this)

        val dark = when (AppThemePreference.mode) {
            "dark" -> true
            "light" -> false
            else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        window.setBackgroundDrawable(ColorDrawable((if (dark) 0xFF111513 else 0xFFF7F7F2).toInt()))
        if (state == null) ShortcutRouter.handle(intent)
        setContent { HishabTheme { HishabApp() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ShortcutRouter.handle(intent)
    }
}
