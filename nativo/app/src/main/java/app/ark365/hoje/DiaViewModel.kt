package app.ark365.hoje

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ark365.dados.Fotos
import app.ark365.dados.Repositorio
import app.ark365.dados.modelo.Dia
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

/** O dia já lido do banco, junto com a data dele (pra tela não mostrar o dia anterior por um instante). */
data class DiaCarregado(val data: LocalDate, val dia: Dia)

/** Um dia aberto na tela: a aba Hoje (que anda pelos dias) e a tela Escrever o dia. */
@OptIn(ExperimentalCoroutinesApi::class)
class DiaViewModel(private val repositorio: Repositorio, inicial: LocalDate) : ViewModel() {
    private val _data = MutableStateFlow(inicial)
    val data: StateFlow<LocalDate> = _data.asStateFlow()

    val dia: StateFlow<DiaCarregado?> = _data
        .flatMapLatest { d -> repositorio.dia(d).map { DiaCarregado(d, it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _guardandoFotos = MutableStateFlow(false)
    val guardandoFotos: StateFlow<Boolean> = _guardandoFotos.asStateFlow()

    private val _aviso = MutableStateFlow<String?>(null)
    val aviso: StateFlow<String?> = _aviso.asStateFlow()

    val fotos: Fotos get() = repositorio.fotos

    fun irPara(d: LocalDate) {
        _data.value = d
    }

    private var hojeConhecido = inicial

    /** Quem estava no dia de hoje continua no dia de hoje quando a data vira. */
    fun acompanharHoje(hoje: LocalDate) {
        if (hoje == hojeConhecido) return
        if (_data.value == hojeConhecido) _data.value = hoje
        hojeConhecido = hoje
    }

    /** Sempre com a data explícita: um texto salvo depois de trocar de dia vai pro dia certo. */
    fun alterar(d: LocalDate, mudar: (Dia) -> Dia) = repositorio.alterar(d, mudar)

    fun adicionarFotos(d: LocalDate, resolver: ContentResolver, origens: List<Uri>, apagarDepois: File? = null) {
        if (origens.isEmpty()) return
        // termina mesmo se a pessoa voltar antes: senão a foto que ela acabou de tirar se perde
        repositorio.escopo.launch {
            _guardandoFotos.value = true
            val entraram = try {
                repositorio.adicionarFotos(d, resolver, origens)
            } finally {
                apagarDepois?.delete()
                _guardandoFotos.value = false
            }
            _aviso.value = when {
                entraram == origens.size -> null
                entraram == 0 && origens.size == 1 -> "Não consegui abrir essa imagem, ou o dia já tem ${Fotos.MAX_POR_DIA} fotos."
                else -> "Entraram $entraram de ${origens.size}. Cada dia guarda até ${Fotos.MAX_POR_DIA} fotos."
            }
        }
    }

    fun removerFoto(d: LocalDate, id: String) = repositorio.removerFoto(d, id)
}
