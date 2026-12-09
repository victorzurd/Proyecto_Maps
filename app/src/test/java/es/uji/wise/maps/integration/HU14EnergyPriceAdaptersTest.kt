package es.uji.wise.maps.integration

import es.uji.wise.maps.model.EnergyPriceUnavailableException
import es.uji.wise.maps.model.FuelType
import es.uji.wise.maps.service.pricing.DatosGobFuelPriceAdapter
import es.uji.wise.maps.service.pricing.ReeElectricityPriceAdapter
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReference

class HU14EnergyPriceAdaptersTest {

    private fun fakeCallFactory(
        status: Int,
        body: String,
        onRequest: (Request) -> Unit = {}
    ): Call.Factory = Call.Factory { request ->
        onRequest(request)
        object : Call {
            private var executed = false
            private var canceled = false
            override fun request(): Request = request
            override fun execute(): Response {
                executed = true
                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(status)
                    .message(if (status in 200..299) "OK" else "Error")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            override fun enqueue(responseCallback: Callback) {
                responseCallback.onResponse(this, execute())
            }
            override fun cancel() { canceled = true }
            override fun isExecuted(): Boolean = executed
            override fun isCanceled(): Boolean = canceled
            override fun timeout(): Timeout = Timeout.NONE
            override fun clone(): Call = this
        }
    }

    @Test
    fun `DatosGobFuelPriceAdapter parsea comas decimales y calcula la media nacional`() {
        val capturedRequest = AtomicReference<Request>()
        val json = """
            {
              "Fecha": "13/09/2023 9:49:15",
              "ListaEESSPrecio": [
                {"Precio Gasolina 95 E5": "1,600", "Precio Gasoleo A": "1,500"},
                {"Precio Gasolina 95 E5": "1,700", "Precio Gasoleo A": ""},
                {"Precio Gasolina 95 E5": "", "Precio Gasoleo A": "1,600"}
              ]
            }
        """.trimIndent()

        val adapter = DatosGobFuelPriceAdapter(fakeCallFactory(200, json) { capturedRequest.set(it) })

        assertEquals(1.65, adapter.getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95), 0.0001)
        assertEquals(1.55, adapter.getAverageFuelPriceEurPerLiter(FuelType.GASOLEO_A), 0.0001)
        assertEquals("sedeaplicaciones.minetur.gob.es", capturedRequest.get().url.host)
        assertEquals(
            "/ServiciosRESTCarburantes/PreciosCarburantes/EstacionesTerrestres",
            capturedRequest.get().url.encodedPath
        )
    }

    @Test
    fun `DatosGobFuelPriceAdapter lanza EnergyPriceUnavailableException ante error HTTP`() {
        val adapter = DatosGobFuelPriceAdapter(fakeCallFactory(503, """{"error":"down"}"""))

        assertThrows(EnergyPriceUnavailableException::class.java) {
            adapter.getAverageFuelPriceEurPerLiter(FuelType.GASOLINA_95)
        }
    }

    @Test
    fun `ReeElectricityPriceAdapter extrae el bloque PVPC y calcula la media diaria`() {
        val capturedRequest = AtomicReference<Request>()
        val json = """
            {
              "included": [
                {
                  "type": "Precio mercado spot",
                  "id": "600",
                  "attributes": { "values": [{"value": 500.0}] }
                },
                {
                  "type": "PVPC",
                  "id": "1001",
                  "attributes": {
                    "values": [
                      {"value": 100.0, "datetime": "2026-12-09T00:00:00.000+01:00"},
                      {"value": 140.0, "datetime": "2026-12-09T01:00:00.000+01:00"}
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val adapter = ReeElectricityPriceAdapter(
            callFactory = fakeCallFactory(200, json) { capturedRequest.set(it) },
            todayProvider = { LocalDate.of(2026, 12, 9) }
        )

        assertEquals(120.0, adapter.getAverageElectricityPriceEurPerMWh(), 0.0001)
        val url = capturedRequest.get().url
        assertEquals("apidatos.ree.es", url.host)
        assertEquals("/es/datos/mercados/precios-mercados-tiempo-real", url.encodedPath)
        assertEquals("2026-12-09T00:00", url.queryParameter("start_date"))
        assertEquals("2026-12-09T23:59", url.queryParameter("end_date"))
        assertEquals("hour", url.queryParameter("time_trunc"))
    }

    @Test
    fun `ReeElectricityPriceAdapter lanza EnergyPriceUnavailableException ante error HTTP`() {
        val adapter = ReeElectricityPriceAdapter(
            callFactory = fakeCallFactory(503, """{"errors":[]}"""),
            todayProvider = { LocalDate.of(2026, 12, 9) }
        )

        assertThrows(EnergyPriceUnavailableException::class.java) {
            adapter.getAverageElectricityPriceEurPerMWh()
        }
    }
}
