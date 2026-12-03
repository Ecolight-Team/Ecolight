package comunicacion
import com.example.ecolight.comunicacion.DispositivoService
import com.example.ecolight.comunicacion.EstadoDispositivo
import com.example.ecolight.comunicacion.Resultado
import kotlinx.coroutines.delay

class HttpDispositivoService : DispositivoService {

    override suspend fun cambiarLuz(
        id: Int,
        encender: Boolean
    ): Resultado {

        // Futuro: POST /luces/{id}

        return Resultado.Error("HTTP_NO_IMPLEMENTADO")
    }

    override suspend fun apagarTodo(): Resultado {

        // Futuro: POST /luces/apagar-todo

        return Resultado.Error("HTTP_NO_IMPLEMENTADO")
    }

    override suspend fun leerLdr(): Int {
        // Futuro: GET /estado

        return 0
    }

    override suspend fun consultarEstado(): EstadoDispositivo? {
        TODO("Not yet implemented")
    }
}
