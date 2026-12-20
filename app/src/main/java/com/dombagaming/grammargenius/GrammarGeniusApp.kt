package com.dombagaming.grammargenius

import android.app.Application
import com.dombagaming.grammargenius.data.local.GrammarDatabase
import com.dombagaming.grammargenius.data.local.SettingsDataStore
import com.dombagaming.grammargenius.data.remote.DictionaryApiClient
import com.dombagaming.grammargenius.data.remote.GeminiApiClient
import com.dombagaming.grammargenius.data.repository.GrammarRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val database: GrammarDatabase = GrammarDatabase.create(application)
    private val settingsDataStore: SettingsDataStore = SettingsDataStore(application)
    private val geminiApiClient: GeminiApiClient = GeminiApiClient(httpClient)
    private val dictionaryApiClient: DictionaryApiClient = DictionaryApiClient(httpClient)

    val repository: GrammarRepository = GrammarRepository(
        settingsDataStore = settingsDataStore,
        sentenceDao = database.sentenceDao(),
        geminiApiClient = geminiApiClient,
        dictionaryApiClient = dictionaryApiClient
    )
}

class GrammarGeniusApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
