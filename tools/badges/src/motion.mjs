// Движение значков. Чистые функции без DOM: ими пользуются и живой показ, и лист кадров (через node).
// Состояние s: yaw, pitch — поворот предмета; tx, ty — наклон света; zoom; lock; glint [азимут°, сила]; alpha; layers {имя: {rot, dx, dy, lift, fill, wave, glow}}
const R = Math.PI / 180;
export const CAM = 5.2;
export const REVEAL = 1.55;            // секунды: появление, оборот, своё движение, блик по кромке

export const clamp = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x));
export const span = (t, a, b) => clamp((t - a) / (b - a));
export const ease = x => x < .5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2;
export const out3 = x => 1 - Math.pow(1 - x, 3);
// Пружина из 1 в 0: z — затухание, w — частота, v — начальная скорость. В Compose это spring(dampingRatio = z, stiffness = w*w).
export function spring(t, z, w, v = 0) {
  if (t <= 0) return 1;
  const d = w * Math.sqrt(1 - z * z);
  return Math.exp(-z * w * t) * (Math.cos(d * t) + (z * w + v) / d * Math.sin(d * t));
}

// Собственное движение по сюжету; u — секунды от его начала.
export const OWN = {
  w1:     { at: .78, f: u => ({ base: { rot: 8.5 * Math.exp(-3.0 * u) * Math.sin(u * 9.2) } }) },                                   // гиря качнулась на хвате
  w100:   { at: .42, f: u => ({ base: { rot: 108 * spring(u, .74, 8.2) } }) },                                                      // блин докрутился до цифры
  s12:    { at: .74, f: u => { const k = spring(u, .62, 13); return { link: { rot: -78 * k, dx: .030 * k, dy: .075 * k, lift: .05 * Math.max(k, 0) } }; } },   // последнее звено защёлкнулось
  bench:  { at: .72, f: u => { const d = ease(span(u, 0, .30)) - ease(span(u, .36, .72)); return { bar: { dy: -.150 * d } }; } },   // одно повторение
  t100:   { at: .62, f: u => ({ tail: { rot: 24 * Math.exp(-2.9 * u) * Math.sin(u * 9.6 + .15) }, base: { rot: 1.6 * Math.exp(-3 * u) * Math.sin(u * 9.6 - .9) } }) },   // кит махнул хвостом
  cardio: { at: .58, f: u => { const p = ease(span(u, .06, .92)), k = Math.sin(Math.PI * span(u, 0, .18)); return { hand: { rot: 360 * (1 - p) }, crown: { dy: -.030 * k } }; } },   // кнопка нажата, стрелка прошла круг
  wt7:    { at: .30, f: u => { const p = out3(span(u, 0, 1.0)); return { base: { fill: u >= 1.12 ? 2 : -1.02 + 2.25 * p, wave: .075 * Math.pow(1 - span(u, .1, 1.1), 1.2) * Math.sin(u * 11) } }; } },   // вода поднялась и качнулась
  ram:    { at: .72, f: u => ({ lamp: { rot: 9 * Math.exp(-2.9 * u) * Math.sin(u * 8.4), glow: .42 * ease(span(u, .10, .72)) + .10 * Math.sin(Math.PI * span(u, .5, .84)) } }) },   // фонарь качнулся и затеплился
};

// Получение: t от 0 до REVEAL.
export function reveal(id, t) {
  const s = rest(id);
  const k = spring(t, .74, 6.6, -1.2);
  s.yaw = -450 * k;                                   // оборот с четвертью, мягкая остановка
  s.pitch = -10 * spring(t, .9, 5);
  s.zoom = 1 - .42 * spring(t, .8, 11);
  s.alpha = span(t, 0, .10);
  const g = span(t, .98, REVEAL);                     // после остановки свет один раз обходит кромку
  s.glint = [138 - 380 * ease(g) * .98, g > 0 && g < 1 ? 11 * Math.pow(Math.sin(Math.PI * g), .55) : 0];
  const o = OWN[id];
  if (o) s.layers = merge(s.layers, o.f(Math.max(0, t - o.at)), t < o.at ? o.f(0) : null);
  return s;
}
function merge(a, b, first) { const r = { ...a }, q = first || b; for (const n in q) r[n] = { ...(r[n] || {}), ...q[n] }; return r; }

// Покой: на экране достижений двигается только свет.
export function rest(id) { return { yaw: 0, pitch: 0, tx: -3, ty: -3, zoom: 1, lock: 0, glint: [138, 0], alpha: 1, layers: {} }; }

// Наклон телефона (градусы, до ±20) в наклон света и лёгкий поворот самого предмета.
export function tilt(s, ax, ay, follow = .22) { return { ...s, tx: -3 + ax, ty: -3 + ay, yaw: s.yaw + ax * follow, pitch: s.pitch + ay * follow }; }

// Юниформы слоя. l — запись слоя из badges.json, px — ширина холста в пикселях, n — размер карты.
export function uniforms(l, s, px, n) {
  const m = s.layers[l.name] || {}, a = s.glint[0] * R, e = 34 * R;
  const back = Math.cos(s.yaw * R) * Math.cos(s.pitch * R) < 0;
  const sh = l.shade, z = l.z + (m.lift || 0), glow = 'glow' in m ? m.glow : l.glow;
  return {
    uView: [s.zoom, CAM, 1000 / (px * s.zoom), 1000 / n],
    uPose: [s.yaw * R, s.pitch * R, s.tx * R, s.ty * R],
    uMove: [((m.rot || 0) + l.rot) * R, m.dx || 0, m.dy || 0, z],
    uBody: [l.pivot[0], l.pivot[1], l.T, l.dome],
    uMetal: l.metal,
    uGroove: [l.burst[0], l.burst[1], l.groove, l.reed],
    uFx: [s.lock, glow * (1 - s.lock), 'fill' in m ? m.fill : 2, m.wave || 0],
    uGlint: [Math.cos(a) * Math.cos(e), Math.sin(a) * Math.cos(e), Math.sin(e), s.glint[1]],
    uShade: back ? [-sh[0], sh[1], sh[2], sh[3]] : sh,
  };
}
// Порядок слоёв: спереди от дальнего к ближнему, с оборота наоборот.
export function order(b, s) { const back = Math.cos(s.yaw * R) * Math.cos(s.pitch * R) < 0; return back ? [...b.layers].reverse() : b.layers; }
