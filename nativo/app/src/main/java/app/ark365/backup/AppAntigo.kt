package app.ark365.backup

import java.io.File
import java.time.LocalDate

/**
 * O app antigo (a versão web dentro do Android) guardava sozinho uma cópia dos dados, sem fotos,
 * em `files/copias/AAAA-MM-DD.json`, no mesmo formato do backup. Quando este app instala por cima
 * dele, a pasta continua ali: dá pra trazer os dias mesmo se o backup foi esquecido.
 */
object AppAntigo {
    private val NOME = Regex("""\d{4}-\d{2}-\d{2}\.json""")

    data class Copia(val arquivo: File, val dia: LocalDate)

    /** A cópia mais nova que o app antigo deixou, ou null. */
    fun copia(pastaDoApp: File): Copia? =
        File(pastaDoApp, "copias").listFiles { f -> f.isFile && f.length() > 0 && NOME.matches(f.name) }
            ?.maxByOrNull { it.name }
            ?.let { f -> runCatching { Copia(f, LocalDate.parse(f.name.take(10))) }.getOrNull() }
}
