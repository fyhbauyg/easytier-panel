package com.congge.easytierpanel

import android.app.Application
import com.topjohnwu.superuser.Shell

class EasyTierPanelApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Shell.enableVerboseLogging = BuildConfig.DEBUG
    }
}
