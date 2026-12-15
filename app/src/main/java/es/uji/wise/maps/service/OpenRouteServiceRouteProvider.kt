package es.uji.wise.maps.service

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName
import es.uji.wise.maps.model.RouteCoordinate
import es.uji.wise.maps.model.RouteNotFoundException
import es.uji.wise.maps.model.RouteServiceUnavailableException
import kotlinx.coroutines.CancellationException
import okhttp3.Call
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private interface OrsDirectionsApi {
    @POST("v2/directions/{profile}/geojson")
    suspend fun directions(
        @Path("profile") profile: String,
        @Header("Authorization") apiKey: String,
        @Body request: OrsDirectionsRequest
    ): OrsDirectionsResponse?
}

private data class OrsDirectionsRequest(
    val coordinates: List<List<Double>>,
    val preference: String,
    val instructions: Boolean = false,
    @SerializedName("alternative_routes") val alternativeRoutes: OrsAlternativeRoutes?
)

private data class OrsAlternativeRoutes(
    @SerializedName("target_count") val targetCount: Int = 3,
    @SerializedName("share_factor") val shareFactor: Double = 0.6,
    @SerializedName("weight_factor") val weightFactor: Double = 1.4
)

private data class OrsDirectionsResponse(val features: List<OrsRouteFeature?>?)
private data class OrsRouteFeature(
    val geometry: OrsLineString?,
    val properties: OrsRouteProperties?
)
private data class OrsLineString(val coordinates: List<List<Double?>?>?)
private data class OrsRouteProperties(val summary: OrsRouteSummary?)
private data class OrsRouteSummary(val distance: Double?, val duration: Double?)
private data class OrsErrorEnvelope(val error: OrsApiError?)
private data class OrsApiError(val code: Int?, val message: String?)

/** Adapter that converts ORS GeoJSON coordinates, units, and DTOs to the routing port. */
class OpenRouteServiceRouteProvider internal constructor(
    private val apiKey: String,
    callFactory: Call.Factory
) : RouteProvider {
    constructor(apiKey: String) : this(apiKey, NetworkClientSingleton.callFactory)

    private val api by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.heigit.org/openrouteservice/")
            .callFactory(callFactory)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OrsDirectionsApi::class.java)
    }

    override suspend fun calculateRoutes(request: RouteProviderRequest): List<RouteProviderResult> {
        if (apiKey.isBlank()) {
            throw RouteServiceUnavailableException("Falta configurar la clave de OpenRouteService")
        }

        val response = try {
            requestDirections(request)
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: IOException) {
            throw RouteServiceUnavailableException(ex.networkErrorMessage(), cause = ex)
        } catch (ex: JsonParseException) {
            throw RouteServiceUnavailableException(
                "OpenRouteService devolvió una respuesta que no se pudo interpretar.",
                cause = ex
            )
        } catch (ex: IllegalStateException) {
            throw RouteServiceUnavailableException(
                "OpenRouteService devolvió una respuesta incompleta.",
                cause = ex
            )
        }

        val features = response?.features
            ?: throw RouteServiceUnavailableException("OpenRouteService respondió sin datos de ruta")
        if (features.isEmpty()) throw RouteNotFoundException()
        return features.mapNotNull { feature -> feature?.toProviderResult() }
            .ifEmpty {
                throw RouteServiceUnavailableException("OpenRouteService devolvió una ruta sin geometría válida")
            }
    }

    private suspend fun requestDirections(request: RouteProviderRequest): OrsDirectionsResponse? {
        try {
            return sendDirections(request, includeAlternatives = request.includeAlternatives)
        } catch (ex: HttpException) {
            val apiError = ex.apiError()
            if (request.includeAlternatives && apiError?.code == ALTERNATIVE_ROUTE_DISTANCE_LIMIT_CODE) {
                // HeiGIT limits alternative-route searches to 100 km. Retry with the
                // requested fastest/shortest/recommended preference and keep its route.
                return try {
                    sendDirections(request, includeAlternatives = false)
                } catch (retry: CancellationException) {
                    throw retry
                } catch (retry: HttpException) {
                    throw retry.toRouteFailure(retry.apiError())
                }
            }
            throw ex.toRouteFailure(apiError)
        }
    }

    private suspend fun sendDirections(
        request: RouteProviderRequest,
        includeAlternatives: Boolean
    ): OrsDirectionsResponse? = api.directions(
        profile = request.profile,
        apiKey = apiKey,
        request = OrsDirectionsRequest(
            coordinates = listOf(
                listOf(request.origin.longitude, request.origin.latitude),
                listOf(request.destination.longitude, request.destination.latitude)
            ),
            preference = request.preference,
            alternativeRoutes = if (includeAlternatives) OrsAlternativeRoutes() else null
        )
    )

    private fun HttpException.toRouteFailure(apiError: OrsApiError?): RuntimeException {
        if (apiError?.code == 2009 || apiError?.code == 2016) return RouteNotFoundException()
        val message = when (code()) {
            401, 403 -> "OpenRouteService rechazó la clave configurada (HTTP ${code()})."
            429 -> "OpenRouteService ha alcanzado el límite de solicitudes (HTTP 429)."
            in 500..599 -> "OpenRouteService no está disponible temporalmente (HTTP ${code()})."
            else -> buildString {
                append("OpenRouteService respondió con HTTP ${code()}.")
                apiError?.message?.takeIf(String::isNotBlank)?.let { append(" $it") }
            }
        }
        return RouteServiceUnavailableException(message, cause = this)
    }

    private fun OrsRouteFeature.toProviderResult(): RouteProviderResult? {
        val summary = properties?.summary ?: return null
        val distance = summary.distance?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val duration = summary.duration?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val coordinates = geometry?.coordinates ?: return null
        val points = coordinates.mapNotNull { pair ->
            val longitude = pair?.getOrNull(0) ?: return@mapNotNull null
            val latitude = pair.getOrNull(1) ?: return@mapNotNull null
            if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
                !longitude.isFinite() || longitude !in -180.0..180.0
            ) return@mapNotNull null
            RouteCoordinate(latitude = latitude, longitude = longitude)
        }
        if (points.isEmpty()) return null
        return RouteProviderResult(
            distanceMeters = distance,
            durationSeconds = duration,
            geometry = points
        )
    }

    private fun HttpException.apiError(): OrsApiError? {
        val body = runCatching { response()?.errorBody()?.string() }.getOrNull() ?: return null
        return runCatching {
            Gson().fromJson(body, OrsErrorEnvelope::class.java)?.error
        }.getOrNull()
    }

    private companion object {
        const val ALTERNATIVE_ROUTE_DISTANCE_LIMIT_CODE = 2004
    }
}

private fun IOException.networkErrorMessage(): String = when (this) {
    is SocketTimeoutException -> "La consulta a OpenRouteService agotó el tiempo de espera."
    is UnknownHostException -> "No se pudo encontrar api.heigit.org. Comprueba la conexión a internet."
    is ConnectException -> "No se pudo conectar con OpenRouteService. Comprueba la conexión a internet."
    else -> "Falló la conexión con OpenRouteService (${javaClass.simpleName})."
}
