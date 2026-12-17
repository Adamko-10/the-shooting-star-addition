#version 150

// SA-04B Proxima CME over the land (client/proxima/ProximaCmeHeavens), the previz's materials (RETURN/previz/C2b/src/cme.js,
// "the land"). One program, a material per Mode. pos is in blocks round the camera (the camera at the origin), so the line of
// sight is -pos. The previz draws in linear light and grades it with ACES and a 2.2 gamma; the game shows what it is given, so
// solid materials are graded here (display) and added light is rolled off softly (glow) instead of clipping.
//  3 a soft round glow (uv 0..1; Color: its colour and strength; Param.x: gain), added
//  4 a band of light (uv.x across, uv.y along; Param.x gain, Param.y flowing noise along it), added
// 10 plain colour (Color)
// 30 the previz's glow sprite (its GLOW texture; uv 0..1; Param.x gain), added: Proxima's core, halo and rays
// 31 the previz's ring sprite (RINGTEX), added: the ring round the star at the bounce, the ring off the gate
// 32 a soft dark disc laid over the sky (Color, Color.a: how much), blended: under the star, so that it reads by day
// 33 the gate's metal (frameMat: dark plates, lit seams, heat; Param.x: heat 0..1)
// 34 the gate's disc of plasma (uv -1..1; Param.x: how strong, Param.y: heat), added
// 35 the gate's shock wave, a shell of light bright where it is seen edge on (Param.x: how strong), added
// 36 the bolt: three nested beams, white core, red sheath, dark red haze (uv.x across, uv.y along 0..1; Param.x), added
// 37 the pillar's streaked sheath, 38 its white-hot core (uv.y 1 at the gate, 0 at the mark; Param.x: how far down it has
//    come, Param.y: how strong), added; both fade out within 12 blocks of the camera, so it can be stood in
// 39 the wall of fire (uv.x round it, uv.y up it; Param.x: how strong), blended
// 40 the burning band on the ground at the wall's foot (uv.y -1..1 across its 40 blocks; Param.x), added
// 41 the gate's shock wave on the land: a low wall of white air (uv.x round it, uv.y up it; Param.x: how strong), blended
// 42 the smoke lying inside the wall of fire (uv: blocks from the mark / 60; Param.x: how thick, Param.y: cleared this far
//    from the camera, Param.z: the bowl's radius, both / 60), blended
// Paint > 0.5: solids are drawn black (the card of light painted for a shader pack, where they only hide what is behind)
uniform float Mode;
uniform float Time;
uniform float Paint;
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

// the previz's heat colour: dark, dull red, orange, white-hot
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
    } else if (mode == 33) {
        if (Paint > 0.5) {
            fragColor = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
        float seam = min(step(0.46, abs(uv.x - 0.5)) + step(0.44, abs(uv.y - 0.5)), 1.0);
        float rim = 1.0 - facing;
        vec3 c = vec3(0.065, 0.06, 0.07) * (0.55 + 0.7 * rim) + vec3(0.9, 0.25, 0.3) * seam * 0.2;
        c += heatCol(Param.x * (0.92 + 0.1 * sin(uv.x * 9.0 + Time * 7.0) * sin(uv.y * 7.0 - Time * 5.0))) * (0.3 + 0.3 * (1.0 - seam));
        fragColor = vec4(display(c), 1.0);
    } else if (mode == 34) {
        float r = length(uv);
        float a = atan(uv.y, uv.x + 0.000001);
        float tw = a + r * 5.0 - Time * (1.6 + 3.0 * Param.y);
        float sw = fbm(vec3(cos(tw) * 2.0, sin(tw) * 2.0, r * 3.0 - Time));
        float edge = 1.0 - smoothstep(0.85, 1.0, r);
        vec3 c = mix(vec3(0.85, 0.1, 0.22), vec3(1.4, 1.1, 1.0), spow(sw, 3.0) * 2.0 + Param.y * 0.5) * sw * edge * (0.25 + 0.75 * r)
            + vec3(1.6, 1.3, 1.1) * Param.y * (1.0 - smoothstep(0.0, 0.35, r)) * 0.8;
        fragColor = light(c * Param.x);
    } else if (mode == 35) {
        float rim = spow(1.0 - facing, 3.0);
        fragColor = light(vec3(1.5, 0.9, 1.0) * (rim + 0.04) * Param.x);
    } else if (mode == 36) {
        // across the outer beam (radius 7 times the core's); each beam is a cylinder seen from the side, both its faces lit
        float x = abs(uv.x * 2.0 - 1.0);
        float xc = x * 7.0;
        float xs = x * 7.0 / 3.6;
        float core = spow(sqrt(max(1.0 - xc * xc, 0.0)), 1.2);
        float sheath = spow(sqrt(max(1.0 - xs * xs, 0.0)), 2.2);
        float haze = spow(sqrt(max(1.0 - x * x, 0.0)), 3.0);
        float flow = 0.7 + 0.3 * vnoise(vec3(uv.y * 2.0 - 1.0 - Time * 34.0, 1.0, 0.0));
        float near = smoothstep(0.4, 3.0, length(pos));
        vec3 c = vec3(2.3, 2.0, 1.9) * core + vec3(1.3, 0.25, 0.3) * sheath + vec3(0.45, 0.05, 0.12) * haze;
        fragColor = light(c * 2.0 * flow * near * Param.x);
    } else if (mode == 37) {
        float along = 1.0 - uv.y;
        if (along > Param.x) {
            discard;
        }
        float streak = spow(fbm(vec3(uv.x * 22.0, along * 9.0 - Time * 2.4, 0.0)), 2.0);
        float body = 0.35 + spow(1.0 - facing, 1.2);
        float head = smoothstep(Param.x - 0.06, Param.x, along);
        float near = smoothstep(4.0, 12.0, length(pos));
        vec3 c = mix(vec3(1.5, 0.12, 0.2), vec3(2.6, 2.0, 1.6), head) * (0.25 + 2.4 * streak) * body * smoothstep(0.0, 0.04, along);
        fragColor = light(c * Param.y * near);
    } else if (mode == 38) {
        float along = 1.0 - uv.y;
        if (along > Param.x) {
            discard;
        }
        float f = spow(facing, 1.3);
        float flow = 0.75 + 0.5 * vnoise(vec3(along * 46.0 - Time * 16.0, uv.x * 8.0, 0.0));
        float near = smoothstep(4.0, 12.0, length(pos));
        vec3 c = vec3(2.6, 2.2, 2.0) * f * flow * (1.0 + 1.5 * smoothstep(Param.x - 0.05, Param.x, along));
        fragColor = light(c * Param.y * near);
    } else if (mode == 39) {
        float h = uv.y;
        float n1 = fbm(vec3(uv.x * 70.0, h * 3.0 - Time * 1.6, Time * 0.4));
        float n2 = fbm3(vec3(uv.x * 220.0, h * 9.0 - Time * 4.0, 2.0));
        // 2026-12-17 (Fable, C3, fourth run): the last stretch of the circle runs into its first: there was a nick where they met
        float seam = smoothstep(0.97, 1.0, uv.x);
        if (seam > 0.0) {
            n1 = mix(n1, fbm(vec3((uv.x - 1.0) * 70.0, h * 3.0 - Time * 1.6, Time * 0.4)), seam);
            n2 = mix(n2, fbm3(vec3((uv.x - 1.0) * 220.0, h * 9.0 - Time * 4.0, 2.0)), seam);
        }
        float top = 0.55 + 0.4 * n1;
        float a = (1.0 - smoothstep(top - 0.12, top, h)) * Param.x;
        if (a < 0.01) {
            discard;
        }
        vec3 smoke = vec3(0.05, 0.02, 0.025);
        vec3 fire = vec3(2.2, 0.75, 0.16);
        vec3 hot = vec3(2.6, 1.9, 1.3);
        float crown = smoothstep(top - 0.34, top - 0.05, h);
        float foot = 1.0 - smoothstep(0.0, 0.16, h);
        vec3 c = mix(smoke, fire, crown * (0.4 + 0.9 * n2));
        c = mix(c, hot, foot * (0.5 + 0.5 * n2));
        fragColor = vec4(display(c), clamp(a * (0.82 + 0.18 * n1), 0.0, 1.0));
    } else if (mode == 40) {
        float d = uv.y * 2.0;
        float wg = exp(-d * d) * Param.x;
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
    } else if (mode == 42) {
        // 2026-12-17 (Fable, C3, second run): dark rolling smoke, the molten bowl glowing up through it
        float r = length(uv);
        vec3 q = vec3(uv * 1.5, Time * 0.35);
        float n = fbm(q + 0.35 * vec3(fbm3(q * 2.1), fbm3(q * 2.1 + vec3(5.2, 1.3, 2.8)), 0.0));
        // the same a step toward the light in the middle: billows lit on that side
        float n2 = fbm3(q + vec3(-0.16 * uv / max(r, 0.2), 0.0));
        float a = Param.x * (Param.y > 0.0 ? smoothstep(Param.y - 1.4, Param.y, length(pos) / 60.0 + 1.6 * (n - 0.5)) : 1.0);
        // not as a ceiling right over someone standing in it
        a *= smoothstep(25.0, 80.0, length(pos));
        if (a < 0.01) {
            discard;
        }
        float lit = exp(-r * r / max(Param.z * Param.z, 0.01) * 1.1);
        float side = clamp(0.5 + 3.0 * (n - n2), 0.0, 1.0);
        vec3 c = mix(vec3(0.010, 0.005, 0.006), vec3(0.060, 0.026, 0.022), smoothstep(0.3, 0.7, n) * (0.4 + 0.6 * side));
        // where it is thin, the molten rock under it
        c += vec3(1.5, 0.38, 0.07) * lit * spow(1.0 - smoothstep(0.26, 0.52, n), 1.5);
        c += vec3(0.20, 0.06, 0.025) * side * (0.25 + lit);
        fragColor = vec4(display(c), clamp(a, 0.0, 1.0));
    } else {
        fragColor = color;
    }
}
