package app.ark365.despertador

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import app.ark365.MainActivity
import app.ark365.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** O que a tela e o serviço combinam enquanto toca. */
object Toque {
    val tocando = MutableStateFlow(false)
    /** Quando a pessoa começou a pegar luz ou agachar (elapsedRealtime), ou null. O som baixa e a vibração para. */
    val baixoDesde = MutableStateFlow<Long?>(null)

    fun baixar(sim: Boolean) { baixoDesde.value = if (sim) SystemClock.elapsedRealtime() else null }
}

/** Toca o despertador. É um serviço pra o som não depender da tela: mesmo se ela não abrir, ele toca. */
class ServicoDespertador : Service() {
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var som: MediaPlayer? = null
    private var bipe: ToneGenerator? = null
    private var acordado: PowerManager.WakeLock? = null

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        ServiceCompat.startForeground(
            this, AVISO_TOCANDO, avisoTocando(),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED else 0,
        )
        if (Toque.tocando.value) return START_REDELIVER_INTENT
        tirarAvisoSoneca(this)
        Toque.tocando.value = true
        Toque.baixar(false)
        acordado = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ark365:despertador").apply { acquire(Despertador.TOCA_MS + 60_000) }
        tocarSom()
        escopo.launch { acompanhar() }
        return START_REDELIVER_INTENT
    }

    /** Sobe o volume aos poucos, abaixa enquanto a pessoa se mexe e desiste depois de um tempo. */
    private suspend fun acompanhar() {
        val inicio = SystemClock.elapsedRealtime()
        var vibrando = false
        while (true) {
            val agora = SystemClock.elapsedRealtime()
            if (agora - inicio >= Despertador.TOCA_MS) break
            val v = Despertador.volume(agora - inicio, Toque.baixoDesde.value?.let { agora - it })
            runCatching { som?.setVolume(v, v) }
            // vibrar atrapalha a contagem dos agachamentos, então só vibra quando o som está pra valer
            val vibrar = v > 0.12f
            if (vibrar != vibrando) { vibrando = vibrar; vibracao(vibrar) }
            delay(400)
        }
        if (Despertador.adiar(this)) avisarSoneca(this)
        else {
            val app = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            avisar(this, "O despertador tocou", "Ninguém parou, então ele parou sozinho às ${LocalTime.now().truncatedTo(ChronoUnit.MINUTES)}.", app)
            Despertador.guardar(this, Soneca())
        }
        stopSelf()
    }

    private fun tocarSom() {
        val opcoes = listOfNotNull(
            Despertador.config(this).som?.let(Uri::parse),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (uri in opcoes) {
            val m = MediaPlayer()
            try {
                m.setAudioAttributes(SOM_DE_ALARME)
                m.setDataSource(this, uri)
                m.isLooping = true
                m.setVolume(0.15f, 0.15f)
                m.prepare()
                m.start()
                som = m
                return
            } catch (e: Exception) { // o arquivo sumiu ou o Android não deixou ler: tenta o próximo
                m.release()
            }
        }
        // nenhum som abriu: um bipe do próprio Android, pra nunca ficar mudo
        runCatching { bipe = ToneGenerator(AudioManager.STREAM_ALARM, 90).apply { startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD) } }
    }

    @Suppress("DEPRECATION") // a forma nova só existe do Android 13 em diante
    private fun vibracao(ligar: Boolean) = runCatching {
        val v = getSystemService(VibratorManager::class.java).defaultVibrator
        if (ligar) v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 900), 0), SOM_DE_ALARME) else v.cancel()
    }

    override fun onDestroy() {
        escopo.cancel()
        vibracao(false)
        runCatching { som?.stop() }
        som?.release()
        bipe?.release()
        acordado?.let { if (it.isHeld) it.release() }
        Toque.tocando.value = false
        Toque.baixar(false)
        super.onDestroy()
    }

    private fun avisoTocando(): Notification {
        val abrir = tela(this)
        return base(this, "Hora de levantar", "Toca aqui pra parar com luz ou agachamentos.")
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true).setContentIntent(abrir).setFullScreenIntent(abrir, true).build()
    }

    companion object {
        private const val CANAL = "despertador"
        private const val AVISO_TOCANDO = 10
        private const val AVISO_SONECA = 11
        private val SOM_DE_ALARME: AudioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

        private fun tela(c: Context) = PendingIntent.getActivity(
            c, 3, Intent(c, AtividadeDespertar::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun base(c: Context, titulo: String, texto: String): NotificationCompat.Builder {
            val canal = NotificationChannel(CANAL, "Despertador", NotificationManager.IMPORTANCE_HIGH)
            canal.setSound(null, null) // quem toca é o serviço
            canal.enableVibration(false)
            canal.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
            return NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.selo).setColor(0xFF6324D6.toInt())
                .setContentTitle(titulo).setContentText(texto).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        }

        private fun avisar(c: Context, titulo: String, texto: String, abrir: PendingIntent) {
            runCatching { NotificationManagerCompat.from(c).notify(AVISO_SONECA, base(c, titulo, texto).setAutoCancel(true).setContentIntent(abrir).build()) }
        }

        fun tirarAvisoSoneca(c: Context) = NotificationManagerCompat.from(c).cancel(AVISO_SONECA)

        /** Enquanto a soneca corre, um aviso quieto mostra até quando e abre a tela pra levantar antes. */
        fun avisarSoneca(c: Context) {
            val ate = Instant.ofEpochMilli(Despertador.soneca(c).ate).atZone(ZoneId.systemDefault()).toLocalTime().truncatedTo(ChronoUnit.MINUTES)
            avisar(c, "Soneca até $ate", "Toca aqui se quiser levantar antes.", tela(c))
        }
    }
}
