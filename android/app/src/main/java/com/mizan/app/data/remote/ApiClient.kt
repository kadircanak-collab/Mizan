package com.mizan.app.data.remote

import com.mizan.app.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class ApiClient(initialBaseUrl: String = DEFAULT_EMULATOR_BASE_URL) {

    @Volatile
    private var currentBaseUrl: String = normalizeBaseUrl(initialBaseUrl)

    @Volatile
    private var apiService: MizanApiService = buildService(currentBaseUrl)

    val baseUrl: String
        get() = currentBaseUrl

    val service: MizanApiService
        get() = apiService

    @Synchronized
    fun updateBaseUrl(newUrl: String): String {
        val normalized = normalizeBaseUrl(newUrl)
        if (normalized != currentBaseUrl) {
            currentBaseUrl = normalized
            apiService = buildService(normalized)
        }
        return currentBaseUrl
    }

    private fun buildService(url: String): MizanApiService {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(url)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(MizanApiService::class.java)
    }

    companion object {
        const val DEFAULT_EMULATOR_BASE_URL = "http://10.0.2.2:8000/"
        const val EXAMPLE_LAN_BASE_URL = "http://192.168.0.108:8000/"

        fun normalizeBaseUrl(raw: String): String {
            var cleaned = raw.trim()
            if (cleaned.isEmpty()) return DEFAULT_EMULATOR_BASE_URL
            if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) {
                cleaned = "http://$cleaned"
            }
            if (!cleaned.endsWith("/")) {
                cleaned = "$cleaned/"
            }
            return cleaned
        }
    }
}
