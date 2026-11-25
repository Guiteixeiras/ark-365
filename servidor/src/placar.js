/* Placar do Ark 365 (Cloudflare Worker + D1).
   O servidor é um armário de pacotes fechados: cada pessoa guarda o seu, já criptografado no celular com um
   código que só o grupo tem. Aqui não chega nome, número, data nem nada do diário, e não há como abrir.

     GET    /v1/g/{grupo}              -> pacotes do grupo
     PUT    /v1/g/{grupo}/m/{membro}   -> guarda o meu   (Authorization: Bearer minha-senha)
     DELETE /v1/g/{grupo}/m/{membro}   -> apaga o meu

   A primeira gravação de um membro define a senha dele (só o resumo SHA-256 fica guardado). */
const MEMBROS = 12, PACOTE = 1200, DIAS = 60;
const ROTA = /^\/v1\/g\/([0-9a-f]{32})(?:\/m\/([0-9a-f]{32}))?$/;
const TABELA = 'CREATE TABLE IF NOT EXISTS linhas (g TEXT NOT NULL, m TEXT NOT NULL, h TEXT NOT NULL, b TEXT NOT NULL, t INTEGER NOT NULL, PRIMARY KEY (g, m))';
const prontos = new WeakSet();

const json = (o, status = 200) => new Response(JSON.stringify(o), { status, headers: { 'content-type': 'application/json', 'cache-control': 'no-store', 'x-content-type-options': 'nosniff' } });
const erro = (c, status) => json({ erro: c }, status);

async function resumo(t) {
  const b = new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(t)));
  return [...b].map(x => x.toString(16).padStart(2, '0')).join('');
}
function iguais(a, b) {
  if (a.length !== b.length) return false;
  let d = 0; for (let i = 0; i < a.length; i++) d |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return d === 0;
}

export default {
  async fetch(req, env) {
    try { return await atender(req, env); }
    catch (e) { return erro('servidor', 500); } // sem detalhes pra fora
  },
};

async function atender(req, env) {
  const r = ROTA.exec(new URL(req.url).pathname);
  if (!r) return erro('rota', 404);
  const [, g, m] = r, db = env.BD, agora = Date.now();
  if (!prontos.has(db)) { await db.prepare(TABELA).run(); prontos.add(db); }

  if (req.method === 'GET' && !m) {
    const l = await db.prepare('SELECT m, b, t FROM linhas WHERE g = ? AND t > ? ORDER BY m LIMIT ?').bind(g, agora - DIAS * 864e5, MEMBROS).all();
    return json({ agora, membros: l.results });
  }
  if (!m || (req.method !== 'PUT' && req.method !== 'DELETE')) return erro('metodo', 405);

  const senha = /^Bearer ([A-Za-z0-9_-]{32,100})$/.exec(req.headers.get('authorization') || '');
  if (!senha) return erro('senha', 401);
  const h = await resumo(senha[1]), tem = await db.prepare('SELECT h FROM linhas WHERE g = ? AND m = ?').bind(g, m).first();
  if (tem && !iguais(tem.h, h)) return erro('senha', 403);

  if (req.method === 'DELETE') {
    await db.prepare('DELETE FROM linhas WHERE g = ? AND m = ?').bind(g, m).run();
    return json({ ok: true });
  }

  const texto = await req.text();
  if (texto.length > PACOTE + 50) return erro('tamanho', 413);
  let b; try { b = JSON.parse(texto).b; } catch (e) { return erro('corpo', 400); }
  if (typeof b !== 'string' || b.length < 40 || b.length > PACOTE || !/^[A-Za-z0-9+/]+=*$/.test(b)) return erro('corpo', 400);
  if (!tem) {
    await db.prepare('DELETE FROM linhas WHERE t < ?').bind(agora - DIAS * 864e5).run(); // quem sumiu há 60 dias sai sozinho
    const n = await db.prepare('SELECT COUNT(*) AS n FROM linhas WHERE g = ?').bind(g).first();
    if (n.n >= MEMBROS) return erro('cheio', 409);
    if (n.n === 0) {
      const k = await db.prepare('SELECT COUNT(DISTINCT g) AS n FROM linhas').first();
      if (k.n >= (Number(env.GRUPOS) || 3)) return erro('grupos', 409);
    }
  }
  // o "WHERE h" protege se duas gravações chegarem juntas com senhas diferentes
  const w = await db.prepare('INSERT INTO linhas (g, m, h, b, t) VALUES (?1, ?2, ?3, ?4, ?5) ON CONFLICT (g, m) DO UPDATE SET b = ?4, t = ?5 WHERE h = ?3').bind(g, m, h, b, agora).run();
  return w.meta && w.meta.changes === 0 ? erro('senha', 403) : json({ ok: true, agora });
}
