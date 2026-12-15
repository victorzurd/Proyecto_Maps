package es.uji.wise.maps.service

import com.google.gson.JsonParseException
import es.uji.wise.maps.model.GeocodingUnavailableException
import okhttp3.Call
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.IOException

private interface OrsGeocodingApi {
    @GET("search")
    suspend fun search(
        @Query("text") text: String,
        @Query("api_key") apiKey: String,
        @Query("size") size: Int = 1,
        // Match the app's initial map area when ranking ambiguous names.
        @Query("focus.point.lat") latitude: Double = 39.9945,
        @Query("focus.point.lon") longitude: Double = -0.0688
    ): GeocodeResponse?
}

private data class GeocodeResponse(val features: List<GeocodeFeature?>?)
private data class GeocodeFeature(val geometry: GeocodeGeometry?)
private data class GeocodeGeometry(val coordinates: List<Double?>?)

class OpenRouteServiceMapProvider internal constructor(
    private val apiKey: String,
    callFactory: Call.Factory?
) : MapProvider {
    constructor(apiKey: String) : this(apiKey, NetworkClientSingleton.callFactory)

    private val api by lazy {
        val builder = Retrofit.Builder()
            .baseUrl("https://api.heigit.org/pelias/v1/")
            .addConverterFactory(GsonConverterFactory.create())
        builder.callFactory(callFactory ?: NetworkClientSingleton.callFactory)
        builder.build().create(OrsGeocodingApi::class.java)
    }

    override suspend fun geocode(toponym: String): List<GeoCoordinates> {
        if (apiKey.isBlank()) throw GeocodingUnavailableException()

        val response = try {
            api.search(text = toponym, apiKey = apiKey)
        } catch (_: IOException) {
            throw GeocodingUnavailableException()
        } catch (_: HttpException) {
            throw GeocodingUnavailableException()
        } catch (_: JsonParseException) {
            throw GeocodingUnavailableException()
        } catch (_: IllegalStateException) {
            throw GeocodingUnavailableException()
        }

        val features = response?.features ?: throw GeocodingUnavailableException()
        return features.map { feature ->
            val coordinates = feature?.geometry?.coordinates
            // GeoJSON orders the pair as [longitude, latitude].
            val longitude = coordinates?.getOrNull(0) ?: throw GeocodingUnavailableException()
            val latitude = coordinates.getOrNull(1) ?: throw GeocodingUnavailableException()
            if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
                throw GeocodingUnavailableException()
            }
            GeoCoordinates(latitude = latitude, longitude = longitude)
        }
    }
}
