// FORMA: эмалевый значок. Общий текст для GLSL ES 1.00 и AGSL.
// Нет препроцессора и производных; циклы с постоянным пределом. Ветки только отсекают лишний счёт: картинка без них та же.
// Обёртка даёт texA, texB, texC (uv 0..1, y вниз) и зовёт badge(координата пикселя, y вниз).
//   A  rgb: цвет эмали (sRGB), затёкший под металл
//   B  r,g: нормаль x,y (сжата unpack, k=0.3); b: затенение
//   C  r: расстояние до края металла, + внутри (k=8 единиц); g: до края силуэта, + внутри (k=24); b: 0 глухая эмаль, 0.25..1 прозрачная, высота гравировки
// Единица = 1/1000 карты. Оси предмета: x вправо, y вверх, z к зрителю, половина карты = 1.

uniform vec2 uRes;     // холст, px
uniform vec4 uView;    // масштаб предмета; дальность камеры; единиц карты в пикселе; единиц в текселе
uniform vec4 uPose;    // поворот предмета вокруг вертикали и горизонтали; наклон только для света (радианы)
uniform vec4 uMove;    // слой: поворот в плоскости (рад), сдвиг x, y, подъём z
uniform vec4 uBody;    // ось поворота слоя x, y; толщина; купол
uniform vec4 uMetal;   // металл rgb (линейный), шероховатость
uniform vec4 uGroove;  // центр лучей x, y; сила гравировки; рифление гурта (число насечек, 0 = гладкий)
uniform vec4 uFx;      // закрыт 0..1; свет изнутри 0..1; уровень эмали по y (2 = залито всё); волна уровня
uniform vec4 uGlint;   // откуда светит бегущий блик (xyz) и его сила
uniform vec4 uShade;   // тень на подложке: сдвиг x, y, размытие, плотность

float unpack(float v, float k) { float w = v * 2.0 - 1.0; return k * w / (1.004 - abs(w)); }

mat3 turn(float a, float b) {
  float ca = cos(a), sa = sin(a), cb = cos(b), sb = sin(b);
  return mat3(ca, 0.0, -sa, sa * sb, cb, ca * sb, sa * cb, -sb, ca * cb);
}
vec2 spin2(vec2 p, float c, float s) { return vec2(c * p.x - s * p.y, s * p.x + c * p.y); }
vec2 toUv(vec2 m) { return vec2(m.x * 0.5 + 0.5, 0.5 - m.y * 0.5); }

// Прямоугольный светильник: L — направление на центр, U и V — его оси, hs — половины сторон, s — мягкость края.
float panel(vec3 d, vec3 L, vec3 U, vec3 V, vec2 hs, float s) {
  float z = dot(d, L);
  vec2 q = vec2(dot(d, U), dot(d, V)) / max(z, 0.05);
  vec2 e = 1.0 - smoothstep(hs - s, hs + s, abs(q));
  return e.x * e.y * smoothstep(0.05, 0.25, z);
}

// Студия. Сверху слева две длинные лампы, широкая и тонкая; над камерой рассеянная карта; справа узкая полоса; снизу справа тёплая лампа послабее.
// k.x: сколько рассеянной карты видно в отражении (металлу вся, стеклу чуть-чуть, иначе эмаль пылится); k.y: сила ламп.
vec3 studio(vec3 d, float r, vec2 k) {
  vec3 c = mix(vec3(0.020, 0.016, 0.013), vec3(0.120, 0.112, 0.102), smoothstep(-0.55 - r, 0.95 + r, d.y));
  c += vec3(1.00, 0.95, 0.88) * 0.150 * smoothstep(0.55, 1.0, d.z) + vec3(0.30, 0.285, 0.265) * smoothstep(0.35, 1.0, -d.x);
  c += vec3(1.00, 0.97, 0.93) * 1.20 * panel(d, vec3(-0.2498, 0.4997, 0.8294), vec3(0.9575, -0.0000, 0.2884), vec3(0.1441, 0.8662, -0.4784), vec2(1.05, 0.46), 0.17 + r);
  float a = panel(d, vec3(-0.4092, 0.4591, 0.7885), vec3(0.7475, 0.6643, 0.0011), vec3(-0.5233, 0.5898, -0.6150), vec2(0.95, 0.085), 0.022 + r) * (0.107 / (0.107 + r * 0.6));
  float b = panel(d, vec3(-0.5529, 0.6233, 0.5529), vec3(0.7481, 0.6636, -0.0000), vec3(-0.3670, 0.4136, -0.8332), vec2(1.10, 0.030), 0.014 + r) * (0.044 / (0.044 + r));
  vec3 l = vec3(1.00, 0.965, 0.91) * (8.0 * a + 9.0 * b);
  l += vec3(1.00, 0.90, 0.78) * 2.8 * panel(d, vec3(0.9280, 0.1000, 0.3590), vec3(0.3608, 0.0000, -0.9326), vec3(-0.0933, 0.9950, -0.0361), vec2(0.10, 1.10), 0.03 + r);
  l += vec3(1.00, 0.84, 0.68) * 2.0 * panel(d, vec3(0.4703, -0.5303, 0.7054), vec3(0.7481, 0.6636, 0.0001), vec3(-0.4681, 0.5277, 0.7088), vec2(0.95, 0.040), 0.030 + r) * (0.07 / (0.07 + r));
  return c * k.x + l * k.y + vec3(1.00, 0.96, 0.88) * uGlint.w * smoothstep(0.93 - r * 0.6, 0.995, dot(d, uGlint.xyz));
}

// Рассеянный свет той же студии.
vec3 diffuse(vec3 n) {
  return vec3(0.360, 0.346, 0.326) + vec3(1.08, 1.04, 0.98) * max(dot(n, vec3(-0.550, 0.620, 0.560)), 0.0)
       + vec3(0.10, 0.085, 0.07) * max(dot(n, vec3(0.450, -0.800, 0.400)), 0.0);
}

vec3 toLin(vec3 c) { return c * c * (c * 0.305 + 0.695) * 0.985 + c * 0.015; }
vec3 toScreen(vec3 c) {
  c = max(c, 0.0);
  c = c / pow(1.0 + c * c * c, vec3(0.3333));          // у белого плавно, тёмное не трогает
  return pow(c, vec3(0.4545));
}

vec3 metal(vec3 N, vec3 V, vec3 F0, float r, float ao, vec3 axis, vec3 nbr) {
  vec3 R = reflect(-V, N);
  float nv = clamp(dot(N, V), 0.0, 1.0);
  vec3 F = F0 + (1.0 - F0) * 0.5 * pow(1.0 - nv, 5.0);
  float low = 1.0 - smoothstep(-0.15, 0.45, dot(R, axis));   // луч уходит в соседнюю эмаль, а не в студию
  vec3 e = studio(R, r, vec2(1.0));
  vec3 rich = mix(F0 / max(F0.r, 0.01), vec3(1.0), smoothstep(0.02, 0.85, e.g));   // в тени металл насыщеннее: свет отразился дважды
  return mix(e * rich, nbr * 0.55 + 0.02, low * 0.75) * F * ao;
}

// Лицевая сторона в точке m карты. v — к зрителю в осях слоя, B — оси предмета в мире, H — наклон света.
vec3 face(vec2 m, vec3 v, mat3 B, mat3 H, vec3 V, float cs, float sn, float px) {
  vec2 slope = v.xy / max(v.z, 0.25);
  vec4 c0 = texC(toUv(m));
  float k0 = clamp(unpack(c0.r, 8.0) / 500.0 / px + 0.5, 0.0, 1.0);
  vec2 m1 = m - slope * 0.016 * (1.0 - k0);            // эмаль лежит глубже металла
  vec2 uv = toUv(m1);
  vec4 b = texB(uv), c = texC(uv);
  float k = max(k0, clamp(unpack(c.r, 8.0) / 500.0 / px + 0.5, 0.0, 1.0));
  vec3 alb = toLin(texA(uv).rgb);

  float lock = uFx.x;
  float lum = dot(alb, vec3(0.30, 0.59, 0.11));
  float level = uFx.z + uFx.w * sin(m.x * 7.5 + uFx.z * 5.0);
  float bare = max(lock, 1.0 - clamp((level - m.y) / px * 0.5 + 0.5, 0.0, 1.0));   // эмаль ещё не залита

  vec2 g = vec2(unpack(b.r, 0.3), unpack(b.g, 0.3));
  g = spin2(g, cs, sn);
  vec2 dome = (m + 0.0) * uBody.w;
  vec3 n = normalize(vec3(g + spin2(dome, cs, sn), sqrt(max(1.0 - dot(g, g), 0.02))));
  vec3 axis = B * vec3(0.0, 0.0, 1.0);
  vec3 N = H * (B * n);
  float ao = b.b;
  // короткая тень от стенок: свет сверху слева, вместе с наклоном она съезжает
  vec3 Ls = (vec3(-0.41, 0.46, 0.79) * H) * B;
  vec2 lx = spin2(Ls.xy, cs, -sn) / max(Ls.z, 0.35);
  float shd = clamp(unpack(texC(toUv(m1 + lx * 0.013)).r, 8.0) / 5.0 + 0.4, 0.0, 1.0) * (1.0 - k);

  // металл
  vec3 F0 = mix(uMetal.rgb, vec3(0.150, 0.136, 0.122), lock * 0.88);
  vec3 nbr = mix(alb, vec3(0.03), bare) * 0.8;
  vec3 cm = metal(N, V, F0, uMetal.w + lock * 0.12, mix(1.0, ao, 0.65), axis, nbr);
  cm += F0 * diffuse(N) * 0.055;                          // пыль полировки: металл не бывает совсем чёрным

  // эмаль: стекло сверху, под ним цвет или гравированный металл
  vec3 Ng = H * (B * normalize(vec3(g + spin2(dome * 1.9, cs, sn), sqrt(max(1.0 - dot(g, g), 0.02)))));
  vec3 R = reflect(-V, Ng);
  float nv = clamp(dot(Ng, V), 0.0, 1.0);
  float fr = 0.042 + 0.55 * pow(1.0 - nv, 5.0);
  float wall = 1.0 - smoothstep(0.05, 0.55, dot(R, axis));
  vec3 gloss = mix(studio(R, 0.012, vec2(0.16, 0.62)), uMetal.rgb * 0.22, wall) * fr * 1.25 * (0.25 + 0.75 * ao);
  vec3 body = alb * diffuse(N) * (0.38 + 0.62 * ao) * (1.0 - 0.26 * shd);

  float tr = smoothstep(0.10, 0.20, c.b);
  vec2 mg = m1 - slope * 0.030;                        // рисунок лежит ещё глубже, под стеклом
  vec2 e = vec2(uView.w / 500.0, 0.0);
  float gx = texC(toUv(mg + e.xy)).b - texC(toUv(mg - e.xy)).b;
  float gy = texC(toUv(mg + e.yx)).b - texC(toUv(mg - e.yx)).b;
  vec2 ray = mg - uGroove.xy;
  vec2 tang = normalize(vec2(-ray.y, ray.x) + 1e-4);
  vec2 gs = -vec2(gx, gy) * uGroove.z * 0.004 / e.x;
  vec3 N0 = H * (B * normalize(vec3(spin2(gs + dome * 1.2, cs, sn), 1.0)));
  vec3 Np = H * (B * normalize(vec3(spin2(gs + dome * 1.2 + tang * 0.30, cs, sn), 1.0)));
  vec3 Nm = H * (B * normalize(vec3(spin2(gs + dome * 1.2 - tang * 0.30, cs, sn), 1.0)));
  vec3 under = studio(reflect(-V, N0), 0.20, vec2(1.0)) * 0.4 + studio(reflect(-V, Np), 0.24, vec2(1.0)) * 0.3 + studio(reflect(-V, Nm), 0.24, vec2(1.0)) * 0.3;
  vec3 deep = (under * 1.25 + 0.10) * alb * sqrt(alb + 0.10) * 1.25 * (0.45 + 0.55 * ao) * (1.0 - 0.36 * shd) + body * 0.22;   // свет проходит стекло дважды
  body = mix(body, deep, tr);

  vec3 raw = metal(N, V, vec3(0.105, 0.095, 0.086) * (0.65 + 1.1 * sqrt(lum)), 0.42, 0.25 + 0.75 * ao, axis, vec3(0.03)) + vec3(0.020, 0.018, 0.016) * (0.5 + sqrt(lum));
  body = mix(body, raw, bare);
  gloss *= 1.0 - bare * 0.85;

  // свет изнутри (фонарь): горит само стекло, без ореола
  float lamp = uFx.y * tr * (1.0 - bare);
  float r2 = dot(m1 - uGroove.xy, m1 - uGroove.xy);
  body += lamp * (alb * 1.5 + vec3(0.55, 0.30, 0.10) * exp(-r2 * 26.0)) * exp(-r2 * 7.0);

  return mix(body + gloss, cm, k);
}

vec4 badge(vec2 frag) {
  vec2 q = (frag / uRes * 2.0 - 1.0) * vec2(1.0, -1.0) / uView.x;
  float px = uView.z / 500.0;
  mat3 B = turn(uPose.x, uPose.y), H = turn(uPose.z, uPose.w);
  vec3 o = vec3(0.0, 0.0, uView.y), d = normalize(vec3(q, 0.0) - o), V = -d;
  o = o * B; d = d * B;                                // луч в осях предмета
  float sd = d.z < 0.0 ? 1.0 : -1.0;                   // 1 лицо, -1 оборот
  float dz = max(abs(d.z), 0.02), T = uBody.z;
  float z0 = uMove.w + (sd > 0.0 ? 0.0 : -T);
  vec2 p = o.xy + d.xy * ((z0 - o.z) / (-sd * dz));
  float cs = cos(uMove.x), sn = sin(uMove.x);
  vec2 m = spin2(p - uBody.xy - uMove.yz, cs, -sn) + uBody.xy;
  vec2 dir = spin2(d.xy, cs, -sn) / dz * T;            // сдвиг луча за всю толщину
  vec3 v = vec3(spin2(-d.xy, cs, -sn), dz);

  // силуэт и боковина
  float s0 = unpack(texC(toUv(m)).g, 24.0) / 500.0 - length(max(abs(m) - 0.995, 0.0));
  float fw = px * mix(1.0, 1.0 / dz, 0.6);
  float cf = clamp(s0 / fw + 0.5, 0.0, 1.0);
  float len = max(length(dir), 1e-4), t = 0.0, f = s0, best = s0, hit = 1.0;
  if (cf < 1.0 && s0 > -len - px) {                    // дальше толщины боковины нет
    for (int i = 0; i < 18; i++) {
      t = min(t + max(-f, px * 0.35) * 0.92 * step(f, 0.0) / len, 1.0);
      vec2 w = m + dir * t;
      f = unpack(texC(toUv(w)).g, 24.0) / 500.0 - length(max(abs(w) - 0.995, 0.0));
      hit = f > best ? t : hit;
      best = max(best, f);
    }
  }
  float cw = clamp(best / px + 0.5, 0.0, 1.0);

  float al = cf + (1.0 - cf) * cw;
  vec3 col = vec3(0.0);
  vec3 F0 = mix(uMetal.rgb, vec3(0.150, 0.136, 0.122), uFx.x * 0.88);
  vec3 axis = B * vec3(0.0, 0.0, 1.0);
  vec2 h = vec2(0.013, 0.0);                           // шаг в три текселя: на карте 512 меньший даёт рябь на металле
  if (cf < 1.0 && cw > 0.0) {
    // ребро
    vec2 wm = m + dir * hit;
    vec2 gr = vec2(texC(toUv(wm + h.xy)).g - texC(toUv(wm - h.xy)).g, texC(toUv(wm + h.yx)).g - texC(toUv(wm - h.yx)).g);
    gr += vec2(texC(toUv(wm + h.xy * 2.0)).g - texC(toUv(wm - h.xy * 2.0)).g, texC(toUv(wm + h.yx * 2.0)).g - texC(toUv(wm - h.yx * 2.0)).g);
    gr = -normalize(gr + 1e-5);
    float ang = atan(wm.y, wm.x);
    float reed = uGroove.w > 0.5 ? sin(ang * uGroove.w) : 0.0;
    vec2 tg = vec2(-gr.y, gr.x);
    float rz = 1.0 - smoothstep(0.0, 0.26, hit) - smoothstep(0.74, 1.0, hit);
    vec3 nw = normalize(vec3(gr + tg * reed * 0.55 * smoothstep(0.10, 0.24, hit) * (1.0 - smoothstep(0.76, 0.90, hit)), sd * rz * 0.95));
    nw = B * vec3(spin2(nw.xy, cs, sn), nw.z);
    col = metal(H * nw, V, F0 * 0.92, uMetal.w + 0.15, 1.0, nw, vec3(0.03)) + F0 * diffuse(H * nw) * 0.05;
  }
  if (cf > 0.0) {
    // лицо или оборот
    vec3 cFace;
    if (sd > 0.0) {
      cFace = face(m, v, B, H, V, cs, sn, px);
    } else {
      // оборот: пескоструйное поле и полированный бортик; A несёт гравировку (r: 1 = вырезано)
      vec2 ub = toUv(vec2(-m.x, m.y));
      vec2 e = vec2(uView.w / 1000.0, 0.0);
      float a0 = texA(ub).r;
      vec2 ga = vec2(texA(ub + e.xy).r - texA(ub - e.xy).r, texA(ub + e.yx).r - texA(ub - e.yx).r);
      vec4 sd4 = vec4(texC(toUv(m + h.xy)).g, texC(toUv(m - h.xy)).g, texC(toUv(m + h.yx)).g, texC(toUv(m - h.yx)).g);
      vec2 gs2 = normalize(vec2(sd4.x - sd4.y, sd4.z - sd4.w) + 1e-5);
      float s1 = mix(s0, unpack(dot(sd4, vec4(0.25)), 24.0) / 500.0, smoothstep(0.010, 0.026, s0));   // глубже от края расстояние записано грубее: берём среднее
      float rim = 1.0 - smoothstep(0.034, 0.048, s1);
      float lip = smoothstep(0.028, 0.040, s1) * (1.0 - smoothstep(0.044, 0.056, s1));
      vec2 nb = gs2 * lip * 0.7 - gs2 * (1.0 - smoothstep(0.0, 0.022, s0)) * 0.8 + vec2(ga.x, -ga.y) * 1.1 * vec2(-1.0, 1.0);
      vec3 nn = normalize(vec3(nb + m * uBody.w, 1.0));
      vec3 N = H * (B * vec3(spin2(nn.xy, cs, sn), -nn.z));
      float rr = mix(0.34, uMetal.w + 0.04, rim);
      cFace = metal(N, V, F0 * mix(1.0, 0.42, a0), rr, 1.0 - 0.35 * lip, -axis, vec3(0.05)) + F0 * diffuse(N) * mix(0.16, 0.05, rim) * (1.0 - 0.5 * a0);
    }
    col = cw > 0.0 ? mix(col, cFace, cf) : cFace;
  }

  // собственная тень на подложке
  if (al >= 1.0) return vec4(toScreen(col), 1.0);
  vec2 cv = vec2(cos(uPose.x), cos(uPose.y));          // с оборота силуэт зеркальный, тень тоже
  vec2 ps = q / max(abs(cv), 0.12) * (step(0.0, cv) * 2.0 - 1.0) - uShade.xy;
  vec2 ms = spin2(ps - uBody.xy - uMove.yz, cs, -sn) + uBody.xy;
  float ss = unpack(texC(toUv(ms)).g, 24.0) - 500.0 * length(max(abs(ms) - 0.995, 0.0));
  float sh = smoothstep(-uShade.z, uShade.z * 0.7, ss) * uShade.w;

  col = toScreen(col);
  return vec4(col * al, al + (1.0 - al) * sh);
}
