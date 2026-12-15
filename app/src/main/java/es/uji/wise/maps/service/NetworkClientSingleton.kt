package es.uji.wise.maps.service

import okhttp3.Call
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Shared HTTP client for external-service adapters; tests can inject isolated clients. */
internal object NetworkClientSingleton {
    val callFactory: Call.Factory by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .build()
    }
}
