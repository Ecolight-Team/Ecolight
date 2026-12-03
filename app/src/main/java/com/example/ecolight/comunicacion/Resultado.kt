package com.example.ecolight.comunicacion

/** Respuesta de un comando enviado al dispositivo (mock ahora, ESP32 después). */
sealed class Resultado {
    data class Ok(val mensaje: String = "OK") : Resultado()
    data class Error(val codigo: String, val mensaje: String = "") : Resultado()
}

/** Códigos de error compartidos entre la app, el mock y el ESP32. */
object CodigosError {
    /** Lo genera la app cuando se agota el tiempo de espera. */
    const val DISPOSITIVO_NO_RESPONDE = "DISPOSITIVO_NO_RESPONDE"

    /** Lo responde el ESP32 cuando el id de la luz no existe. */
    const val ID_INVALIDO = "ID_INVALIDO"

    /** Lo genera la app cuando el usuario escribe un valor no válido. */
    const val DATOS_INVALIDOS = "DATOS_INVALIDOS"
}
