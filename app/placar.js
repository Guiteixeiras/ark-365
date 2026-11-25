/* Placar do grupo: regras e criptografia (as telas ficam em app.js).
   Do celular só sai um pacote com: apelido, dia do desafio, sequência, dias registrados, treinos da semana e o
   último dia com registro. Ele sai fechado (AES-256-GCM) com uma chave tirada do convite, que o servidor não tem. */
const placar = (() => {
  'use strict';
  const enc = new TextEncoder(), dec = new TextDecoder();
  const b64 = u => { let s = ''; for (const x of u) s += String.fromCharCode(x); return btoa(s); };
  const de64 = t => Uint8Array.from(atob(t), c => c.charCodeAt(0));
  const url64 = u => b64(u).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  const deUrl64 = t => de64(t.replace(/-/g, '+').replace(/_/g, '/') + '==='.slice((t.length + 3) % 4));
  const hex = u => [...u].map(x => x.toString(16).padStart(2, '0')).join('');
  const sorte = n => crypto.getRandomValues(new Uint8Array(n));
  const okSitio = s => /^([a-z0-9][a-z0-9-]{0,62}\.)+[a-z][a-z0-9-]{1,62}$/.test(s) && s.length <= 200;
  const TAM = 300; // todo pacote sai do mesmo tamanho, pra nem o tamanho contar nada

  async function derivar(segredo) {
    const k = await crypto.subtle.importKey('raw', segredo, 'HKDF', false, ['deriveBits', 'deriveKey']);
    const p = info => ({ name: 'HKDF', hash: 'SHA-256', salt: enc.encode('ark365'), info: enc.encode(info) });
    return {
      gid: hex(new Uint8Array(await crypto.subtle.deriveBits(p('grupo'), k, 128))),
      chave: await crypto.subtle.deriveKey(p('chave'), k, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']),
    };
  }
  let cache = null;
  const chaves = async g => { if (!cache || cache.s !== g.s) cache = { s: g.s, ...(await derivar(deUrl64(g.s))) }; return cache; };

  const aad = (gid, mid) => enc.encode(gid + '|' + mid);
  async function fechar(g, dados) {
    const { gid, chave } = await chaves(g), iv = sorte(12), t = enc.encode(JSON.stringify(dados));
    if (t.length > TAM) throw new Error('grande');
    const cheio = new Uint8Array(TAM).fill(32); cheio.set(t);
    const c = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv, additionalData: aad(gid, g.m) }, chave, cheio));
    const tudo = new Uint8Array(12 + c.length); tudo.set(iv); tudo.set(c, 12);
    return b64(tudo);
  }
  const int = (v, max) => { const n = Math.round(Number(v)); return n >= 0 && n <= max ? n : 0; };
  const limparNome = n => String(n || '').replace(/[\u0000-\u001f\u007f​-‏‪-‮⁠-⁩]/g, '').replace(/\s+/g, ' ').trim().split(/(?:)/u).slice(0, 20).join('');
  // o que vem dos outros nunca é usado cru
  const limpar = d => !d || typeof d !== 'object' ? null : {
    n: limparNome(d.n) || 'Sem nome', dia: int(d.dia, 365), seq: int(d.seq, 365), reg: int(d.reg, 365), u: /^\d{4}-\d{2}-\d{2}$/.test(d.u) ? d.u : '', tr: d.tr == null ? null : int(d.tr, 30),
  };
  async function abrir(g, mid, b) {
    const { gid, chave } = await chaves(g), u = de64(b);
    const c = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: u.slice(0, 12), additionalData: aad(gid, mid) }, chave, u.slice(12));
    return limpar(JSON.parse(dec.decode(c)));
  }

  /* convite: ark1.<segredo>.<endereço do servidor> */
  const convite = g => 'ark1.' + g.s + '.' + g.b;
  function lerConvite(t) {
    const m = /ark1\.([A-Za-z0-9_-]{27})\.([a-z0-9.-]+)/.exec(String(t || '').trim());
    return m && okSitio(m[2].replace(/\.+$/, '')) ? { s: m[1], b: m[2].replace(/\.+$/, '') } : null;
  }
  const sitioDe = t => { const s = String(t || '').trim().toLowerCase().replace(/^https:\/\//, '').replace(/\/.*$/, ''); return okSitio(s) ? s : null; };
  const novo = (b, s) => ({ b, s: s || url64(sorte(20)), m: hex(sorte(16)), k: url64(sorte(32)) });

  /* conversa com o servidor, sempre pela porta nativa */
  async function pedir(g, metodo, meu, corpo) {
    const { gid } = await chaves(g);
    const r = await nativo.placar(g.b, metodo, '/v1/g/' + gid + (meu ? '/m/' + g.m : ''), meu ? g.k : '', corpo ? JSON.stringify(corpo) : '');
    if (r.status >= 200 && r.status < 300) try { return JSON.parse(r.corpo); } catch (e) { throw { code: 'servidor' }; }
    let c = ''; try { c = JSON.parse(r.corpo).erro; } catch (e) {}
    throw { code: r.status === 0 ? 'offline' : c || 'servidor' };
  }
  const enviar = async (g, dados) => pedir(g, 'PUT', true, { b: await fechar(g, dados) });
  const sair = g => pedir(g, 'DELETE', true);
  async function ver(g) {
    const r = await pedir(g, 'GET', false), out = [];
    for (const x of Array.isArray(r.membros) ? r.membros.slice(0, 20) : []) {
      if (!x || !/^[0-9a-f]{32}$/.test(x.m) || typeof x.b !== 'string') continue;
      try { const d = await abrir(g, x.m, x.b); if (d) out.push({ ...d, m: x.m, eu: x.m === g.m, ha: Math.max(0, Number(r.agora) - Number(x.t)) || 0 }); } catch (e) {} // não abriu: não é do grupo
    }
    return out;
  }
  /* quem não registra nem hoje nem ontem perdeu a sequência, mesmo que o app dele ainda não saiba */
  function ordenar(l, dias, hoje) {
    return l.map(x => { const d = x.u ? dias(hoje, x.u) : 999; return { ...x, hoje: d <= 0, viva: d <= 1 ? x.seq : 0 }; })
      .sort((a, b) => b.viva - a.viva || b.reg - a.reg || (a.n < b.n ? -1 : 1));
  }
  return { convite, lerConvite, sitioDe, novo, enviar, sair, ver, ordenar, limparNome };
})();
