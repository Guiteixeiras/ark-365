package app.ark365;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;

/** Regras dos lembretes, sem nada do Android, pra poder testar no computador. */
final class Regra {
    private Regra() {}

    /** Horários dos lembretes do bichinho. água: fração da meta que já devia ter sido bebida. */
    static final String[][] PET = {{"cafe", "09:00"}, {"almoco", "12:30"}, {"jantar", "19:30"}, {"agua1", "11:00"}, {"agua2", "15:00"}, {"agua3", "18:00"}};
    static final double[] FRACAO_AGUA = {0, .3, .6, .8};

    /** Próxima vez que o relógio marca hh:mm, contando de agora (sempre no futuro). */
    static ZonedDateTime proximo(ZonedDateTime agora, String hhmm) {
        LocalTime h = hora(hhmm);
        ZoneId z = agora.getZone();
        ZonedDateTime t = agora.toLocalDate().atTime(h).atZone(z);
        if (!t.isAfter(agora)) t = agora.toLocalDate().plusDays(1).atTime(h).atZone(z);
        return t;
    }

    static LocalTime hora(String hhmm) {
        try {
            return LocalTime.parse(hhmm);
        } catch (RuntimeException e) {
            return LocalTime.of(21, 0);
        }
    }

    /** Dos lembretes ligados, qual toca primeiro. Cada item: {nome, hh:mm}. Devolve null se nenhum. */
    static Object[] seguinte(ZonedDateTime agora, List<String[]> ligados) {
        Object[] melhor = null;
        for (String[] s : ligados) {
            ZonedDateTime t = proximo(agora, s[1]);
            if (melhor == null || t.isBefore((ZonedDateTime) melhor[1])) melhor = new Object[]{s[0], t};
        }
        return melhor;
    }

    /** Datas em aaaa-mm-dd. Avisa só dentro do desafio e só se o dia ainda não tem nota. */
    static boolean deveAvisar(String hoje, String inicio, String fim, String diaComNota) {
        if (inicio.isEmpty() || fim.isEmpty()) return false;
        return hoje.compareTo(inicio) >= 0 && hoje.compareTo(fim) <= 0 && !hoje.equals(diaComNota);
    }

    /** Refeição ainda não registrada hoje. As informações valem só pro dia em que foram mandadas. */
    static boolean faltaRefeicao(String hoje, String diaInfo, String feitas, String refeicao) {
        if (!hoje.equals(diaInfo)) return true;
        return !Arrays.asList(feitas.split(",")).contains(refeicao);
    }

    /** Copos bebidos abaixo do que já devia ter sido bebido a essa hora. */
    static boolean faltaAgua(String hoje, String diaInfo, int copos, int meta, double fracao) {
        int bebidos = hoje.equals(diaInfo) ? copos : 0;
        return bebidos < Math.ceil(Math.max(1, meta) * fracao);
    }
}
