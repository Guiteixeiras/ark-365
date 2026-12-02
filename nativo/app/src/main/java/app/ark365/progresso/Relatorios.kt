package app.ark365.progresso

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ark365.dados.modelo.Ajustes
import app.ark365.dados.modelo.MOTIVOS_BONS
import app.ark365.dados.modelo.MOTIVOS_RUINS
import app.ark365.dados.modelo.SENTIMENTOS
import app.ark365.progresso.Analise.Companion.um
import app.ark365.treino.GraficoLinha
import app.ark365.ui.Cartao
import app.ark365.ui.porExtenso
import app.ark365.ui.tema.LocalCoresArk

private val DIAS_DA_SEMANA = listOf("Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo")

/** Os relatórios de um período, calculados aqui mesmo. Nada sai do celular. */
@Composable
fun Relatorios(r: Relatorio, ajustes: Ajustes, periodo: Int?, onPeriodo: (Int?) -> Unit) {
    val a = r.analise
    val cores = LocalCoresArk.current
    val curto = { d: java.time.LocalDate -> d.porExtenso().substringBeforeLast(" de ") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7 to "7 dias", 30 to "30 dias", null to "Desafio todo").forEach { (p, nome) -> FilterChip(selected = periodo == p, onClick = { onPeriodo(p) }, label = { Text(nome) }) }
        }

        Cartao {
            Text(
                if (a.comNota.isEmpty()) "Relatório" else "Nota média ${um(a.media)} " + (if (periodo == null) "no desafio" else "nos últimos $periodo dias"),
                style = MaterialTheme.typography.headlineSmall,
            )
            if (a.dias.isNotEmpty()) Text("${curto(a.dias.first())} a ${curto(a.dias.last())}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            val h0 = a.habitos.firstOrNull()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Numero("${a.registrados.size} de ${a.dias.size}", "dias registrados")
                if (h0 != null) Numero("${h0.feitos}", "dias de ${h0.nome.lowercase()}")
                Numero("${a.boas.sumOf { it.vezes }}", "coisas boas")
                Numero("${a.ruins.sumOf { it.vezes }}", "coisas ruins")
            }
            ColunasDasNotas(a, r)
        }

        Cartao {
            Text("Recomendações", style = MaterialTheme.typography.titleLarge)
            Text("Calculadas aqui mesmo, a partir dos seus registros e metas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r.recomendacoes.forEach { rec ->
                Surface(
                    color = when (rec.tom) {
                        Recomendacao.Tom.BOM -> cores.notas[4].copy(alpha = 0.25f)
                        Recomendacao.Tom.ATENCAO -> cores.notas[2].copy(alpha = 0.25f)
                        Recomendacao.Tom.NEUTRO -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(rec.titulo, style = MaterialTheme.typography.titleSmall)
                        Text(rec.texto, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        Cartao {
            Text("O que te move", style = MaterialTheme.typography.titleLarge)
            Motivos(a.motivosBons, MOTIVOS_BONS, cores.notas[5])
            a.porquesBons.take(4).forEach { p -> Porque(p, MOTIVOS_BONS) }
        }
        Cartao {
            Text("O que te puxa pra baixo", style = MaterialTheme.typography.titleLarge)
            Motivos(a.motivosRuins, MOTIVOS_RUINS, cores.notas[1])
            a.porquesRuins.take(4).forEach { p -> Porque(p, MOTIVOS_RUINS) }
        }

        Cartao {
            Text("Como você se sentiu", style = MaterialTheme.typography.titleLarge)
            val s = SENTIMENTOS.map { Triple(it.second, a.sentimentos[it.first] ?: 0, it.third) }.filter { it.second > 0 }.sortedByDescending { it.second }.take(8)
            if (s.isEmpty()) Vazio("Marca como você se sentiu ao escrever o dia.")
            s.forEach { (nome, n, bom) -> Barra(nome, n / s.first().second.toFloat(), "$n×", if (bom) cores.notas[5] else cores.notas[1]) }
        }

        Cartao {
            Text("Sono e peso", style = MaterialTheme.typography.titleLarge)
            if (a.sonos.isEmpty()) Vazio("Anota quantas horas dormiu e aparece aqui como o sono mexe no seu dia.")
            else {
                Text("Média de ${um(Analise.media(a.sonos))}h por noite em ${a.sonos.size} ${if (a.sonos.size == 1) "noite anotada" else "noites anotadas"}. Nota média por faixa de sono:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(Triple("Menos de 6h", 0.0, 6.0), Triple("6h a 7h", 6.0, 7.0), Triple("7h a 8h", 7.0, 8.0), Triple("8h ou mais", 8.0, 25.0)).forEach { (nome, de, ate) ->
                    val (m, n) = a.notaPorSono(de, ate)
                    Barra(nome, (m / 5).toFloat(), if (n > 0) um(m) else "–", cores.notas[if (n > 0) m.toInt().coerceIn(1, 5) else 0])
                }
            }
            when {
                a.pesos.size >= 2 -> {
                    GraficoLinha(a.pesos.map { it.second })
                    val dif = a.pesos.last().second - a.pesos.first().second
                    Text("Peso: de ${um(a.pesos.first().second)} para ${um(a.pesos.last().second)} kg (${if (dif >= 0) "+" else ""}${um(dif)} kg) no período.", style = MaterialTheme.typography.bodySmall)
                }
                a.pesos.size == 1 -> Text("Peso: ${um(a.pesos[0].second)} kg. Com mais registros aparece a linha.", style = MaterialTheme.typography.bodySmall)
                else -> Vazio("Anota o peso de vez em quando ao escrever o dia e aparece a linha aqui.")
            }
        }

        Cartao {
            Text("Por dia da semana", style = MaterialTheme.typography.titleLarge)
            a.porDiaDaSemana.forEachIndexed { i, (m, n) -> Barra(DIAS_DA_SEMANA[i], (m / 5).toFloat(), if (n > 0) um(m) else "–", cores.notas[if (n > 0) m.toInt().coerceIn(1, 5) else 0]) }
        }

        Cartao {
            Text("Hábitos", style = MaterialTheme.typography.titleLarge)
            Text("Em quantos dias registrados você fez, e como ficou a nota com e sem.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            a.habitos.forEach { h ->
                Barra(h.nome, if (h.registrados > 0) h.feitos / h.registrados.toFloat() else 0f, "${h.feitos}/${h.registrados}", MaterialTheme.colorScheme.primary)
                if (h.diasCom >= 2 && h.diasSem >= 2) Text("Nota com: ${um(h.notaCom)} · sem: ${um(h.notaSem)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Cartao {
            Text("O que mais se repetiu", style = MaterialTheme.typography.titleLarge)
            Text("De bom", style = MaterialTheme.typography.titleSmall)
            if (a.boas.isEmpty()) Vazio("Nada no período.")
            a.boas.take(6).forEach { Barra(it.texto, it.vezes / a.boas.first().vezes.toFloat(), "${it.vezes}×", cores.notas[5]) }
            Text("De ruim", style = MaterialTheme.typography.titleSmall)
            if (a.ruins.isEmpty()) Vazio("Nada no período.")
            a.ruins.take(6).forEach { Barra(it.texto, it.vezes / a.ruins.first().vezes.toFloat(), "${it.vezes}×", cores.notas[1]) }
        }

        Cartao {
            Text("O que te ajudou", style = MaterialTheme.typography.titleLarge)
            Text("Dos seus dias Bom ou Ótimo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (a.ajudou.isEmpty()) Vazio("Nada ainda.")
            a.ajudou.take(6).forEach { (t, d) -> Text("• $t  (${curto(d)})") }
            Text("O que você não curtiu", style = MaterialTheme.typography.titleLarge)
            if (a.naoCurti.isEmpty()) Vazio("Nada ainda.")
            a.naoCurti.take(6).forEach { (t, d) -> Text("• $t  (${curto(d)})") }
        }

        Cartao {
            Text("Água e jejum", style = MaterialTheme.typography.titleLarge)
            if (a.copos.isEmpty()) Vazio("Nenhum copo anotado no período.")
            else Text("Média de ${um(Analise.media(a.copos.map { it.toDouble() }))} copos por dia (meta ${ajustes.metaAgua}). Bateu a meta em ${a.copos.count { it >= ajustes.metaAgua }} de ${a.copos.size} dias anotados.")
            val inicio = a.dias.firstOrNull()?.atStartOfDay(java.time.ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: 0L
            val jj = r.jejuns.filter { it.inicio >= inicio }
            if (jj.isEmpty()) Vazio("Nenhum jejum no período.")
            else {
                val dur = jj.map { it.fim - it.inicio }
                Text("${jj.size} ${if (jj.size == 1) "jejum" else "jejuns"}, ${jj.count { it.completo }} até a meta. Em média ${app.ark365.jejum.Jejuns.horasEMinutos(dur.average().toLong())}; o maior foi de ${app.ark365.jejum.Jejuns.horasEMinutos(dur.max())}.")
            }
        }
    }
}

@Composable
private fun Numero(valor: String, rotulo: String) {
    Column {
        Text(valor, style = MaterialTheme.typography.headlineSmall)
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Vazio(texto: String) = Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

/** Uma linha de barra: nome, barra e valor. */
@Composable
fun Barra(nome: String, fracao: Float, valor: String, cor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(nome, Modifier.width(110.dp), style = MaterialTheme.typography.bodySmall, maxLines = 2)
        LinearProgressIndicator(
            progress = { fracao.coerceIn(0f, 1f) }, modifier = Modifier.weight(1f).height(10.dp), color = cor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {}, gapSize = 0.dp,
        )
        Text(valor, Modifier.width(40.dp), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End)
    }
}

@Composable
private fun Motivos(contagem: Map<String, Int>, lista: List<Pair<String, String>>, cor: Color) {
    val l = lista.map { (k, nome) -> nome to (contagem[k] ?: 0) }.filter { it.second > 0 }.sortedByDescending { it.second }
    if (l.isEmpty()) Vazio("Quando você marcar o porquê das coisas, aparece aqui.")
    l.forEach { (nome, n) -> Barra(nome, n / l.first().second.toFloat(), "$n×", cor) }
}

@Composable
private fun Porque(p: app.ark365.progresso.Porque, motivos: List<Pair<String, String>>) {
    Column {
        Text(p.texto, style = MaterialTheme.typography.titleSmall)
        Text(listOfNotNull(motivos.firstOrNull { it.first == p.motivo }?.second, p.porque).joinToString(": "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Uma coluna por dia, na cor e na altura da nota. */
@Composable
private fun ColunasDasNotas(a: Analise, r: Relatorio) {
    val cores = LocalCoresArk.current
    val semNota = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val n = a.dias.size.coerceAtLeast(1)
        val largura = size.width / n
        a.dias.forEachIndexed { i, d ->
            val dia = r.registros[d]
            val nota = dia?.nota ?: 0
            val altura = size.height * when {
                nota > 0 -> nota / 5f
                dia?.temRegistro == true -> 0.1f
                else -> 0.03f
            }
            drawRoundRect(
                if (nota > 0) cores.notas[nota] else semNota,
                Offset(i * largura + largura * 0.12f, size.height - altura), Size(largura * 0.76f, altura), CornerRadius(3f, 3f),
            )
        }
    }
}
