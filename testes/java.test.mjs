// Compila Regra.java e Rede.java e roda contra o servidor do placar no próprio computador. Precisa do JDK.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import http from 'node:http';
import { promisify } from 'node:util';
import { execFile } from 'node:child_process';
import { RAIZ, ambiente, abrir } from './apoio.mjs';

const roda = promisify(execFile);
const cfg = path.join(RAIZ, 'ferramentas/local.json');
const java = (fs.existsSync(cfg) && JSON.parse(fs.readFileSync(cfg, 'utf8')).java) || process.env.JAVA_HOME;

test('lembrete e porta de rede em Java', { skip: !java && 'sem JDK' }, async () => {
  const out = fs.mkdtempSync(path.join(os.tmpdir(), 'ark-')), bin = n => path.join(java, 'bin', n), src = path.join(RAIZ, 'android/src/app/ark365');
  const s = await abrir(ambiente()), vistos = [];
  s.on('visto', r => vistos.push(r.headers));
  const desvio = http.createServer((q, r) => { r.writeHead(302, { location: 'http://127.0.0.1:' + s.address().port + '/fuga' }); r.end(); });
  await new Promise(ok => desvio.listen(0, '127.0.0.1', ok));
  try {
    await roda(bin('javac'), ['-encoding', 'UTF-8', '-d', out, path.join(src, 'Regra.java'), path.join(src, 'Rede.java'), path.join(RAIZ, 'testes/java/app/ark365/Testes.java')]);
    const r = await roda(bin('java'), ['-cp', out, 'app.ark365.Testes', '127.0.0.1:' + s.address().port, '127.0.0.1:' + desvio.address().port]);
    assert.match(r.stdout, /verificações|verifica/);
    assert.ok(vistos.length >= 4);
    for (const h of vistos) { assert.equal(h['user-agent'], 'ark365'); assert.equal(h.cookie, undefined); assert.equal(h['accept-language'], undefined); }
  } finally { s.close(); desvio.close(); fs.rmSync(out, { recursive: true, force: true }); }
});
