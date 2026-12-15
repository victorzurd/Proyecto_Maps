package es.uji.wise.maps.model

import java.util.Locale

enum class RouteType(val value: String) {
    FASTEST("más rápida"),
    SHORTEST("más corta"),
    CHEAPEST("más económica");

    fun label(): String = value.replaceFirstChar { it.uppercase() }

    companion object {
        fun fromValue(value: String?): RouteType? {
            val normalized = value?.trim()?.lowercase(Locale.ROOT) ?: return null
            return entries.firstOrNull { it.value == normalized }
        }
    }
}
