// model/Habitacion.kt
package com.example.ecolight.model
data class Habitacion(val id: Int, var nombre: String, var potenciaW: Int,
                      var encendida: Boolean = false, var horaEncendido: Long? = null)
data class Evento(val hora: Long, val idHabitacion: Int, val accion: String)

// comunicacion/DispositivoService.kt
sealed class Resultado {
    data class Ok(val mensaje: String) : Resultado()
    data class Error(val codigo: String) : Resultado()
}
interface DispositivoService {
    suspend fun cambiarLuz(id: Int, encender: Boolean): Resultado
    suspend fun apagarTodo(): Resultado
    suspend fun leerLdr(): Int   // luminosidad ambiental 0–100 %
}
