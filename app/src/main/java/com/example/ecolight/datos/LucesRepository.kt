package com.example.ecolight.datos

import com.example.ecolight.comunicacion.CodigosError
import com.example.ecolight.comunicacion.DispositivoService
import com.example.ecolight.comunicacion.Resultado
import com.example.ecolight.model.Evento
import com.example.ecolight.model.Habitacion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Único lugar donde se cambian las habitaciones, el historial y la tarifa.
 *
 * Regla del equipo: una luz cambia, se guarda y queda en el historial
 * SÓLO si el dispositivo responde Resultado.Ok. Si hay error, todo queda igual
 * y la pantalla muestra el mensaje.
 *
 * La interfaz puede observar los StateFlow con collectAsState():
 *   val habitaciones by repo.habitaciones.collectAsState()
 */
class LucesRepository(
    private val storage: PreferenciasStorage,
    private val dispositivoService: DispositivoService,
    private val reloj: () -> Long = { System.currentTimeMillis() }
) {
    private val _habitaciones = MutableStateFlow(storage.cargarHabitaciones())
    val habitaciones: StateFlow<List<Habitacion>> = _habitaciones.asStateFlow()

    private val _eventos = MutableStateFlow(storage.cargarEventos())
    val eventos: StateFlow<List<Evento>> = _eventos.asStateFlow()

    private val _tarifa = MutableStateFlow(storage.cargarTarifa())
    val tarifa: StateFlow<Double> = _tarifa.asStateFlow()

    private var registro: RegistroDia =
        storage.cargarRegistroDia() ?: RegistroDia(dia = CalculadoraConsumo.claveDia(reloj()))

    // ---------- Configuración ----------

    fun actualizarTarifa(nuevaTarifa: Double): Resultado {
        if (nuevaTarifa <= 0.0 || nuevaTarifa.isNaN() || nuevaTarifa.isInfinite()) {
            return Resultado.Error(CodigosError.DATOS_INVALIDOS, "La tarifa debe ser mayor que 0")
        }
        _tarifa.value = nuevaTarifa
        storage.guardarTarifa(nuevaTarifa)
        return Resultado.Ok()
    }

    fun agregarHabitacion(nombre: String, potenciaW: Double): Resultado {
        validar(nombre, potenciaW)?.let { return it }
        val actuales = _habitaciones.value
        val nueva = Habitacion(
            id = (actuales.maxOfOrNull { it.id } ?: 0) + 1,
            nombre = nombre.trim(),
            potenciaW = potenciaW
        )
        guardarHabitaciones(actuales + nueva)
        return Resultado.Ok("Habitación agregada")
    }

    fun editarHabitacion(id: Int, nombre: String, potenciaW: Double): Resultado {
        validar(nombre, potenciaW)?.let { return it }
        val actuales = _habitaciones.value
        if (actuales.none { it.id == id }) {
            return Resultado.Error(CodigosError.ID_INVALIDO, "La habitación no existe")
        }
        guardarHabitaciones(actuales.map {
            if (it.id == id) it.copy(nombre = nombre.trim(), potenciaW = potenciaW) else it
        })
        return Resultado.Ok("Habitación actualizada")
    }

    /** Para eliminar una habitación, primero hay que apagar su luz. */
    fun eliminarHabitacion(id: Int): Resultado {
        revisarCambioDeDia()
        val hab = _habitaciones.value.find { it.id == id }
            ?: return Resultado.Error(CodigosError.ID_INVALIDO, "La habitación no existe")
        if (hab.encendida) {
            return Resultado.Error(CodigosError.DATOS_INVALIDOS, "Apaga la luz antes de eliminar la habitación")
        }
        // Su consumo de hoy se conserva en el total del día.
        registro = registro.copy(
            tiempoMs = registro.tiempoMs - id,
            kwh = registro.kwh - id,
            kwhEliminadas = registro.kwhEliminadas + (registro.kwh[id] ?: 0.0)
        )
        storage.guardarRegistroDia(registro)
        guardarHabitaciones(_habitaciones.value.filter { it.id != id })
        return Resultado.Ok("Habitación eliminada")
    }

    // ---------- Comandos al dispositivo ----------

    suspend fun cambiarLuz(idHabitacion: Int, encender: Boolean): Resultado {
        val hab = _habitaciones.value.find { it.id == idHabitacion }
            ?: return Resultado.Error(CodigosError.ID_INVALIDO, "La habitación no existe")
        if (hab.encendida == encender) return Resultado.Ok("Sin cambios")

        val resultado = dispositivoService.cambiarLuz(idHabitacion, encender)
        if (resultado !is Resultado.Ok) return resultado

        // Se vuelve a leer la lista: pudo cambiar mientras se esperaba la respuesta.
        val ahora = reloj()
        revisarCambioDeDia(ahora)
        val actual = _habitaciones.value.find { it.id == idHabitacion } ?: return resultado
        if (actual.encendida == encender) return resultado

        val actualizada = if (encender) {
            actual.copy(encendida = true, horaEncendido = ahora)
        } else {
            acumularTramo(actual, ahora)
            actual.copy(encendida = false, horaEncendido = null)
        }
        guardarHabitaciones(_habitaciones.value.map { if (it.id == idHabitacion) actualizada else it })
        registrarEvento(ahora, actual, if (encender) Evento.ENCENDIDA else Evento.APAGADA)
        return resultado
    }

    suspend fun activarModoSalida(): Resultado {
        val resultado = dispositivoService.apagarTodo()
        if (resultado !is Resultado.Ok) return resultado

        val ahora = reloj()
        revisarCambioDeDia(ahora)
        val encendidas = _habitaciones.value.filter { it.encendida }
        if (encendidas.isEmpty()) return resultado

        encendidas.forEach { acumularTramo(it, ahora) }
        guardarHabitaciones(_habitaciones.value.map {
            if (it.encendida) it.copy(encendida = false, horaEncendido = null) else it
        })
        encendidas.forEach { registrarEvento(ahora, it, Evento.APAGADA_MODO_SALIDA) }
        return resultado
    }

    suspend fun leerLuzAmbiental(): Int = dispositivoService.leerLdr()

    // ---------- Consumo del día ----------

    /** Tiempo desde que se encendió, para "Encendida hace...". */
    fun tiempoDesdeEncendidoMs(idHabitacion: Int): Long {
        val hab = _habitaciones.value.find { it.id == idHabitacion } ?: return 0L
        return CalculadoraConsumo.tiempoEncendidaActualMs(hab, reloj())
    }

    fun tiempoTotalDiaMs(idHabitacion: Int): Long {
        val ahora = reloj()
        revisarCambioDeDia(ahora)
        val cerrado = registro.tiempoMs[idHabitacion] ?: 0L
        val hab = _habitaciones.value.find { it.id == idHabitacion } ?: return cerrado
        return cerrado + CalculadoraConsumo.tiempoEncendidaHoyMs(hab, ahora)
    }

    fun kwhDiaHabitacion(idHabitacion: Int): Double {
        val ahora = reloj()
        revisarCambioDeDia(ahora)
        val cerrado = registro.kwh[idHabitacion] ?: 0.0
        val hab = _habitaciones.value.find { it.id == idHabitacion } ?: return cerrado
        return cerrado + kwhTramoEnCurso(hab, ahora)
    }

    fun costoDiaHabitacion(idHabitacion: Int): Double =
        CalculadoraConsumo.calcularCosto(kwhDiaHabitacion(idHabitacion), _tarifa.value)

    /** Incluye el consumo de hoy de las habitaciones eliminadas. */
    fun kwhTotalDia(): Double {
        val ahora = reloj()
        revisarCambioDeDia(ahora)
        return registro.kwhEliminadas + _habitaciones.value.sumOf { kwhDiaHabitacion(it.id) }
    }

    fun costoTotalDia(): Double = CalculadoraConsumo.calcularCosto(kwhTotalDia(), _tarifa.value)

    // ---------- Ayudantes privados ----------

    private fun validar(nombre: String, potenciaW: Double): Resultado.Error? = when {
        nombre.isBlank() ->
            Resultado.Error(CodigosError.DATOS_INVALIDOS, "Escribe un nombre")
        potenciaW <= 0.0 || potenciaW.isNaN() || potenciaW.isInfinite() ->
            Resultado.Error(CodigosError.DATOS_INVALIDOS, "La potencia debe ser mayor que 0")
        else -> null
    }

    private fun guardarHabitaciones(lista: List<Habitacion>) {
        _habitaciones.value = lista
        storage.guardarHabitaciones(lista)
    }

    /** Si pasó la medianoche, el consumo del día vuelve a 0. */
    private fun revisarCambioDeDia(ahora: Long = reloj()) {
        val hoy = CalculadoraConsumo.claveDia(ahora)
        if (registro.dia != hoy) {
            registro = RegistroDia(dia = hoy)
            storage.guardarRegistroDia(registro)
        }
    }

    private fun kwhTramoEnCurso(hab: Habitacion, ahora: Long): Double {
        val horas = CalculadoraConsumo.msAHoras(CalculadoraConsumo.tiempoEncendidaHoyMs(hab, ahora))
        return CalculadoraConsumo.calcularKwh(hab.potenciaW, horas)
    }

    /** Suma al registro de hoy el tramo que se cierra al apagar la luz. */
    private fun acumularTramo(hab: Habitacion, ahora: Long) {
        val ms = CalculadoraConsumo.tiempoEncendidaHoyMs(hab, ahora)
        val kwh = kwhTramoEnCurso(hab, ahora)
        registro = registro.copy(
            tiempoMs = registro.tiempoMs + (hab.id to (registro.tiempoMs[hab.id] ?: 0L) + ms),
            kwh = registro.kwh + (hab.id to (registro.kwh[hab.id] ?: 0.0) + kwh)
        )
        storage.guardarRegistroDia(registro)
    }

    private fun registrarEvento(hora: Long, hab: Habitacion, accion: String) {
        val nuevo = Evento(hora = hora, idHabitacion = hab.id, nombreHabitacion = hab.nombre, accion = accion)
        val lista = (listOf(nuevo) + _eventos.value).take(MAX_EVENTOS)
        _eventos.value = lista
        storage.guardarEventos(lista)
    }

    companion object {
        /** Para que el historial guardado no crezca sin límite. */
        private const val MAX_EVENTOS = 200
    }
}
