package com.mizan.app

import android.app.Application
import com.mizan.app.data.local.ImportCoordinator
import com.mizan.app.data.local.OfflineMizanStore
import com.mizan.app.data.local.PreferencesManager
import com.mizan.app.data.local.WatchedFolderScanner
import com.mizan.app.data.remote.ApiClient
import com.mizan.app.data.remote.AppUpdateChecker
import com.mizan.app.data.remote.DirectGeminiService
import com.mizan.app.data.repository.MizanRepository

class MizanAppContainer(application: Application) {
    val preferencesManager = PreferencesManager(application)
    val apiClient = ApiClient(initialBaseUrl = preferencesManager.getBaseUrl())
    val offlineStore = OfflineMizanStore(prefs = preferencesManager)
    val directGeminiService = DirectGeminiService(prefs = preferencesManager)
    val watchedFolderScanner = WatchedFolderScanner(application)
    val appUpdateChecker = AppUpdateChecker(application)
    val importCoordinator = ImportCoordinator(
        context = application,
        prefs = preferencesManager,
        scanner = watchedFolderScanner,
    )
    val repository = MizanRepository(
        apiClient = apiClient,
        offlineStore = offlineStore,
        prefs = preferencesManager,
        directGeminiService = directGeminiService,
    )
}

class MizanApplication : Application() {
    lateinit var container: MizanAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = MizanAppContainer(this)
    }
}
