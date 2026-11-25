// Peças comuns dos testes: o servidor do placar rodando no computador e um "celular" com o placar.js de verdade.
import fs from 'node:fs';
import path from 'node:path';
import http from 'node:http';
import vm from 'node:vm';
import { DatabaseSync } from 'node:sqlite';
import servidor from '../servidor/src/placar.js';

export const RAIZ = path.join(import.meta.dirname, '..');

// D1 de mentira em cima do SQLite do Node (mesma linguagem, mesmas regras de chave)
export function banco() {
  const db = new DatabaseSync(':memory:');
  const preparo = (sql, args = []) => {
    const st = () => db.prepare(sql);
    return {
      bind: (...a) => preparo(sql, a),
      all: async () => ({ results: st().all(...args).map(x => ({ ...x })) }),
      first: async () => { const x = st().get(...args); return x ? { ...x } : null; },
      run: async () => ({ meta: { changes: Number(st().run(...args).changes) } }),
    };
  };
  return { prepare: sql => preparo(sql), cru: db };
}

export const ambiente = (extra = {}) => ({ BD: banco(), GRUPOS: '3', ...extra });
export const chamar = (env, metodo, caminho, { senha, corpo } = {}) => servidor.fetch(new Request('https://x.test' + caminho, {
  method: metodo, headers: { ...(senha ? { authorization: 'Bearer ' + senha } : {}) }, ...(corpo != null ? { body: typeof corpo === 'string' ? corpo : JSON.stringify(corpo) } : {}),
}), env);

// um celular: carrega app/placar.js com uma porta nativa que fala com o servidor acima
export function celular(env, espia) {
  const nativo = {
    async placar(sitio, metodo, caminho, senha, corpo) {
      if (espia) espia({ sitio, metodo, caminho, senha, corpo });
      const r = await chamar(env, metodo, caminho, { senha, corpo: corpo || null });
      return { status: r.status, corpo: await r.text() };
    },
  };
  const ctx = vm.createContext({ nativo, crypto: globalThis.crypto, TextEncoder, TextDecoder, btoa, atob, Uint8Array, console });
  vm.runInContext(fs.readFileSync(path.join(RAIZ, 'app/placar.js'), 'utf8') + ';globalThis.placar=placar', ctx);
  return ctx.placar;
}

export const dias = (a, b) => Math.round((Date.parse(a) - Date.parse(b)) / 864e5);

// servidor http local (pro teste da rede em Java e pra ver as telas)
export async function abrir(env, porta = 0) {
  const s = http.createServer(async (req, res) => {
    let c = ''; for await (const x of req) c += x;
    const h = {}; if (req.headers.authorization) h.authorization = req.headers.authorization;
    const r = await servidor.fetch(new Request('http://x' + req.url, { method: req.method, headers: h, ...(c ? { body: c } : {}) }), env);
    s.emit('visto', req);
    res.writeHead(r.status, Object.fromEntries(r.headers)); res.end(await r.text());
  });
  await new Promise(ok => s.listen(porta, '127.0.0.1', ok));
  return s;
}
