package app.ark365.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ark365.dados.Repositorio
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Dia
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface EstadoApp {
    data object Carregando : EstadoApp
    /** Ainda não tem desafio: mostra as boas-vindas. */
    data object Novo : EstadoApp
    data class Pronto(val ajustes: Ajustes, val diasRegistrados: Int) : EstadoApp
}

class PrincipalViewModel(private val repositorio: Repositorio) : ViewModel() {
    val estado: StateFlow<EstadoApp> = combine(repositorio.ajustes, repositorio.quantosDias) { ajustes, dias ->
        if (ajustes == null) EstadoApp.Novo else EstadoApp.Pronto(ajustes, dias)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoApp.Carregando)

    val hoje: StateFlow<Dia?> = repositorio.dia(LocalDate.now())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun comecar(inicio: LocalDate) {
        viewModelScope.launch { repositorio.comecar(inicio) }
    }
}
