
interface DispositivoService {

    suspend fun cambiarLuz(
        id: Int,
        encender: Boolean
    ): Resultado

    suspend fun apagarTodo(): Resultado

    fun leerLdr(): Int
}

