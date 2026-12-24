#version 300 es
// Фигура FORMA: гладкая тёмная кожа из вершин, живая мышца из атласа. Свет закреплён относительно зрителя.
precision highp float;
precision highp int;
precision highp usampler2D;

in vec3 vNormal;
in vec3 vView;
in vec3 vSkin;
in vec2 vUv;
flat in vec4 vTurn;

uniform sampler2D uNormalMap;           // RGB — нормаль мышцы в осях тела, 0..1 -> -1..1
uniform sampler2D uDetail;              // R — затенение складок, G — волокно, B — плотность к сухожилию
uniform usampler2D uIds;                // R8UI: 5 младших бит — номер мышцы, 3 старших — доля точки под ней
uniform vec4 uTone[20];                 // rgb — цвет мышцы в линейном свете, a — нагрузка 0..1, < 0 — не работала
uniform float uReveal;                  // выше этой высоты (м) мышцы уже проявились
uniform float uRing;                    // яркость линии на этой высоте, 0 — нет

out vec4 oColor;

const vec3 KEY = vec3(-0.3601, 0.5401, 0.7602);
const vec3 FILL = vec3(0.8468, 0.0529, 0.5293);
const vec3 SIDE = vec3(0.8017, 0.1069, 0.5880);
const vec3 GLOSS = vec3(-0.2220, 0.3145, 0.9250);
// цвета в линейном свете
const vec3 SKIN_DARK = vec3(0.00658, 0.00456, 0.00339);
const vec3 SKIN_LIGHT = vec3(0.07156, 0.05448, 0.03831);
const vec3 RIM = vec3(0.27978, 0.21524, 0.16290);
const vec3 SHINE = vec3(1.0, 0.79210, 0.74040);
const vec3 EDGE = vec3(0.82, 0.3516, 0.3307);

float lit(vec3 n, vec3 d) { return clamp(dot(n, d), 0.0, 1.0); }

void main() {
    vec3 n = normalize(vNormal);
    vec3 v = normalize(vView);
    float nz = clamp(1.0 - dot(n, v), 0.0, 1.0);
    float aos = clamp(1.0 - 0.5 * vSkin.x, 0.2, 1.0);

    // кожа
    float l = (0.80 * lit(n, KEY) + 0.20 * lit(n, SIDE)) * clamp(1.0 - 0.46 * vSkin.x, 0.2, 1.0);
    l = pow(clamp(l, 0.0, 1.0), 1.9);
    float rim = pow(nz, 2.2) * 0.05 + pow(nz, 1.6) * clamp(n.x, 0.0, 1.0) * 0.10 * aos;
    vec3 color = mix(SKIN_DARK, SKIN_LIGHT, l) + rim * RIM;

    // четыре соседние точки номеров: смешиваем уже цвета, поэтому край гладкий и без каймы
    ivec2 size = textureSize(uIds, 0);
    vec2 at = vUv * vec2(size) - 0.5;
    ivec2 b = ivec2(floor(at));
    vec2 f = at - vec2(b);
    vec4 share = vec4((1.0 - f.x) * (1.0 - f.y), f.x * (1.0 - f.y), (1.0 - f.x) * f.y, f.x * f.y);
    uvec4 id = uvec4(texelFetch(uIds, b, 0).r, texelFetch(uIds, b + ivec2(1, 0), 0).r, texelFetch(uIds, b + ivec2(0, 1), 0).r, texelFetch(uIds, b + ivec2(1, 1), 0).r);
    share *= vec4(id >> 5u) / 7.0;
    vec4 t0 = uTone[id.x & 31u], t1 = uTone[id.y & 31u], t2 = uTone[id.z & 31u], t3 = uTone[id.w & 31u];
    share *= step(vec4(0.0), vec4(t0.a, t1.a, t2.a, t3.a));
    float part = share.x + share.y + share.z + share.w;
    if (part > 0.002) {
        vec4 tone = (t0 * share.x + t1 * share.y + t2 * share.z + t3 * share.w) / part;
        vec3 d = texture(uDetail, vUv).rgb;
        vec3 m = texture(uNormalMap, vUv).rgb * 2.0 - 1.0;
        m.x *= vTurn.z;
        m = normalize(vec3(vTurn.x * m.x - vTurn.y * m.z, m.y, vTurn.y * m.x + vTurn.x * m.z));
        float ao = d.r, fib = (d.g * 255.0 - 128.0) / 127.0 * 2.2;
        float li = (0.16 + 0.82 * pow(lit(m, KEY), 1.15) + 0.13 * lit(m, FILL)) * vSkin.z * (1.0 + 0.055 * fib);
        float s9 = pow(lit(m, GLOSS), 9.0) * (1.0 + 0.055 * fib);
        float edge = pow(clamp(1.0 - dot(m, v), 0.0, 1.0), 2.6);
        float load = tone.a;
        float shadow = clamp(1.0 - li * 1.6, 0.0, 1.0);
        float deep = 1.0 + (0.55 + 0.35 * clamp(1.0 - 2.0 * load, 0.0, 1.0)) * clamp(1.05 - li * ao, 0.0, 1.0);
        float r0 = max(tone.r, 1e-4);
        vec3 c = r0 * pow(max(tone.rgb, vec3(1e-5)) / r0, vec3(deep));
        c *= pow(li, 1.18) * 1.12 * pow(vec3(ao), vec3(0.82, 1.16, 1.12)) * mix(vec3(1.0), vec3(1.06, 0.82, 0.86), shadow);
        float g4 = s9 * s9; g4 *= g4;
        c += (g4 * (0.022 + 0.075 * load) + s9 * 0.016) * ao * SHINE + edge * 0.045 * EDGE;
        color = mix(color, c, part * d.b * smoothstep(uReveal - 0.02, uReveal + 0.02, vSkin.y));
    }
    if (uRing > 0.0) {
        float k = abs(vSkin.y - uReveal) / max(fwidth(vSkin.y), 1e-6);
        color += uRing * (exp(-k * k * 0.9) * 0.55 + exp(-abs(vSkin.y - uReveal) * 160.0) * 0.05) * vec3(1.0, 0.86, 0.72);
    }
    oColor = vec4(pow(clamp(color, 0.0, 1.0), vec3(1.0 / 2.2)), 1.0);
}
