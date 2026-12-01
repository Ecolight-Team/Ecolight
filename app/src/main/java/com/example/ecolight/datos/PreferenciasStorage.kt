package com.example.ecolight.datos

import android.content.Context
import com.example.ecolight.model.Evento
import com.example.ecolight.model.Habitacion
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PreferenciasStorage(context: Context) {

    private val prefs = context.getSharedPreferences("ecolight_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun guardarHabitaciones(habitaciones: List<Habitacion>) {
        prefs.edit().putString(KEY_HABITACIONES, gson.toJson(habitaciones)).apply()
    }

    fun cargarHabitaciones(): List<Habitacion> {
        val json = prefs.getString(KEY_HABITACIONES, null) ?: return habitacionesIniciales()
        val tipo = object : TypeToken<List<Habitacion>>() {}.type
        return runCatching { gson.fromJson<List<Habitacion>>(json, tipo) }.getOrNull()
            ?: habitacionesIniciales()
    }

    fun guardarTarifa(tarifaPorKwh: Double) {
        prefs.edit().putFloat(KEY_TARIFA, tarifaPorKwh.toFloat()).apply()
    }

    fun cargarTarifa(): Double {
        val valor = prefs.getFloat(KEY_TARIFA, 200f).toDouble()
        return if (valor > 0.0) valor else 200.0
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

    fun cargarTiempoDiarioMs(ahoraMs: Long = System.currentTimeMillis()): MutableMap<Int, Long> {
        val hoy = claveDia(ahoraMs)
        val diaGuardado = prefs.getString(KEY_DIA_ACTUAL, null)
        if (diaGuardado != hoy) {
            prefs.edit()
                .putString(KEY_DIA_ACTUAL, hoy)
                .putString(KEY_TIEMPO_DIARIO, gson.toJson(emptyMap<Int, Long>()))
                .apply()
            return mutableMapOf()
        }
        val json = prefs.getString(KEY_TIEMPO_DIARIO, null) ?: return mutableMapOf()
        val tipo = object : TypeToken<MutableMap<Int, Long>>() {}.type
        return runCatching { gson.fromJson<MutableMap<Int, Long>>(json, tipo) }.getOrNull()
            ?: mutableMapOf()
    }

    fun guardarTiempoDiarioMs(tiemposPorHabitacion: Map<Int, Long>, ahoraMs: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putString(KEY_DIA_ACTUAL, claveDia(ahoraMs))
            .putString(KEY_TIEMPO_DIARIO, gson.toJson(tiemposPorHabitacion))
            .apply()
    }

    private fun claveDia(ms: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(ms))
    }

    private fun habitacionesIniciales(): List<Habitacion> = listOf(
        Habitacion(id = 1, nombre = "Living", potenciaW = 12),
        Habitacion(id = 2, nombre = "Dormitorio", potenciaW = 9),
        Habitacion(id = 3, nombre = "Cocina", potenciaW = 15),
        Habitacion(id = 4, nombre = "Baño", potenciaW = 9)
    )

    companion object {
        private const val KEY_HABITACIONES = "habitaciones_json"
        private const val KEY_TARIFA = "tarifa_kwh"
        private const val KEY_EVENTOS = "eventos_json"
        private const val KEY_DIA_ACTUAL = "dia_actual"
        private const val KEY_TIEMPO_DIARIO = "tiempo_diario_json"
    }
}