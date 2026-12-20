#version 150

// SA-04B the Proxima CME's film near Earth (client/proxima/ProximaCmeOrbit; Fable, 2026-12-17, task C3), the near-Earth half
// of the approved previz's cme.js. One program, a material per Mode. Earth, its clouds, its air, the gate and the beams are
// proxima_space's (2026-12-17, round 3: SA-04A's own gate and beams, Adam: "use the same model for everything"); what is drawn
// here goes round them. 3 and 10 mean what they mean in proxima_space.fsh:
//  3 a soft round glow (uv across it; Color: its colour, Color.a: how strong; Param.x: a gain past 1), added
// 10 plain colour (Color)
// 33 the shock wave's shell of light, on a unit sphere on its own origin (Param.x: how strong), added
// 34 a wave running over the Earth, on a sphere a hair over the clouds (Centre: the point on Earth it runs out from, under the
//    gate or the caster's spot; Param.x: how far it has run from there, in radians; Param.y: how strong), blended over the clouds
// 35 the auroras round both poles, on a sphere just over the clouds (Param.x: how strong), added
// The previz drew in linear light, then bloom and a tone curve; here the screen clips at 1, so what can pass 1 is toned here.
uniform float Mode;
uniform float Time;
uniform vec3 CamPos;
uniform vec4 Param;
uniform vec3 Centre;

in vec3 pos;
in vec2 uv;
in vec4 color;
in vec3 normal;

out vec4 fragColor;

// the auroras' magnetic axis, a little off the turning axis (the previz's, as round 2 turned it into this scene)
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

void main() {
    int mode = int(Mode + 0.5);
    vec3 view = normalize(CamPos - pos);
    if (mode == 3) {
        float r = length(uv * 2.0 - 1.0);
        float g = exp(-r * r * 14.0) * 0.55 + 0.45 * pow(max(0.0, 1.0 - r), 3.0);
        fragColor = vec4(color.rgb * color.a * g * Param.x, 1.0);
    } else if (mode == 33) {
        float rim = spow(1.0 - abs(dot(normalize(pos), view)), 3.0);
        fragColor = vec4(tone(vec3(1.5, 0.9, 1.0) * (rim + 0.04) * Param.x), 1.0);
    } else if (mode == 34) {
        float dw = acos(clamp(dot(normalize(pos), normalize(Centre)), -1.0, 1.0)) - Param.x;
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
