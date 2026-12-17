#version 150

// SA-04B Proxima CME's film far from Earth (client/proxima/ProximaCmeCosmos): the previz's deep-space materials, one per Mode.
// The previz draws in linear light, then blooms, tone maps (ACES) and turns it to the screen's gamma; the game does none of
// that, so every material here ends in grade(): the same tone map and gamma, on its own pixels. Light that is added on is
// blended as a screen (src + dst * (1 - src)), so that layers of it sum the way tone-mapped light does and never clip to a
// flat white. Exposure: the frame's (the previz's G.exp).
//  1 Proxima Centauri, ray cast inside a mesh a hair bigger than it (its horizon is round however close the camera skims);
//    the previz's star: big cells, granules, finer ones and dark lanes appearing as the camera nears, spots, small flares,
//    darker toward its limb. CamPos in the star's own space; Param.x: how bright, Param.y: its scale
//  2 the shell's 2,000 panels (uv: corner weights; Color.rg: the panel's number; Param.x: how lit its inside is)
//  3 a soft round glow (the previz's sprite: Color, Color.a, Param.x a gain past 1)
//  4 a band of light (uv.x across, uv.y along; Param.x: gain, .y: flowing noise, .z: dashes, .w: 1 = flat, a ring's tube)
//  5 the strands of the plasma arches (uv.x along them; Color.rg: the strand's number; Param.x: how bright)
//  6 a rib, its pulses running to the iris (uv.x along it; Param.x: how fast the light flows)
//  7 a ring girder and its running lamps (uv.x round it)
//  8 a mirror (moved in the vertex shader; uv: its corner; Param.x: how lit)
//  9 an iris blade (uv: its place on the blade; Normal: the way out of the sphere; Param.x: how lit its inside is)
// 10 plain colour (Color)
// 11 a lens tile (uv.x: how near the rim it is, uv.y: its number; Param.x: its heat), lit by its heat
// 12 the relay lens's frame (uv: across each face; Param.x: its heat)
// 13 a stream of plasma drawn off the star (uv.x along it, uv.y round it; Param.x: how strong, Param.y: how far it has run)
// 14 a sheath of the bolt (uv.y along it; Param.x: strength, .y: how sharp its edge, .z: a gain past 1 on Color)
// 15 the light falling into the lens (moved in the vertex shader; Param.y: how strong)
// 16 the bounce's shell of light, a unit sphere on its own origin (CamPos in its space; Param.x: how strong)
// 17 the stars streaking past (moved in the vertex shader; Param.z: how strong)
// 18 the dust and far stars' haze behind everything, on a cube round the camera
// 19 the picture's edges darkened (multiplied in; Param.x: how much)
uniform float Mode;
uniform float Time;
uniform vec3 CamPos;
uniform vec3 CamDir;
uniform float Exposure;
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

float fbm(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 5; i++) {
        v += a * vnoise(p);
        p = p * 2.03 + vec3(1.7, 9.2, 3.1);
        a *= 0.5;
    }
    return v;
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
    vec3 x = max(c, vec3(0.0)) * Exposure;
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
    if (mode == 1) {
        // the mesh's far side lies behind its near side: skip its noise (only clearly hidden pixels, so that neighbours agree)
        if (dot(pos, CamPos - pos) < -0.02) {
            discard;
        }
        vec3 d = unit(pos - CamPos);
        float b = dot(CamPos, d);
        float disc = b * b - (dot(CamPos, CamPos) - 1.0);
        float along = -b - sqrt(max(disc, 0.0));
        vec3 hit = CamPos + d * along;
        // how much star one pixel covers: finer detail fades in as it shrinks (taken before any pixel is thrown away)
        float foot = length(dFdx(hit)) * Param.y;
        if (disc < 0.0 || along < 0.0) {
            discard;
        }
        vec3 o = unit(hit);
        float t = Time;
        float nearK = 1.0 - smoothstep(0.0004, 0.002, foot);
        float midK = 1.0 - smoothstep(0.002, 0.012, foot);
        float big = fbm(o * 3.2 + vec3(0.0, t * 0.05, t * 0.04));
        float gran = fbm3(o * 21.0 + vec3(t * 0.22, 0.0, -t * 0.18));
        float g2 = fbm3(o * 85.0 + vec3(0.0, t * 0.5, 0.0)) * midK;
        float g3 = fbm3(o * 330.0 - vec3(t)) * nearK;
        float cells = smoothstep(0.34, 0.7, gran * 0.62 + g2 * 0.3 + g3 * 0.22 + 0.08 * (1.0 - midK));
        // dark lanes between the boiling cells (the zero lines of noise make a net), finer ones as the camera nears
        float lanes = smoothstep(0.80, 0.97, 1.0 - abs(vnoise(o * 46.0 + vec3(t * 0.12)) * 2.0 - 1.0)) * midK * 0.55
            + smoothstep(0.80, 0.97, 1.0 - abs(vnoise(o * 170.0 - vec3(t * 0.3)) * 2.0 - 1.0)) * nearK * 0.5;
        float sp = fbm(o * 1.5 + vec3(11.0));
        float spots = smoothstep(0.62, 0.70, sp);
        float pen = smoothstep(0.56, 0.62, sp) * (1.0 - spots);
        vec3 c = mix(vec3(0.42, 0.03, 0.012), vec3(0.95, 0.17, 0.035), smoothstep(0.25, 0.75, big));
        c = mix(c, vec3(1.15, 0.46, 0.16), cells * 0.62 * (0.45 + big));
        c *= (1.0 - 0.9 * spots) * (1.0 - 0.45 * pen) * (1.0 - 0.6 * lanes);
        c += vec3(2.2, 1.5, 1.0) * spow(fbm3(o * 6.0 + vec3(t * 0.2)), 7.0) * 1.1;
        float mu = max(dot(o, -d), 0.0);
        c *= 0.16 + 0.84 * spow(mu, 0.6);
        fragColor = vec4(grade(c * Param.x), 1.0);
    } else if (mode == 2) {
        float seed = seedOf(color);
        vec3 bary = vec3(uv, 1.0 - uv.x - uv.y);
        float edge = min(min(bary.x, bary.y), bary.z);
        float seam = 1.0 - smoothstep(0.0, 0.03, edge);
        vec3 n = unit(normal);
        vec3 v = unit(CamPos - pos);
        float facing = dot(n, v);
        vec3 c;
        if (facing > 0.0) {
            // the outside: dark plating, starlight round its outline, a few lit hatches
            float fres = spow(1.0 - abs(facing), 2.5);
            c = vec3(0.028, 0.026, 0.032) * (0.6 + 0.9 * seed) + vec3(0.9, 0.22, 0.12) * fres * 0.10;
            c += vec3(1.2, 0.5, 0.22) * step(0.975, seed) * step(0.3, fract(Time * 0.3 + seed * 7.0)) * (1.0 - smoothstep(0.08, 0.25, edge));
            c += vec3(0.9, 0.24, 0.1) * seam * 0.09;
        } else {
            // the inside: bare dark metal behind the mirrors
            c = vec3(0.045, 0.014, 0.011) * (0.5 + 0.7 * seed) * Param.x + vec3(0.02, 0.012, 0.012) * seam;
        }
        fragColor = vec4(grade(c), 1.0);
    } else if (mode == 3) {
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
    } else if (mode == 6) {
        float s = abs(uv.x - 0.5) * 2.0;
        float f = fract(s * 9.0 - Time * 0.35 * Param.x);
        float pulse = smoothstep(0.0, 0.04, f) * (1.0 - smoothstep(0.04, 0.22, f));
        fragColor = vec4(grade(vec3(0.05, 0.035, 0.035) + vec3(1.5, 0.75, 0.3) * pulse * (0.35 + 0.65 * Param.x * 0.5)), 1.0);
    } else if (mode == 7) {
        float lamp = step(0.9, fract(uv.x * 120.0 - Time * 0.25));
        fragColor = vec4(grade(vec3(0.04, 0.032, 0.035) + vec3(1.2, 0.42, 0.2) * lamp), 1.0);
    } else if (mode == 8) {
        float seed = seedOf(color);
        float frame = step(0.42, max(abs(uv.x), abs(uv.y)));
        vec3 v = unit(CamPos - pos);
        vec3 l = unit(-pos);
        vec3 n = unit(normal);
        if (dot(n, v) < 0.0) {
            fragColor = vec4(grade(vec3(0.012, 0.01, 0.012)), 1.0);
        } else {
            float glint = spow(dot(reflect(-l, n), v), 24.0);
            vec3 c = mix(vec3(0.16, 0.035, 0.015) * (0.4 + 0.6 * max(dot(n, l), 0.0)) * (0.5 + seed) + vec3(2.0, 1.0, 0.45) * glint * glint,
                vec3(0.02, 0.016, 0.02), frame);
            fragColor = vec4(grade(c * Param.x), 1.0);
        }
    } else if (mode == 9) {
        float line = step(0.9, fract(length(uv) * 9.0));
        vec3 c = dot(normal, CamPos - pos) > 0.0 ? vec3(0.035, 0.032, 0.04) + vec3(0.5, 0.14, 0.08) * line * 0.3
            : vec3(0.4, 0.09, 0.04) * Param.x * (0.6 + 0.4 * line);
        fragColor = vec4(grade(c), 1.0);
    } else if (mode == 10) {
        fragColor = vec4(grade(color.rgb), 1.0);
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
    } else if (mode == 13) {
        if (uv.x > Param.y) {
            discard;
        }
        float body = spow(abs(dot(unit(normal), unit(CamPos - pos))), 1.3);
        float flow = spow(fbm3(vec3(uv.x * 14.0 - Time * 2.6, uv.y * 3.0, 1.0)), 2.0) * 2.4;
        vec3 c = mix(vec3(1.0, 0.16, 0.06), vec3(1.5, 1.0, 0.75), flow * 0.5) * body * (0.25 + flow) * Param.x
            * smoothstep(0.0, 0.05, uv.x) * (0.5 + 0.5 * smoothstep(Param.y - 0.15, Param.y, uv.x));
        fragColor = vec4(grade(c * 1.1), 1.0);
    } else if (mode == 14) {
        float f = spow(abs(dot(unit(normal), unit(CamPos - pos))), Param.y);
        float flow = 0.7 + 0.3 * vnoise(vec3((uv.y - 0.5) * 2.0 - Time * 34.0, 1.0, 0.0));
        // a bolt passing the camera fades, or it becomes a wall of light
        float near = smoothstep(0.4, 3.0, distance(pos, CamPos));
        fragColor = vec4(grade(color.rgb * Param.z * f * flow * Param.x * near), 1.0);
    } else if (mode == 15) {
        vec3 c = mix(vec3(1.9, 1.5, 1.2), vec3(1.2, 0.25, 0.12), normal.y) * normal.x * Param.y * (1.0 - normal.y);
        fragColor = vec4(grade(c), 1.0);
    } else if (mode == 16) {
        float rim = spow(1.0 - abs(dot(unit(pos), unit(CamPos - pos))), 3.0);
        fragColor = vec4(grade(vec3(1.5, 0.9, 1.0) * (rim + 0.04) * Param.x), 1.0);
    } else if (mode == 17) {
        fragColor = vec4(grade(vec3(0.75, 0.82, 1.0) * normal.x * Param.z * (1.0 - normal.y * 0.7)), 1.0);
    } else if (mode == 18) {
        vec3 d = unit(pos - CamPos);
        float q = dot(d, normalize(vec3(0.25, 0.9, 0.35))) / 0.22;
        float band = exp(-q * q);
        float a = spow(fbm(d * 3.1), 3.0);
        float b = spow(fbm(d * 7.0 + vec3(5.0)), 2.0);
        fragColor = vec4(grade(vec3(1.0, 0.5, 0.55) * (0.012 + band * (0.05 + 0.5 * a) * (0.4 + b))), 1.0);
    } else if (mode == 19) {
        vec2 q = uv - 0.5;
        float f = clamp(1.0 - Param.x * dot(q, q) * 1.6, 0.0, 1.0);
        fragColor = vec4(f, f, f, 1.0);
    } else {
        fragColor = vec4(grade(color.rgb), 1.0);
    }
}
