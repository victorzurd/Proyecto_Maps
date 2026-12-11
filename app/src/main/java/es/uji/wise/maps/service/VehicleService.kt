package es.uji.wise.maps.service

import es.uji.wise.maps.model.DuplicateVehicleException
import es.uji.wise.maps.model.InvalidConsumptionException
import es.uji.wise.maps.model.InvalidVehicleTypeException
import es.uji.wise.maps.model.ReservedVehicleNameException
import es.uji.wise.maps.model.TipoVehiculo
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.repository.VehicleRepository
import java.util.Locale

class VehicleService(
    private val vehicleRepository: VehicleRepository,
    private val sessionManager: SessionManager
) {
    private val nombresReservados = setOf("bicicleta", "a pie")

    fun updateVehicle(
        nombreActual: String,
        nombre: String,
        tipoEnergia: String?,
        consumoMedio: Double?
    ): Vehicle = TODO("HU-11")

    /**
     * HU-09: Dar de alta un vehículo
     */
    fun addVehicle(
        nombre: String,
        tipo: String,
        tipoEnergia: String? = null,
        consumoMedio: Double? = null
    ): Vehicle {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) {
            throw UnauthorizedActionException()
        }

        val cleanName = nombre.trim()
        val normalizedName = cleanName.lowercase(Locale.ROOT)

        if (nombresReservados.contains(normalizedName)) {
            throw ReservedVehicleNameException()
        }

        val tipoValido = TipoVehiculo.fromString(tipo)
            ?: throw InvalidVehicleTypeException()

        if (consumoMedio != null && consumoMedio <= 0.0) {
            throw InvalidConsumptionException()
        }

        val userVehicles = vehicleRepository.findAllByUser(session.email)
        if (userVehicles.any { it.nombre.trim().lowercase(Locale.ROOT) == normalizedName }) {
            throw DuplicateVehicleException()
        }

        val nuevoOrden = (userVehicles.maxOfOrNull { it.ordenAlta } ?: 0) + 1
        val nuevoVehiculo = Vehicle(
            nombre = cleanName,
            tipo = tipoValido.valor,
            tipoEnergia = tipoEnergia?.trim()?.lowercase(Locale.ROOT),
            consumoMedio = consumoMedio,
            favorito = false,
            ordenAlta = nuevoOrden
        )

        vehicleRepository.save(session.email, nuevoVehiculo)
        return nuevoVehiculo
    }

    /**
     * HU-10: Consultar la lista de vehículos
     */
    fun getVehicles(): List<Vehicle> {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) {
            throw UnauthorizedActionException("Acción no autorizada")
        }

        return vehicleRepository.findAllByUser(session.email)
            .sortedWith(
                compareByDescending<Vehicle> { it.favorito }
                    .thenBy { it.ordenAlta }
            )
    }
}
