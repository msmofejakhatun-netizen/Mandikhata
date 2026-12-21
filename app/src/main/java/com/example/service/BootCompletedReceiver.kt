package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.auth.SessionStore
import com.example.data.model.UserRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restarts OnlineOrderForegroundService after device reboot if the wholesaler is signed in
 * and has online_order_enabled turned ON.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != "android.intent.action.QUICKBOOT_POWERON") {
            return
        }
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = SessionStore(appContext)
                val session = store.getSession()
                val enabled = store.getOnlineOrderEnabled()
                if (session != null && session.role == UserRole.WHOLESALER && enabled) {
                    OnlineOrderForegroundService.start(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
