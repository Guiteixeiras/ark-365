package app.ark365.treino

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ark365.dados.Repositorio
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.JSON
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import kotlin.random.Random

/** Tudo que a tela do treino precisa de uma vez. */
data class EstadoTreino(
    val data: LocalDate,
    val treino: Treino?,
    val regras: RegrasTreino,
    val rotinas: List<Rotina>,
    val info: Map<String, InfoExercicio>,
    /** O último treino antes deste dia (pra "Repetir último"). */
    val anterior: Pair<LocalDate, Treino>?,
) {
    val rotinaDoTreino: Rotina? get() = treino?.let { t -> rotinas.firstOrNull { normalizar(it.nome) == normalizar(t.nome) } }
}

/** O descanso entre séries: termina em [fim] (milissegundos); [total] em segundos. */
data class Descanso(val fim: Long, val total: Int)

class TreinoViewModel(private val repositorio: Repositorio, hoje: LocalDate) : ViewModel() {
    private val _data = MutableStateFlow(hoje)
    val data: StateFlow<LocalDate> = _data.asStateFlow()

    private val rotinas = repositorio.documento(ROTINAS).map { lerRotinas(it as? JsonArray) }
    private val info = repositorio.documento(INFO).map { lerInfo(it as? JsonObject) }

    val estado: StateFlow<EstadoTreino?> = combine(_data, repositorio.todosOsDias, rotinas, info) { d, dias, r, i ->
        val treinos = dias.mapNotNull { (data, dia) -> dia.treinoDoDia?.let { data to it } }.toMap()
        EstadoTreino(d, treinos[d], RegrasTreino(treinos, i), r, i, treinos.keys.filter { it < d }.maxOrNull()?.let { it to treinos.getValue(it) })
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _descanso = MutableStateFlow<Descanso?>(null)
    val descanso: StateFlow<Descanso?> = _descanso.asStateFlow()

    private val _concluido = MutableStateFlow<Pair<Treino, ResumoTreino>?>(null)
    /** O resumo que aparece quando o treino termina. */
    val concluido: StateFlow<Pair<Treino, ResumoTreino>?> = _concluido.asStateFlow()

    fun irPara(d: LocalDate) { _data.value = d }

    private var hojeConhecido = hoje

    /** Quem estava no dia de hoje continua no dia de hoje quando a data vira. */
    fun acompanharHoje(hoje: LocalDate, podeIr: Boolean) {
        if (hoje == hojeConhecido) return
        if (podeIr && _data.value == hojeConhecido) _data.value = hoje
        hojeConhecido = hoje
    }

    /** Muda o treino do dia (se houver). Sempre com a data, pra não cair no dia errado. */
    fun mudar(d: LocalDate, f: (Treino) -> Treino) = repositorio.alterar(d) { dia -> dia.treinoDoDia?.let { dia.comTreino(f(it)) } ?: dia }

    fun mudarExercicio(d: LocalDate, xi: Int, f: (ExercicioFeito) -> ExercicioFeito) = mudar(d) { t ->
        t.copy(exercicios = t.exercicios.mapIndexed { i, x -> if (i == xi) f(x) else x })
    }

    fun mudarSerie(d: LocalDate, xi: Int, si: Int, f: (Serie) -> Serie) = mudarExercicio(d, xi) { x ->
        x.copy(series = x.series.mapIndexed { i, s -> if (i == si) f(s) else s })
    }

    /** Começa um treino. Marca o hábito de academia do dia, como no app atual. */
    fun comecar(e: EstadoTreino, exercicios: List<ExercicioFeito>, nome: String, habito: String?) {
        val agora = if (e.data == LocalDate.now()) System.currentTimeMillis() else 0L
        repositorio.alterar(e.data) { dia ->
            val comHabito: Dia = if (habito != null) dia.copy(habitos = dia.habitos + (habito to true)) else dia
            comHabito.comTreino(Treino(nome, exercicios, inicio = agora))
        }
    }

    fun comecarDaRotina(e: EstadoTreino, r: Rotina, habito: String?) = comecar(e, r.exercicios.map { m ->
        var series = seriesDaUltimaVez(e, m.nome, m.series)
        val trabalho = series.count { it.tipo != "a" }
        if (!e.regras.ehCardio(m.nome) && trabalho < m.series) {
            val modelo = series.lastOrNull { it.tipo != "a" } ?: Serie()
            series = series + List(m.series - trabalho) { modelo.copy(feita = false) }
        }
        ExercicioFeito(m.nome, series)
    }, r.nome, habito)

    fun repetirUltimo(e: EstadoTreino, habito: String?) {
        val t = e.anterior?.second ?: return
        comecar(e, t.exercicios.map { x -> x.copy(series = x.series.map { it.copy(feita = false) }) }, t.nome, habito)
    }

    /** As séries da última vez (sem marcar como feitas), ou séries vazias. */
    fun seriesDaUltimaVez(e: EstadoTreino, nome: String, quantas: Int): List<Serie> =
        e.regras.ultimaVez(nome, e.data)?.series?.map { it.copy(feita = false) } ?: List(maxOf(1, quantas)) { Serie() }

    /**
     * Marcar uma série como feita: se estiver vazia, copia a da última vez; começa o cronômetro
     * do treino (só hoje) e o descanso. Devolve o nome do exercício se for recorde.
     */
    fun marcarFeita(e: EstadoTreino, xi: Int, si: Int, feita: Boolean, descansoSegundos: Int): String? {
        val t = e.treino ?: return null
        val x = t.exercicios.getOrNull(xi) ?: return null
        val s = x.series.getOrNull(si) ?: return null
        var nova = s.copy(feita = feita)
        if (feita && !e.regras.ehCardio(x.nome) && s.kg == null && s.reps == null) {
            e.regras.ultimaVez(x.nome, e.data)?.series?.getOrNull(si)?.let { p -> nova = nova.copy(kg = p.kg, reps = p.reps) }
        }
        val comecaAgora = feita && t.inicio == 0L && e.data == LocalDate.now()
        mudar(e.data) { tr ->
            tr.copy(
                inicio = if (comecaAgora && tr.inicio == 0L) System.currentTimeMillis() else tr.inicio,
                exercicios = tr.exercicios.mapIndexed { i, ex -> if (i == xi) ex.copy(series = ex.series.mapIndexed { j, se -> if (j == si) nova else se }) else ex },
            )
        }
        if (!feita) return null
        comecarDescanso(descansoSegundos)
        val antes = e.regras.melhorAntes(x.nome, e.data)
        return if (nova.valida && antes > 0 && RegrasTreino.umRm(nova) > antes + 1e-9) x.nome else null
    }

    fun comecarDescanso(segundos: Int) {
        _descanso.value = Descanso(System.currentTimeMillis() + segundos * 1000L, segundos)
    }

    fun ajustarDescanso(segundos: Int) {
        val d = _descanso.value ?: return
        val fim = d.fim + segundos * 1000L
        _descanso.value = Descanso(fim, maxOf(d.total, ((fim - System.currentTimeMillis()) / 1000).toInt()))
    }

    fun pararDescanso() { _descanso.value = null }

    fun finalizar(e: EstadoTreino) {
        val t = e.treino ?: return
        val fim = System.currentTimeMillis()
        mudar(e.data) { it.copy(fim = fim) }
        pararDescanso()
        _concluido.value = t.copy(fim = fim) to e.regras.resumo(t, e.data)
    }

    fun fecharResumo() { _concluido.value = null }

    fun apagar(d: LocalDate) {
        repositorio.alterar(d) { it.comTreino(null) }
        pararDescanso()
    }

    /** Guarda o treino como rotina: as séries de trabalho viram a meta, e as reps viram a faixa. */
    fun salvarComoRotina(e: EstadoTreino): String? {
        val t = e.treino ?: return null
        val nome = t.nome.trim().ifEmpty { "Treino" }
        val exercicios = t.exercicios.filter { it.nome.isNotBlank() }.map { x ->
            val trabalho = x.series.filter { it.tipo != "a" }
            val reps = trabalho.mapNotNull { it.reps }
            MetaExercicio(x.nome.trim(), maxOf(1, trabalho.size), reps.minOrNull() ?: 8.0, reps.maxOrNull() ?: 12.0)
        }
        if (exercicios.isEmpty()) return null
        val existente = e.rotinas.firstOrNull { normalizar(it.nome) == normalizar(nome) }
        salvarRotinas(if (existente != null) e.rotinas.map { if (it.id == existente.id) it.copy(exercicios = exercicios) else it } else e.rotinas + Rotina(novoId(), nome, exercicios))
        return nome
    }

    fun salvarRotina(e: EstadoTreino, r: Rotina) {
        salvarRotinas(if (e.rotinas.any { it.id == r.id }) e.rotinas.map { if (it.id == r.id) r else it } else e.rotinas + r)
    }

    fun apagarRotina(e: EstadoTreino, id: String) = salvarRotinas(e.rotinas.filter { it.id != id })

    private fun salvarRotinas(l: List<Rotina>) = repositorio.guardarDocumento(ROTINAS, JSON.encodeToJsonElement(ListSerializer(Rotina.serializer()), l))

    fun salvarInfo(e: EstadoTreino, nome: String, f: (InfoExercicio) -> InfoExercicio) {
        val k = normalizar(nome).ifEmpty { return }
        val nova = e.info + (k to f(e.info[k] ?: InfoExercicio()))
        repositorio.guardarDocumento(INFO, JSON.encodeToJsonElement(MapSerializer(String.serializer(), InfoExercicio.serializer()), nova))
    }

    fun salvarDescansoPadrao(segundos: Int) = repositorio.salvarDescanso(segundos)

    companion object {
        const val ROTINAS = "extra.routines"
        const val INFO = "extra.exmeta"

        fun novoId(): String = "g" + System.currentTimeMillis().toString(36) + Random.nextInt(36 * 36 * 36 * 36).toString(36)

        // cada rotina é lida sozinha: uma estragada não apaga as outras
        fun lerRotinas(a: JsonArray?): List<Rotina> = a.orEmpty().mapNotNull { runCatching { JSON.decodeFromJsonElement(Rotina.serializer(), it) }.getOrNull() }

        fun lerInfo(o: JsonObject?): Map<String, InfoExercicio> =
            o.orEmpty().mapNotNull { (k, v) -> runCatching { k to JSON.decodeFromJsonElement(InfoExercicio.serializer(), v) }.getOrNull() }.toMap()
    }
}
