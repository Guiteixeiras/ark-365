package app.ark365.dados.banco

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Um dia guardado. As colunas soltas servem pras consultas rápidas (calendário, relatórios);
 * o dia inteiro fica em [conteudo], no mesmo JSON do backup.
 */
@Entity(tableName = "dia")
data class DiaEntidade(
    @PrimaryKey val data: String, // "2026-12-01"
    val nota: Int,
    val sono: Double?,
    val peso: Double?,
    val marcante: Boolean,
    val conteudo: String,
)

/** Ajustes, metas, rotinas, cartas e o resto: um JSON por chave. */
@Entity(tableName = "documento")
data class DocumentoEntidade(
    @PrimaryKey val chave: String,
    val conteudo: String,
)

@Dao
abstract class ArkDao {
    @Upsert abstract suspend fun salvarDias(dias: List<DiaEntidade>)
    @Upsert abstract suspend fun salvarDocumentos(docs: List<DocumentoEntidade>)

    @Query("SELECT * FROM documento WHERE chave = :chave")
    abstract fun observarDocumento(chave: String): Flow<DocumentoEntidade?>

    @Query("SELECT * FROM documento WHERE chave = :chave")
    abstract suspend fun documento(chave: String): DocumentoEntidade?

    @Query("SELECT * FROM dia WHERE data = :data")
    abstract fun observarDia(data: String): Flow<DiaEntidade?>

    @Query("SELECT * FROM dia WHERE data = :data")
    abstract suspend fun dia(data: String): DiaEntidade?

    @Query("DELETE FROM dia WHERE data = :data")
    abstract suspend fun apagarDia(data: String)

    /** Só o JSON de cada dia: serve pra saber quais fotos ainda estão em uso. */
    @Query("SELECT conteudo FROM dia")
    abstract suspend fun conteudos(): List<String>

    @Query("SELECT * FROM dia ORDER BY data")
    abstract fun observarTodos(): Flow<List<DiaEntidade>>

    @Query("SELECT * FROM dia ORDER BY data")
    abstract suspend fun todos(): List<DiaEntidade>

    @Query("SELECT COUNT(*) FROM dia")
    abstract fun observarQuantosDias(): Flow<Int>

    @Query("SELECT MIN(data) FROM dia")
    abstract suspend fun primeiroDia(): String?

    /** Tudo de uma vez: ou o backup entra inteiro, ou nada muda. */
    @Transaction
    open suspend fun importar(dias: List<DiaEntidade>, docs: List<DocumentoEntidade>) {
        salvarDias(dias)
        salvarDocumentos(docs)
    }
}

@Database(entities = [DiaEntidade::class, DocumentoEntidade::class], version = 1, exportSchema = false)
abstract class ArkBanco : RoomDatabase() {
    abstract fun dao(): ArkDao

    companion object {
        fun abrir(contexto: Context): ArkBanco =
            Room.databaseBuilder(contexto, ArkBanco::class.java, "ark365.db").build()
    }
}
