package es.uji.wise.maps.model

class DuplicateUserException(message: String = "El usuario con este correo ya existe") : RuntimeException(message)
class InvalidUserDataException(message: String = "Datos de registro inválidos") : RuntimeException(message)
class InvalidCredentialsException(message: String = "Credenciales inválidas") : RuntimeException(message)
class NoActiveSessionException(message: String = "No hay sesión activa para cerrar") : RuntimeException(message)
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
class VehicleNotFoundException : RuntimeException("Vehículo no encontrado")
class InvalidVehicleDataException(message: String) : RuntimeException(message)

