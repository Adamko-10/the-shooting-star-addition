#version 330
#extension GL_ARB_separate_shader_objects : require

// SA-03A Roche's film in space (client/roche/RocheCosmos): the materials Proxima's shared space shader does not have, one
// for each Mode. Earth, the Moon, the sky, glows and bands stay that shader's.
//  0 the ice world whole: a unit sphere on its own origin (CamPos in its frame). Param.x: how bright its cracks glow
//  1 a plate of it (client/roche/RochePlates). uv: where on the world this bit was, seen from the pole it is nearest to;
//    Color.r: what it is (0 skin, 1 broken side, 2 underside; twice that, plus 1 for the northern half, in steps of 32),
//    Color.g: how deep under the skin, Color.b: how hot from the blast, Color.a: a number of its own. Core: the light inside.
//    Param: how bright the cracks, a little light on everything after the blast, how strong the light inside
//  2 the light inside (a unit sphere). Param.x: how strong
//  3 light standing out of a crack, added (uv.x along it, uv.y 0 at the crack to 1 at the top; Color.a: how strong)
//  4 the blast's shell, added (a unit sphere on its own origin). Param.x: how strong
//  5 the ring's disc, blended (uv.x -1 to 1 across it, uv.y -1 to 1 round it from where it broke). Param.x: how far round
//    it has closed, Param.y: how strong
//  6 the ring's shadow on Earth, blended (a sphere just over the clouds). Param as 5; RingU, RingV: its plane; Size: its radius
//  7 a chunk (its light is worked out in Java, client/roche/RocheCosmos; this breaks its faces up). Color: its colour, lit
uniform sampler2D Sampler0; // 0, 1: ice.png
uniform sampler2D Sampler1; // 0, 1: cracks.png
uniform sampler2D Sampler2; // 0, 1: relief.png
// Core: the light inside; Size: 0, 1: the world's radius in this draw's units; 6: the ring's; Axis: from the ice world toward Earth
layout(std140) uniform RocheScene {
    mat4 ModelViewMat;
    vec4 CameraTime;
    vec4 SunMode;
    vec4 Param;
    vec4 CoreSize;
    vec4 AxisWay;
    vec4 RingUWay;
    vec4 RingVWay;
};
#define CamPos CameraTime.xyz
#define Time CameraTime.w
#define SunDir SunMode.xyz
#define Mode SunMode.w
#define Core CoreSize.xyz
#define Size CoreSize.w
#define Axis AxisWay.xyz
#define RingU RingUWay.xyz
#define RingV RingVWay.xyz

layout(location = 0) in vec3 pos;
layout(location = 1) in vec2 uv;
layout(location = 2) in vec4 color;
layout(location = 3) in vec3 normal;

layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;

float hash31(vec3 p) {
    p = fract(p * 0.3183099 + 0.1);
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float vnoise(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash31(i), hash31(i + vec3(1.0, 0.0, 0.0)), f.x),
                   mix(hash31(i + vec3(0.0, 1.0, 0.0)), hash31(i + vec3(1.0, 1.0, 0.0)), f.x), f.y),
               mix(mix(hash31(i + vec3(0.0, 0.0, 1.0)), hash31(i + vec3(1.0, 0.0, 1.0)), f.x),
                   mix(hash31(i + vec3(0.0, 1.0, 1.0)), hash31(i + vec3(1.0, 1.0, 1.0)), f.x), f.y), f.z);
}

float fbm(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * vnoise(p);
        p = p * 2.03 + vec3(1.7, 9.2, 3.1);
        a *= 0.5;
    }
    return v / 0.9375;
}

// the cells its cracks run between, number for number as art/make_roche_textures.js draws them, so that close up the lines can
// be drawn here, sharp at any distance, and still lie on the picture's
float cellHash(int x, int y, int z) {
    uint h = uint(x) * 374761393u + uint(y) * 668265263u + uint(z) * 2147483647u;
    h = (h ^ (h >> 13u)) * 1274126177u;
    return float(h ^ (h >> 16u)) / 4294967296.0;
}

// how far from the nearest edge between two cells: 0 on it
float cells(vec3 p) {
    ivec3 at = ivec3(floor(p));
    float f1 = 9.0;
    float f2 = 9.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
                ivec3 c = at + ivec3(x, y, z);
                vec3 q = vec3(c) + vec3(cellHash(c.x, c.y, c.z), cellHash(c.x + 17, c.y, c.z), cellHash(c.x, c.y + 31, c.z)) - p;
                float d = dot(q, q);
                if (d < f1) {
                    f2 = f1;
                    f1 = d;
                } else if (d < f2) {
                    f2 = d;
                }
            }
        }
    }
    return sqrt(f2) - sqrt(f1);
}

// bright parts roll off to white instead of clipping; the rest stays as it is
vec3 roll(vec3 c) {
    vec3 k = max(c - 0.72, 0.0);
    return min(c, vec3(0.72)) + 0.28 * (1.0 - exp(-k / 0.28 * 0.9));
}

// the normal tipped by the slope of a height, from how both change from pixel to pixel
vec3 tipped(vec3 at, vec3 n, float height) {
    vec3 dx = dFdx(at);
    vec3 dy = dFdy(at);
    vec3 r1 = cross(dy, n);
    vec3 r2 = cross(n, dx);
    float det = dot(dx, r1);
    vec3 slope = sign(det) * (dFdx(height) * r1 + dFdy(height) * r2);
    // toward the horizon the two steps from pixel to pixel run almost the same way over the ice: what lies between them is then a small
    // difference of big numbers, wrong in every other pixel (dotted, stair-like lines there). The slope goes by how far apart they are,
    // and is never steeper than ice gets
    slope *= smoothstep(0.15, 0.65, abs(det) / max(1.0e-20, length(dx) * length(dy)));
    slope *= min(1.0, 0.8 * abs(det) / max(1.0e-20, length(slope)));
    vec3 out1 = abs(det) * n - slope;
    return dot(out1, out1) < 1.0e-20 ? n : normalize(out1);
}

// the ice's skin. s: where on the unit world, n: the way it looks now, view: to the camera, fresh: light on everything after the blast
vec3 skin(vec3 s, vec3 n, vec3 view, float glow, float fresh) {
    vec2 at = vec2(atan(s.z, s.x) / (2.0 * PI), 0.5 + asin(clamp(s.y, -1.0, 1.0)) / PI);
    vec2 gx = dFdx(at);
    vec2 gy = dFdy(at);
    // (the picture's own edge, where it starts again: a jump of a whole turn is none)
    gx.x -= floor(gx.x + 0.5);
    gy.x -= floor(gy.x + 0.5);
    float foot = max(length(dFdx(s)), length(dFdy(s)));
    vec3 ice = textureGrad(Sampler0, at, gx, gy).rgb;
    float crack = textureGrad(Sampler1, at, gx, gy).r;
    // nearer than the picture is sharp, the same cracks and more of them are worked out for each pixel
    float close = 1.0 - smoothstep(0.0012, 0.0045, foot);
    float shine = 0.0;
    float height = 0.0;
    if (close > 0.0) {
        // (each kind of detail goes before a pixel is as wide as it is, or the pixels pick out single grains of it: glitter)
        float rough = (vnoise(s * 160.0) - 0.5) * (1.0 - smoothstep(0.0010, 0.0032, foot));
        float big = cells(s * 5.0 + vec3(2.0, 0.0, 0.0)) + 0.022 * rough;
        float mid = cells(s * 13.0 + vec3(-4.0, 0.0, 0.0)) + 0.03 * rough;
        float small = cells(s * 47.0 + 3.0 * rough * 0.05);
        float seeSmall = 1.0 - smoothstep(0.0006, 0.0022, foot);
        float grain = (1.0 - smoothstep(0.0002, 0.0011, foot)) * (fbm(s * 900.0) - 0.5);
        float hills = fbm(s * 24.0);
        // (its crest is rounded over a pixel or two: a sharp one was seen by some pixels and missed by others, a dotted line along every crest)
        float crest = 2.0 * fbm(s * 62.0 + 4.0) - 1.0;
        float soft = 0.05 + 130.0 * foot;
        float ridge = max(0.0, 1.0 - sqrt(crest * crest + soft * soft));
        float rubble = (fbm(s * 260.0) - 0.5) * (1.0 - smoothstep(0.0004, 0.0018, foot));
        float near = max(clamp(1.0 - big / 0.06, 0.0, 1.0), 0.45 * clamp(1.0 - mid / 0.05, 0.0, 1.0));
        float line = clamp(1.0 - small / 0.07, 0.0, 1.0) * seeSmall;
        float up = 0.006 * hills + 0.0024 * ridge * ridge + 0.0007 * rubble + 0.00012 * grain
            + 0.0020 * smoothstep(0.24, 0.07, big) - 0.0052 * smoothstep(0.075, 0.0, big) - 0.0011 * smoothstep(0.08, 0.0, mid) - 0.00022 * line;
        // (toward the horizon a pixel holds many of these: they flatten out there instead of flickering)
        height = up * close * (1.0 - 0.85 * smoothstep(0.0003, 0.0024, foot));
        crack = mix(crack, near, close);
        // clean blue ice where it is low, old snow on the high ground, brown dust that has gathered in patches
        vec3 fine = mix(vec3(0.46, 0.62, 0.80), vec3(0.90, 0.94, 0.98), smoothstep(0.30, 0.62, hills + 0.25 * (ridge - 0.5) + 0.35 * rubble));
        fine = mix(fine, vec3(0.50, 0.44, 0.38), smoothstep(0.56, 0.78, fbm(s * 9.0 + 7.0)) * 0.55 * (0.6 + 0.8 * rubble));
        fine *= 0.86 + 0.34 * (rubble + 0.5) + 0.5 * grain;
        fine = mix(fine, vec3(0.30, 0.46, 0.62), line * 0.55);
        fine = mix(fine, vec3(0.035, 0.085, 0.15), smoothstep(0.35, 0.95, near) * 0.93);
        ice = mix(ice, fine * mix(vec3(1.0), ice / max(0.35, dot(ice, vec3(0.3333))), 0.5), close * 0.85);
        shine = close * (1.0 - smoothstep(0.45, 0.60, hills));
    } else {
        ice *= 0.86 + 0.28 * fbm(s * 38.0);
    }
    // the picture's own heights: how much they rise a texel to the east and to the north
    float step1 = 0.0012;
    float h0 = textureGrad(Sampler2, at, gx, gy).r;
    float east = textureGrad(Sampler2, at + vec2(step1, 0.0), gx, gy).r - h0;
    float north = textureGrad(Sampler2, at + vec2(0.0, step1), gx, gy).r - h0;
    vec3 e = vec3(-s.z, 0.0, s.x) / max(0.05, length(s.xz));
    vec3 b = normalize(n - (e * east / max(0.2, length(s.xz)) + cross(e, s) * north) * 1.1 * (1.0 - close));
    if (close > 0.0) {
        b = tipped(pos, b, height * Size);
    }
    float sun = max(dot(b, SunDir), 0.0);
    float day = smoothstep(-0.05, 0.12, dot(n, SunDir));
    vec3 c = ice * vec3(0.84, 0.94, 1.04) * (1.12 * sun * day + 0.030);
    float mu = clamp(dot(n, view), 0.0, 1.0);
    // the Sun's glint: broad from afar, sharp on the bare ice close up
    float h = max(dot(b, normalize(SunDir + view)), 0.0);
    c += vec3(0.90, 0.95, 1.0) * (pow(h, 60.0) * 0.12 + pow(h, 260.0) * 0.9 * shine) * day;
    c += vec3(0.55, 0.75, 1.0) * pow(1.0 - mu, 3.0) * 0.22 * smoothstep(-0.2, 0.4, dot(n, SunDir));
    // the light in its cracks: hottest on the side Earth pulls at
    float pulled = 0.35 + 0.65 * smoothstep(-0.4, 0.9, dot(s, Axis));
    vec3 hot = mix(vec3(0.16, 0.55, 0.85), vec3(0.75, 0.95, 1.0), smoothstep(0.45, 1.0, crack * pulled * min(glow, 1.4)));
    c += hot * pow(max(crack, 0.0), 1.5) * glow * pulled * 2.4;
    return c + vec3(0.20, 0.24, 0.30) * fresh * (0.35 + 0.65 * mu);
}

// how much ice the ring has at k (-1 its inner edge, 1 its outer): the land's ring's own profile (RocheRingBand.PROFILE: place, density;
// keep the two in step), with fine bands in it
const vec2 PROFILE[19] = vec2[19](vec2(0.0, 0.0), vec2(0.05, 0.22), vec2(0.12, 0.34), vec2(0.22, 0.42), vec2(0.26, 0.8), vec2(0.36, 1.0),
    vec2(0.43, 0.8), vec2(0.5, 1.0), vec2(0.58, 0.94), vec2(0.63, 0.86), vec2(0.65, 0.07), vec2(0.69, 0.05), vec2(0.71, 0.7), vec2(0.8, 0.76),
    vec2(0.855, 0.62), vec2(0.87, 0.2), vec2(0.885, 0.58), vec2(0.95, 0.4), vec2(1.0, 0.0));

float bands(float k) {
    float v = clamp(k * 0.5 + 0.5, 0.0, 1.0);
    float b = 0.0;
    for (int i = 1; i < 19; i++) {
        if (v <= PROFILE[i].x) {
            b = mix(PROFILE[i - 1].y, PROFILE[i].y, (v - PROFILE[i - 1].x) / (PROFILE[i].x - PROFILE[i - 1].x));
            break;
        }
    }
    return b * mix(1.0, 0.82, smoothstep(0.3, 0.5, vnoise(vec3(k * 31.0, 5.0, 0.0))));
}

// how far the ring has come round at a (-1 to 1 from where it broke)
float closed(float a) {
    return 1.0 - smoothstep(Param.x * 1.12 - 0.12, Param.x * 1.12, abs(a));
}

void main() {
    int mode = int(Mode + 0.5);
    vec3 view = normalize(CamPos - pos);
    if (mode == 0) {
        vec3 s = normalize(pos);
        fragColor = vec4(roll(skin(s, s, view, Param.x, 0.0)), 1.0);
    } else if (mode == 1) {
        int tag = int(color.r * 255.0 / 32.0 + 0.5);
        int kind = tag / 2;
        float q = dot(uv, uv);
        float north = tag - kind * 2 == 1 ? 1.0 : -1.0;
        vec3 s = vec3(2.0 * uv.x, north * (1.0 - q), 2.0 * uv.y) / (1.0 + q);
        vec3 n = normalize(normal);
        float deep = color.g;
        float heat = color.b;
        vec3 c;
        if (kind == 0) {
            c = skin(s, n, view, Param.x, Param.y);
        } else {
            // broken ice: pale under the skin, blue further in, a dark rocky layer at the bottom, streaks across
            float st = fbm(s * 13.0 + vec3(0.0, deep * 5.0, color.a * 40.0));
            float rock = smoothstep(0.55, 0.75, deep + 0.35 * (st - 0.5));
            vec3 ice = mix(vec3(0.62, 0.78, 0.92), vec3(0.30, 0.50, 0.70), smoothstep(0.0, 0.6, deep));
            ice = mix(ice, vec3(0.17, 0.18, 0.21), rock) * (0.65 + 0.8 * st);
            if (kind == 2) {
                ice = mix(vec3(0.13, 0.14, 0.17), vec3(0.24, 0.32, 0.42), smoothstep(0.45, 0.70, fbm(s * 9.0))) * (0.7 + 0.6 * st);
            }
            c = ice * (0.70 * max(dot(n, SunDir), 0.0) + 0.025);
            // lit by the light inside
            vec3 to = Core - pos;
            float away = length(to);
            float wrap = clamp(dot(n, to / max(away, 1.0e-4)) * 0.6 + 0.4, 0.0, 1.0);
            c += (ice * 0.9 + vec3(0.02, 0.09, 0.16)) * vec3(0.28, 0.74, 1.25) * Param.z * wrap * (0.35 + 1.1 * deep)
                / (0.25 + away * away * 9.0) * 1.7;
            c += vec3(0.5, 0.85, 1.2) * heat * (0.25 + 0.75 * deep) * (0.5 + 0.9 * st);
            c += vec3(0.10, 0.17, 0.26) * Param.y * (0.35 + 0.65 * max(dot(n, view), 0.0));
        }
        c += vec3(0.35, 0.70, 1.0) * heat * 0.12;
        fragColor = vec4(roll(c), 1.0);
    } else if (mode == 2) {
        vec3 n = normalize(pos);
        float a = fbm(n * 4.0 + vec3(0.0, Time * 0.25, 0.0));
        float b = fbm(n * 11.0 + a * 2.0 - Time * 0.3);
        vec3 c = mix(vec3(0.06, 0.30, 0.80), vec3(0.80, 0.95, 1.0), smoothstep(0.35, 0.75, a * 0.6 + b * 0.5));
        fragColor = vec4(roll(c * Param.x * (0.5 + 0.8 * pow(max(dot(n, view), 0.0), 0.7))), 1.0);
    } else if (mode == 3) {
        float k = clamp(1.0 - uv.y, 0.0, 1.0);
        float f = pow(k, 1.4) * (0.45 + 0.9 * vnoise(vec3(uv.x * 16.0, Time * 0.8, color.r * 60.0)));
        fragColor = vec4(mix(vec3(0.10, 0.42, 0.95), vec3(0.55, 0.85, 1.0), pow(k, 4.0)) * color.a * 2.0 * f, 1.0);
    } else if (mode == 4) {
        float mu = min(1.0, abs(dot(normalize(pos), view)));
        fragColor = vec4(vec3(0.62, 0.86, 1.0) * (pow(1.0 - mu, 9.0) * 1.6 + pow(1.0 - mu, 3.0) * 0.10) * Param.x, 1.0);
    } else if (mode == 5) {
        float b = bands(uv.x);
        // countless pieces: a grain that is gone once a pixel holds many of them
        float ang = uv.y * PI;
        float wide = fwidth(uv.x) + 0.00001;
        float grain = vnoise(vec3(ang * 260.0, uv.x * 90.0, 2.0)) * 0.6 + vnoise(vec3(ang * 900.0, uv.x * 300.0, 5.0)) * 0.4;
        b *= mix(1.0, 0.45 + 1.1 * grain, 1.0 - smoothstep(0.004, 0.02, wide));
        // Earth's shadow falls across it
        float along = dot(pos, SunDir);
        float off = length(pos - SunDir * along);
        float light = along < 0.0 ? smoothstep(0.94, 1.03, off) : 1.0;
        vec3 c = mix(vec3(0.80, 0.91, 1.0), vec3(0.42, 0.62, 0.92), vnoise(vec3(uv.x * 7.0, 8.0, 3.0))) * (0.05 + 1.05 * light);
        // seen edge on there is more ice in the way
        float mu = abs(dot(normalize(cross(RingU, RingV)), view));
        float cover = 1.0 - pow(1.0 - clamp(b * Param.y, 0.0, 0.98), 1.0 / max(mu, 0.16) * 0.4);
        // it thins out before the lens, so that flying through it never lays a sheet over the picture
        cover *= smoothstep(0.10, 0.9, length(CamPos - pos));
        fragColor = vec4(c, cover * closed(uv.y));
    } else if (mode == 6) {
        vec3 n = normalize(pos);
        vec3 plane = normalize(cross(RingU, RingV));
        float tilt = dot(SunDir, plane);
        float go = -dot(n, plane) / (abs(tilt) < 0.02 ? 0.02 : tilt);
        vec3 hit = n + SunDir * go;
        float k = (length(hit) / Size - 1.0) / 0.125;
        float a = atan(dot(hit, RingV), dot(hit, RingU)) / PI;
        float dark = go > 0.0 && abs(k) < 1.0 ? bands(k) * closed(a) : 0.0;
        fragColor = vec4(0.01, 0.02, 0.05, dark * Param.y * smoothstep(0.0, 0.25, dot(n, SunDir)));
    } else if (mode == 7) {
        float g = fbm(vec3(uv * 3.0, 1.0));
        float vein = 1.0 - smoothstep(0.0, 0.05, abs(fbm(vec3(uv * 1.7, 9.0)) - 0.5));
        fragColor = vec4(roll(color.rgb * (0.66 + 0.68 * g) * mix(vec3(1.0), vec3(0.72, 0.92, 1.15), vein * 0.6)), 1.0);
    } else {
        fragColor = color;
    }
}
