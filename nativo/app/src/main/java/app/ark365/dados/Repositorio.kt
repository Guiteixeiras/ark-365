package app.ark365.dados

import app.ark365.backup.BackupLido
import app.ark365.backup.Importador
import app.ark365.dados.banco.ArkBanco
import app.ark365.dados.banco.DiaEntidade
import app.ark365.dados.banco.DocumentoEntidade
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import app.ark365.dados.modelo.dataValida
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/** Quantos dias e fotos entraram numa importação. */
data class ResultadoImportacao(val dias: Int, val fotos: Int)

/** A única porta das telas pros dados: o banco e a pasta de fotos. */
class Repositorio(banco: ArkBanco, private val pastaFotos: File) {
    private val dao = banco.dao()

    /** null enquanto o desafio não começou. */
    val ajustes: Flow<Ajustes?> = dao.observarDocumento(AJUSTES).map { doc -> doc?.let { Ajustes.de(it.conteudo) } }

    val quantosDias: Flow<Int> = dao.observarQuantosDias()

    fun dia(data: LocalDate): Flow<Dia?> = dao.observarDia(data.toString()).map { it?.let { e -> Dia.deJson(e.conteudo) } }

    suspend fun comecar(inicio: LocalDate) = withContext(Dispatchers.IO) {
        dao.salvarDocumentos(listOf(DocumentoEntidade(AJUSTES, Importador.ajustesPadrao(inicio).toString())))
    }

    /**
     * Junta um backup aos dados: dias com a mesma data são trocados pelos do backup, e as fotos
     * que algum dia usa vão pra pasta do app. Os ajustes do backup valem se tiverem um Dia 1.
     */
    suspend fun importar(lido: BackupLido): ResultadoImportacao = withContext(Dispatchers.IO) {
        val convertido = Importador.converter(lido.json)

        val usadas = convertido.dias.values.flatMap { it.fotos }.toSet()
        pastaFotos.mkdirs()
        var fotos = 0
        for ((id, arquivo) in lido.fotos) {
            if (id !in usadas || !Importador.idDeFotoValido(id)) continue
            arquivo.copyTo(File(pastaFotos, "$id.jpg"), overwrite = true)
            fotos++
        }

        val docs = convertido.documentos.map { (chave, valor) -> DocumentoEntidade(chave, valor.toString()) }.toMutableList()
        val ajustes = convertido.ajustes
            ?: if (dao.documento(AJUSTES) == null) {
                val primeiro = listOfNotNull(convertido.dias.keys.minOrNull(), dataValida(dao.primeiroDia())).minOrNull()
                Importador.ajustesPadrao(primeiro ?: LocalDate.now())
            } else null
        if (ajustes != null) docs += DocumentoEntidade(AJUSTES, ajustes.toString())

        dao.importar(convertido.dias.map { (data, dia) -> dia.paraEntidade(data) }, docs)
        ResultadoImportacao(convertido.dias.size, fotos)
    }

    private fun Dia.paraEntidade(data: LocalDate) =
        DiaEntidade(data.toString(), nota, sono, peso, marcante, paraJson())

    companion object {
        const val AJUSTES = "settings"
    }
}
