package es.uji.wise.maps.model

class DuplicateUserException(message: String = "El usuario con este correo ya existe") : RuntimeException(message)
class InvalidUserDataException(message: String = "Datos de registro inválidos") : RuntimeException(message)
class InvalidCredentialsException(message: String = "Credenciales inválidas") : RuntimeException(message)
class NoActiveSessionException(message: String = "No hay sesión activa para cerrar") : RuntimeException(message)
class AccountDeletionCancelledException : RuntimeException("Operación cancelada. La cuenta permanece activa.")
class AccountDeletionFailedException(cause: Throwable) : RuntimeException("No se pudo eliminar la cuenta", cause)
class UnauthorizedActionException(message: String = "Acción no autorizada") : RuntimeException(message)
class InvalidCoordinatesException(message: String = "Coordenadas fuera de rango válido") : RuntimeException(message)
class DuplicatePlaceException(message: String = "Ya existe un lugar con ese nombre") : RuntimeException(message)
class PlaceNotFoundException : RuntimeException("Lugar de interés no encontrado")
class ToponymNotFoundException : RuntimeException("Topónimo no encontrado")
class GeocodingUnavailableException : RuntimeException("Servicio de geocodificación no disponible")
class DuplicateVehicleException(message: String = "Ya existe un vehículo con ese nombre") : RuntimeException(message)
class InvalidVehicleTypeException(message: String = "Tipo de vehículo no válido") : RuntimeException(message)
class InvalidConsumptionException(message: String = "Consumo no válido") : RuntimeException(message)
class ReservedVehicleNameException(message: String = "Nombre reservado") : RuntimeException(message)
class RouteNotCalculatedException(message: String = "No hay ruta calculada") : RuntimeException(message)
class InvalidRouteDistanceException(message: String = "La distancia de la ruta debe ser mayor que 0") : RuntimeException(message)
class InvalidVehicleForCostException(message: String = "El vehículo debe ser un coche con energía y consumo medio válidos") : RuntimeException(message)
class EnergyPriceUnavailableException(
    message: String = "Servicio de precios de energía no disponible",
    cause: Throwable? = null
) : RuntimeException(message, cause)
class VehicleNotFoundException : RuntimeException("Vehículo no encontrado")
class InvalidVehicleDataException(message: String) : RuntimeException(message)
class InvalidRouteCriterionException(message: String = "Criterio de ruta no válido") : RuntimeException(message)
class OriginPlaceNotFoundException(message: String = "Lugar de origen no registrado") : RuntimeException(message)
class DestinationPlaceNotFoundException(message: String = "Lugar de destino no registrado") : RuntimeException(message)
class InvalidMobilityException(message: String = "Modo de movilidad no válido") : RuntimeException(message)
class MissingMobilityException(message: String = "Falta movilidad") : RuntimeException(message)
class SameRoutePlaceException(
    message: String = "El origen y el destino no pueden ser el mismo lugar"
) : RuntimeException(message)
class RouteServiceUnavailableException(
    message: String = "Servicio de rutas no disponible",
    cause: Throwable? = null
) : RuntimeException(message, cause)
class RouteNotFoundException(message: String = "No se ha encontrado ninguna ruta") : RuntimeException(message)
class RouteVehicleNotFoundException(message: String = "Vehículo no encontrado") : RuntimeException(message)
class VehicleMobilityMismatchException(
    message: String = "El vehículo no corresponde al modo de movilidad"
) : RuntimeException(message)
class InvalidRouteVehicleEnergyException(
    message: String = "El vehículo debe tener un tipo de energía específico para calcular el coste"
) : RuntimeException(message)
class InvalidRouteVehicleConsumptionException(
    message: String = "El vehículo debe tener un consumo positivo para calcular el coste"
) : RuntimeException(message)
class InvalidMobilityForCaloriesException(
    message: String = "El cálculo de calorías solo aplica a rutas a pie o en bicicleta"
) : RuntimeException(message)
class InvalidBodyWeightException(
    message: String = "El peso corporal debe ser mayor que 0"
) : RuntimeException(message)
class InvalidDefaultMobilityException(
    message: String = "Vehículo o modo de transporte no válido"
) : RuntimeException(message)
class SavedRouteNotFoundException : RuntimeException("Ruta guardada no encontrada")
class DuplicateRouteException(
    message: String = "La ruta ya está guardada"
) : RuntimeException(message)

class PersistenceCommitException(
    message: String = "No se pudo confirmar la escritura persistente",
    cause: Throwable? = null
) : RuntimeException(message, cause)

class ElementNotFoundException(
    message: String = "Elemento no encontrado"
) : RuntimeException(message)

class FavoriteSyncException(
    message: String = "No se pudo actualizar el favorito por falta de conexión",
    cause: Throwable? = null
) : RuntimeException(message, cause)

