package es.uji.wise.maps.service

/**
 * Estrategia genérica de ordenación de listados de dominio (Patrón GoF Strategy).
 */
fun interface OrderStrategy<T> {
    fun sort(items: List<T>): List<T>
}

/**
 * HU-20: Ordena primero los elementos marcados como favoritos y conserva en cada
 * grupo el orden de alta original.
 */
class FavoriteFirstOrderStrategy<T>(
    private val isFavorite: (T) -> Boolean,
    private val registrationOrder: (T) -> Int
) : OrderStrategy<T> {
    override fun sort(items: List<T>): List<T> =
        items.sortedWith(
            compareByDescending(isFavorite).thenBy(registrationOrder)
        )
}
