// 1. Las líneas del cartel se ajustan para llenar el ancho.
const lineas = document.querySelectorAll('.estelares strong');
function ajustar() {
  lineas.forEach(l => {
    const ancho = l.parentElement.clientWidth;
    l.style.fontSize = '100px';
    const px = 100 * ancho / l.offsetWidth;
    l.style.fontSize = Math.min(px, innerWidth * .19, 210) + 'px';
  });
}
(document.fonts ? document.fonts.ready : Promise.resolve()).then(ajustar);
addEventListener('resize', ajustar);

// 2. Los pliegues del logo, movidos por el sonido.
const capas = document.querySelectorAll('#ondas path');
const quieto = matchMedia('(prefers-reduced-motion: reduce)').matches;
function pintar(n, t) {
  const base = [70, 165, 285], amp = [70, 60, 45], N = 12;
  capas.forEach((p, i) => {
    const pts = [];
    for (let k = 0; k <= N; k++) {
      const u = k / N;
      const loma = Math.sin(u * Math.PI * 1.55 + .35 + i * .22) * amp[i];
      const baile = n[i] * 95 * Math.sin(u * Math.PI * (2 + i) + t * (1.6 - i * .3));
      pts.push([u * 1440, base[i] + 45 - loma - baile]);
    }
    let d = `M0 ${pts[0][1].toFixed(1)}`;
    const q = k => pts[Math.max(0, Math.min(N, k))];
    for (let k = 0; k < N; k++) {
      const a = q(k - 1), b = q(k), c = q(k + 1), e = q(k + 2);
      d += `C${(b[0] + (c[0] - a[0]) / 6).toFixed(1)} ${(b[1] + (c[1] - a[1]) / 6).toFixed(1)} ${(c[0] - (e[0] - b[0]) / 6).toFixed(1)} ${(c[1] - (e[1] - b[1]) / 6).toFixed(1)} ${c[0]} ${c[1].toFixed(1)}`;
    }
    p.setAttribute('d', d + (i < 2 ? 'V440H0Z' : 'H1450V461H-10Z'));
  });
}
pintar([0, 0, 0], 0);

// 3. Un ritmo propio, hecho aquí mismo, para probar los efectos.
let ctx, fuente, nodos, analizador, cuadro, suena = false;
const fx = { ocho: false, sala: false, bajo: false };
const BPM = 94, PASO = 60 / BPM / 4, LARGO = PASO * 64;

async function componer() {
  const sr = 44100, o = new OfflineAudioContext(2, Math.round(LARGO * sr), sr);
  const nota = (t, f, dur, tipo, vol, corte) => {
    const s = o.createOscillator(), g = o.createGain(), q = o.createBiquadFilter();
    s.type = tipo; s.frequency.value = f; q.frequency.value = corte;
    g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(vol, t + .008); g.gain.exponentialRampToValueAtTime(.0008, t + dur);
    s.connect(q).connect(g).connect(o.destination); s.start(t); s.stop(t + dur);
  };
  const ruido = o.createBuffer(1, sr * .25, sr), r = ruido.getChannelData(0);
  for (let i = 0; i < r.length; i++) r[i] = Math.random() * 2 - 1;
  const golpe = (t, tipo, f, dur, vol) => {
    const s = o.createBufferSource(), q = o.createBiquadFilter(), g = o.createGain();
    s.buffer = ruido; q.type = tipo; q.frequency.value = f;
    g.gain.setValueAtTime(vol, t); g.gain.exponentialRampToValueAtTime(.0008, t + dur);
    s.connect(q).connect(g).connect(o.destination); s.start(t); s.stop(t + dur);
  };
  const acordes = [[220, 261.63, 329.63], [174.61, 220, 261.63], [261.63, 329.63, 392], [196, 246.94, 293.66]];
  const melodia = [0, 2, 1, 2, 0, 1, 2, 1];
  for (let p = 0; p < 64; p++) {
    const t = p * PASO, c = p % 16, a = acordes[p >> 4];
    if (c % 4 === 0) {
      const s = o.createOscillator(), g = o.createGain();
      s.frequency.setValueAtTime(140, t); s.frequency.exponentialRampToValueAtTime(46, t + .12);
      g.gain.setValueAtTime(.75, t); g.gain.exponentialRampToValueAtTime(.001, t + .3);
      s.connect(g).connect(o.destination); s.start(t); s.stop(t + .3);
    }
    if ([3, 6, 11, 14].includes(c)) golpe(t, 'bandpass', 1900, .14, .5);
    if (c % 2 === 0) golpe(t, 'highpass', 8000, .04, .1);
    if ([0, 3, 6, 8, 11, 14].includes(c)) nota(t, a[0] / 4, PASO * 2.4, 'triangle', .42, 420);
    if (c % 2 === 0) nota(t, a[melodia[c / 2]] * 2, PASO * 3, 'sawtooth', .085, 2300);
    if (c === 0) a.forEach(f => nota(t, f, PASO * 15, 'triangle', .07, 1200));
  }
  return o.startRendering();
}
async function preparar() {
  ctx = new (window.AudioContext || window.webkitAudioContext)();
  const buf = await componer();
  const bajo = ctx.createBiquadFilter(); bajo.type = 'lowshelf'; bajo.frequency.value = 130; bajo.gain.value = 0;
  const seco = ctx.createGain(), mojado = ctx.createGain(), sala = ctx.createConvolver(), pan = ctx.createStereoPanner();
  const giro = ctx.createOscillator(), fondo = ctx.createGain(), freno = ctx.createDynamicsCompressor(), sal = ctx.createGain();
  const ir = ctx.createBuffer(2, ctx.sampleRate * 2.4, ctx.sampleRate);
  for (let c = 0; c < 2; c++) { const d = ir.getChannelData(c); for (let i = 0; i < d.length; i++) d[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / d.length, 3); }
  sala.buffer = ir; mojado.gain.value = 0; giro.frequency.value = .16; fondo.gain.value = 0; sal.gain.value = .7;
  analizador = ctx.createAnalyser(); analizador.fftSize = 512; analizador.smoothingTimeConstant = .82;
  bajo.connect(seco).connect(pan); bajo.connect(sala).connect(mojado).connect(pan);
  giro.connect(fondo).connect(pan.pan); giro.start();
  pan.connect(freno).connect(sal).connect(analizador).connect(ctx.destination);
  nodos = { buf, bajo, mojado, fondo };
}
function aplicar() {
  if (!nodos) return;
  const t = ctx.currentTime;
  nodos.bajo.gain.setTargetAtTime(fx.bajo ? 11 : 0, t, .08);
  nodos.mojado.gain.setTargetAtTime(fx.sala ? .55 : 0, t, .12);
  nodos.fondo.gain.setTargetAtTime(fx.ocho ? .95 : 0, t, .25);
}
function bucle(ms) {
  const d = new Uint8Array(analizador.frequencyBinCount); analizador.getByteFrequencyData(d);
  const media = (a, b) => { let s = 0; for (let i = a; i < b; i++) s += d[i]; return s / (b - a) / 255; };
  pintar([media(24, 90) * 1.5, media(5, 24), media(0, 4) * .55], ms / 1000);
  cuadro = requestAnimationFrame(bucle);
}
const play = document.getElementById('play'), texto = play.querySelector('span');
play.addEventListener('click', async () => {
  if (suena) {
    fuente.stop(); suena = false; cancelAnimationFrame(cuadro); pintar([0, 0, 0], 0);
  } else {
    play.disabled = true;
    try {
      if (!ctx) await preparar();
      await ctx.resume();
      fuente = ctx.createBufferSource(); fuente.buffer = nodos.buf; fuente.loop = true;
      fuente.connect(nodos.bajo); fuente.start(); aplicar(); suena = true;
      if (!quieto) cuadro = requestAnimationFrame(bucle);
    } catch (e) { texto.textContent = 'Tu navegador no pudo reproducir'; play.disabled = false; return; }
    play.disabled = false;
  }
  play.setAttribute('aria-pressed', suena); texto.textContent = suena ? 'Pausar' : 'Reproducir';
});
document.querySelectorAll('[data-fx]').forEach(b => b.addEventListener('click', () => {
  const k = b.dataset.fx; fx[k] = !fx[k]; b.setAttribute('aria-pressed', fx[k]); aplicar();
}));
