package com.example.ecolight.datos

import com.example.ecolight.model.Habitacion

object CalculadoraConsumo {

    fun calcularKwh(potenciaW: Int, horas: Double): Double {
        if (potenciaW <= 0 || horas <= 0.0) return 0.0
        return (potenciaW.toDouble() * horas) / 1000.0
    }

    fun calcularCosto(kwh: Double, tarifaPorKwh: Double): Double {
        if (kwh <= 0.0 || tarifaPorKwh <= 0.0) return 0.0
        return kwh * tarifaPorKwh
    }

    fun tiempoEncendidaActualMs(habitacion: Habitacion, ahoraMs: Long = System.currentTimeMillis()): Long {
        val inicio = habitacion.horaEncendido ?: return 0L
        if (!habitacion.encendida) return 0L
        return (ahoraMs - inicio).coerceAtLeast(0L)
    }

    fun msAHoras(ms: Long): Double = ms / 3_600_000.0
}