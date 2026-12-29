package es.uji.wise.maps.repository

/** Un borrado conserva su estado anterior hasta que se completa la operación de cuenta. */
fun interface Deletion {
    fun restore()
}
