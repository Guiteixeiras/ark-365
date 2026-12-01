package app.ark365;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Lembretes com o alarme do próprio celular: tocam com o app fechado e voltam depois de reiniciar.
 * Um alarme só fica agendado por vez: o próximo da lista. Quando ele toca, decide se avisa e agenda o seguinte.
 */
public class Lembrete extends BroadcastReceiver {
    static final String ACAO = "app.ark365.LEMBRAR";
    static final String CANAL = "lembrete";

    static SharedPreferences pref(Context c) {
        return c.getSharedPreferences("lembrete", Context.MODE_PRIVATE);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        try {
            if (ACAO.equals(i.getAction())) avisar(c, i.getStringExtra("qual"));
        } finally {
            agendar(c);
        }
    }

    private static List<String[]> ligados(SharedPreferences p) {
        List<String[]> l = new ArrayList<>();
        if (p.getBoolean("on", false)) l.add(new String[]{"dia", p.getString("h", "21:00")});
        boolean dados = !p.getString("cdia", "").isEmpty(); // o app já contou o que foi registrado
        for (String[] s : Regra.PET) {
            boolean agua = s[0].startsWith("agua");
            if (dados && p.getBoolean(agua ? "agua" : "refeicoes", false)) l.add(s);
        }
        return l;
    }

    static void agendar(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        Intent base = new Intent(c, Lembrete.class).setAction(ACAO);
        am.cancel(PendingIntent.getBroadcast(c, 1, base, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        SharedPreferences p = pref(c);
        Object[] s = Regra.seguinte(ZonedDateTime.now(), ligados(p));
        long jf = p.getLong("jfim", 0);
        if (jf > System.currentTimeMillis()) {
            ZonedDateTime tj = Instant.ofEpochMilli(jf).atZone(ZoneId.systemDefault());
            if (s == null || tj.isBefore((ZonedDateTime) s[1])) s = new Object[]{"jejum", tj};
        }
        if (s == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, base.putExtra("qual", (String) s[0]), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long t = ((ZonedDateTime) s[1]).toInstant().toEpochMilli();
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
    }

    static void criarCanal(Context c) {
        NotificationChannel n = new NotificationChannel(CANAL, "Lembretes", NotificationManager.IMPORTANCE_HIGH);
        n.setDescription("Registrar o dia, as refeições e a água");
        n.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        c.getSystemService(NotificationManager.class).createNotificationChannel(n);
    }

    /** Os avisos não levam nada do que foi escrito: só o convite pra registrar. */
    static void avisar(Context c, String qual) {
        SharedPreferences p = pref(c);
        if (qual == null || MainActivity.visivel) return;
        String hoje = LocalDate.now().toString(), nome = p.getString("pet", ""), dia = p.getString("cdia", "");
        String titulo, texto, aba = "registrar";
        int id;
        if ("jejum".equals(qual)) {
            long jf = p.getLong("jfim", 0);
            if (jf == 0 || System.currentTimeMillis() < jf - 60_000) return;
            p.edit().remove("jfim").apply();
            titulo = nome.isEmpty() ? "Jejum completo" : nome + " comemora";
            texto = "Seu jejum de " + p.getInt("jh", 16) + "h terminou. Bom apetite!";
            aba = "bichinho";
            id = 4;
        } else if ("dia".equals(qual)) {
            if (!p.getBoolean("on", false) || !Regra.deveAvisar(hoje, p.getString("inicio", ""), p.getString("fim", ""), p.getString("nota", ""))) return;
            titulo = "Como foi hoje?";
            texto = "Um minuto pra pintar o quadradinho do dia.";
            id = 1;
        } else if (qual.startsWith("agua")) {
            int k = qual.charAt(4) - '0';
            if (!p.getBoolean("agua", false) || k < 1 || k > 3) return;
            if (!Regra.faltaAgua(hoje, dia, p.getInt("ccopos", 0), p.getInt("cmeta", 8), Regra.FRACAO_AGUA[k])) return;
            titulo = nome.isEmpty() ? "Hora de um copo d'água" : nome + " está com sede";
            texto = "Que tal um copo d'água agora?";
            aba = "bichinho";
            id = 3;
        } else {
            if (!p.getBoolean("refeicoes", false)) return;
            if (!Regra.faltaRefeicao(hoje, dia, p.getString("crefs", ""), qual)) return;
            titulo = nome.isEmpty() ? "Hora de registrar a refeição" : nome + " está com fome";
            texto = "cafe".equals(qual) ? "Já tomou café? Registra aí." : "almoco".equals(qual) ? "Já almoçou? Registra aí." : "Já jantou? Registra aí.";
            aba = "bichinho";
            id = 2;
        }
        criarCanal(c);
        PendingIntent abrir = PendingIntent.getActivity(c, id,
                new Intent(c, MainActivity.class).setAction(aba).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, CANAL)
                .setSmallIcon(R.drawable.selo)
                .setColor(0xFF6324D6)
                .setContentTitle(titulo)
                .setContentText(texto)
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .build();
        c.getSystemService(NotificationManager.class).notify(id, n);
    }
}
