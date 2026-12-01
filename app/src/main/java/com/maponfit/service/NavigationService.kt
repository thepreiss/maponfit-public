package com.maponfit.service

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
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.maponfit.BuildConfig
import com.maponfit.MainActivity
import com.maponfit.data.api.RetrofitClient
import com.maponfit.data.model.OrsRequest
import com.maponfit.domain.engine.RouteEngine
import com.maponfit.domain.repository.NavigationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class NavigationService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private val NOTIFICATION_CHANNEL_ID = "fitnav_channel"
    private val NOTIFICATION_ID = 1001

    private var routeEngine: RouteEngine? = null
    
    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var isRecalculating = false

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_NAVIGATION) {
            stopLocationUpdates()
            stopSelf()
            return START_NOT_STICKY
        }

        // Pega a rota da memoria e inicializa o motor
        val activeRoute = NavigationRepository.activeRoute
        if (activeRoute != null) {
            routeEngine = RouteEngine(activeRoute)
        }

        val notification = createNotification("Iniciando GPS...", "Aguardando sinal")
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startLocationUpdates()

        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Navegacao MapOnFit",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificacoes de direcao para a Smartband"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(title: String, text: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            // Vibracao intensa para o relogio
            .setVibrate(longArrayOf(0, 500, 200, 500)) 
            .build()
    }

    private fun updateNotification(title: String, text: String) {
        val notification = createNotification(title, text)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000)
            .setMinUpdateIntervalMillis(2000)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                for (location in locationResult.locations) {
                    val engine = routeEngine
                    if (engine != null && !isRecalculating) {
                        val event = engine.processLocation(location)
                        when (event) {
                            is RouteEngine.NavigationEvent.InstructionUpdate -> {
                                updateNotification("\${event.emoji} a \${event.distanceToTurn}m", event.instruction)
                            }
                            is RouteEngine.NavigationEvent.OffRoute -> {
                                updateNotification("⚠️ FORA DA ROTA", event.message)
                                triggerRecalculation(location)
                            }
                            is RouteEngine.NavigationEvent.Arrived -> {
                                updateNotification("🏁 Chegou!", event.message)
                                stopLocationUpdates()
                            }
                        }
                    }
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (unlikely: SecurityException) {
            Log.e("NavigationService", "Permissao negada.")
        }
    }
    
    private fun triggerRecalculation(currentLocation: android.location.Location) {
        if (isRecalculating) return
        isRecalculating = true
        
        val destination = NavigationRepository.destination
        if (destination == null) {
            updateNotification("Erro fatal", "Destino perdido.")
            stopSelf()
            return
        }
        
        serviceScope.launch {
            try {
                val apiKey = BuildConfig.ORS_API_KEY
                val request = OrsRequest(
                    coordinates = listOf(
                        listOf(currentLocation.longitude, currentLocation.latitude),
                        listOf(destination.longitude, destination.latitude)
                    )
                )
                
                val response = RetrofitClient.orsApi.getDirections("foot-walking", apiKey, request)
                if (response.routes.isNotEmpty()) {
                    val newRoute = response.routes[0] // Pega a melhor rota
                    NavigationRepository.activeRoute = newRoute
                    routeEngine = RouteEngine(newRoute) // Reinicia o motor com a nova rota
                    isRecalculating = false
                    updateNotification("🔄 Rota Recalculada", "Siga a nova direção")
                }
            } catch (e: Exception) {
                Log.e("NavigationService", "Erro ao recalcular rota: \${e.message}")
                updateNotification("⚠️ Erro de Recálculo", "Verifique internet.")
                isRecalculating = false
            }
        }
    }

    private fun stopLocationUpdates() {
        if (::locationCallback.isInitialized) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopLocationUpdates()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    companion object {
        const val ACTION_START_NAVIGATION = "ACTION_START_NAVIGATION"
        const val ACTION_STOP_NAVIGATION = "ACTION_STOP_NAVIGATION"
    }
}
