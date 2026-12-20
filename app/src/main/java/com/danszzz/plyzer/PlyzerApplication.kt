package com.danszzz.plyzer

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import com.danszzz.plyzer.utils.CrashHandler
import java.util.Locale

class PlyzerApplication : Application() {

    override fun attachBaseContext(base: Context) {
        val prefs = base.getSharedPreferences("locale_prefs", Context.MODE_PRIVATE)
        val langTag = prefs.getString("app_language", "en") ?: "en"
        val locale = Locale(langTag)
        Locale.setDefault(locale)

        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        val localizedContext = base.createConfigurationContext(config)
        super.attachBaseContext(localizedContext)
    }

    override fun onCreate() {
        super.onCreate()
        CrashHandler.init(this)
    }
}
