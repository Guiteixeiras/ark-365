package app.ark365.bichinho

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ark365.ArkApplication
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.Pet
import app.ark365.widget.WidgetBichinho
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

/** O bichinho e como ele está agora. [estado] é null quando não tem bichinho (ou ele está escondido). */
data class VistaBichinho(val ajustes: Ajustes, val pet: Pet?, val estado: EstadoBichinho?, val oculto: Boolean) {
    val especie: Especie get() = ESPECIES[pet?.especie] ?: ESPECIES.getValue("espirito")
    val frase: String get() = if (pet != null && estado != null) Regras.frase(estado, pet.nome) else ""
}

class BichinhoViewModel(private val app: ArkApplication) : ViewModel() {
    private val repositorio = app.repositorio

    // a cada minuto: ele dorme às 23h e o dia vira à meia-noite
    private val relogio = flow { while (true) { emit(LocalDateTime.now().withSecond(0).withNano(0)); delay(60_000) } }.distinctUntilChanged()

    private val _versaoImagem = MutableStateFlow(0)

    val vista: StateFlow<VistaBichinho?> = combine(repositorio.ajustes, repositorio.todosOsDias, relogio) { ajustes, dias, agora ->
        ajustes ?: return@combine null
        val pet = ajustes.pet
        val oculto = "bichinho" in ajustes.ocultos
        if (pet == null || oculto) return@combine VistaBichinho(ajustes, pet, null, oculto)
        val hoje = minOf(agora.toLocalDate(), ajustes.fim)
        val desde = maxOf(pet.desde ?: ajustes.inicio, ajustes.inicio).let { if (it > hoje) hoje else it }
        VistaBichinho(ajustes, pet, Regras.estado(desde, hoje, dias, ajustes.metaAgua, agora.hour), oculto = false)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** A imagem própria carregada (ou null). Muda quando a pessoa troca a imagem. */
    val imagem: StateFlow<Bitmap?> = combine(vista.map { it?.pet?.imagemPropria == true }.distinctUntilChanged(), _versaoImagem) { usa, _ ->
        if (usa) withContext(Dispatchers.IO) { repositorio.imagemPropria.carregar() } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // o widget acompanha o bichinho enquanto o app está aberto
        viewModelScope.launch {
            combine(vista.filterNotNull(), imagem) { v, img -> v to img }
                .map { (v, img) -> Triple(chaveDoWidget(v), v, img) }
                .distinctUntilChanged { a, b -> a.first == b.first && a.third === b.third }
                .collect { (_, v, img) ->
                    withContext(Dispatchers.Default) {
                        val e = v.estado
                        if (v.pet == null || e == null) WidgetBichinho.atualizar(app, null, "Ark 365", "Abre o app pra cuidar do seu bichinho.")
                        else WidgetBichinho.atualizar(app, bitmapDoBichinho(v.especie, e.expressao, v.pet.acessorio, img), v.pet.nome, v.frase)
                    }
                }
        }
    }

    private fun chaveDoWidget(v: VistaBichinho) = listOf(v.pet, v.estado?.expressao, v.frase, v.oculto).toString()

    fun adotar(especie: String, nome: String) {
        repositorio.salvarPet(Pet(especie, nome.trim().take(16).ifEmpty { "Bichinho" }, desde = java.time.LocalDate.now()))
    }

    fun agoraNao(ajustes: Ajustes) = repositorio.salvarOcultos(ajustes.ocultos + "bichinho")

    fun mudar(pet: Pet) = repositorio.salvarPet(pet)

    /** Trocar de espécie mantém o nome, o cuidado e os acessórios. */
    fun trocarEspecie(pet: Pet, especie: String) = repositorio.salvarPet(pet.copy(especie = especie, imagemPropria = false))

    fun usarImagem(pet: Pet, origem: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repositorio.imagemPropria.guardar(app.contentResolver, origem) }.onSuccess {
                _versaoImagem.value++
                repositorio.salvarPet(pet.copy(imagemPropria = true))
            }
        }
    }

    fun tirarImagem(pet: Pet) {
        repositorio.salvarPet(pet.copy(imagemPropria = false))
        viewModelScope.launch(Dispatchers.IO) { repositorio.imagemPropria.apagar() }
    }
}
