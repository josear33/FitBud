package com.fitbud.app.service

import android.os.SystemClock
import com.fitbud.core.wearable.WearOsDataLayerBridge
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Receives real-time and batch telemetry payloads sent from the Pixel Watch Wear OS companion.
 */
class FitBudPhoneWearListenerService : WearableListenerService() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WearBridgeEntryPoint {
        fun wearOsDataLayerBridge(): WearOsDataLayerBridge
    }

    private val wearBridge: WearOsDataLayerBridge by lazy {
        EntryPointAccessors
            .fromApplication(applicationContext, WearBridgeEntryPoint::class.java)
            .wearOsDataLayerBridge()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        wearBridge.onMessageReceived(
            sourceNodeId = messageEvent.sourceNodeId,
            path = messageEvent.path,
            data = messageEvent.data,
            nowMonotonicNanos = SystemClock.elapsedRealtimeNanos(),
            nowUtcMillis = System.currentTimeMillis(),
        )
    }

    override fun onCapabilityChanged(capabilityInfo: CapabilityInfo) {
        super.onCapabilityChanged(capabilityInfo)
        serviceScope.launch {
            wearBridge.refreshConnectedNodes()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
