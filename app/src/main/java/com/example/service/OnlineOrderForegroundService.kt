package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SupabaseConfig
import com.example.data.auth.SessionStore
import com.example.data.model.OnlineOrderStatus
import com.example.data.model.UserRole
import com.example.data.remote.SupabaseRealtimeManager
import com.example.data.repository.MandiRepository
import com.example.data.repository.OnlineOrderRepository
import com.example.util.OrderAlertManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps Supabase Realtime active + runs a lightweight 20-second fallback polling loop
 * while the app is minimized, swiped away, or the screen is off (no Firebase needed).
 */
class OnlineOrderForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var sessionStore: SessionStore
    private lateinit var mandiRepository: MandiRepository
    private lateinit var onlineOrderRepository: OnlineOrderRepository
    private lateinit var alertManager: OrderAlertManager
    private val realtimeManager = SupabaseRealtimeManager()

    private var listenerJob: Job? = null
    private var pollJob: Job? = null
    private val cachedAlertedIds = mutableSetOf<String>()

    override fun onCreate() {
        super.onCreate()
        sessionStore = SessionStore(applicationContext)
        mandiRepository = MandiRepository(applicationContext, sessionStore)
        onlineOrderRepository = OnlineOrderRepository(mandiRepository)
        alertManager = OrderAlertManager.getInstance(applicationContext)
        ensureServiceChannel()
        promoteToForeground()
        _isRunning.value = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        promoteToForeground()
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startOrderMonitoring()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        _isRunning.value = false
        listenerJob?.cancel()
        pollJob?.cancel()
        realtimeManager.disconnect()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun promoteToForeground() {
        val notification = buildOngoingNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    SERVICE_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(SERVICE_NOTIFICATION_ID, notification)
            }
        }
    }

    private fun startOrderMonitoring() {
        if (listenerJob?.isActive == true && pollJob?.isActive == true) return

        listenerJob?.cancel()
        listenerJob = serviceScope.launch {
            // Load runtime Supabase overrides & persisted alerted IDs
            mandiRepository.loadSavedRuntimeCredentials()
            cachedAlertedIds.addAll(sessionStore.getAlertedOrderIds())

            val session = sessionStore.getSession()
            val enabled = sessionStore.getOnlineOrderEnabled()
            if (session == null || session.role != UserRole.WHOLESALER || !enabled) {
                stopSelf()
                return@launch
            }

            realtimeManager.connect(session.userId, session.accessToken)
            realtimeManager.newOrderIds.collect { orderId ->
                handlePossibleNewOrder(orderId)
            }
        }

        pollJob?.cancel()
        pollJob = serviceScope.launch {
            while (isActive) {
                delay(FALLBACK_POLL_INTERVAL_MS)
                val session = sessionStore.getSession()
                val enabled = sessionStore.getOnlineOrderEnabled()
                if (session == null || session.role != UserRole.WHOLESALER || !enabled) {
                    stopSelf()
                    break
                }
                realtimeManager.connect(session.userId, session.accessToken)
                pollForNewOrders()
            }
        }
    }

    private suspend fun pollForNewOrders() {
        runCatching {
            val session = mandiRepository.requireValidSession()
            val res = mandiRepository.restApi.getOnlineOrdersByStatus(
                apiKey = SupabaseConfig.anonKey,
                bearer = "Bearer ${session.accessToken}",
                statusFilter = "eq.${OnlineOrderStatus.NEW.name}",
                limit = 20
            )
            if (!res.isSuccessful) return
            val newOrders = res.body().orEmpty()
            val persisted = sessionStore.getAlertedOrderIds()
            cachedAlertedIds.addAll(persisted)

            val freshOrder = newOrders.firstOrNull {
                it.statusEnum == OnlineOrderStatus.NEW && it.id !in cachedAlertedIds
            } ?: return

            handlePossibleNewOrder(freshOrder.id)
        }
    }

    private suspend fun handlePossibleNewOrder(orderId: String) {
        if (orderId.isBlank()) return
        if (orderId in cachedAlertedIds || alertManager.isCurrentlyRingingOrder(orderId)) return

        val persisted = sessionStore.getAlertedOrderIds()
        if (orderId in persisted) {
            cachedAlertedIds.add(orderId)
            return
        }

        val session = sessionStore.getSession() ?: return
        if (session.role != UserRole.WHOLESALER || !sessionStore.getOnlineOrderEnabled()) return

        val customersMap = mandiRepository.fetchDashboardData()
            .getOrNull()?.customers?.associateBy { it.id }.orEmpty()

        onlineOrderRepository.fetchNewOnlineOrderById(orderId, customersMap)
            .onSuccess { bundle ->
                if (bundle != null && bundle.order.statusEnum == OnlineOrderStatus.NEW) {
                    cachedAlertedIds.add(orderId)
                    sessionStore.markOrderAlerted(orderId)
                    alertManager.startRinging(bundle)
                }
            }
    }

    private fun ensureServiceChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(SERVICE_CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                SERVICE_CHANNEL_ID,
                "Online Order Background Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps MandiKhata listening for new customer vegetable orders"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildOngoingNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            2001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, SERVICE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("MandiKhata Online Order active hai")
            .setContentText("Naye order aate hi phone turant ring karega")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        private const val SERVICE_CHANNEL_ID = "mandikhata_online_order_service_v1"
        private const val SERVICE_NOTIFICATION_ID = 4200
        private const val FALLBACK_POLL_INTERVAL_MS = 20_000L
        private const val ACTION_STOP = "com.example.service.STOP_ORDER_LISTENER"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, OnlineOrderForegroundService::class.java)
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, OnlineOrderForegroundService::class.java)
            runCatching {
                appCtx.stopService(intent)
            }
        }
    }
}
