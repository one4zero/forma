#version 300 es
// Фигура FORMA: вершины половины тела. Вторая половина — тот же буфер при uMirror = -1.
layout(location = 0) in vec3 aPos;      // int16, нормированные: координата / 32767
layout(location = 1) in vec2 aSkin;     // uint8, нормированные: x — затенение кожи / 2, y — номер мышцы * 8 / 255
layout(location = 2) in vec3 aNormal;   // int8, нормированные: нормаль гладкой кожи в осях тела
layout(location = 3) in vec2 aUv;       // uint16, нормированные: место в атласе

uniform vec3 uPosScale, uPosShift;      // из заголовка body.bin, метры
uniform float uMirror;                  // 1 — левая половина (x > 0), -1 — правая
uniform float uYaw;                     // радианы: 0 — лицом к зрителю, рост поворачивает тело левым боком к зрителю
uniform vec4 uCam;                      // x — до камеры, м; y — масштаб (половин экрана по высоте на метр); z — высота центра кадра, м; w — ширина / высота

out vec3 vNormal;                       // кожа, оси зрителя
out vec3 vView;                         // от точки к камере, м
out vec3 vSkin;                         // x — затенение, y — высота точки, м, z — выравнивание яркости мышцы
out vec2 vUv;
flat out vec4 vTurn;                    // cos, sin поворота, зеркало

// Во сколько раз поднять свет мышцы, чтобы равная нагрузка давала равный цвет с любой стороны: ряд Фурье по углу.
/*LIFT*/

void main() {
    float c = cos(uYaw), s = sin(uYaw);
    vec3 p = aPos * uPosScale + uPosShift;
    vec3 n = aNormal;
    p.x *= uMirror;
    n.x *= uMirror;
    vec3 q = vec3(c * p.x - s * p.z, p.y - uCam.z, s * p.x + c * p.z);
    vNormal = vec3(c * n.x - s * n.z, n.y, s * n.x + c * n.z);
    vView = vec3(-q.xy, uCam.x - q.z);
    vSkin = vec3(aSkin.x * 2.0, p.y, 1.0);
    vUv = aUv;
    vTurn = vec4(c, s, uMirror, 0.0);
    // Лёгкая перспектива: на расстоянии uCam.x от камеры (плоскость z = 0) масштаб ровно uCam.y.
    float w = 1.0 - q.z / uCam.x;
    gl_Position = vec4(q.x * uCam.y / uCam.w, q.y * uCam.y, -q.z / 0.6 * w, w);
}
