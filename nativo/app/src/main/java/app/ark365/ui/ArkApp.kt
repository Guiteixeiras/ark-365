package app.ark365.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.ark365.ArkApplication
import app.ark365.R
import app.ark365.ajustes.TelaAjustes
import app.ark365.ano.TelaAno
import app.ark365.backup.BackupAutomatico
import app.ark365.bichinho.BichinhoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.ark365.diario.TelaEscrever
import app.ark365.animo.Animo
import app.ark365.animo.TelaAnimo
import app.ark365.hoje.TelaHoje
import app.ark365.inicio.TelaBoasVindas
import app.ark365.lembretes.Lembretes
import app.ark365.progresso.AvisosDoDia
import app.ark365.progresso.TelaProgresso
import app.ark365.treino.TelaTreino
import app.ark365.ui.tema.LocalCoresArk
import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.reflect.KClass

@Serializable object RotaHoje
@Serializable object RotaAno
@Serializable object RotaTreino
@Serializable object RotaProgresso
@Serializable object RotaAjustes

/** O "Me anima", em tela cheia. */
@Serializable object RotaAnimo

/** A tela cheia de escrever um dia ("2026-12-01"). */
@Serializable data class RotaEscrever(val data: String)

/** Um dia aberto pelo ano ou pela busca: a mesma tela da aba Hoje, na data escolhida. */
@Serializable data class RotaDia(val data: String)

/** As quatro abas da barra de baixo. A engrenagem fica no topo, fora da barra. */
private enum class Aba(val rota: Any, val classe: KClass<*>, val nome: String, @DrawableRes val icone: Int) {
    Hoje(RotaHoje, RotaHoje::class, "Hoje", R.drawable.ic_hoje),
    Ano(RotaAno, RotaAno::class, "Ano", R.drawable.ic_ano),
    Treino(RotaTreino, RotaTreino::class, "Treino", R.drawable.ic_treino),
    Progresso(RotaProgresso, RotaProgresso::class, "Progresso", R.drawable.ic_progresso),
}

@Composable
fun ArkApp() {
    val app = LocalContext.current.applicationContext as ArkApplication
    val vm: PrincipalViewModel = viewModel { PrincipalViewModel(app.repositorio) }
    val estado by vm.estado.collectAsStateWithLifecycle()

    when (val e = estado) {
        EstadoApp.Carregando -> Box(Modifier.fillMaxSize().background(LocalCoresArk.current.faixa))
        EstadoApp.Novo -> TelaBoasVindas(onComecar = vm::comecar)
        is EstadoApp.Pronto -> Principal(e)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Principal(estado: EstadoApp.Pronto) {
    val app = LocalContext.current.applicationContext as ArkApplication
    // um só bichinho pro app inteiro: ele também mantém o widget atualizado
    val bichinho: BichinhoViewModel = viewModel { BichinhoViewModel(app) }
    PedirNotificacaoUmaVez()
    AvisosDoDia(estado.ajustes)
    // backup automático: no máximo uma vez por semana, um pouco depois de abrir
    LaunchedEffect(Unit) {
        if (BackupAutomatico.devido(app, LocalDate.now())) app.repositorio.escopo.launch {
            delay(15_000)
            BackupAutomatico.fazer(app, app.repositorio)
        }
    }
    // o aviso de fim do jejum acompanha o jejum guardado (inclusive o que veio de um backup)
    LaunchedEffect(estado.ajustes.jejum) {
        val j = estado.ajustes.jejum
        Lembretes.marcarJejum(app, j?.fim ?: 0L, j?.horas ?: 0)
    }
    val hoje = hojeAoVoltar()
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val destino = entrada?.destination
    val abaAtual = Aba.entries.firstOrNull { aba -> destino?.hierarchy?.any { it.hasRoute(aba.classe) } == true }
    val nosAjustes = destino?.hasRoute(RotaAjustes::class) == true
    val escrevendo = destino?.hasRoute(RotaEscrever::class) == true
    val noDia = destino?.hasRoute(RotaDia::class) == true
    val noAnimo = destino?.hasRoute(RotaAnimo::class) == true
    val dentro = nosAjustes || escrevendo || noDia // telas que abrem por cima, com seta de voltar
    val cores = LocalCoresArk.current

    Scaffold(
        topBar = {
            if (!noAnimo) TopAppBar(
                title = {
                    Text(
                        when {
                            nosAjustes -> "Ajustes"
                            noDia -> "Registro do dia"
                            escrevendo -> entrada?.toRoute<RotaEscrever>()?.let { nomeDoDia(LocalDate.parse(it.data)) } ?: ""
                            abaAtual == Aba.Hoje || abaAtual == null -> tituloDoDia(estado, hoje)
                            else -> abaAtual.nome
                        },
                    )
                },
                navigationIcon = {
                    if (dentro) IconButton(onClick = { nav.popBackStack() }) {
                        Icon(painterResource(R.drawable.ic_voltar), contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (!dentro && Animo.OCULTO !in estado.ajustes.ocultos) TextButton(
                        onClick = { nav.navigate(RotaAnimo) { launchSingleTop = true } },
                        colors = ButtonDefaults.textButtonColors(contentColor = cores.naFaixa),
                    ) { Text("Me anima") }
                    if (!dentro) IconButton(onClick = { nav.navigate(RotaAjustes) { launchSingleTop = true } }) {
                        Icon(painterResource(R.drawable.ic_ajustes), contentDescription = "Ajustes")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = cores.faixa, titleContentColor = cores.naFaixa,
                    navigationIconContentColor = cores.naFaixa, actionIconContentColor = cores.naFaixa,
                ),
            )
        },
        bottomBar = {
            if (!escrevendo && !noDia && !noAnimo) NavigationBar {
                Aba.entries.filter { it != Aba.Treino || "treino" !in estado.ajustes.ocultos }.forEach { aba ->
                    NavigationBarItem(
                        selected = aba == abaAtual,
                        onClick = {
                            nav.navigate(aba.rota) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(painterResource(aba.icone), contentDescription = null) },
                        label = { Text(aba.nome) },
                    )
                }
            }
        },
    ) { margem ->
        NavHost(nav, startDestination = RotaHoje, modifier = if (noAnimo) Modifier else Modifier.padding(margem)) {
            composable<RotaHoje> {
                TelaHoje(estado.ajustes, bichinho = bichinho, onEscrever = { nav.navigate(RotaEscrever(it.toString())) })
            }
            composable<RotaEscrever> { e -> TelaEscrever(LocalDate.parse(e.toRoute<RotaEscrever>().data), estado.ajustes) }
            composable<RotaDia> { e ->
                TelaHoje(estado.ajustes, inicial = LocalDate.parse(e.toRoute<RotaDia>().data), onEscrever = { nav.navigate(RotaEscrever(it.toString())) })
            }
            composable<RotaAno> { TelaAno(estado.ajustes, bichinho, onAbrirDia = { nav.navigate(RotaDia(it.toString())) }) }
            composable<RotaTreino> { TelaTreino(estado.ajustes) }
            composable<RotaProgresso> { TelaProgresso(estado.ajustes, onAbrirDia = { nav.navigate(RotaDia(it.toString())) }) }
            composable<RotaAnimo> { TelaAnimo(estado.ajustes, bichinho, onFechar = { nav.popBackStack(RotaAnimo, inclusive = true) }) }
            composable<RotaAjustes> { TelaAjustes(estado.ajustes, estado.diasRegistrados) }
        }
    }
}

/** Na primeira vez, pede pra mostrar notificação (o lembrete das 21h já vem ligado). */
@Composable
private fun PedirNotificacaoUmaVez() {
    val contexto = LocalContext.current
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val p = contexto.getSharedPreferences("lembretes", Context.MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33 && Lembretes.config(contexto).diaLigado && !Lembretes.notificacoesLiberadas(contexto) && !p.getBoolean("pediu", false)) {
            p.edit().putBoolean("pediu", true).apply()
            pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private fun tituloDoDia(estado: EstadoApp.Pronto, hoje: LocalDate): String {
    val n = estado.ajustes.diaNumero(hoje)
    return when {
        n < 1 -> "Começa em breve"
        n > 365 -> "Desafio concluído"
        else -> "Dia $n de 365"
    }
}
