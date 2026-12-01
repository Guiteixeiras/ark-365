package app.ark365;

import java.io.IOException;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Testa no computador as classes que não dependem do Android. Chamado por testes/java.test.mjs. */
public final class Testes {
    private static int n;

    private static void eq(Object a, Object b) {
        if (!a.equals(b)) throw new AssertionError(a + " != " + b);
        n++;
    }

    private static void recusa(String sitio, String metodo, String caminho, String senha, String corpo) {
        try {
            Rede.pedir(sitio, metodo, caminho, senha, corpo);
        } catch (IOException e) {
            n++;
            return;
        }
        throw new AssertionError("devia recusar: " + sitio + " " + metodo + " " + caminho);
    }

    public static void main(String[] a) throws IOException {
        lembrete();
        rede(a[0], a[1]);
        System.out.println(n + " verificações");
    }

    private static void lembrete() {
        ZoneId z = ZoneId.of("America/Sao_Paulo");
        eq(Regra.proximo(ZonedDateTime.of(2026, 11, 24, 20, 59, 59, 0, z), "21:00").toLocalDate().toString(), "2026-11-24");
        eq(Regra.proximo(ZonedDateTime.of(2026, 11, 24, 21, 0, 0, 0, z), "21:00").toLocalDate().toString(), "2026-11-25");
        eq(Regra.proximo(ZonedDateTime.of(2026, 12, 31, 23, 0, 0, 0, z), "21:00").toLocalDate().toString(), "2027-01-01");
        eq(Regra.proximo(ZonedDateTime.of(2026, 11, 24, 10, 0, 0, 0, z), "lixo").toLocalTime().toString(), "21:00");
        eq(Regra.deveAvisar("2026-11-24", "2026-11-18", "2027-11-17", ""), true);
        eq(Regra.deveAvisar("2026-11-24", "2026-11-18", "2027-11-17", "2026-11-24"), false);
        eq(Regra.deveAvisar("2026-11-17", "2026-11-18", "2027-11-17", ""), false);
        eq(Regra.deveAvisar("2027-11-18", "2026-11-18", "2027-11-17", ""), false);
        eq(Regra.deveAvisar("2026-11-24", "", "", ""), false);
        // lembretes do bichinho
        java.util.List<String[]> l = java.util.Arrays.asList(new String[]{"dia", "21:00"}, Regra.PET[0], Regra.PET[1], Regra.PET[2], Regra.PET[3]);
        eq(Regra.seguinte(ZonedDateTime.of(2026, 12, 1, 8, 0, 0, 0, z), l)[0], "cafe");
        eq(Regra.seguinte(ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, z), l)[0], "agua1");
        eq(Regra.seguinte(ZonedDateTime.of(2026, 12, 1, 20, 0, 0, 0, z), l)[0], "dia");
        eq(((ZonedDateTime) Regra.seguinte(ZonedDateTime.of(2026, 12, 1, 22, 0, 0, 0, z), l)[1]).toLocalDate().toString(), "2026-12-02");
        eq(Regra.seguinte(ZonedDateTime.of(2026, 12, 1, 8, 0, 0, 0, z), new java.util.ArrayList<>()) == null, true);
        eq(Regra.faltaRefeicao("2026-12-01", "2026-12-01", "cafe,almoco", "almoco"), false);
        eq(Regra.faltaRefeicao("2026-12-01", "2026-12-01", "cafe", "almoco"), true);
        eq(Regra.faltaRefeicao("2026-12-01", "2026-11-30", "cafe,almoco", "almoco"), true);
        eq(Regra.faltaRefeicao("2026-12-01", "2026-12-01", "", "cafe"), true);
        eq(Regra.faltaAgua("2026-12-01", "2026-12-01", 3, 8, .3), false);
        eq(Regra.faltaAgua("2026-12-01", "2026-12-01", 4, 8, .6), true);
        eq(Regra.faltaAgua("2026-12-01", "2026-11-30", 8, 8, .3), true);
    }

    private static void rede(String sitio, String sitioQueRedireciona) throws IOException {
        String g = "a".repeat(32), m = "b".repeat(32), gm = "/v1/g/" + g + "/m/" + m, s = "S".repeat(43), b = "{\"b\":\"" + "A".repeat(440) + "\"}";
        for (String x : new String[]{"localhost", "127.0.0.1", "x", "user@x.dev", "x.dev/abc", "x.dev:8443", "X.dev", "x..dev", "http://x.dev", " x.dev", "x.dev\n", "", null}) eq(Rede.sitioOk(x), false);
        eq(Rede.sitioOk("ark365-placar.nome.workers.dev"), true);
        Rede.teste = true;
        recusa("x", "GET", "/v1/g/" + g, "", "");
        recusa(sitio, "POST", gm, s, b);
        recusa(sitio, "GET", "/v1/g/" + g + "/../../x", "", "");
        recusa(sitio, "GET", "/v1/g/" + g + "?x=1", "", "");
        recusa(sitio, "GET", gm, "", "");
        recusa(sitio, "PUT", "/v1/g/" + g, s, b);
        recusa(sitio, "PUT", gm, "curta", b);
        recusa(sitio, "PUT", gm, s + "\r\nX: y", b);
        recusa(sitio, "PUT", gm, s, "x".repeat(Rede.MAX_ENVIO + 1));
        eq(Rede.pedir(sitio, "PUT", gm, s, b).status, 200);
        Rede.Resposta r = Rede.pedir(sitio, "GET", "/v1/g/" + g, "", "");
        eq(r.status, 200);
        eq(r.corpo.contains("\"m\":\"" + m), true);
        eq(Rede.pedir(sitio, "PUT", gm, "T".repeat(43), b).status, 403);
        eq(Rede.pedir(sitio, "DELETE", gm, s, "").status, 200);
        eq(Rede.pedir(sitioQueRedireciona, "GET", "/v1/g/" + g, "", "").status, 302); // não segue pra outro lugar
        recusa("127.0.0.1:1", "GET", "/v1/g/" + g, "", "");
        // produto: só números, e o endereço é sempre o da base
        Rede.sitioProdutos = sitio;
        for (String x : new String[]{"123", "7891000100103/../x", "789100010010a", "7891000100103?x=1", "", null}) try {
            Rede.produto(x);
            throw new AssertionError("devia recusar " + x);
        } catch (IOException e) {
            n++;
        }
        eq(Rede.produto("7891000100103").status, 404);
    }
}
