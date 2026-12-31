package es.uji.wise.maps.service.pricing

import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName
import es.uji.wise.maps.model.EnergyPriceUnavailableException
import es.uji.wise.maps.model.FuelType
import es.uji.wise.maps.service.NetworkClientSingleton
import okhttp3.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import java.io.IOException

private interface DatosGobCarburantesApi {
    @GET("EstacionesTerrestres/")
    fun getEstacionesTerrestres(): retrofit2.Call<EstacionesTerrestresResponse>
}

private data class EstacionesTerrestresResponse(
    @SerializedName("ListaEESSPrecio")
    val estaciones: List<Map<String, String?>>?
)

/**
 * Adapter (Patrón Adapter) para la API pública de precios de carburantes de datos.gob.es.
 * Desacopla el formato JSON (comas decimales y nombres de campo españoles) del dominio.
 */
class DatosGobFuelPriceAdapter internal constructor(
    private val callFactory: Call.Factory?
) : FuelPriceProvider {
    constructor() : this(NetworkClientSingleton.callFactory)

    private val api: DatosGobCarburantesApi by lazy {
        val builder = Retrofit.Builder()
            .baseUrl("https://energia.serviciosmin.gob.es/ServiciosRestCarburantes/PreciosCarburantes/")
            .addConverterFactory(GsonConverterFactory.create())
        if (callFactory != null) {
            builder.callFactory(callFactory)
        }
        builder.build().create(DatosGobCarburantesApi::class.java)
    }

    override fun getAverageFuelPriceEurPerLiter(fuelType: FuelType): Double {
        val response = try {
            api.getEstacionesTerrestres().execute()
        } catch (_: IOException) {
            throw EnergyPriceUnavailableException()
        } catch (_: JsonParseException) {
            throw EnergyPriceUnavailableException()
        } catch (_: IllegalStateException) {
            throw EnergyPriceUnavailableException()
        }

        if (!response.isSuccessful) {
            throw EnergyPriceUnavailableException()
        }

        val estaciones = response.body()?.estaciones
            ?: throw EnergyPriceUnavailableException()

        val precios = estaciones.mapNotNull { estacion ->
            estacion[fuelType.apiFieldName]
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.replace(',', '.')
                ?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it > 0.0 }
        }

        if (precios.isEmpty()) {
            throw EnergyPriceUnavailableException()
        }

        return precios.average()
    }
}
