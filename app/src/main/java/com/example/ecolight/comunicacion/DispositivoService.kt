package com.example.ecolight.comunicacion

/** Estado completo del dispositivo, respuesta de GET /estado. */
data class EstadoDispositivo(
    /** id de la luz -> true si está encendida. */
    val luces: Map<Int, Boolean>,
    /** Luz ambiental del LDR, de 0 a 100 %. */
    val luzAmbiental: Int
)

/**
 * Contrato con el dispositivo. Lo implementan:
 * - MockDispositivoService (simulación, ahora).
 * - HttpDispositivoService (ESP32 por Wi-Fi + HTTP REST, a futuro).
 */
interface DispositivoService {
    /** POST /luces/{id} con {"estado":"ON"} o {"estado":"OFF"}. */
    suspend fun cambiarLuz(id: Int, encender: Boolean): Resultado

    /** Apaga todas las luces (Modo Salida). */
    suspend fun apagarTodo(): Resultado


    /** Luz ambiental del LDR, de 0 a 100 %. */
    suspend fun leerLdr(): Int

    /** GET /estado. Devuelve null si el dispositivo no responde. */
    suspend fun consultarEstado(): EstadoDispositivo?
}
