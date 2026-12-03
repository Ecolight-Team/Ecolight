package comunicacion

import com.example.ecolight.comunicacion.DispositivoService
import com.example.ecolight.comunicacion.EstadoDispositivo
import com.example.ecolight.comunicacion.Resultado
import kotlinx.coroutines.delay
import kotlin.random.Random

class MockDispositivoService(
    private val idsValidos: () -> Set<Int> = {
        setOf(1, 2, 3, 4, 5)
    }
) : DispositivoService {

    private val estadosLuces = mutableMapOf<Int, Boolean>()

    // Simular errores de comunicación del 10 %
    private fun hayError(): Boolean {
        return Random.nextInt(100) < 10
    }

    // Encender o apagar una habitación
    override suspend fun cambiarLuz(
        id: Int,
        encender: Boolean
    ): Resultado {
        delay(300)

        if (id !in idsValidos()) {
            return Resultado.Error("ID_INVALIDO")
        }

        if (hayError()) {
            return Resultado.Error("DISPOSITIVO_NO_RESPONDE")
        }

        estadosLuces[id] = encender

        return Resultado.Ok(
            "Habitación $id: ${if (encender) "ON" else "OFF"}"
        )
    }

    // Apagar todas las luces
    override suspend fun apagarTodo(): Resultado {
        delay(300)

        if (hayError()) {
            return Resultado.Error("DISPOSITIVO_NO_RESPONDE")
        }

        estadosLuces.keys.toList().forEach {
            estadosLuces[it] = false
        }

        return Resultado.Ok("Todas las luces apagadas")
    }

    // Simular el sensor LDR (0 a 100 %)
    override suspend fun leerLdr(): Int {
        delay(300)
        return Random.nextInt(0, 101)
    }

    override suspend fun consultarEstado(): EstadoDispositivo? {
        TODO("Not yet implemented")
    }

    // Simular GET /estado: devuelve null si el dispositivo no responde
    override suspend fun obtenerEstado(): EstadoDispositivo? {
        delay(300)

        if (hayError()) {
            return null
        }

        val mapaActual = idsValidos().associateWith { id ->
            estadosLuces[id] ?: false
        }

        return EstadoDispositivo(
            luces = mapaActual,
            luzAmbiental = Random.nextInt(0, 101)
        )
    }

    // Consultar los estados actuales en memoria
    fun obtenerEstados(): Map<Int, Boolean> {
        return estadosLuces.toMap()
    }
}