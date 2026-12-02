package com.example.ecolight.model

/**
 * Una habitación y su luz.
 * Es inmutable (todo es val): para cambiarla se crea una copia con copy().
 * Así Compose detecta el cambio y actualiza la pantalla.
 */
data class Habitacion(
    val id: Int,
    val nombre: String,
    val potenciaW: Double,
    val encendida: Boolean = false,
    /** Momento (en milisegundos) en que se encendió. Es null si está apagada. */
    val horaEncendido: Long? = null
)
