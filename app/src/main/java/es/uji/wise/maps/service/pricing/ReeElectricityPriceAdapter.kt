package es.uji.wise.maps.service.pricing

import com.google.gson.JsonParseException
import es.uji.wise.maps.model.EnergyPriceUnavailableException
import es.uji.wise.maps.service.NetworkClientSingleton
import okhttp3.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

private interface ReePreciosApi {
    @GET("es/datos/mercados/precios-mercados-tiempo-real")
    fun getPreciosTiempoReal(
        @Query("start_date") startDate: String,
        @Query("end_date") endDate: String,
        @Query("time_trunc") timeTrunc: String = "hour"
    ): retrofit2.Call<ReeResponse>
}

private data class ReeResponse(
    val included: List<ReeIncludedItem?>?
)

private data class ReeIncludedItem(
    val type: String?,
    val id: String?,
    val attributes: ReeAttributes?
)

private data class ReeAttributes(
    val values: List<ReePriceValue?>?
)

private data class ReePriceValue(
    val value: Double?
)

/**
 * Adapter (Patrón Adapter) para la API pública de precios PVPC de Red Eléctrica (REE).
 * Convierte la serie horaria JSON de REE en el precio medio diario en €/MWh.
 */
class ReeElectricityPriceAdapter internal constructor(
    private val callFactory: Call.Factory?,
    private val todayProvider: () -> LocalDate = { LocalDate.now(ZoneId.of("Europe/Madrid")) }
) : ElectricityPriceProvider {
    constructor() : this(NetworkClientSingleton.callFactory)

    private val api: ReePreciosApi by lazy {
        val builder = Retrofit.Builder()
            .baseUrl("https://apidatos.ree.es/")
            .addConverterFactory(GsonConverterFactory.create())
        if (callFactory != null) {
            builder.callFactory(callFactory)
        }
        builder.build().create(ReePreciosApi::class.java)
    }

    override fun getAverageElectricityPriceEurPerMWh(): Double {
        val date = todayProvider()
        val response = try {
            api.getPreciosTiempoReal(
                startDate = "${date}T00:00",
                endDate = "${date}T23:59",
                timeTrunc = "hour"
            ).execute()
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

        val pvpcBlock = response.body()?.included
            ?.firstOrNull { item ->
                item != null && (item.type.equals("PVPC", ignoreCase = true) || item.id == "1001")
            }
            ?: throw EnergyPriceUnavailableException()

        val valores = pvpcBlock.attributes?.values
            ?.mapNotNull { it?.value }
            ?.filter { it.isFinite() && it >= 0.0 }
            .orEmpty()

        if (valores.isEmpty()) {
            throw EnergyPriceUnavailableException()
        }

        return valores.average()
    }
}
