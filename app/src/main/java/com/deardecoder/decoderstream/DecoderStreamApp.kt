package com.deardecoder.decoderstream

import android.app.Application
import com.deardecoder.decoderstream.data.AppRepository
import com.deardecoder.decoderstream.data.SecureKeyStore
import com.deardecoder.decoderstream.service.StreamManagerService
import com.deardecoder.decoderstream.service.ThermalMonitor

class DecoderStreamApp : Application() {

    lateinit var secureKeyStore: SecureKeyStore
        private set

    lateinit var repository: AppRepository
        private set

    lateinit var thermalMonitor: ThermalMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        secureKeyStore = SecureKeyStore(applicationContext)
        repository = AppRepository(applicationContext, secureKeyStore)
        thermalMonitor = ThermalMonitor(applicationContext).apply { start() }
        StreamManagerService.ensureNotificationChannel(applicationContext)
    }
}
