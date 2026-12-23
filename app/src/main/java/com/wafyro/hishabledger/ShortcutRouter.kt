package com.wafyro.hishabledger

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Receives launcher shortcuts and notification deep-links (e.g., Open Backup). */
object ShortcutRouter {
    const val ACTION_ADD_DUE = "com.wafyro.hishabledger.action.ADD_DUE"
    const val ACTION_ADD_PAYMENT = "com.wafyro.hishabledger.action.ADD_PAYMENT"
    var pending by mutableStateOf<TxType?>(null)
    var pendingOpenBackup by mutableStateOf(false)

    fun handle(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_ADD_DUE -> pending = TxType.DUE
            ACTION_ADD_PAYMENT -> pending = TxType.PAYMENT
        }
        if (intent.getBooleanExtra(NotificationCenter.EXTRA_OPEN_BACKUP, false)) {
            pendingOpenBackup = true
            intent.removeExtra(NotificationCenter.EXTRA_OPEN_BACKUP)
        }
    }
}
