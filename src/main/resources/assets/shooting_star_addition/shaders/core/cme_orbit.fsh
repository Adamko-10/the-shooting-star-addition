#version 150

// SA-04B the Proxima CME's film near Earth (client/proxima/ProximaCmeOrbit; Fable, 2026-12-17, task C3), the near-Earth half
// of the approved previz's cme.js. One program, a material per Mode. Earth, its clouds and its air are proxima_space's
// (modes 5, 6, 23, 7); what is drawn here goes round them. 3, 4 and 10 mean what they mean in proxima_space.fsh:
//  3 a soft round glow (uv across it; Color: its colour, Color.a: how strong; Param.x: a gain past 1), added
//  4 a band of light (uv.x across it, uv.y along it; Param.x: gain, Param.y: flowing noise along it), added
// 10 plain colour (Color)
// 30 the gate's metal, heating (the previz's frameMat): dark plating with lit seams near uv's edges, dull red, orange,
//    white-hot (Param.x: the heat 0 to 1); opaque
// 31 the gate's disc of plasma (uv: -1..1 across it; Param.x: how strong, Param.y: how hot), added
// 32 a beam's part (the previz's makeBeam: uv.y along it): Param.x: how strong, Param.y: which part (0 the white core, 1 the red
//    sheath, 2 the dark outer sheath), Param.z: its length; it fades where it passes the camera; added
// 33 the shock wave's shell of light, on a unit sphere on its own origin (Param.x: how strong), added
// 34 the CME's wave running over the Earth, on a sphere a hair over the clouds (Param.x: how far it has run from the spot, in
//    radians; Param.y: how strong), blended over the clouds
// 35 the auroras round both poles, on a sphere just over the clouds (Param.x: how strong), added
// The previz drew in linear light, then bloom and a tone curve; here the screen clips at 1, so what can pass 1 is toned here.
uniform float Mode;
uniform float Time;
uniform vec3 CamPos;
uniform vec4 Param;

in vec3 pos;
in vec2 uv;
in vec4 color;
in vec3 normal;

out vec4 fragColor;

// where the caster stands on Earth (ProximaCmeOrbit.SPOT, JumboCosmos.SPOT, proxima_space's PUSHED)
const vec3 SPOT = vec3(-0.62035, 0.62035, 0.48027);
// the auroras' magnetic axis: the previz's (0.12, 1, -0.08), turned into this scene as all its ways are (ProximaCmeOrbit.fromPreviz)
const vec3 MAGNETIC = vec3(0.13892, 0.98976, 0.03282);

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

float fbmThree(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 3; i++) {
        v += a * vnoise(p);
        p = p * 2.03 + vec3(1.7, 9.2, 3.1);
        a *= 0.5;
    }
    return v;
}

// pow of a negative number is undefined: clamp first
float spow(float x, float e) {
    return pow(max(x, 0.0), e);
}

// a filmic roll-off, so bright parts glow to white instead of clipping flat (proxima_space's)
vec3 tone(vec3 c) {
    return vec3(1.0) - exp(-c * 1.15);
}

// the previz's heat ramp: dark, dull red, orange, white-hot
vec3 heatCol(float h) {
    h = clamp(h, 0.0, 1.0);
    if (h < 0.33) {
        return mix(vec3(0.0), vec3(0.50, 0.035, 0.015), h / 0.33);
    }
    if (h < 0.66) {
        return mix(vec3(0.50, 0.035, 0.015), vec3(1.7, 0.5, 0.07), (h - 0.33) / 0.33);
    }
    return mix(vec3(1.7, 0.5, 0.07), vec3(3.0, 2.6, 2.1), (h - 0.66) / 0.34);
}

void main() {
    int mode = int(Mode + 0.5);
    vec3 view = normalize(CamPos - pos);
    if (mode == 3) {
        float r = length(uv * 2.0 - 1.0);
        float g = exp(-r * r * 14.0) * 0.55 + 0.45 * pow(max(0.0, 1.0 - r), 3.0);
        fragColor = vec4(color.rgb * color.a * g * Param.x, 1.0);
    } else if (mode == 4) {
        float across = 1.0 - abs(uv.x * 2.0 - 1.0);
        float k = spow(across, 1.6);
        if (Param.y > 0.0) {
            k *= 0.7 + 0.3 * vnoise(vec3(uv.y * Param.y - Time * 30.0, 0.0, 0.0));
        }
        fragColor = vec4(color.rgb * color.a * k * Param.x, 1.0);
    } else if (mode == 30) {
        float seam = min(step(0.46, abs(uv.x - 0.5)) + step(0.44, abs(uv.y - 0.5)), 1.0);
        float rim = 1.0 - abs(dot(normalize(normal), view));
        vec3 c = vec3(0.065, 0.06, 0.07) * (0.55 + 0.7 * rim) + vec3(0.9, 0.25, 0.3) * seam * 0.2;
        float h = Param.x * (0.92 + 0.1 * sin(uv.x * 9.0 + Time * 7.0) * sin(uv.y * 7.0 - Time * 5.0));
        c += heatCol(h) * (0.3 + 0.3 * (1.0 - seam));
        fragColor = vec4(tone(c), 1.0);
    } else if (mode == 31) {
        float r = length(uv);
        if (r > 1.0) {
            discard;
        }
        float a = atan(uv.y, uv.x);
        float tw = a + r * 5.0 - Time * (1.6 + 3.0 * Param.y);
        float sw = fbm(vec3(cos(tw) * 2.0, sin(tw) * 2.0, r * 3.0 - Time));
        float edge = smoothstep(1.0, 0.85, r);
        vec3 c = mix(vec3(0.85, 0.1, 0.22), vec3(1.4, 1.1, 1.0), spow(sw, 3.0) * 2.0 + Param.y * 0.5) * sw * edge * (0.25 + 0.75 * r)
            + vec3(1.6, 1.3, 1.1) * Param.y * smoothstep(0.35, 0.0, r) * 0.8;
        fragColor = vec4(tone(c * Param.x), 1.0);
    } else if (mode == 32) {
        int part = int(Param.y + 0.5);
        float facing = abs(dot(normalize(normal), view));
        vec3 tint = vec3(2.3, 2.0, 1.9);
        float f = spow(facing, 1.2);
        if (part == 1) {
            tint = vec3(1.3, 0.25, 0.3);
            f = spow(facing, 2.2);
        } else if (part == 2) {
            tint = vec3(0.45, 0.05, 0.12);
            f = spow(facing, 3.0);
        }
        float flow = 0.7 + 0.3 * vnoise(vec3(uv.y * Param.z * 2.0 - Time * 34.0, 1.0, 0.0));
        // a beam passing the camera fades, or it would become a wall of light
        float near = smoothstep(0.4, 3.0, distance(pos, CamPos));
        fragColor = vec4(tone(tint * f * flow * Param.x * near), 1.0);
    } else if (mode == 33) {
        float rim = spow(1.0 - abs(dot(normalize(pos), view)), 3.0);
        fragColor = vec4(tone(vec3(1.5, 0.9, 1.0) * (rim + 0.04) * Param.x), 1.0);
    } else if (mode == 34) {
        float dw = acos(clamp(dot(normalize(pos), SPOT), -1.0, 1.0)) - Param.x;
        float wv = exp(-dw * dw * 1800.0) + 0.35 * exp(-(dw + 0.07) * (dw + 0.07) * 2500.0)
            + 0.22 * smoothstep(-0.35, 0.0, dw) * step(dw, 0.0);
        wv *= Param.y;
        if (wv < 0.002) {
            discard;
        }
        // orange-red, not REPEL's cream. 2026-12-17 (Fable, C3, first run): it was clamped at full strength, a flat painted band in the
        // game (the previz's bloom hid that); now it thins out softly to both sides of a white-hot line
        vec3 hot = mix(vec3(2.2, 0.66, 0.28), vec3(3.4, 2.1, 1.35), smoothstep(0.9, 2.6, wv));
        fragColor = vec4(tone(hot), 1.0 - exp(-wv * 0.85));
    } else if (mode == 35) {
        vec3 o = normalize(pos);
        float la = abs(asin(clamp(dot(o, MAGNETIC), -1.0, 1.0)));
        float lon = atan(o.z, o.x);
        float mid = 1.21 - 0.07 * fbmThree(vec3(cos(lon) * 2.0, sin(lon) * 2.0, Time * 0.3)) - 0.07 * Param.x;
        float d = (la - mid) / 0.036;
        float ray = 0.35 + 1.3 * spow(fbmThree(vec3(cos(lon) * 22.0, sin(lon) * 22.0, Time * 0.8)), 1.6);
        float band = exp(-d * d) * ray;
        float red = exp(-(d + 1.5) * (d + 1.5) * 0.9) * ray * 0.35;
        fragColor = vec4(tone((vec3(0.10, 1.3, 0.45) * band + vec3(1.2, 0.10, 0.22) * red) * Param.x), 1.0);
    } else {
        fragColor = color;
    }
}
