package app.ark365.progresso

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ark365.dados.Repositorio
import app.ark365.dados.modelo.Dia
import app.ark365.jejum.JejumFeito
import app.ark365.jejum.Jejuns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/** O relatório de um período: a análise e as recomendações. */
data class Relatorio(val analise: Analise, val recomendacoes: List<Recomendacao>, val registros: Map<LocalDate, Dia>, val jejuns: List<JejumFeito>)

class ProgressoViewModel(private val repositorio: Repositorio) : ViewModel() {
    /** Dias do período: 7, 30 ou null (o desafio todo). */
    val periodo = MutableStateFlow<Int?>(30)

    private fun <T> lista(chave: String, s: kotlinx.serialization.KSerializer<T>): StateFlow<List<T>> =
        repositorio.documento(chave).map { Documentos.ler(it, s) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val metas = lista(Documentos.METAS, Meta.serializer())
    val cartas = lista(Documentos.CARTAS, Carta.serializer())
    val revisoes = lista(Documentos.REVISOES, Revisao.serializer())
    private val jejuns: Flow<List<JejumFeito>> = repositorio.documento(Jejuns.CHAVE).map(Jejuns::ler)

    val dias: StateFlow<Map<LocalDate, Dia>?> = repositorio.todosOsDias.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val relatorio: StateFlow<Relatorio?> = combine(repositorio.ajustes, repositorio.todosOsDias, periodo, metas, jejuns) { ajustes, dias, p, m, j ->
        ajustes ?: return@combine null
        val hoje = LocalDate.now()
        val a = Analise(Analise.periodo(ajustes, hoje, p), dias, ajustes)
        Relatorio(a, Recomendacoes.calcular(a, dias, ajustes, m, hoje), dias, j)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // a última lista gravada: dois toques seguidos não se perdem enquanto o banco ainda não respondeu
    private var ultimasMetas: Pair<Long, List<Meta>>? = null

    fun salvarMetas(l: List<Meta>) {
        ultimasMetas = System.currentTimeMillis() to l
        repositorio.guardarDocumento(Documentos.METAS, Documentos.escrever(l, Meta.serializer()))
    }

    fun mudarMeta(id: String, f: (Meta) -> Meta) {
        val base = ultimasMetas?.takeIf { System.currentTimeMillis() - it.first < 2_000 }?.second ?: metas.value
        salvarMetas(base.map { if (it.id == id) f(it) else it })
    }
    fun salvarCartas(l: List<Carta>) = repositorio.guardarDocumento(Documentos.CARTAS, Documentos.escrever(l, Carta.serializer()))
    fun salvarRevisoes(l: List<Revisao>) = repositorio.guardarDocumento(Documentos.REVISOES, Documentos.escrever(l, Revisao.serializer()))
}
