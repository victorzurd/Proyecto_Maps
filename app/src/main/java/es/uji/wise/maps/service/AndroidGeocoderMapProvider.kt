package es.uji.wise.maps.service

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import es.uji.wise.maps.model.GeocodingUnavailableException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AndroidGeocoderMapProvider(context: Context) : MapProvider {
    private val geocoder = Geocoder(context.applicationContext)

    override suspend fun geocode(toponym: String): List<GeoCoordinates> {
        if (!Geocoder.isPresent()) throw GeocodingUnavailableException()

        val addresses = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(12_000) {
                    suspendCancellableCoroutine<List<Address>> { continuation ->
                        geocoder.getFromLocationName(toponym, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                continuation.resume(addresses)
                            }

                            override fun onError(errorMessage: String?) {
                                continuation.resumeWithException(GeocodingUnavailableException())
                            }
                        })
                    }
                } ?: throw GeocodingUnavailableException()
            } else {
                @Suppress("DEPRECATION")
                withContext(Dispatchers.IO) { geocoder.getFromLocationName(toponym, 1).orEmpty() }
            }
        } catch (_: IOException) {
            throw GeocodingUnavailableException()
        }

        return addresses.map { address ->
            if (!address.hasLatitude() || !address.hasLongitude()) {
                throw GeocodingUnavailableException()
            }
            GeoCoordinates(address.latitude, address.longitude)
        }
    }
}
