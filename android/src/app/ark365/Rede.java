package app.ark365;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * A única porta de saída do app, e ela é estreita: só https, só o caminho do placar, só pacotes pequenos.
 * As telas (WebView) continuam sem acesso à rede. Sem nada do Android aqui, pra poder testar no computador.
 */
final class Rede {
    static final int MAX_ENVIO = 1400, MAX_RESPOSTA = 64 * 1024;
    private static final Pattern SITIO = Pattern.compile("(?:[a-z0-9][a-z0-9-]{0,62}\\.)+[a-z][a-z0-9-]{1,62}");
    private static final Pattern CAMINHO = Pattern.compile("/v1/g/[0-9a-f]{32}(/m/[0-9a-f]{32})?");
    private static final Pattern SENHA = Pattern.compile("[A-Za-z0-9_-]{32,100}");
    private static final Pattern CODIGO = Pattern.compile("[0-9]{8,14}");
    static String sitioProdutos = "world.openfoodfacts.org"; // base aberta de produtos (ODbL)
    static boolean teste; // só os testes ligam: deixa usar http://127.0.0.1

    static final class Resposta {
        final int status;
        final String corpo;

        Resposta(int status, String corpo) {
            this.status = status;
            this.corpo = corpo;
        }
    }

    private Rede() {}

    static boolean sitioOk(String s) {
        return s != null && (s.length() <= 200 && SITIO.matcher(s).matches() || teste && s.startsWith("127.0.0.1:"));
    }

    static Resposta pedir(String sitio, String metodo, String caminho, String senha, String corpo) throws IOException {
        if (!sitioOk(sitio)) throw new IOException("endereço");
        if (!CAMINHO.matcher(caminho).matches()) throw new IOException("caminho");
        boolean put = "PUT".equals(metodo), del = "DELETE".equals(metodo), get = "GET".equals(metodo);
        if (!put && !del && !get) throw new IOException("método");
        if (caminho.contains("/m/") == get) throw new IOException("caminho");
        if (!get && !SENHA.matcher(senha).matches()) throw new IOException("senha");
        byte[] dados = put ? corpo.getBytes(StandardCharsets.UTF_8) : new byte[0];
        if (dados.length > MAX_ENVIO) throw new IOException("tamanho");
        return conectar((teste ? "http://" : "https://") + sitio + caminho, metodo, senha, dados);
    }

    /** Dados de um produto pelo código de barras. Só sai o número do código: o endereço é montado aqui. */
    static Resposta produto(String codigo) throws IOException {
        if (codigo == null || !CODIGO.matcher(codigo).matches()) throw new IOException("código");
        String url = (teste ? "http://" : "https://") + sitioProdutos + "/api/v2/product/" + codigo
                + ".json?fields=product_name,product_name_pt,brands,nutriments,serving_size,serving_quantity";
        return conectar(url, "GET", "", new byte[0]);
    }

    private static Resposta conectar(String url, String metodo, String senha, byte[] dados) throws IOException {
        boolean put = "PUT".equals(metodo), get = "GET".equals(metodo);
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod(metodo);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            c.setRequestProperty("User-Agent", "ark365"); // o padrão do Android entregaria o modelo do celular
            c.setRequestProperty("Accept", "application/json");
            if (!get) c.setRequestProperty("Authorization", "Bearer " + senha);
            if (put) {
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(dados.length);
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream o = c.getOutputStream()) {
                    o.write(dados);
                }
            }
            int st = c.getResponseCode();
            try (InputStream in = st >= 400 ? c.getErrorStream() : c.getInputStream()) {
                return new Resposta(st, in == null ? "" : ler(in));
            }
        } finally {
            c.disconnect();
        }
    }

    private static String ler(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int n; (n = in.read(b)) > 0; ) {
            o.write(b, 0, n);
            if (o.size() > MAX_RESPOSTA) throw new IOException("resposta grande demais");
        }
        return new String(o.toByteArray(), StandardCharsets.UTF_8);
    }
}
