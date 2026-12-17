package es.uji.wise.maps.testing

import es.uji.wise.maps.service.OpenRouteServiceMapProvider
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

internal fun orsTestProvider(
    status: Int,
    body: String,
    onRequest: (Request) -> Unit = {}
): OpenRouteServiceMapProvider = OpenRouteServiceMapProvider("test-key", orsTestClient(status, body, onRequest))

internal fun orsTestClient(
    status: Int,
    body: String,
    onRequest: (Request) -> Unit = {}
): OkHttpClient =
    OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        onRequest(request)
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("Test response")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }.build()
