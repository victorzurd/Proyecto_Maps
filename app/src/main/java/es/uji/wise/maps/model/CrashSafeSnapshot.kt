package es.uji.wise.maps.model

const val INCOMPLETE_OPERATION_RECOVERY_MESSAGE =
    "Se restauró el último estado confirmado. La operación anterior no se completó."

/**
 * Instantánea inmutable y desacoplada del estado completo de un usuario (HU-24).
 */
data class UserStateSnapshot(
    val lugares: List<PlaceOfInterest> = emptyList(),
    val vehiculos: List<Vehicle> = emptyList(),
    val rutasGuardadas: List<Route> = emptyList(),
    val tipoRutaDefecto: String? = null,
    val movilidadDefecto: String? = null
)

/**
 * Resultado de la recuperación tras un cierre inesperado del proceso (HU-24).
 */
data class CrashRecoveryResult(
    val state: UserStateSnapshot,
    val discardedIncompleteOperation: Boolean = false,
    val recoveryMessage: String? = null
)
