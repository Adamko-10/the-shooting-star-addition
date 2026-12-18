#version 150

// SA-04B Proxima CME's film far from Earth (client/proxima/ProximaCmeCosmos): what the CME adds to SA-04A's sphere, one material per
// Mode (the sphere, its star, rings, lens and the windup's lines are SA-04A's own proxima_space). The previz draws these in linear light,
// then tone maps (ACES) and turns them to the screen's gamma; the game does none of that, so every material here ends in grade(): the
// same tone map and gamma, on its own pixels. Light that is added on is blended as a screen (src + dst * (1 - src)), so that layers of
// it sum the way tone-mapped light does and never clip to a flat white. The frame's darkening is mode 19's.
//  3 a soft round glow (the previz's sprite: Color, Color.a, Param.x a gain past 1)
//  4 a band of light (uv.x across, uv.y along; Param.x: gain, .y: flowing noise, .z: dashes, .w: 1 = flat, a ring's tube)
//  5 the strands of the plasma arches, close to the star in the long film (uv.x along them; Color.rg: the strand's number; Param.x: how bright)
// 11 a tile of the relay lens (uv.x: how near the rim it is, uv.y: its number; Param.x: its heat), lit by its heat
// 12 the relay lens's frame (uv: across each face; Param.x: its heat)
// 14 a sheath of the discharge through the lens as the mass is fired (uv.y along it; Param.x: strength, .y: how sharp its edge, .z: a
//    gain past 1 on Color) (2026-12-18, Fable, C3, round 4: CME 4's bolt sheath, back for its heavy firing; Adam: "i liked the old one u did")
// 15 the light falling into the star (moved in the vertex shader; Param.y: how strong)
// 16 the bounce's shell of light, a unit sphere on its own origin (CamPos in its space; Param.x: how strong)
// (2026-12-17, Fable, C3, round 3: the stars streak in SA-04A's backdrop: mode 17 is gone)
// 19 the whole picture darkened (multiplied in; Param.x: what is kept), the frame's exposure as the star caves in
uniform float Mode;
uniform float Time;
uniform vec3 CamPos;
uniform vec3 CamDir;
uniform vec4 Param;

in vec3 pos;
in vec2 uv;
in vec4 color;
in vec3 normal;

out vec4 fragColor;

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

float fbm3(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 3; i++) {
        v += a * vnoise(p);
        p = p * 2.03 + vec3(1.7, 9.2, 3.1);
        a *= 0.5;
    }
    return v;
}

float spow(float x, float e) {
    return pow(max(x, 0.0), e);
}

vec3 unit(vec3 v) {
    return v / max(length(v), 0.000001);
}

float seedOf(vec4 c) {
    return (floor(c.r * 255.0 + 0.5) * 256.0 + floor(c.g * 255.0 + 0.5)) / 65535.0;
}

// the previz's grade, on one pixel: ACES, then the screen's gamma
vec3 grade(vec3 c) {
    vec3 x = max(c, vec3(0.0));
    vec3 a = clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
    return pow(a, vec3(1.0 / 2.2));
}

// a tile's or the frame's heat: dark, dull red, orange, white-hot
vec3 heatCol(float h) {
    float k = clamp(h, 0.0, 1.0);
    if (k < 0.33) {
        return mix(vec3(0.0), vec3(0.50, 0.035, 0.015), k / 0.33);
    }
    if (k < 0.66) {
        return mix(vec3(0.50, 0.035, 0.015), vec3(1.7, 0.5, 0.07), (k - 0.33) / 0.33);
    }
    return mix(vec3(1.7, 0.5, 0.07), vec3(3.0, 2.6, 2.1), (k - 0.66) / 0.34);
}

// the previz's glow sprite: its picture's falloff from the middle (1) to the edge (0)
float glowShape(float r) {
    if (r < 0.18) {
        return mix(1.0, 0.55, r / 0.18);
    }
    if (r < 0.45) {
        return mix(0.55, 0.12, (r - 0.18) / 0.27);
    }
    return mix(0.12, 0.0, clamp((r - 0.45) / 0.55, 0.0, 1.0));
}

void main() {
    int mode = int(Mode + 0.5);
    if (mode == 3) {
        float g = glowShape(length(uv * 2.0 - 1.0));
        fragColor = vec4(grade(color.rgb * color.a * g * Param.x), 1.0);
    } else if (mode == 4) {
        float across = 1.0 - abs(uv.x * 2.0 - 1.0);
        float k = Param.w > 0.5 ? smoothstep(0.0, 0.35, across) : spow(across, 1.6);
        if (Param.y > 0.0) {
            k *= 0.7 + 0.3 * vnoise(vec3(uv.y * Param.y - Time * 30.0, 0.0, 0.0));
        }
        if (Param.z > 0.0) {
            k *= step(0.82, fract(uv.y * Param.z - Time * 0.6));
        }
        fragColor = vec4(grade(color.rgb * color.a * k * Param.x), 1.0);
    } else if (mode == 5) {
        float seed = seedOf(color);
        float s = min(uv.x, 1.0 - uv.x) * 2.0;
        float flow = fbm3(vec3(uv.x * 11.0 - Time * (0.35 + 0.3 * fract(seed * 7.0)), seed * 31.0, 0.0));
        float knots = smoothstep(0.42, 0.78, flow);
        float body = spow(abs(dot(unit(normal), unit(CamPos - pos))), 1.6);
        vec3 c = mix(vec3(1.25, 0.16, 0.05), vec3(1.7, 0.85, 0.4), knots) * (0.18 + 1.5 * knots + 0.9 * (1.0 - smoothstep(0.0, 0.22, s))) * body;
        fragColor = vec4(grade(c * Param.x * (0.35 + 0.65 * fract(seed * 13.0))), 1.0);
    } else if (mode == 11) {
        float rim = 1.0 - abs(dot(unit(normal), CamDir));
        vec3 c = vec3(0.05, 0.045, 0.055) * (0.5 + rim) + vec3(0.8, 0.22, 0.12) * rim * 0.25;
        float h = clamp(Param.x * 1.7 - (1.0 - uv.x) * 0.75, 0.0, 1.0) * (0.9 + 0.1 * sin(Time * 9.0 + uv.y * 40.0));
        c += heatCol(h) * (0.55 + 0.45 * (1.0 - rim));
        fragColor = vec4(grade(c), 1.0);
    } else if (mode == 12) {
        float seam = min(step(0.46, abs(uv.x - 0.5)) + step(0.44, abs(uv.y - 0.5)), 1.0);
        float rim = 1.0 - abs(dot(unit(normal), CamDir));
        vec3 c = vec3(0.065, 0.06, 0.07) * (0.55 + 0.7 * rim) + vec3(0.9, 0.25, 0.3) * seam * 0.2;
        c += heatCol(Param.x * (0.92 + 0.1 * sin(uv.x * 9.0 + Time * 7.0) * sin(uv.y * 7.0 - Time * 5.0))) * (0.3 + 0.3 * (1.0 - seam));
        fragColor = vec4(grade(c), 1.0);
    } else if (mode == 14) {
        float f = spow(abs(dot(unit(normal), unit(CamPos - pos))), Param.y);
        float flow = 0.7 + 0.3 * vnoise(vec3((uv.y - 0.5) * 2.0 - Time * 34.0, 1.0, 0.0));
        // a sheath passing the camera fades, or it becomes a wall of light
        float near = smoothstep(0.4, 3.0, distance(pos, CamPos));
        fragColor = vec4(grade(color.rgb * Param.z * f * flow * Param.x * near), 1.0);
    } else if (mode == 15) {
        vec3 c = mix(vec3(1.9, 1.5, 1.2), vec3(1.2, 0.25, 0.12), normal.y) * normal.x * Param.y * (1.0 - normal.y);
        fragColor = vec4(grade(c), 1.0);
    } else if (mode == 16) {
        float rim = spow(1.0 - abs(dot(unit(pos), unit(CamPos - pos))), 3.0);
        fragColor = vec4(grade(vec3(1.5, 0.9, 1.0) * (rim + 0.04) * Param.x), 1.0);
    } else if (mode == 19) {
        fragColor = vec4(vec3(Param.x), 1.0);
    } else {
        fragColor = vec4(grade(color.rgb), 1.0);
    }
}
