package com.example.ecolight.datos

import com.example.ecolight.model.Habitacion
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object CalculadoraConsumo {

    fun calcularKwh(potenciaW: Double, horas: Double): Double {
        if (potenciaW <= 0.0 || horas <= 0.0) return 0.0
        return (potenciaW * horas) / 1000.0
    }

    fun calcularCosto(kwh: Double, tarifaPorKwh: Double): Double {
        if (kwh <= 0.0 || tarifaPorKwh <= 0.0) return 0.0
        return kwh * tarifaPorKwh
    }

    /** Tiempo desde que se encendió la luz, para mostrar "Encendida hace...". */
    fun tiempoEncendidaActualMs(habitacion: Habitacion, ahoraMs: Long = System.currentTimeMillis()): Long {
        val inicio = habitacion.horaEncendido ?: return 0L
        if (!habitacion.encendida) return 0L
        return (ahoraMs - inicio).coerceAtLeast(0L)
    }

    /** Igual que el anterior, pero sólo cuenta desde las 00:00 de hoy. Se usa para el consumo del día. */
    fun tiempoEncendidaHoyMs(habitacion: Habitacion, ahoraMs: Long = System.currentTimeMillis()): Long {
        val inicio = habitacion.horaEncendido ?: return 0L
        if (!habitacion.encendida) return 0L
        val desde = maxOf(inicio, inicioDelDiaMs(ahoraMs))
        return (ahoraMs - desde).coerceAtLeast(0L)
    }

    fun msAHoras(ms: Long): Double = ms / 3_600_000.0

    /** Las 00:00 del día de [ms], en milisegundos. */
    fun inicioDelDiaMs(ms: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = ms
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Texto como "2026-12-01", para saber si cambió el día. */
    fun claveDia(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))
}
