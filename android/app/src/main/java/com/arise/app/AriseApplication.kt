package com.arise.app

import android.app.Application
import com.arise.app.notifications.NotificationHelper

class AriseApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
    }
}
