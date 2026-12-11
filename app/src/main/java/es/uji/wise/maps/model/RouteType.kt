package es.uji.wise.maps.model

enum class RouteType(val value: String) {
    FASTEST("más rápida"),
    SHORTEST("más corta"),
    CHEAPEST("más económica");

    companion object {
        fun fromValue(value: String?): RouteType? = entries.firstOrNull { it.value == value }
    }
}
