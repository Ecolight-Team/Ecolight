package com.example.ecolight.datos

import com.example.ecolight.comunicacion.DispositivoService
import com.example.ecolight.comunicacion.Resultado
import com.example.ecolight.model.Evento
import com.example.ecolight.model.Habitacion

class LucesRepository(
    private val storage: PreferenciasStorage,
    private val dispositivoService: DispositivoService
) {
    private var habitaciones: MutableList<Habitacion> = storage.cargarHabitaciones().toMutableList()
    private var eventos: MutableList<Evento> = storage.cargarEventos().toMutableList()
    private var tarifaPorKwh: Double = storage.cargarTarifa()
    private var tiempoDiarioMs: MutableMap<Int, Long> = storage.cargarTiempoDiarioMs()

    fun obtenerHabitaciones(): List<Habitacion> = habitaciones.toList()

    fun obtenerEventos(): List<Evento> = eventos.toList()

    fun obtenerTarifa(): Double = tarifaPorKwh

    fun actualizarTarifa(nuevaTarifa: Double) {
        if (nuevaTarifa > 0.0) {
            tarifaPorKwh = nuevaTarifa
            storage.guardarTarifa(tarifaPorKwh)
        }
    }

    fun agregarHabitacion(nombre: String, potenciaW: Int): Habitacion {
        val nuevoId = (habitaciones.maxOfOrNull { it.id } ?: 0) + 1
        val nueva = Habitacion(
            id = nuevoId,
            nombre = nombre.trim(),
            potenciaW = potenciaW,
            encendida = false,
            horaEncendido = null
        )
        habitaciones.add(nueva)
        storage.guardarHabitaciones(habitaciones)
        return nueva
    }

    fun editarHabitacion(id: Int, nombre: String, potenciaW: Int) {
        val hab = habitaciones.find { it.id == id } ?: return
        hab.nombre = nombre.trim()
        hab.potenciaW = potenciaW
        storage.guardarHabitaciones(habitaciones)
    }

    fun eliminarHabitacion(id: Int) {
        habitaciones.removeAll { it.id == id }
        tiempoDiarioMs.remove(id)
        storage.guardarHabitaciones(habitaciones)
        storage.guardarTiempoDiarioMs(tiempoDiarioMs)
    }

    suspend fun cambiarLuz(idHabitacion: Int, encender: Boolean): Resultado {
        val hab = habitaciones.find { it.id == idHabitacion }
            ?: return Resultado.Error("ID_INVALIDO")

        val resultado = dispositivoService.cambiarLuz(idHabitacion, encender)
        if (resultado is Resultado.Ok) {
            val ahora = System.currentTimeMillis()
            if (encender) {
                if (!hab.encendida) {
                    hab.encendida = true
                    hab.horaEncendido = ahora
                    registrarEvento(ahora, hab.id, "ENCENDIDA")
                }
            } else {
                if (hab.encendida) {
                    acumularTiempoEncendido(hab, ahora)
                    hab.encendida = false
                    hab.horaEncendido = null
                    registrarEvento(ahora, hab.id, "APAGADA")
                }
            }
            storage.guardarHabitaciones(habitaciones)
            storage.guardarTiempoDiarioMs(tiempoDiarioMs)
        }
        return resultado
    }

    suspend fun activarModoSalida(): Resultado {
        val resultado = dispositivoService.apagarTodo()
        if (resultado is Resultado.Ok) {
            val ahora = System.currentTimeMillis()
            var huboCambios = false
            for (hab in habitaciones) {
                if (hab.encendida) {
                    acumularTiempoEncendido(hab, ahora)
                    hab.encendida = false
                    hab.horaEncendido = null
                    registrarEvento(ahora, hab.id, "APAGADO_MODO_SALIDA")
                    huboCambios = true
                }
            }
            if (huboCambios) {
                storage.guardarHabitaciones(habitaciones)
                storage.guardarTiempoDiarioMs(tiempoDiarioMs)
            }
        }
        return resultado
    }

    suspend fun leerLuzAmbiental(): Int = dispositivoService.leerLdr()

    fun tiempoTotalDiaMs(idHabitacion: Int, ahoraMs: Long = System.currentTimeMillis()): Long {
        val acumulado = tiempoDiarioMs[idHabitacion] ?: 0L
        val hab = habitaciones.find { it.id == idHabitacion } ?: return acumulado
        val enCurso = CalculadoraConsumo.tiempoEncendidaActualMs(hab, ahoraMs)
        return acumulado + enCurso
    }

    fun kwhDiaHabitacion(idHabitacion: Int, ahoraMs: Long = System.currentTimeMillis()): Double {
        val hab = habitaciones.find { it.id == idHabitacion } ?: return 0.0
        val horas = CalculadoraConsumo.msAHoras(tiempoTotalDiaMs(idHabitacion, ahoraMs))
        return CalculadoraConsumo.calcularKwh(hab.potenciaW, horas)
    }

    fun costoDiaHabitacion(idHabitacion: Int, ahoraMs: Long = System.currentTimeMillis()): Double {
        return CalculadoraConsumo.calcularCosto(kwhDiaHabitacion(idHabitacion, ahoraMs), tarifaPorKwh)
    }

    fun costoTotalDia(ahoraMs: Long = System.currentTimeMillis()): Double {
        return habitaciones.sumOf { costoDiaHabitacion(it.id, ahoraMs) }
    }

    private fun acumularTiempoEncendido(hab: Habitacion, ahoraMs: Long) {
        val tramo = CalculadoraConsumo.tiempoEncendidaActualMs(hab, ahoraMs)
        val previo = tiempoDiarioMs[hab.id] ?: 0L
        tiempoDiarioMs[hab.id] = previo + tramo
    }

    private fun registrarEvento(hora: Long, idHabitacion: Int, accion: String) {
        eventos.add(0, Evento(hora = hora, idHabitacion = idHabitacion, accion = accion))
        storage.guardarEventos(eventos)
    }
}