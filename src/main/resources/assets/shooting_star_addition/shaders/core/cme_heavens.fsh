#version 330
#extension GL_ARB_separate_shader_objects : require

// SA-04B Proxima CME over the land (client/proxima/ProximaCmeHeavens).
layout(std140) uniform CmeHeavensScene {
    mat4 ModelViewMat;
    mat4 ModelMat;
    vec4 ModeTimeFar;
    vec4 Param;
};
#define Mode ModeTimeFar.x
#define Time ModeTimeFar.y
#define Far ModeTimeFar.z

layout(location = 0) in vec3 pos;
layout(location = 1) in vec2 uv;
layout(location = 2) in vec4 color;
layout(location = 3) in vec3 normal;

layout(location = 0) out vec4 fragColor;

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

// the previz's grade: ACES, then the 2.2 gamma of its screen
vec3 display(vec3 c) {
    vec3 x = max(c, vec3(0.0));
    vec3 a = clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
    return pow(a, vec3(1.0 / 2.2));
}

// added light rolled off softly: what the previz's bloom and grade make of it, never past white
vec3 glow(vec3 c) {
    return vec3(1.0) - exp(-max(c, vec3(0.0)));
}

// the same with an alpha of its own: none where there is no light. With Fabulous graphics this is drawn into a layer laid over the world by its
// alpha, and a full one made black squares of every glow
vec4 light(vec3 c) {
    vec3 g = glow(c);
    return vec4(g, clamp(max(g.r, max(g.g, g.b)) * 0.12, 0.0, 1.0));
}

// the previz's sprite textures, by the distance from the middle (0..1)
float glowTex(float r) {
    if (r < 0.18) {
        return mix(1.0, 0.55, r / 0.18);
    }
    if (r < 0.45) {
        return mix(0.55, 0.12, (r - 0.18) / 0.27);
    }
    return mix(0.12, 0.0, clamp((r - 0.45) / 0.55, 0.0, 1.0));
}

float ringTex(float r) {
    if (r < 0.78 || r >= 1.0) {
        return 0.0;
    }
    if (r < 0.92) {
        return (r - 0.78) / 0.14;
    }
    if (r < 0.97) {
        return mix(1.0, 0.35, (r - 0.92) / 0.05);
    }
    return mix(0.35, 0.0, (r - 0.97) / 0.03);
}

vec3 unit(vec3 v) {
    return v / max(length(v), 0.000001);
}

void main() {
    int mode = int(Mode + 0.5);
    vec3 n = unit(normal);
    vec3 view = unit(-pos);
    float facing = abs(dot(n, view));
    if (mode == 3) {
        float r = length(uv * 2.0 - 1.0);
        float g = exp(-r * r * 14.0) * 0.55 + 0.45 * pow(max(0.0, 1.0 - r), 3.0);
        fragColor = light(color.rgb * color.a * g * Param.x);
    } else if (mode == 4) {
        float across = 1.0 - abs(uv.x * 2.0 - 1.0);
        float k = spow(across, 1.6);
        if (Param.y > 0.0) {
            k *= 0.7 + 0.3 * vnoise(vec3(uv.y * Param.y - Time * 30.0, 0.0, 0.0));
        }
        fragColor = light(color.rgb * color.a * k * Param.x);
    } else if (mode == 30) {
        float r = length(uv * 2.0 - 1.0);
        fragColor = light(color.rgb * color.a * glowTex(r) * Param.x);
    } else if (mode == 31) {
        float r = length(uv * 2.0 - 1.0);
        fragColor = light(color.rgb * color.a * ringTex(r) * Param.x);
    } else if (mode == 32) {
        float r = length(uv * 2.0 - 1.0);
        float a = color.a * exp(-r * r * 3.0) * (1.0 - smoothstep(0.75, 1.0, r));
        fragColor = vec4(color.rgb, a);
    } else if (mode == 35) {
        float rim = spow(1.0 - facing, 3.0);
        fragColor = light(vec3(1.5, 0.9, 1.0) * (rim + 0.04) * Param.x);
    } else if (mode == 39) {
        // 2026-12-18 (Fable, C3, round 4; Adam: "too much smoke", his pick "Clean blast like SA-04A"): SA-04A's shock wall (ProximaFx.shockWave:
        // white-hot at its foot, crimson up its lower half, fading out at its crest), bigger, a bright line along the land, nothing dark in it
        float h = (uv.y - Param.y) / max(1.0 - Param.y, 0.01);
        float n1 = fbm3(vec3(uv.x * 160.0, h * 4.0 - Time * 3.0, Time * 0.5));
        // (the last stretch of the circle runs into its first, as before)
        float seam = smoothstep(0.97, 1.0, uv.x);
        if (seam > 0.0) {
            n1 = mix(n1, fbm3(vec3((uv.x - 1.0) * 160.0, h * 4.0 - Time * 3.0, Time * 0.5)), seam);
        }
        float top = 0.78 + 0.22 * n1;
        float body = (1.0 - smoothstep(top * 0.4, top, h)) * smoothstep(-0.04, 0.0, h);
        // (2026-12-18, first run: seen through, as SA-04A's; it was a solid white band half its height up)
        vec3 c = mix(vec3(3.0, 2.5, 2.0), vec3(2.2, 0.42, 0.68), smoothstep(0.0, 0.16, h)) * body * (0.65 + 0.55 * n1) * 0.5;
        c += vec3(3.0, 2.8, 2.6) * exp(-h * h * 900.0) * 1.6;
        fragColor = light(c * Param.x);
    } else if (mode == 40) {
        // (2026-12-18, round 4 review: one-sided, as SA-04A's band, which lies only behind its wall: ahead of it (uv.y > 0) it is gone within
        // a few blocks, so no orange glows on land the wall has not reached yet; behind it as before)
        float d = uv.y * 2.0;
        float wg = (uv.y > 0.0 ? exp(-pow(uv.y * 5.0, 2.0)) : exp(-d * d)) * Param.x;
        fragColor = light(vec3(2.6, 0.9, 0.25) * wg * 0.8);
    } else if (mode == 41) {
        // 2026-12-17 (Fable, C3): the previz's shockLand, thick at its foot and ragged at its top, dust in it
        float n = fbm(vec3(uv.x * 90.0, uv.y * 2.5 - Time * 2.0, Time * 0.7));
        // (its ends joined too, as the wall of fire's)
        float seam = smoothstep(0.97, 1.0, uv.x);
        if (seam > 0.0) {
            n = mix(n, fbm(vec3((uv.x - 1.0) * 90.0, uv.y * 2.5 - Time * 2.0, Time * 0.7)), seam);
        }
        float a = (1.0 - smoothstep(0.0, 0.35 + 0.65 * n, uv.y)) * Param.x;
        if (a < 0.01) {
            discard;
        }
        fragColor = vec4(display(mix(vec3(1.25, 1.12, 1.1), vec3(0.75, 0.62, 0.52), n)), clamp(a, 0.0, 1.0));
    } else if (mode == 43) {
        // 2026-12-18 (Fable, C3, round 4): the white-hot dome at the mark, boiling, its rim pink-orange; bursting, it thins to its rim and goes
        float rim = spow(1.0 - facing, 2.0);
        float boil = fbm3(n * 4.0 + vec3(0.0, -Time * 2.5, Time * 0.8));
        vec3 c = mix(vec3(3.0, 2.6, 2.2) * (0.7 + 0.5 * boil), vec3(2.4, 0.9, 0.55) * (0.8 + 0.6 * boil), rim) * (0.6 + 0.8 * rim);
        c *= mix(1.0, 1.6 * rim, clamp(Param.y - 1.0, 0.0, 1.0));
        fragColor = light(c * Param.x);
    } else if (mode == 44) {
        // 2026-12-18 (Fable, C3, round 4): the bowl white-hot cooling to orange, the char round it dull red, both fading; only behind the wall
        float r = length(uv);
        float k = fbm3(vec3(uv * 5.0, Param.y * 0.15));
        float cool = exp(-Param.y / 3.0);
        float inBowl = 1.0 - smoothstep(0.88, 1.04, r);
        float inChar = (1.0 - smoothstep(Param.z * 0.85, Param.z, r)) * (1.0 - inBowl);
        vec3 molten = mix(vec3(2.2, 0.55, 0.1), vec3(3.0, 2.5, 2.0), cool * (1.0 - r * r));
        vec3 c = molten * inBowl * exp(-Param.y / 9.0) * (0.7 + 0.6 * k) + vec3(1.1, 0.16, 0.05) * inChar * exp(-Param.y / 5.0) * (0.4 + 0.9 * k);
        c *= 1.0 - smoothstep(Param.w - 0.15, Param.w, r);
        fragColor = light(c * Param.x);
    } else if (mode == 45) {
        // 2026-12-18 (Fable, C3, round 4): aurora curtains, the CME's own: a bright green foot, pink higher up, rays running up them, gone at
        // their tops and their ends
        float q = fract(uv.x);
        float ends = smoothstep(0.0, 0.3, q) * (1.0 - smoothstep(0.7, 1.0, q));
        float rays = 0.35 + 0.65 * fbm3(vec3(uv.x * 26.0, uv.y * 1.5 - Time * 0.6, Time * 0.2));
        float body = smoothstep(0.0, 0.05, uv.y) * (1.0 - smoothstep(0.5, 1.0, uv.y));
        float edge = exp(-(uv.y - 0.06) * (uv.y - 0.06) * 200.0);
        vec3 green = vec3(0.25, 1.7, 0.7);
        vec3 c = mix(green, vec3(1.5, 0.35, 1.0), smoothstep(0.2, 0.7, uv.y)) * body * rays * 0.8 + green * edge * rays * 1.4;
        fragColor = light(c * ends * color.r * Param.x * 0.6);
    } else {
        fragColor = color;
    }
}
