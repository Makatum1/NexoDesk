package com.example

import android.app.Application
import android.content.res.Configuration
import java.util.Locale

class NexoDeskApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        applySpanishLocale()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySpanishLocale()
    }

    private fun applySpanishLocale() {
        val esLocale = Locale.forLanguageTag("es-ES")
        if (Locale.getDefault() != esLocale) {
            Locale.setDefault(esLocale)
        }
        val config = resources.configuration
        @Suppress("DEPRECATION")
        if (config.locales.isEmpty || config.locales[0] != esLocale) {
            val updated = Configuration(config)
            updated.setLocale(esLocale)
            @Suppress("DEPRECATION")
            resources.updateConfiguration(updated, resources.displayMetrics)
        }
    }
}
