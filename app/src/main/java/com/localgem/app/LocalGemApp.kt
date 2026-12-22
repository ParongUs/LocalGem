package com.localgem.app

import android.app.Application
import com.localgem.app.cloud.CloudApiClient
import com.localgem.app.data.LocalGemDatabase
import com.localgem.app.data.SettingsStore
import com.localgem.app.engine.LlmEngineClient
import com.localgem.app.models.ModelDownloader

class LocalGemApp : Application() {

    lateinit var database: LocalGemDatabase
        private set

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var downloader: ModelDownloader
        private set

    lateinit var engineClient: LlmEngineClient
        private set

    lateinit var cloudApiClient: CloudApiClient
        private set

    override fun onCreate() {
        super.onCreate()
        database = LocalGemDatabase.getInstance(this)
        settingsStore = SettingsStore(this)
        downloader = ModelDownloader(this)
        engineClient = LlmEngineClient(this)
        cloudApiClient = CloudApiClient()
    }
}
