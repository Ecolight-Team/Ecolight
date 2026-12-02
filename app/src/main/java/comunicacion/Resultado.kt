
sealed class Resultado {

    data class Ok(
        val mensaje: String
    ) : Resultado()

    data class Error(
        val codigo: String
    ) : Resultado()
}

