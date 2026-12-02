package com.example.ecolight.datos

import android.content.Context
import com.example.ecolight.model.Evento
import com.example.ecolight.model.Habitacion
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Consumo acumulado de un día.
 * - tiempoMs y kwh: por id de habitación, sólo de tramos ya cerrados (luz apagada).
 * - kwhEliminadas: consumo de hoy de habitaciones que se eliminaron, para que no desaparezca del total.
 */
data class RegistroDia(
    val dia: String,
    val tiempoMs: Map<Int, Long> = emptyMap(),
    val kwh: Map<Int, Double> = emptyMap(),
    val kwhEliminadas: Double = 0.0
)

class PreferenciasStorage(context: Context) {

    private val prefs = context.getSharedPreferences("ecolight_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun guardarHabitaciones(habitaciones: List<Habitacion>) {
        prefs.edit().putString(KEY_HABITACIONES, gson.toJson(habitaciones)).apply()
    }

    fun cargarHabitaciones(): List<Habitacion> {
        val json = prefs.getString(KEY_HABITACIONES, null) ?: return HABITACIONES_INICIALES
        val tipo = object : TypeToken<List<Habitacion>>() {}.type
        return runCatching { gson.fromJson<List<Habitacion>>(json, tipo) }.getOrNull()
            ?: HABITACIONES_INICIALES
    }

    fun guardarTarifa(tarifaPorKwh: Double) {
        // Se guarda como texto para no perder decimales (Float los redondea).
        prefs.edit().putString(KEY_TARIFA, tarifaPorKwh.toString()).apply()
    }

    fun cargarTarifa(): Double {
        val valor = prefs.getString(KEY_TARIFA, null)?.toDoubleOrNull() ?: TARIFA_INICIAL
        return if (valor > 0.0) valor else TARIFA_INICIAL
    }

    fun guardarEventos(eventos: List<Evento>) {
        prefs.edit().putString(KEY_EVENTOS, gson.toJson(eventos)).apply()
    }

    fun cargarEventos(): List<Evento> {
        val json = prefs.getString(KEY_EVENTOS, null) ?: return emptyList()
        val tipo = object : TypeToken<List<Evento>>() {}.type
        return runCatching { gson.fromJson<List<Evento>>(json, tipo) }.getOrNull()
            ?: emptyList()
    }

    fun guardarRegistroDia(registro: RegistroDia) {
        prefs.edit().putString(KEY_REGISTRO_DIA, gson.toJson(registro)).apply()
    }

    /** Devuelve el registro guardado, o null si no hay. El repositorio revisa si es de hoy. */
    fun cargarRegistroDia(): RegistroDia? {
        val json = prefs.getString(KEY_REGISTRO_DIA, null) ?: return null
        return runCatching { gson.fromJson(json, RegistroDia::class.java) }.getOrNull()
    }

    companion object {
        private const val KEY_HABITACIONES = "habitaciones_json"
        private const val KEY_TARIFA = "tarifa_kwh_texto"
        private const val KEY_EVENTOS = "eventos_json"
        private const val KEY_REGISTRO_DIA = "registro_dia_json"

        /** Valores iniciales: los mismos que muestra la interfaz. */
        const val TARIFA_INICIAL = 180.0

        val HABITACIONES_INICIALES = listOf(
            Habitacion(id = 1, nombre = "Living", potenciaW = 9.0),
            Habitacion(id = 2, nombre = "Dormitorio", potenciaW = 9.0),
            Habitacion(id = 3, nombre = "Cocina", potenciaW = 12.0),
            Habitacion(id = 4, nombre = "Baño", potenciaW = 7.0),
            Habitacion(id = 5, nombre = "Patio", potenciaW = 15.0)
        )
    }
}
