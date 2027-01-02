package com.barlauncher

import android.content.ComponentName
import android.service.notification.NotificationListenerService

class MediaListener : NotificationListenerService() {

    companion object {
        @Volatile
        var connected = false

        @Volatile
        var instance: MediaListener? = null
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
        instance = this
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        connected = false
        instance = null
        try {
            requestRebind(ComponentName(this, MediaListener::class.java))
        } catch (e: Exception) {
        }
    }
}
