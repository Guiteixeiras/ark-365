package app.ark365.despertador

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import app.ark365.MainActivity
import app.ark365.ui.nomeDoDia
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** O despertador fica só neste celular, fora do backup. */
data class ConfigDespertador(
    val ligado: Boolean = false,
    val hora: LocalTime = LocalTime.of(6, 30),
    val dias: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    /** O som escolhido (endereço dado pelo Android), ou null pro som de alarme do celular. */
    val som: String? = null,
)

/** A soneca: até quando vai e quantas já foram nesta manhã. */
data class Soneca(val ate: Long = 0, val usadas: Int = 0) {
    val restam: Int get() = (Despertador.SONECAS - usadas).coerceAtLeast(0)

    /** Começou a tocar em [agora]: se foi pela soneca, a conta continua; se é um toque novo, zera. */
    fun tocou(agora: Long) = if (ate in 1..agora + 1_000) copy(ate = 0) else Soneca()

    fun adiar(agora: Long): Soneca? = if (restam == 0) null else Soneca(agora + Despertador.SONECA_MS, usadas + 1)
}

/**
 * Um despertador que ajuda a levantar: para com luz ou com agachamentos, os mesmos da Manhã.
 * Sempre dá pra parar segurando o dedo: ninguém fica preso com o celular tocando.
 */
object Despertador {
    const val SONECAS = 2
    const val SONECA_MS = 5 * 60_000L
    /** Sem ninguém pra parar, toca até aqui e tenta de novo na soneca. */
    const val TOCA_MS = 10 * 60_000L
    private const val SOBE_MS = 40_000L
    private const val BAIXO_MS = 90_000L
    internal const val TOCAR = "app.ark365.DESPERTAR"

    /** O próximo toque depois de [agora], ou null se está desligado. */
    fun proximo(agora: LocalDateTime, cfg: ConfigDespertador): LocalDateTime? {
        if (!cfg.ligado) return null
        return (0L..7L).map { agora.toLocalDate().plusDays(it).atTime(cfg.hora) }.firstOrNull { it.isAfter(agora) && it.dayOfWeek in cfg.dias }
    }

    /** "hoje às 06:30", "amanhã às 06:30" ou "segunda-feira às 06:30". */
    fun quando(proximo: LocalDateTime, agora: LocalDateTime): String {
        val dia = when (proximo.toLocalDate()) {
            agora.toLocalDate() -> "hoje"
            agora.toLocalDate().plusDays(1) -> "amanhã"
            else -> nomeDoDia(proximo.toLocalDate(), agora.toLocalDate()).lowercase()
        }
        return "$dia às ${proximo.toLocalTime()}"
    }

    /**
     * O volume do som, de 0 a 1: começa baixinho e sobe em [SOBE_MS]. Enquanto a pessoa pega luz ou
     * agacha ([baixoHa] é há quanto tempo ela começou) fica baixo, mas não pra sempre.
     */
    fun volume(tocandoHa: Long, baixoHa: Long?): Float =
        if (baixoHa != null && baixoHa < BAIXO_MS) 0.12f
        else 0.15f + 0.85f * (tocandoHa.toFloat() / SOBE_MS).coerceIn(0f, 1f)

    private fun pref(c: Context) = c.getSharedPreferences("despertador", Context.MODE_PRIVATE)

    fun config(c: Context): ConfigDespertador = pref(c).let { p ->
        ConfigDespertador(
            ligado = p.getBoolean("ligado", false),
            hora = runCatching { LocalTime.parse(p.getString("hora", "06:30")) }.getOrDefault(LocalTime.of(6, 30)),
            dias = p.getStringSet("dias", null)?.mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }?.toSet() ?: DayOfWeek.entries.toSet(),
            som = p.getString("som", null),
        )
    }

    fun salvar(c: Context, cfg: ConfigDespertador) {
        pref(c).edit {
            putBoolean("ligado", cfg.ligado); putString("hora", cfg.hora.toString())
            putStringSet("dias", cfg.dias.map { it.name }.toSet()); putString("som", cfg.som)
        }
        if (!cfg.ligado) guardar(c, Soneca())
        agendar(c)
    }

    fun soneca(c: Context) = Soneca(pref(c).getLong("sonecaAte", 0), pref(c).getInt("sonecas", 0))

    internal fun guardar(c: Context, s: Soneca) = pref(c).edit { putLong("sonecaAte", s.ate); putInt("sonecas", s.usadas) }

    /** Toca daqui a 15 segundos, pelo mesmo caminho do alarme de verdade. */
    fun testar(c: Context) {
        guardar(c, Soneca(System.currentTimeMillis() + 15_000))
        agendar(c)
    }

    /** Mais cinco minutos. Devolve false quando as sonecas acabaram. */
    fun adiar(c: Context): Boolean {
        val nova = soneca(c).adiar(System.currentTimeMillis()) ?: return false
        guardar(c, nova)
        agendar(c)
        return true
    }

    /** A pessoa levantou (ou parou): acaba com a soneca que estiver esperando. */
    fun encerrar(c: Context) {
        guardar(c, Soneca())
        agendar(c)
        ServicoDespertador.tirarAvisoSoneca(c)
        c.stopService(Intent(c, ServicoDespertador::class.java))
    }

    /** No Android 12 a pessoa pode tirar a permissão de alarme na hora certa; do 13 em diante ela vem junto. */
    fun podeAgendar(c: Context) = Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    /** Agenda o próximo toque: a soneca, se tiver uma esperando, ou o horário marcado. */
    fun agendar(c: Context) {
        val alarmes = c.getSystemService(AlarmManager::class.java) ?: return
        val toque = PendingIntent.getBroadcast(
            c, 0, Intent(c, DespertadorReceiver::class.java).setAction(TOCAR), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmes.cancel(toque)
        val agora = System.currentTimeMillis()
        val marcado = proximo(LocalDateTime.now(), config(c))?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
        val quando = listOfNotNull(soneca(c).ate.takeIf { it > agora }, marcado).minOrNull() ?: return
        if (!podeAgendar(c)) return // a tela de Ajustes avisa
        val abrir = PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // alarme de despertador: toca mesmo com o celular economizando bateria, e mostra o reloginho no alto da tela
        runCatching { alarmes.setAlarmClock(AlarmManager.AlarmClockInfo(quando, abrir), toque) }
    }
}

/** A hora chegou: põe o serviço pra tocar e já deixa marcado o próximo. */
class DespertadorReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Despertador.TOCAR) return
        Despertador.guardar(c, Despertador.soneca(c).tocou(System.currentTimeMillis()))
        Despertador.agendar(c)
        ContextCompat.startForegroundService(c, Intent(c, ServicoDespertador::class.java))
    }
}
