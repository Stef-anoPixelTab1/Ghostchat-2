package com.ghostchat.app.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        PushRegistrar.saveToken(this, token)
        CoroutineScope(Dispatchers.IO).launch { PushRegistrar.upload(token) }
    }

    override fun onMessageReceived(m: RemoteMessage) {
        if (Notifier.inForeground()) return
        val d = m.data
        when (d["type"]) {
            "message" -> Notifier.showMessage(this, d["conv"] ?: return, d["title"] ?: "Ghostchat", d["body"] ?: "")
            "call" -> Notifier.showCall(this, d["title"] ?: "Ghostchat", d["video"] == "true")
        }
    }
}
