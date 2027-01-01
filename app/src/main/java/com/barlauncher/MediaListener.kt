package com.barlauncher

import android.content.ComponentName
import android.service.notification.NotificationListenerService

class MediaListener : NotificationListenerService() {

    companion object {
        @Volatile
        var connected = false
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        connected = false
        try {
            requestRebind(ComponentName(this, MediaListener::class.java))
        } catch (e: Exception) {
        }
    }
}
