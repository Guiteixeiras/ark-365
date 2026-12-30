package app.ark365.manha

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ark365.ArkApplication
import app.ark365.dados.modelo.dataValida
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** O que a Manhã lembra entre uma abertura e outra do app. Fica só neste celular, fora do backup. */
data class SituacaoDaManha(
    /** Quando a pessoa disse que ia largar o celular (milissegundos), ou 0. */
    val largouEm: Long = 0,
    /** O dia em que ela fechou o cartão. */
    val fechadaEm: LocalDate? = null,
)

class ManhaViewModel(private val app: ArkApplication) : ViewModel() {
    private val pref = app.getSharedPreferences("manha", Context.MODE_PRIVATE)

    private val _situacao = MutableStateFlow(SituacaoDaManha(pref.getLong(LARGOU, 0), dataValida(pref.getString(FECHADA, null))))
    val situacao: StateFlow<SituacaoDaManha> = _situacao.asStateFlow()

    /** Quantas manhãs já foram acesas no desafio. */
    val acesas: StateFlow<Int> = app.repositorio.todosOsDias.map { Manha.acesas(it.values) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun fechar(dia: LocalDate) = guardar(_situacao.value.copy(fechadaEm = dia))
    fun abrir() = guardar(_situacao.value.copy(fechadaEm = null))
    fun largar() = guardar(_situacao.value.copy(largouEm = System.currentTimeMillis()))
    fun desistirDeLargar() = guardar(_situacao.value.copy(largouEm = 0))

    /** Já deram os 20 minutos? Marca no dia em que começaram, mesmo se o app ficou fechado esse tempo todo. */
    fun conferir(agora: Long = System.currentTimeMillis()) {
        val desde = _situacao.value.largouEm
        if (desde == 0L) return
        if (agora < desde) return desistirDeLargar() // mexeram no relógio do celular
        if (Manha.faltaLargar(desde, agora) > 0) return
        val dia = Instant.ofEpochMilli(desde).atZone(ZoneId.systemDefault()).toLocalDate()
        app.repositorio.alterar(dia) { it.comPasso(Passo.LARGAR, true) }
        desistirDeLargar()
    }

    private fun guardar(s: SituacaoDaManha) {
        _situacao.value = s
        pref.edit {
            putLong(LARGOU, s.largouEm)
            putString(FECHADA, s.fechadaEm?.toString())
        }
    }

    private companion object {
        const val LARGOU = "largou"
        const val FECHADA = "fechada"
    }
}
