package app.ark365.treino

import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.JSON
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonObject

/**
 * O treino de um dia, com os mesmos nomes do app atual ("w" dentro do dia), pra o backup ser o mesmo.
 * [inicio] e [fim] são a hora em milissegundos (0 quando não teve cronômetro).
 */
@Serializable
data class Treino(
    @SerialName("n") val nome: String = "Treino",
    @SerialName("ex") val exercicios: List<ExercicioFeito> = emptyList(),
    @SerialName("note") val nota: String = "",
    @SerialName("st") val inicio: Long = 0,
    @SerialName("en") val fim: Long = 0,
) {
    val emAndamento: Boolean get() = inicio > 0 && fim == 0L
}

@Serializable
data class ExercicioFeito(
    @SerialName("n") val nome: String = "",
    @SerialName("s") val series: List<Serie> = listOf(Serie()),
)

/** Uma série. [tipo]: "" normal, "a" aquecimento, "d" drop set, "f" até a falha. Cardio usa minutos e km. */
@Serializable
data class Serie(
    @SerialName("kg") val kg: Double? = null,
    @SerialName("r") val reps: Double? = null,
    @SerialName("d") val feita: Boolean = false,
    @SerialName("t") val tipo: String = "",
    @SerialName("min") val minutos: Double? = null,
    @SerialName("km") val km: Double? = null,
) {
    /** Conta pra recorde e volume: não é aquecimento e tem carga e repetições. */
    val valida: Boolean get() = tipo != "a" && kg != null && (reps ?: 0.0) > 0
    val vazia: Boolean get() = kg == null && reps == null && minutos == null && km == null
}

/** Uma rotina: treino pronto, com meta de séries e de repetições ("routines" no backup). */
@Serializable
data class Rotina(
    @SerialName("id") val id: String,
    @SerialName("n") val nome: String,
    @SerialName("ex") val exercicios: List<MetaExercicio>,
)

@Serializable
data class MetaExercicio(
    @SerialName("n") val nome: String,
    @SerialName("sets") val series: Int = 3,
    @SerialName("rmin") val repsMin: Double = 8.0,
    @SerialName("rmax") val repsMax: Double = 12.0,
)

/** Grupo muscular escolhido e nota de um exercício ("exmeta" no backup, pelo nome normalizado). */
@Serializable
data class InfoExercicio(
    @SerialName("g") val grupo: String = "",
    @SerialName("note") val nota: String = "",
)

val TIPOS = listOf("" to "Normal", "a" to "Aquecimento", "d" to "Drop set", "f" to "Até a falha")

val GRUPOS = listOf("Peito", "Costas", "Ombros", "Bíceps", "Tríceps", "Pernas", "Glúteos", "Panturrilha", "Abdômen", "Cardio", "Outro")

/** Os exercícios que o app já conhece, com o grupo. Os mesmos do app atual. */
val BIBLIOTECA = listOf(
    "Supino reto" to "Peito", "Supino inclinado" to "Peito", "Supino inclinado com halteres" to "Peito", "Supino com halteres" to "Peito",
    "Supino declinado" to "Peito", "Crucifixo" to "Peito", "Crossover" to "Peito", "Peck deck" to "Peito", "Flexão" to "Peito",
    "Puxada frontal" to "Costas", "Barra fixa" to "Costas", "Remada curvada" to "Costas", "Remada baixa" to "Costas",
    "Remada unilateral" to "Costas", "Remada cavalinho" to "Costas", "Pulldown" to "Costas", "Levantamento terra" to "Costas",
    "Desenvolvimento" to "Ombros", "Desenvolvimento com halteres" to "Ombros", "Elevação lateral" to "Ombros", "Elevação frontal" to "Ombros",
    "Crucifixo inverso" to "Ombros", "Encolhimento" to "Ombros",
    "Rosca direta" to "Bíceps", "Rosca alternada" to "Bíceps", "Rosca martelo" to "Bíceps", "Rosca scott" to "Bíceps", "Rosca concentrada" to "Bíceps",
    "Tríceps corda" to "Tríceps", "Tríceps pulley" to "Tríceps", "Tríceps testa" to "Tríceps", "Tríceps francês" to "Tríceps", "Mergulho" to "Tríceps",
    "Agachamento livre" to "Pernas", "Agachamento búlgaro" to "Pernas", "Agachamento smith" to "Pernas", "Hack" to "Pernas", "Leg press" to "Pernas",
    "Cadeira extensora" to "Pernas", "Mesa flexora" to "Pernas", "Cadeira flexora" to "Pernas", "Stiff" to "Pernas", "Afundo" to "Pernas",
    "Elevação pélvica" to "Glúteos", "Cadeira abdutora" to "Glúteos", "Glúteo no cabo" to "Glúteos",
    "Panturrilha" to "Panturrilha", "Panturrilha sentado" to "Panturrilha",
    "Abdominal" to "Abdômen", "Abdominal infra" to "Abdômen", "Prancha" to "Abdômen",
    "Esteira" to "Cardio", "Bicicleta" to "Cardio", "Elíptico" to "Cardio", "Escada" to "Cardio", "Corrida" to "Cardio", "Pular corda" to "Cardio",
)

private val PONTO_FINAL = Regex("[.!?,;]+$")

/** Nome comparável: minúsculo, sem espaço nas pontas e sem pontuação no fim (igual ao app atual). */
fun normalizar(nome: String): String = nome.lowercase().trim().replace(PONTO_FINAL, "")

/** O treino guardado no dia (ou null). Um treino estragado não derruba a tela: vira null. */
val Dia.treinoDoDia: Treino?
    get() = treino?.let { runCatching { JSON.decodeFromJsonElement(Treino.serializer(), it) }.getOrNull() }

fun Dia.comTreino(t: Treino?): Dia = copy(treino = t?.let { JSON.encodeToJsonElement(Treino.serializer(), it).jsonObject })
