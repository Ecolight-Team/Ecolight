package com.example.ecolight.comunicacion

sealed class Resultado {
    data class Ok(val mensaje: String) : Resultado()
    data class Error(val codigo: String) : Resultado()
}

interface DispositivoService {
    suspend fun cambiarLuz(id: Int, encender: Boolean): Resultado
    suspend fun apagarTodo(): Resultado
    suspend fun leerLdr(): Int // luminosidad ambiental 0–100
}