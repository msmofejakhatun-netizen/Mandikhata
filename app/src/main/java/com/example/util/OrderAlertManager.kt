package com.example.util

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.OnlineOrderWithItems

/**
 * Zomato Partner–style looping custom ringtone (`R.raw.order_ring`), vibration,
 * and high-priority alarm notification manager for incoming MandiKhata online orders.
 */
class OrderAlertManager(private val appContext: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private var isRinging: Boolean = false
    private var activeOrderId: String? = null

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    init {
        ensureNotificationChannel()
    }

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return

            // Remove the old v1 channel so Android doesn't retain stale cached sound settings.
            runCatching {
                if (manager.getNotificationChannel(LEGACY_CHANNEL_ID) != null) {
                    manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
                }
            }

            if (manager.getNotificationChannel(CHANNEL_ID) != null) return

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Online Orders Alarm",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Loud ringing custom alerts for new customer vegetable orders"
                enableVibration(true)
                vibrationPattern = VIBRATION_PATTERN
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(customRingUri(), alarmAudioAttributes())
                if (manager.isNotificationPolicyAccessGranted) {
                    setBypassDnd(true)
                }
            }
            manager.createNotificationChannel(channel)
        }
    }

    @Synchronized
    fun startRinging(order: OnlineOrderWithItems) {
        ensureNotificationChannel()
        activeOrderId = order.order.id
        if (!isRinging) {
            isRinging = true
            startLoopingRingtone()
            startVibration()
        }
        postHighPriorityNotification(order)
    }

    @Synchronized
    fun stopRinging() {
        isRinging = false
        activeOrderId = null
        releaseMediaPlayer()

        runCatching {
            vibrator?.cancel()
        }

        cancelNotification()
    }

    @Synchronized
    fun stopRingingIfOrderMatches(orderId: String) {
        if (activeOrderId == orderId) {
            stopRinging()
        }
    }

    private fun releaseMediaPlayer() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) {
                    mp.stop()
                }
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    private fun startLoopingRingtone() {
        releaseMediaPlayer()
        if (tryStartCustomRawPlayer()) return

        // Safe fallback to default system alarm tone only if R.raw.order_ring fails to load.
        val alarmFallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return
        tryStartUriPlayer(alarmFallback)
    }

    private fun tryStartCustomRawPlayer(): Boolean {
        var created: MediaPlayer? = null
        return try {
            val mp = MediaPlayer.create(
                appContext,
                R.raw.order_ring,
                alarmAudioAttributes(),
                AudioManager.AUDIO_SESSION_ID_GENERATE
            ) ?: return false
            created = mp
            mp.isLooping = true
            mp.setOnErrorListener { _, _, _ ->
                false
            }
            mp.start()
            mediaPlayer = mp
            true
        } catch (_: Exception) {
            runCatching { created?.reset() }
            runCatching { created?.release() }
            false
        }
    }

    private fun tryStartUriPlayer(uri: Uri): Boolean {
        var created: MediaPlayer? = null
        return try {
            val mp = MediaPlayer()
            created = mp
            mp.setAudioAttributes(alarmAudioAttributes())
            mp.setDataSource(appContext, uri)
            mp.isLooping = true
            mp.prepare()
            mp.start()
            mediaPlayer = mp
            true
        } catch (_: Exception) {
            runCatching { created?.reset() }
            runCatching { created?.release() }
            false
        }
    }

    private fun startVibration() {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(VIBRATION_PATTERN, 0))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(VIBRATION_PATTERN, 0)
            }
        }
    }

    private fun postHighPriorityNotification(order: OnlineOrderWithItems) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val itemSummary = order.items.take(3).joinToString(", ") {
            "${Formatters.formatQuantity(it.quantity)} ${it.unit} ${it.itemName}"
        } + if (order.items.size > 3) " +${order.items.size - 3} more" else ""

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Naya Online Order: ${order.customerName.ifBlank { "Customer" }}")
            .setContentText(itemSummary.ifBlank { "Tap to accept or reject order" })
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    buildString {
                        append(itemSummary.ifBlank { "New vegetable order received." })
                        order.order.notes?.takeIf { it.isNotBlank() }?.let {
                            append("\nNote: $it")
                        }
                    }
                )
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(customRingUri())
            .setVibrate(VIBRATION_PATTERN)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun cancelNotification() {
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
        }
    }

    private fun customRingUri(): Uri {
        return Uri.parse("android.resource://${appContext.packageName}/${R.raw.order_ring}")
    }

    private fun alarmAudioAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "mandikhata_online_order_alarm_v2"
        private const val LEGACY_CHANNEL_ID = "mandikhata_online_orders"
        private const val NOTIFICATION_ID = 4201
        private val VIBRATION_PATTERN = longArrayOf(0L, 600L, 300L, 600L, 500L)
    }
}
