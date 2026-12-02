package com.example.ecolight.model

/**
 * Un registro del historial.
 * Guarda el nombre de la habitación para que el evento se pueda mostrar
 * aunque la habitación se elimine después.
 */
data class Evento(
    val hora: Long,
    val idHabitacion: Int,
    val nombreHabitacion: String,
    val accion: String,
    /** true mientras la respuesta venga del mock y no de un ESP32 real. */
    val simulado: Boolean = true
) {
    companion object {
        const val ENCENDIDA = "ENCENDIDA"
        const val APAGADA = "APAGADA"
        const val APAGADA_MODO_SALIDA = "APAGADA_MODO_SALIDA"
    }
}
