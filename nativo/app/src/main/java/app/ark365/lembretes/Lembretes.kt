package app.ark365.lembretes

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.ark365.ArkApplication
import app.ark365.MainActivity
import app.ark365.R
import app.ark365.bichinho.Regras
import app.ark365.despertador.Despertador
import app.ark365.jejum.Jejuns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Quais lembretes estão ligados. Ficam só neste celular (não vão pro backup). */
data class ConfigLembretes(
    val diaLigado: Boolean = true,
    val hora: LocalTime = LocalTime.of(21, 0),
    val aguaLigada: Boolean = false,
    /** Quando o jejum em andamento acaba (o aviso toca nessa hora). */
    val jejumFim: LocalDateTime? = null,
)

/**
 * Um alarme agendado por vez: o próximo lembrete. Quando ele toca, o app confere se ainda faz
 * sentido avisar (o dia já tem nota? já bebeu água?) e agenda o seguinte.
 * O aviso não mostra nada do que foi escrito.
 */
object Lembretes {
    private const val ACAO = "app.ark365.LEMBRETE"
    private const val CANAL = "lembretes"

    /** O próximo aviso depois de [agora]: ("dia" ou "agua1".."agua3", quando). */
    fun proximo(agora: LocalDateTime, cfg: ConfigLembretes): Pair<String, LocalDateTime>? {
        val candidatos = buildList {
            if (cfg.diaLigado) add("dia" to cfg.hora)
            if (cfg.aguaLigada) Regras.HORAS_AGUA.forEachIndexed { i, (h, _) -> add("agua${i + 1}" to LocalTime.of(h, 0)) }
        }
        val jejum = cfg.jejumFim?.takeIf { it.isAfter(agora) }?.let { "jejum" to it }
        return (candidatos.map { (qual, hora) ->
            val hoje = agora.toLocalDate().atTime(hora)
            qual to if (hoje.isAfter(agora)) hoje else hoje.plusDays(1)
        } + listOfNotNull(jejum)).minByOrNull { it.second }
    }

    private fun pref(c: Context) = c.getSharedPreferences("lembretes", Context.MODE_PRIVATE)

    fun config(c: Context): ConfigLembretes = pref(c).let { p ->
        ConfigLembretes(
            diaLigado = p.getBoolean("dia", true),
            hora = runCatching { LocalTime.parse(p.getString("hora", "21:00")) }.getOrDefault(LocalTime.of(21, 0)),
            aguaLigada = p.getBoolean("agua", false),
            jejumFim = p.getLong("jejumFim", 0).takeIf { it > 0 }?.let { Jejuns.data(it) },
        )
    }

    fun salvar(c: Context, cfg: ConfigLembretes) {
        pref(c).edit().putBoolean("dia", cfg.diaLigado).putString("hora", cfg.hora.toString()).putBoolean("agua", cfg.aguaLigada).apply()
        agendar(c)
    }

    /** O jejum começou (ou acabou, com [fim] = 0): o aviso de fim entra (ou sai) da fila. */
    fun marcarJejum(c: Context, fim: Long, horas: Int) {
        val p = pref(c)
        if (p.getLong("jejumFim", 0) == fim && p.getInt("jejumHoras", 0) == horas) return
        p.edit().putLong("jejumFim", fim).putInt("jejumHoras", horas).apply()
        agendar(c)
    }

    fun notificacoesLiberadas(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled()

    /** Agenda o próximo lembrete (ou cancela, se nenhum estiver ligado). */
    fun agendar(c: Context) {
        val alarmes = c.getSystemService(AlarmManager::class.java) ?: return
        val proximo = proximo(LocalDateTime.now().plusSeconds(30), config(c)) // folga: o alarme que acabou de tocar não volta
        val pendente = PendingIntent.getBroadcast(
            c, 0, Intent(c, AlarmeReceiver::class.java).setAction(ACAO).putExtra("qual", proximo?.first),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmes.cancel(pendente)
        proximo ?: return
        val quando = proximo.second.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // sem permissão de alarme exato o Android ainda avisa, só que com alguns minutos de folga
        if (Build.VERSION.SDK_INT < 31 || alarmes.canScheduleExactAlarms()) alarmes.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pendente)
        else alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pendente)
    }

    /** Confere se o lembrete ainda faz sentido e mostra a notificação. */
    internal suspend fun avisar(c: Context, qual: String) {
        if (MainActivity.visivel || !notificacoesLiberadas(c)) return
        val repositorio = (c.applicationContext as ArkApplication).repositorio
        val ajustes = repositorio.ajustes.first() ?: return
        val hoje = LocalDate.now()
        if (hoje < ajustes.inicio || hoje > ajustes.fim) return
        val dia = repositorio.dia(hoje).first()
        if (qual == "jejum") {
            val p = pref(c)
            val fim = p.getLong("jejumFim", 0)
            if (fim == 0L || System.currentTimeMillis() < fim - 60_000) return
            p.edit().remove("jejumFim").apply()
            val pet = ajustes.pet?.takeIf { "bichinho" !in ajustes.ocultos }
            notificar(c, 4, if (pet != null) "${pet.nome} comemora" else "Jejum completo", "Seu jejum de ${p.getInt("jejumHoras", 16)}h terminou. Bom apetite!")
            return
        }
        val (titulo, texto) = when {
            qual == "dia" -> if (dia.nota > 0) return else "Como foi hoje?" to "Um minuto pra pintar o quadradinho do dia."
            qual.startsWith("agua") -> {
                val fracao = Regras.HORAS_AGUA.getOrNull(qual.removePrefix("agua").toIntOrNull()?.minus(1) ?: -1)?.second ?: return
                if (!Regras.faltaAgua(dia.copos, ajustes.metaAgua, fracao)) return
                val pet = ajustes.pet?.takeIf { "bichinho" !in ajustes.ocultos }
                (if (pet != null) "${pet.nome} está com sede" else "Hora de um copo d'água") to "Que tal um copo d'água agora?"
            }
            else -> return
        }
        notificar(c, if (qual == "dia") 1 else 3, titulo, texto)
    }

    private fun notificar(c: Context, id: Int, titulo: String, texto: String) {
        val gerenciador = c.getSystemService(NotificationManager::class.java)
        gerenciador.createNotificationChannel(NotificationChannel(CANAL, "Lembretes", NotificationManager.IMPORTANCE_DEFAULT))
        gerenciador.deleteNotificationChannel("lembrete") // o canal do app antigo, que este substitui
        val abrir = PendingIntent.getActivity(
            c, 1, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val aviso = NotificationCompat.Builder(c, CANAL)
            .setSmallIcon(R.drawable.selo).setColor(0xFF6324D6.toInt())
            .setContentTitle(titulo).setContentText(texto)
            .setContentIntent(abrir).setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        runCatching { NotificationManagerCompat.from(c).notify(id, aviso) }
    }
}

/** Recebe o alarme do lembrete e os avisos do sistema (celular ligou, hora mudou, app atualizado). */
class AlarmeReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val qual = i.getStringExtra("qual")
        val fim = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (qual != null) runCatching { Lembretes.avisar(c, qual) }
                Lembretes.agendar(c)
                if (qual == null) Despertador.agendar(c) // o celular ligou, a hora mudou ou o app foi atualizado
            } finally {
                fim.finish()
            }
        }
    }
}
