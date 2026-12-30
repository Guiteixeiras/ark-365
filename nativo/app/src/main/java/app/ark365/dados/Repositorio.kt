package app.ark365.dados

import android.content.ContentResolver
import android.net.Uri
import app.ark365.backup.BackupLido
import app.ark365.backup.Importador
import app.ark365.bichinho.ImagemPropria
import app.ark365.jejum.Jejuns
import app.ark365.dados.banco.ArkBanco
import app.ark365.dados.banco.DiaEntidade
import app.ark365.dados.banco.DocumentoEntidade
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.JSON
import app.ark365.dados.modelo.Pet
import app.ark365.dados.modelo.dataValida
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.time.LocalDate

/** Quantos dias e fotos entraram numa importação. */
data class ResultadoImportacao(val dias: Int, val fotos: Int)

/** A única porta das telas pros dados: o banco e a pasta de fotos. */
class Repositorio(banco: ArkBanco, private val pastaFotos: File, private val pastaTemporaria: File) {
    private val dao = banco.dao()
    val fotos = Fotos(pastaFotos)
    val imagemPropria = ImagemPropria(File(pastaFotos.parentFile, "bichinho"))

    /**
     * Gravações que precisam terminar mesmo se a tela fechar (o texto digitado logo antes de sair,
     * por exemplo). Vive enquanto o app vive.
     */
    val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // uma mudança por vez: duas telas mexendo no mesmo dia não se atropelam
    private val trava = Mutex()

    /** null enquanto o desafio não começou. */
    val ajustes: Flow<Ajustes?> = dao.observarDocumento(AJUSTES).map { doc -> doc?.let { Ajustes.de(it.conteudo) } }

    val quantosDias: Flow<Int> = dao.observarQuantosDias()

    /** O dia numa data. Dia sem registro vem vazio. */
    fun dia(data: LocalDate): Flow<Dia> = dao.observarDia(data.toString()).map { it?.let { e -> Dia.deJson(e.conteudo) } ?: Dia() }

    /**
     * Todos os dias registrados (no máximo 365, então cabe tudo na memória). Várias telas olham isto ao
     * mesmo tempo: o ano é lido uma vez só pra todas. Sem ninguém olhando, nada fica guardado.
     */
    val todosOsDias: Flow<Map<LocalDate, Dia>> = dao.observarTodos().map { lista ->
        lista.mapNotNull { e -> dataValida(e.data)?.let { it to Dia.deJson(e.conteudo) } }.toMap()
    }.flowOn(Dispatchers.Default).shareIn(escopo, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), replay = 1)

    /** Muda um dia. Se ele ficar vazio, sai do banco. */
    suspend fun alterarDia(data: LocalDate, mudar: (Dia) -> Dia) = trava.withLock {
        withContext(Dispatchers.IO) {
            val atual = dao.dia(data.toString())?.let { Dia.deJson(it.conteudo) } ?: Dia()
            val novo = mudar(atual)
            if (novo == atual) return@withContext
            if (novo.temRegistro) dao.salvarDias(listOf(novo.paraEntidade(data))) else dao.apagarDia(data.toString())
        }
    }

    /** O mesmo que [alterarDia], sem esperar: a gravação termina mesmo se a tela fechar. */
    fun alterar(data: LocalDate, mudar: (Dia) -> Dia) {
        escopo.launch { alterarDia(data, mudar) }
    }

    /** Reduz e guarda as fotos escolhidas e põe no dia, até o limite de 9. Devolve quantas entraram. */
    suspend fun adicionarFotos(data: LocalDate, resolver: ContentResolver, origens: List<Uri>): Int = withContext(Dispatchers.IO) {
        val ids = origens.mapNotNull { runCatching { fotos.guardar(resolver, it) }.getOrNull() }
        var entraram = 0
        alterarDia(data) { dia ->
            val novas = ids.take(Fotos.MAX_POR_DIA - dia.fotos.size)
            entraram = novas.size
            dia.copy(fotos = dia.fotos + novas)
        }
        entraram
    }

    /** Tira a foto do dia. O arquivo some na próxima limpeza, uma hora depois. */
    fun removerFoto(data: LocalDate, id: String) = alterar(data) { it.copy(fotos = it.fotos - id) }

    suspend fun limparFotosSoltas() = trava.withLock {
        withContext(Dispatchers.IO) {
            Fotos.emUso(dao.conteudos())?.let(fotos::limparSoltas)
        }
    }

    /** Muda um campo dos ajustes, guardando o resto do documento como está. */
    suspend fun alterarAjustes(campo: String, valor: JsonElement) = trava.withLock {
        withContext(Dispatchers.IO) {
            val atual = dao.documento(AJUSTES)?.let { JSON.parseToJsonElement(it.conteudo).jsonObject } ?: return@withContext
            dao.salvarDocumentos(listOf(DocumentoEntidade(AJUSTES, JsonObject(atual + (campo to valor)).toString())))
        }
    }

    /** Um documento (rotinas, informações dos exercícios, metas...) como JSON, ou null. */
    fun documento(chave: String): Flow<JsonElement?> =
        dao.observarDocumento(chave).map { e -> e?.let { runCatching { JSON.parseToJsonElement(it.conteudo) }.getOrNull() } }

    fun guardarDocumento(chave: String, valor: JsonElement) {
        escopo.launch { trava.withLock { dao.salvarDocumentos(listOf(DocumentoEntidade(chave, valor.toString()))) } }
    }

    fun salvarDescanso(segundos: Int) { escopo.launch { alterarAjustes("rest", JsonPrimitive(segundos.coerceIn(15, 600))) } }

    fun comecarJejum(inicio: Long, horas: Int) {
        escopo.launch {
            alterarAjustes("jejum", JsonObject(mapOf("ini" to JsonPrimitive(inicio), "h" to JsonPrimitive(horas))))
            alterarAjustes("jejumH", JsonPrimitive(horas))
        }
    }

    /** Fecha o jejum: vai pro histórico (se durou 10 minutos ou mais) e sai dos ajustes. */
    fun encerrarJejum(agora: Long) {
        escopo.launch {
            val ativo = ajustes.first()?.jejum ?: return@launch
            val historico = Jejuns.ler(documento(Jejuns.CHAVE).first())
            val novo = Jejuns.encerrar(historico, ativo, agora)
            if (novo != historico) trava.withLock { dao.salvarDocumentos(listOf(DocumentoEntidade(Jejuns.CHAVE, Jejuns.escrever(novo).toString()))) }
            alterarAjustes("jejum", JsonNull)
        }
    }

    fun marcarVistos(marcos: Set<Int>) { escopo.launch { alterarAjustes("seen", JsonArray(marcos.sorted().map { JsonPrimitive(it) })) } }

    fun salvarHabitos(habitos: List<String>) { escopo.launch { alterarAjustes("habits", JsonArray(habitos.map(::JsonPrimitive))) } }

    /** Muda o Dia 1. Os marcos até hoje contam como vistos, pra não aparecerem todos de uma vez. */
    fun salvarInicio(inicio: LocalDate) {
        escopo.launch {
            val vistos = (ajustes.first()?.vistos.orEmpty() + app.ark365.progresso.Marcos.ate(inicio, LocalDate.now())).sorted()
            alterarAjustes("start", JsonPrimitive(inicio.toString()))
            alterarAjustes("seen", JsonArray(vistos.map { JsonPrimitive(it) }))
        }
    }

    fun salvarPorque(texto: String) { escopo.launch { alterarAjustes("why", JsonPrimitive(texto)) } }

    fun salvarJejumHoras(horas: Int) { escopo.launch { alterarAjustes("jejumH", JsonPrimitive(horas)) } }

    fun salvarPet(pet: Pet?) { escopo.launch { alterarAjustes("pet", pet?.paraJson() ?: JsonNull) } }

    fun salvarMetaAgua(copos: Int) { escopo.launch { alterarAjustes("agua", JsonPrimitive(copos.coerceIn(1, 30))) } }

    fun salvarOcultos(ocultos: Set<String>) { escopo.launch { alterarAjustes("ocultos", JsonArray(ocultos.sorted().map(::JsonPrimitive))) } }

    /**
     * Escreve o backup completo em [saida]: zip com fotos, ou o arquivo .ark com senha.
     * Mesmo formato do app atual. Devolve quantos dias foram.
     */
    suspend fun exportar(saida: java.io.OutputStream, senha: String?): Int = withContext(Dispatchers.IO) {
        val (json, fotosDoZip, n) = trava.withLock {
            val ajustes = dao.documento(AJUSTES)?.let { JSON.parseToJsonElement(it.conteudo).jsonObject } ?: throw IllegalStateException("sem desafio")
            val dias = dao.todos().mapNotNull { e -> dataValida(e.data)?.let { it to Dia.deJson(e.conteudo) } }.toMap()
            val chaves = listOf("goals") + listOf("routines", "reviews", "letters", "exmeta", "alimentos", "jejuns").map { "extra.$it" }
            val docs = chaves.mapNotNull { k -> dao.documento(k)?.let { d -> runCatching { k to JSON.parseToJsonElement(d.conteudo) }.getOrNull() } }.toMap()
            Triple(app.ark365.backup.Exportador.json(ajustes, dias, docs), app.ark365.backup.Exportador.fotos(dias, fotos::arquivo), dias.size)
        }
        if (senha.isNullOrEmpty()) app.ark365.backup.Exportador.zip(saida, json, fotosDoZip)
        else {
            pastaTemporaria.mkdirs()
            val zip = File(pastaTemporaria, "backup-${System.nanoTime()}.zip")
            try {
                zip.outputStream().use { app.ark365.backup.Exportador.zip(it, json, fotosDoZip) }
                zip.inputStream().use { app.ark365.backup.Cofre.trancar(it, saida, senha) }
            } finally {
                zip.delete()
            }
        }
        saida.flush()
        n
    }

    suspend fun comecar(inicio: LocalDate) = withContext(Dispatchers.IO) {
        dao.salvarDocumentos(listOf(DocumentoEntidade(AJUSTES, Importador.ajustesPadrao(inicio).toString())))
    }

    /**
     * Junta um backup aos dados: dias com a mesma data são trocados pelos do backup, e as fotos
     * que algum dia usa vão pra pasta do app. Os ajustes do backup valem se tiverem um Dia 1.
     */
    suspend fun importar(lido: BackupLido): ResultadoImportacao = trava.withLock {
        withContext(Dispatchers.IO) {
            val convertido = Importador.converter(lido.json)

            val usadas = convertido.dias.values.flatMap { it.fotos }.toSet()
            pastaFotos.mkdirs()
            var quantasFotos = 0
            for ((id, arquivo) in lido.fotos) {
                if (id !in usadas || !Importador.idDeFotoValido(id)) continue
                arquivo.copyTo(fotos.arquivo(id), overwrite = true)
                quantasFotos++
            }

            val docs = convertido.documentos.map { (chave, valor) -> DocumentoEntidade(chave, valor.toString()) }.toMutableList()
            val ajustes = convertido.ajustes
                ?: if (dao.documento(AJUSTES) == null) {
                    val primeiro = listOfNotNull(convertido.dias.keys.minOrNull(), dataValida(dao.primeiroDia())).minOrNull()
                    Importador.ajustesPadrao(primeiro ?: LocalDate.now())
                } else null
            if (ajustes != null) docs += DocumentoEntidade(AJUSTES, ajustes.toString())

            dao.importar(convertido.dias.map { (data, dia) -> dia.paraEntidade(data) }, docs)
            ResultadoImportacao(convertido.dias.size, quantasFotos)
        }
    }

    private fun Dia.paraEntidade(data: LocalDate) =
        DiaEntidade(data.toString(), nota, sono, peso, marcante, paraJson())

    companion object {
        const val AJUSTES = "settings"
    }
}
