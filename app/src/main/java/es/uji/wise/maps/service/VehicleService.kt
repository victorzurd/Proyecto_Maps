package es.uji.wise.maps.service

import es.uji.wise.maps.model.DuplicateVehicleException
import es.uji.wise.maps.model.ElementNotFoundException
import es.uji.wise.maps.model.FavoriteSyncException
import es.uji.wise.maps.model.InvalidConsumptionException
import es.uji.wise.maps.model.InvalidDefaultMobilityException
import es.uji.wise.maps.model.InvalidVehicleDataException
import es.uji.wise.maps.model.InvalidVehicleTypeException
import es.uji.wise.maps.model.MobilityMode
import es.uji.wise.maps.model.ReservedVehicleNameException
import es.uji.wise.maps.model.TipoEnergia
import es.uji.wise.maps.model.TipoVehiculo
import es.uji.wise.maps.model.UnauthorizedActionException
import es.uji.wise.maps.model.Vehicle
import es.uji.wise.maps.model.VehicleNotFoundException
import es.uji.wise.maps.model.normalizedVehicleName
import es.uji.wise.maps.repository.VehicleRepository
import java.util.Locale

class VehicleService(
    private val vehicleRepository: VehicleRepository,
    private val sessionManager: SessionManager
) {
    private val nombresReservados = setOf("bicicleta", "a pie")
    private val modosGeneralesDefecto = setOf(MobilityMode.BICICLETA.valor, MobilityMode.A_PIE.valor)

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
        val normalizedName = cleanName.normalizedVehicleName()

        if (nombresReservados.contains(normalizedName)) {
            throw ReservedVehicleNameException()
        }

        val tipoValido = TipoVehiculo.fromString(tipo)
            ?: throw InvalidVehicleTypeException()

        if (consumoMedio != null && consumoMedio <= 0.0) {
            throw InvalidConsumptionException()
        }

        val userVehicles = vehicleRepository.findAllByUser(session.email)
        if (userVehicles.any { it.nombre.normalizedVehicleName() == normalizedName }) {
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

    /** HU-11: Update the editable fields of an existing vehicle. */
    fun updateVehicle(
        nombreActual: String,
        nombre: String,
        tipoEnergia: String?,
        consumoMedio: Double?
    ): Vehicle {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) throw UnauthorizedActionException()

        val currentName = nombreActual.normalizedVehicleName()
        val current = vehicleRepository.findAllByUser(session.email)
            .find { it.nombre.normalizedVehicleName() == currentName }
            ?: throw VehicleNotFoundException()

        val cleanName = nombre.trim()
        if (cleanName.isEmpty()) throw InvalidVehicleDataException("Introduce un nombre para el vehículo.")
        if (cleanName.normalizedVehicleName() in nombresReservados) throw ReservedVehicleNameException()
        if (consumoMedio != null && (!consumoMedio.isFinite() || consumoMedio <= 0.0)) {
            throw InvalidConsumptionException()
        }

        val energy = tipoEnergia?.let {
            TipoEnergia.fromString(it)?.valor ?: throw InvalidVehicleDataException("Tipo de energía no válido")
        }
        val updated = current.copy(nombre = cleanName, tipoEnergia = energy, consumoMedio = consumoMedio)
        if (!vehicleRepository.update(session.email, current, updated)) throw VehicleNotFoundException()
        return updated
    }

    private val vehicleOrder = FavoriteFirstOrderStrategy<Vehicle>({ it.favorito }, { it.ordenAlta })

    /**
     * HU-10: Consultar la lista de vehículos
     */
    fun getVehicles(): List<Vehicle> {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) {
            throw UnauthorizedActionException("Acción no autorizada")
        }

        return vehicleOrder.sort(vehicleRepository.findAllByUser(session.email))
    }

    /**
     * HU-20: Alternar estado favorito de un vehículo y devolver la lista ordenada.
     */
    fun toggleFavorite(nombre: String): List<Vehicle> {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) {
            throw UnauthorizedActionException()
        }
        val normalizedTarget = nombre.normalizedVehicleName()
        if (normalizedTarget.isEmpty()) throw ElementNotFoundException()
        return try {
            val existing = vehicleRepository.findAllByUser(session.email)
                .firstOrNull { it.nombre.normalizedVehicleName() == normalizedTarget }
                ?: throw ElementNotFoundException()
            if (!vehicleRepository.updateFavorite(session.email, existing.nombre, !existing.favorito)) {
                throw ElementNotFoundException()
            }
            vehicleOrder.sort(vehicleRepository.findAllByUser(session.email))
        } catch (ex: ElementNotFoundException) {
            throw ex
        } catch (ex: UnauthorizedActionException) {
            throw ex
        } catch (ex: RuntimeException) {
            throw FavoriteSyncException(cause = ex)
        }
    }

    /**
     * HU-21: Consultar el vehículo o modo de transporte por defecto
     */
    fun getDefaultMobility(): String? {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) {
            throw UnauthorizedActionException()
        }

        return vehicleRepository.findDefaultMobility(session.email)
    }

    /**
     * HU-21: Establecer el vehículo o modo de transporte por defecto
     */
    @Synchronized
    fun setDefaultMobility(mobility: String?): String {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) {
            throw UnauthorizedActionException()
        }

        val cleanValue = mobility?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw InvalidDefaultMobilityException()
        val normalizedValue = cleanValue.normalizedVehicleName()

        val canonicalValue = if (normalizedValue in modosGeneralesDefecto) {
            normalizedValue
        } else {
            vehicleRepository.findAllByUser(session.email)
                .firstOrNull { it.nombre.normalizedVehicleName() == normalizedValue }
                ?.nombre
                ?: throw InvalidDefaultMobilityException()
        }

        vehicleRepository.saveDefaultMobility(session.email, canonicalValue)
        return canonicalValue
    }

    /**
     * HU-12: Eliminar un vehículo por nombre
     */
    fun deleteVehicle(nombre: String): Boolean {
        val session = sessionManager.sesionActiva
        if (session == null || !session.autenticado) {
            throw UnauthorizedActionException()
        }

        val cleanName = nombre.trim()
        if (cleanName.isEmpty()) {
            throw VehicleNotFoundException()
        }

        val deleted = vehicleRepository.deleteByName(session.email, cleanName)
        if (!deleted) {
            throw VehicleNotFoundException()
        }

        return true
    }
}
