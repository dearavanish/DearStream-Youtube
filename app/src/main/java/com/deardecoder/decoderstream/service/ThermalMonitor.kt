package com.deardecoder.decoderstream.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import com.deardecoder.decoderstream.model.ThermalLevel
import com.deardecoder.decoderstream.model.ThermalSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors Android 10+ PowerManager thermal status and battery temperature in real time
 * so Decoder Stream can step down video bitrates or protect hardware during long multi-stream sessions.
 */
class ThermalMonitor(private val context: Context) {

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val _snapshot = MutableStateFlow(ThermalSnapshot())
    val snapshot: StateFlow<ThermalSnapshot> = _snapshot.asStateFlow()

    private var registered = false

    private val thermalListener = PowerManager.OnThermalStatusChangedListener { status ->
        updateSnapshot(thermalStatus = status, batteryTempC = _snapshot.value.batteryTempC)
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val tenthsC = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
            val tempC = tenthsC / 10f
            updateSnapshot(
                thermalStatus = powerManager.currentThermalStatus,
                batteryTempC = tempC
            )
        }
    }

    fun start() {
        if (registered) return
        registered = true
        try {
            powerManager.addThermalStatusListener(thermalListener)
        } catch (_: Exception) {
        }
        val sticky = context.registerReceiver(
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val initialTemp = (sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        updateSnapshot(
            thermalStatus = powerManager.currentThermalStatus,
            batteryTempC = initialTemp
        )
    }

    fun stop() {
        if (!registered) return
        registered = false
        try {
            powerManager.removeThermalStatusListener(thermalListener)
        } catch (_: Exception) {
        }
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
    }

    private fun updateSnapshot(thermalStatus: Int, batteryTempC: Float) {
        val statusLevel = when (thermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NORMAL
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.WARM
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
            PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
            PowerManager.THERMAL_STATUS_CRITICAL,
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalLevel.CRITICAL
            else -> ThermalLevel.NORMAL
        }

        val tempLevel = when {
            batteryTempC >= 48.0f -> ThermalLevel.CRITICAL
            batteryTempC >= 45.0f -> ThermalLevel.SEVERE
            batteryTempC >= 42.0f -> ThermalLevel.MODERATE
            batteryTempC >= 39.0f -> ThermalLevel.WARM
            else -> ThermalLevel.NORMAL
        }

        val effective = if (statusLevel.ordinal >= tempLevel.ordinal) statusLevel else tempLevel
        _snapshot.value = ThermalSnapshot(
            level = effective,
            batteryTempC = batteryTempC,
            thermalStatusCode = thermalStatus
        )
    }
}
