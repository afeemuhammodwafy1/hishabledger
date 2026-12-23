package com.wafyro.hishabledger

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

object AppLanguage {
    var isBangla by mutableStateOf(false)
    fun load(context: Context) {
        isBangla = context.getSharedPreferences("hishab_language", Context.MODE_PRIVATE)
            .getString("language", "en") == "bn"
    }
    fun set(context: Context, bangla: Boolean) {
        isBangla = bangla
        context.getSharedPreferences("hishab_language", Context.MODE_PRIVATE)
            .edit().putString("language", if (bangla) "bn" else "en").apply()
    }
}

/** Picks the English or the Bangla text, following the language chosen in Settings. */
fun tr(en: String, bn: String): String = if (AppLanguage.isBangla) bn else en

/** Resolves an Android string resource in the currently selected in-app language (English or Bangla). */
fun localizedString(context: Context, @StringRes id: Int, isBangla: Boolean = AppLanguage.isBangla): String {
    val locale = if (isBangla) Locale("bn", "BD") else Locale.ENGLISH
    val config = Configuration(context.resources.configuration).apply { setLocale(locale) }
    return context.createConfigurationContext(config).resources.getString(id)
}

@Composable
fun appString(@StringRes id: Int): String {
    val context = LocalContext.current
    val bn = AppLanguage.isBangla
    return remember(context, id, bn) { localizedString(context, id, bn) }
}
