const { WebSocketServer } = require('ws');
const SENHA = process.env.SENHA || 'troque';
const wss = new WebSocketServer({ port: process.env.PORT || 8080, maxPayload: 100000 });
const users = new Map(); // "sala|nick" -> socket

const manda = (s, ...p) => s && s.readyState === 1 && s.send(p.join('|'));

function soltar(s, aviso) {
  const p = s.par;
  if (!p) return;
  s.par = p.par = null;
  s.ativa = p.ativa = false;
  manda(p, aviso, s.nick);
}

wss.on('connection', s => {
  s.vivo = true;
  s.on('pong', () => (s.vivo = true));
  s.on('error', () => {});
  s.on('message', raw => {
    const [tipo, a, b, c] = raw.toString().split('|');
    if (!s.chave) {
      const chave = `${b}|${(c || '').toLowerCase()}`;
      if (tipo !== 'entrar' || a !== SENHA || !c || users.has(chave)) return s.close();
      Object.assign(s, { chave, sala: b, nick: c });
      users.set(chave, s);
      return;
    }
    if (tipo === 'ligar') {
      const alvo = users.get(`${s.sala}|${(a || '').toLowerCase()}`);
      if (!alvo) return manda(s, 'erro', 'Sem o mod ou offline');
      if (alvo === s || alvo.par || s.par) return manda(s, 'erro', 'Ocupado');
      s.par = alvo; alvo.par = s; s.chamador = true; alvo.chamador = false;
      manda(alvo, 'ligando', s.nick);
    } else if (tipo === 'aceitar' && s.par && !s.chamador) {
      s.ativa = s.par.ativa = true;
      manda(s.par, 'aceito', s.nick);
    } else if (tipo === 'recusar') soltar(s, 'recusado');
    else if (tipo === 'desligar') soltar(s, 'desligado');
    else if (tipo === 'quadro' && s.ativa && s.par.bufferedAmount < 200000) manda(s.par, 'quadro', s.nick, b);
  });
  s.on('close', () => {
    soltar(s, 'desligado');
    if (s.chave) users.delete(s.chave);
  });
});

setInterval(() => wss.clients.forEach(s => {
  if (!s.vivo) return s.terminate();
  s.vivo = false;
  s.ping();
}), 30000);
