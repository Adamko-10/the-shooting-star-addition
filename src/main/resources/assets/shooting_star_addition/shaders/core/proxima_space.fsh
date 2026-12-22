#version 330
#extension GL_ARB_separate_shader_objects : require

// SA-04 Proxima's film, its space and Earth shots (client/proxima/ProximaCosmos). One program, a material per Mode:
//  0 the deep-space backdrop (Param.x: the red nebula, Param.y: how many stars, Param.z: the warp, the stars drawn out
//    into streaks away from where the camera heads, SunDir), a cube round the camera
//  1 Proxima Centauri's surface: great convection cells swirling, fine granules boiling in them, starspots with dark
//    cores and grey rims, bright faculae, darker toward its limb with a thin hot rim (Param.x: how bright)
//    2026-12-17 (Fable, C3), for SA-04B's film only: Param.z: how far it is squeezed (proxima_space.vsh; SunDir: the axis),
//    Param.w: finer granules where the camera skims it. Both 0 for SA-04A: its star stays as it was
//  2 the Dyson sphere's panels (uv: the corner weights, for the glowing seams; Color.r: each panel's own number)
//    2026-12-17 (Fable, C3), for SA-04B's windup only: Param.x: the strain opening the seams, Param.y: the inside going dark
//    with the star. Both 0 for SA-04A
//  3 a soft round glow (uv across it; Color: its colour, Color.a: how strong; Param.x: a gain past 1), added
//  4 a band of light (uv.x across it, uv.y along it; Param.x: gain, Param.y: flowing noise along it, Param.z: dashes
//    along it), added
//  5 Earth (Sampler0: earth_day, Sampler1: earth_detail, art/make_earth.sh; SunDir; Param.x: the relief), 6 its clouds
//    (Sampler1), 7 its air, added
// (the spheres, the star's and Earth's, sit on the scene's origin: their normal is their position)
//  8 the gate's disc of plasma (uv: -1..1 across it; Param.x: how strong), added
// 10 plain colour (Color), 11 a lens tile (uv across it; Param.x: its charge)
// 12 a lit body on its own origin (SA-03A Roche's ice world, the Moon; see the branch below)
// 20 SA-03B JuMBO's film (client/jumbo/JumboCosmos): the gas giant, a unit sphere on its own origin (see its branch)
//    (2026-12-16, L1: Param.z from 2 to 3, its colour coming back from the side that faces Earth)
// 22 JuMBO's air seen edge on, on a shell a little bigger than it (Param.x: gain, Param.y: how frozen it is), added
// 23 Earth's clouds shoved out into a ring by LET IT PASS's push (client/jumbo/JumboPassCosmos; see its branch)
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
layout(std140) uniform ProximaScene {
    mat4 ModelViewMat;
    vec4 CameraTime;
    vec4 SunMode;
    vec4 Param;
};
#define CamPos CameraTime.xyz
#define Time CameraTime.w
#define SunDir SunMode.xyz
#define Mode SunMode.w

layout(location = 0) in vec3 pos;
layout(location = 1) in vec2 uv;
layout(location = 2) in vec4 color;
layout(location = 3) in vec3 normal;
// the unit sphere's own point (only the squeezed star reads it)
layout(location = 4) in vec3 sphere;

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

// a filmic roll-off, so bright parts glow to white instead of clipping flat
vec3 tone(vec3 c) {
    return vec3(1.0) - exp(-c * 1.15);
}

// added light for the modes drawn in the world too (3, 4, 8). With Fabulous graphics they land in the particle layer, which
// the game lays over the world as world * (1 - alpha) + light, skipping every pixel whose alpha is 0 (its transparency.fsh):
// a full alpha blacks out the whole quad, none loses the light. So the least alpha an 8-bit layer can hold, and only where
// the light itself is enough to show in it. Everywhere else this alpha is not read
vec4 added(vec3 c) {
    float brightest = max(c.r, max(c.g, c.b));
    return vec4(c, brightest >= 0.5 / 255.0 ? 1.0 / 255.0 : 0.0);
}

// one layer of stars on the sky: a star in some cells of a grid round the camera
vec3 stars(vec3 d, float scale, float density, float size) {
    vec3 p = d * scale;
    vec3 cell = floor(p);
    if (hash31(cell) > density) {
        return vec3(0.0);
    }
    vec3 at = cell + vec3(hash31(cell + 17.1), hash31(cell + 31.7), hash31(cell + 53.3)) * 0.6 + 0.2;
    float b = hash31(cell + 7.7);
    float glow = smoothstep(size, 0.0, length(p - at)) * (0.3 + 1.6 * b * b * b);
    vec3 tint = b > 0.85 ? vec3(0.7, 0.8, 1.0) : (b < 0.15 ? vec3(1.0, 0.75, 0.6) : vec3(1.0));
    return tint * glow;
}

// where the push was made on the Earth (JumboCosmos.SPOT)
const vec3 PUSHED = vec3(-0.62035, 0.62035, 0.48027);

// how thick Earth's clouds are at n (2026-12-16, Fable, L1) once everything round the spot has been shoved outward: the
// picture is read where this bit of cloud came from, nearer the spot (what lay inside the hole, Param.x in radians, is
// squeezed into the ring round it), turned a little by the swirl (Param.w). st: the picture's place at at, which it is
// read beside (the mesh is turned under the picture, so only the difference in longitude counts)
float pushedClouds(vec3 n, vec3 at, vec2 st, float lod) {
    float hole = max(Param.x, 0.0001);
    float away = acos(clamp(dot(n, PUSHED), -1.0, 1.0));
    vec3 out1 = normalize(n - PUSHED * dot(n, PUSHED) + vec3(0.00001));
    vec3 side = cross(PUSHED, out1);
    float reach = hole * 2.4;
    float from = away < hole ? 0.0 : (away < reach ? reach * (away - hole) / (reach - hole) : away);
    from *= 1.0 + 0.5 * Param.w * exp(-away * 4.0);
    float turn = Param.w * exp(-away * 3.2);
    vec3 m = PUSHED * cos(from) + (out1 * cos(turn) + side * sin(turn)) * sin(from);
    float lon = atan(m.z, -m.x) - atan(at.z, -at.x);
    vec2 place = vec2(st.x + lon / 6.2831853, acos(clamp(m.y, -1.0, 1.0)) / 3.14159265);
    float c = smoothstep(0.02, 0.95, textureLod(Sampler1, place, lod).a);
    // the sky over the spot is overcast, so that there is something to blow away
    c = max(c, smoothstep(1.05, 0.2, away) * smoothstep(0.36, 0.68, fbm(m * 7.0)) * (0.7 + 0.5 * fbm(m * 31.0)));
    c *= smoothstep(hole * 0.94, hole * 1.04, away);
    float wall = (away - hole * 1.14) / (hole * 0.16 + 0.01);
    return clamp(c * (1.0 + 1.5 * exp(-wall * wall)), 0.0, 1.25);
}

void main() {
    int mode = int(Mode + 0.5);
    vec3 view = normalize(CamPos - pos);
    if (mode == 0) {
        vec3 d = normalize(pos - CamPos);
        float a = pow(fbm(d * 2.6), 3.0);
        float b = pow(fbm(d * 1.3 + 5.0), 2.0);
        vec3 c = (vec3(0.10, 0.018, 0.04) * a * 1.4 + vec3(0.03, 0.02, 0.07) * b * 1.1) * Param.x;
        float w = Param.z;
        if (w > 0.001) {
            // the warp: each pixel gathers the stars lying between it and the heading, so each star is drawn out into a
            // streak running away from the heading (longer to the sides), its tail fading; a cold glow round the tunnel
            vec3 ahead = normalize(SunDir);
            vec3 side = d - ahead * dot(d, ahead);
            vec3 streak = vec3(0.0);
            for (int i = 0; i < 14; i++) {
                float k = float(i) / 13.0;
                vec3 dd = normalize(d - side * k * w * 0.45);
                streak += (stars(dd, 340.0, 0.09 * Param.y, 0.32) + stars(dd, 120.0, 0.03 * Param.y, 0.22) * 1.3) * (1.0 - k);
            }
            c += streak * (0.35 + 0.25 * w) * vec3(0.85, 0.9, 1.0);
            c += vec3(0.25, 0.3, 0.55) * w * 0.12 * smoothstep(0.2, 1.0, length(side));
        } else {
            c += stars(d, 340.0, 0.09 * Param.y, 0.32);
            c += stars(d, 120.0, 0.03 * Param.y, 0.22) * 1.3;
        }
        fragColor = vec4(c, 1.0);
    } else if (mode == 1) {
        vec3 n = normalize(Param.z > 0.0 ? sphere : pos);
        float slow = Time * 0.05;
        // the great convection cells, their flow swirled by a warp of the space they're drawn in
        vec3 q = n * 2.2;
        vec3 flow = vec3(fbm(q + vec3(0.0, slow, 0.0)), fbm(q + vec3(5.2, 1.3 - slow, 2.8)), fbm(q + vec3(1.7, 9.2, slow)));
        float big = fbm(n * 3.0 + flow * 1.8 + slow);
        // the granules boiling inside them: bright cell tops, darker lanes between
        float g1 = fbm(n * 19.0 + flow * 0.7 + vec3(Time * 0.15, 0.0, -Time * 0.12));
        float g2 = fbm(n * 46.0 + vec3(-Time * 0.3, Time * 0.25, 0.0));
        float granules = smoothstep(0.4, 0.72, g1) * 0.7 + smoothstep(0.45, 0.78, g2) * 0.3;
        // starspots: a dark core, a grey rim, bright faculae just round them
        float spot = fbm(n * 1.6 + 11.0 + flow * 0.15);
        float penumbra = smoothstep(0.6, 0.655, spot);
        float umbra = smoothstep(0.665, 0.705, spot);
        float faculae = smoothstep(0.54, 0.6, spot) * (1.0 - penumbra);
        vec3 c = mix(vec3(0.5, 0.04, 0.015), vec3(1.0, 0.27, 0.06), smoothstep(0.25, 0.75, big));
        c = mix(c, vec3(1.0, 0.6, 0.3), granules * 0.55 * (0.4 + big));
        c += vec3(1.0, 0.45, 0.18) * faculae * 0.5;
        c *= 1.0 - 0.5 * penumbra - 0.45 * umbra;
        // darker toward the limb, then a thin hot rim (the chromosphere)
        // 2026-12-17 (Fable, C3): a squeezed star's limb is its new outline's; where a pixel holds a hair of it, finer granules
        float mu = clamp(dot(Param.z > 0.0 ? normalize(normal) : n, view), 0.0, 1.0);
        float foot = length(dFdx(pos));
        if (Param.w > 0.0) {
            float nearK = 1.0 - smoothstep(0.0006, 0.004, foot);
            c *= 1.0 + Param.w * nearK * (1.5 * (fbm(n * 150.0 + vec3(Time * 0.5)) - 0.47) + 0.9 * (fbm(n * 420.0 - vec3(Time * 0.8)) - 0.47));
        }
        c *= 0.22 + 0.78 * pow(mu, 0.5);
        c += vec3(1.0, 0.22, 0.08) * pow(1.0 - mu, 7.0) * 0.9;
        fragColor = vec4(tone(c * Param.x), 1.0);
    } else if (mode == 2) {
        float edge = min(min(uv.x, uv.y), 1.0 - uv.x - uv.y);
        float seam = 1.0 - smoothstep(0.0, 0.028, edge);
        float seed = color.r;
        vec3 n = normalize(normal);
        float facing = dot(n, view);
        vec3 c;
        if (facing > 0.0) {
            // the outside: dark plating, a rim of starlight round the shell's outline, a few lit hatches
            float fres = pow(1.0 - abs(facing), 2.5);
            c = vec3(0.03, 0.028, 0.034) * (0.6 + 0.9 * seed) + vec3(0.9, 0.22, 0.12) * fres * 0.12;
            float hatch = step(0.965, seed) * step(0.3, fract(Time * 0.3 + seed * 7.0));
            c += vec3(1.4, 0.55, 0.25) * hatch * (1.0 - smoothstep(0.08, 0.25, edge));
        } else {
            // the inside, lit by the star: each panel split into smaller plates (their own seams), each plate its own
            // shade of heat-stained metal with grime over it, a few venting a hot glow, starlight glancing off edge-on
            vec3 bary = vec3(uv.x, uv.y, 1.0 - uv.x - uv.y);
            vec3 sub = fract(bary * 4.0);
            float subEdge = min(min(sub.x, sub.y), sub.z);
            float subSeam = 1.0 - smoothstep(0.0, 0.07, subEdge);
            vec3 cell = floor(bary * 4.0);
            float shade = hash31(cell + vec3(seed * 37.0, seed * 11.0, 3.0));
            float grime = fbm(pos * 16.0);
            c = mix(vec3(0.28, 0.06, 0.03), vec3(0.85, 0.24, 0.08), shade) * (0.55 + 0.7 * grime);
            c *= 1.0 - 0.65 * subSeam;
            float vent = step(0.9, hash31(cell * 1.7 + vec3(seed * 13.0))) * (0.7 + 0.3 * sin(Time * 2.5 + shade * 20.0));
            c += vec3(1.5, 0.6, 0.22) * vent * smoothstep(0.08, 0.3, subEdge);
            c += vec3(1.0, 0.4, 0.16) * pow(1.0 - abs(facing), 4.0) * 0.5;
            // 2026-12-17 (Fable, C3): dark as the CME's star caves in
            c *= 1.0 - 0.93 * Param.y;
        }
        c += vec3(1.2, 0.32, 0.12) * seam * (0.35 + 0.2 * sin(Time * 1.7 + seed * 30.0)) * (1.0 - Param.y);
        // 2026-12-17 (Fable, C3): the CME's windup straining the seams open, more light through them
        c += vec3(1.6, 0.62, 0.3) * (seam + 0.25 * (1.0 - smoothstep(0.0, 0.10, edge))) * Param.x;
        fragColor = vec4(tone(c), 1.0);
    } else if (mode == 3) {
        float r = length(uv * 2.0 - 1.0);
        float g = exp(-r * r * 14.0) * 0.55 + 0.45 * pow(max(0.0, 1.0 - r), 3.0);
        fragColor = added(color.rgb * color.a * g * Param.x);
    } else if (mode == 4) {
        float across = 1.0 - abs(uv.x * 2.0 - 1.0);
        float k = pow(across, 1.6);
        if (Param.y > 0.0) {
            k *= 0.7 + 0.3 * vnoise(vec3(uv.y * Param.y - Time * 30.0, 0.0, 0.0));
        }
        if (Param.z > 0.0) {
            k *= step(0.82, fract(uv.y * Param.z - Time * 0.6));
        }
        fragColor = added(color.rgb * color.a * k * Param.x);
    } else if (mode == 5) {
        // Sampler0: the day side (rgb) and its water (a); Sampler1: the land's relief (rg), city lights (b), clouds (a)
        vec3 n = normalize(pos);
        vec4 surface = texture(Sampler0, uv);
        vec4 detail = texture(Sampler1, uv);
        float water = surface.a;
        // the relief: the normal map's slopes along east and north, on land only (Param.x: how strong)
        vec3 east = normalize(vec3(n.z, 0.0, -n.x) + vec3(0.00001, 0.0, 0.0));
        vec3 north = cross(n, east);
        vec2 slope = (detail.rg * 2.0 - 1.0) * (1.0 - water) * Param.x;
        vec3 nb = normalize(n + east * slope.x + north * slope.y);
        float ndl = dot(n, SunDir);
        float dayside = smoothstep(-0.15, 0.2, ndl);
        // sunlight on the ground, a little sky light, and under the clouds a touch of their shade
        vec3 c = surface.rgb * (1.3 * max(dot(nb, SunDir), 0.0) + 0.1 * dayside) * (1.0 - 0.18 * detail.a * dayside);
        // the sun's glint on the water: a sharp core in a broad sheen
        vec3 h = normalize(SunDir + view);
        float nh = max(dot(n, h), 0.0);
        c += vec3(1.0, 0.94, 0.84) * (pow(nh, 1500.0) * 1.1 + pow(nh, 70.0) * 0.06) * water * dayside;
        // the cities at night
        c += vec3(1.0, 0.7, 0.36) * detail.b * 1.6 * (1.0 - smoothstep(-0.22, 0.04, ndl));
        // the air: a blue haze over everything, thicker toward the edge (a longer way through it), lit by the sun, with a
        // warm band along the terminator
        float mu = max(dot(n, view), 0.0);
        float haze = 1.0 - exp(-0.3 / (mu + 0.1));
        vec3 sky = vec3(0.47, 0.68, 1.0) * smoothstep(-0.1, 0.3, ndl) + vec3(0.2, 0.07, 0.02) * exp(-pow((ndl - 0.02) / 0.05, 2.0));
        c = mix(c, sky, haze * 0.9);
        fragColor = vec4(tone(c * 1.35), 1.0);
    } else if (mode == 6) {
        // the clouds (Sampler1's a): white in the sun, a bluish grey where it slants, dark at night, hazed toward the edge
        vec3 n = normalize(pos);
        float a = texture(Sampler1, uv).a;
        float ndl = dot(n, SunDir);
        float dayside = smoothstep(-0.12, 0.3, ndl);
        vec3 c = mix(vec3(0.55, 0.62, 0.78), vec3(1.0, 0.99, 0.97), smoothstep(0.0, 0.5, ndl)) * dayside;
        c = mix(c, vec3(1.0, 0.6, 0.4), (1.0 - smoothstep(0.0, 0.12, ndl)) * dayside * 0.25);
        float mu = max(dot(n, view), 0.0);
        c = mix(c, vec3(0.6, 0.76, 1.0) * dayside, (1.0 - exp(-0.12 / (mu + 0.1))) * 0.7);
        fragColor = vec4(tone(c * 1.6) + vec3(0.015), a * (0.45 + 0.5 * dayside));
    } else if (mode == 7) {
        // the air round Earth's edge, seen side on: drawn on the front of a shell a little bigger than Earth; by where the
        // line of sight passes closest to Earth, a glow that is brightest at the edge and fades out over the shell
        vec3 n = normalize(pos);
        if (dot(n, view) < 0.0) {
            discard;
        }
        vec3 d = -view;
        vec3 closest = CamPos + d * max(-dot(CamPos, d), 0.0);
        float hgt = length(closest);
        float g = hgt < 1.0 ? exp(-(1.0 - hgt) / 0.03) * 0.5 : exp(-(hgt - 1.0) / 0.012);
        float sun = dot(normalize(closest), SunDir);
        vec3 tint = mix(vec3(1.0, 0.45, 0.2), vec3(0.42, 0.68, 1.0), smoothstep(-0.1, 0.3, sun));
        fragColor = vec4(tint * g * smoothstep(-0.3, 0.3, sun) * 1.2, 1.0);
    } else if (mode == 8) {
        vec2 p = uv;
        float r = length(p);
        float a = atan(p.y, p.x);
        float swirl = fbm(vec3(cos(a + r * 4.0 - Time * 2.0) * 2.0, sin(a + r * 4.0 - Time * 2.0) * 2.0, r * 3.0 - Time));
        float edge = smoothstep(1.0, 0.85, r);
        vec3 c = mix(vec3(0.9, 0.12, 0.25), vec3(1.3, 1.0, 1.15), pow(swirl, 3.0) * 2.0) * swirl * edge * (0.25 + 0.75 * r);
        fragColor = added(c * Param.x);
    } else if (mode == 12) {
        // a lit body that isn't Earth (SA-03A Roche's ice world, the Moon), drawn as a unit sphere on its own origin:
        // Sampler0 its surface, Sampler1's red a glow added in ice blue (Param.x: how bright, more on its night side);
        // Param.y: how much of it is still whole (patches go by noise above it); Param.z: an icy rim light;
        // Param.w: its crack network drawn dark on the surface, and fine frost detail (0 for the Moon)
        vec3 n = normalize(pos);
        if (Param.y < 0.999) {
            float h = fract(sin(dot(floor(n * 18.0), vec3(12.9898, 78.233, 37.719))) * 43758.5453);
            if (fbm(n * 3.5) * 0.85 + 0.15 * h > Param.y) {
                discard;
            }
        }
        vec3 albedo = texture(Sampler0, uv).rgb;
        if (Param.w > 0.0) {
            float seam = texture(Sampler1, uv).r;
            albedo *= (1.0 - 0.45 * Param.w * seam) * (1.0 + Param.w * (0.28 * fbm(n * 38.0) - 0.14));
        }
        float lit = max(dot(n, SunDir), 0.0);
        vec3 c = albedo * (1.25 * lit + 0.06);
        float mu = max(dot(n, view), 0.0);
        c += vec3(0.55, 0.75, 1.0) * pow(1.0 - mu, 3.0) * 0.35 * smoothstep(-0.2, 0.4, dot(n, SunDir)) * Param.z;
        c += vec3(0.45, 0.85, 1.0) * texture(Sampler1, uv).r * Param.x * (0.5 + 0.5 * (1.0 - lit));
        fragColor = vec4(tone(c), 1.0);
    } else if (mode == 11) {
        float r = length(uv * 2.0 - 1.0);
        float rim = smoothstep(0.62, 0.95, r);
        vec3 c = vec3(0.06, 0.05, 0.06) + vec3(1.6, 0.5, 0.25) * rim * 0.9 + vec3(2.2, 1.6, 1.9) * Param.x * (0.4 + 0.6 * rim);
        fragColor = vec4(tone(c), 1.0);
    } else if (mode == 20) {
        // 2026-12-12 (Fable; compiled and drawn outside the game only, never seen in it). SA-03B JuMBO, a gas giant: a
        // unit sphere on its own origin, its pole on y (the caller hands CamPos and SunDir over in that frame).
        // Sampler0: its bands (textures/jumbo/body.png); Sampler1: its storm cells (textures/jumbo/storms.png).
        // Time: ITS OWN clock in seconds, which the caller stops at the time lock (the streaks and the lightning stop).
        // Param.x: how bright; Param.y: how frozen (0 to 1: its colour drained to grey-blue); Param.z: how strong the
        // fine streaks are; Param.w: how far it has turned (in turns)
        vec3 n = normalize(pos);
        float frozen = clamp(Param.y, 0.0, 1.0);
        float detail = Param.z;
        float front = 0.0;
        if (detail > 1.5) {
            // 2026-12-16 (Fable, L1): its time comes back: a thin bright line runs from the point that faces Earth (x)
            // to the far side, its colour whole again behind it
            float off = acos(clamp(n.x, -1.0, 1.0)) - (detail - 2.0) * 3.3;
            frozen *= smoothstep(-0.07, 0.02, off);
            front = exp(-off * off * 400.0) * step(2.001, detail);
            detail = 1.0;
        }
        vec2 st = vec2(fract(uv.x - Param.w), uv.y);
        float lat = (0.5 - uv.y) * 3.14159265;
        float lon = (uv.x - Param.w) * 6.2831853;
        vec3 albedo = texture(Sampler0, st).rgb;
        // fine detail, the shader's own (the image is 512 wide: close up it is soft): thin stripes along the latitude,
        // wobbling a little, and streaks carried along each band at the band's own speed. The streaks are two copies
        // half a cycle apart, each sheared for one 12 s cycle and cross-faded as it resets, so the flow never winds
        // up. All of it fades out where a pixel covers more than half a stripe (JuMBO far off), or it would shimmer
        float fine = detail * (1.0 - smoothstep(0.2, 0.7, fwidth(lat) * 150.0));
        float wob = lat + 0.012 * sin(lon * 7.0 + lat * 31.0);
        float stripes = 0.6 * vnoise(vec3(wob * 60.0, 3.7, 0.0)) + 0.4 * vnoise(vec3(wob * 140.0, 9.1, 0.0));
        float cycle = Time / 12.0;
        float shear = 0.5 * sin(lat * 6.0);
        float cl = cos(lat);
        float a0 = lon + shear * (fract(cycle) - 0.5);
        float a1 = lon + shear * (fract(cycle + 0.5) - 0.5) + 2.4;
        vec3 q0 = vec3(cos(a0) * cl * 26.0, lat * 110.0, sin(a0) * cl * 26.0);
        vec3 q1 = vec3(cos(a1) * cl * 26.0, lat * 110.0 + 7.3, sin(a1) * cl * 26.0);
        float s0 = 0.65 * vnoise(q0) + 0.35 * vnoise(q0 * 2.3 + 5.0);
        float s1 = 0.65 * vnoise(q1) + 0.35 * vnoise(q1 * 2.3 + 5.0);
        float streaks = mix(s0, s1, abs(fract(cycle) * 2.0 - 1.0));
        albedo *= max(1.0 + fine * (0.55 * (stripes - 0.5) + 0.6 * (streaks - 0.5)), 0.0);
        // frozen: the colour drained to grey-blue (the land's sky swaps to frozen.png)
        albedo = mix(albedo, dot(albedo, vec3(0.3333)) * vec3(0.76, 0.92, 1.15), frozen);
        // sunlight into deep cloud: a soft terminator, darker toward the limb, a pale haze thickening there
        float ndl = dot(n, SunDir);
        float mu = max(dot(n, view), 0.0);
        float day = smoothstep(-0.12, 0.3, ndl);
        vec3 c = albedo * (1.15 * max(ndl, 0.0) + 0.1 * day) * (0.4 + 0.6 * pow(mu, 0.5));
        vec3 air = mix(vec3(1.0, 0.86, 0.68), vec3(0.72, 0.82, 1.0), frozen);
        c = mix(c, air * day * 0.8, (1.0 - exp(-0.07 / (mu + 0.06))) * 0.6);
        // its night side: the storm cells glow dull red (cold blue once frozen), and now and then a patch of them is
        // lit by lightning for a third of a second (held as it is when Time stops)
        float cells = texture(Sampler1, st).r;
        float night = 1.0 - smoothstep(-0.25, 0.15, ndl);
        c += mix(vec3(0.85, 0.22, 0.12), vec3(0.3, 0.42, 0.7), frozen) * cells * 0.3 * night;
        float beat = Time * 2.857;
        vec2 tile = st * vec2(22.0, 11.0);
        float bolt = step(0.965, hash31(vec3(floor(tile), floor(beat)))) * (1.0 - fract(beat))
            * smoothstep(0.5, 0.1, length(fract(tile) - 0.5));
        c += vec3(0.9, 0.93, 1.0) * cells * bolt * (0.35 + 0.65 * night) * 1.4;
        c += vec3(1.0, 0.86, 0.6) * front * 0.9;
        fragColor = vec4(tone(c * max(Param.x, 0.0)), 1.0);
    } else if (mode == 22) {
        // 2026-12-12 (Fable; compiled and drawn outside the game only). JuMBO's air seen edge on: as mode 7 for Earth,
        // on a shell a little bigger than the unit sphere, but far thinner and in JuMBO's colours (Param.x: gain;
        // Param.y: how frozen, warm tan to cold blue). From inside the shell its far side is drawn, not thrown away
        vec3 n = normalize(pos);
        if (dot(n, view) < 0.0 && dot(CamPos, CamPos) > dot(pos, pos)) {
            discard;
        }
        vec3 d = -view;
        vec3 closest = CamPos + d * max(-dot(CamPos, d), 0.0);
        float hgt = length(closest);
        float g = hgt < 1.0 ? exp(-(1.0 - hgt) / 0.012) * 0.5 : exp(-(hgt - 1.0) / 0.005);
        float sun = dot(normalize(closest), SunDir);
        vec3 tint = mix(vec3(1.0, 0.72, 0.45), vec3(0.6, 0.72, 0.95), clamp(Param.y, 0.0, 1.0));
        fragColor = vec4(tint * g * smoothstep(-0.25, 0.3, sun) * Param.x, 1.0);
    } else if (mode == 23) {
        // 2026-12-16 (Fable, L1): Earth's clouds with LET IT PASS's push at work on them, and its wave running over the
        // Earth. Param.x: the bald spot's radius, Param.y: how far the wave has run (both radians from the spot), Param.z:
        // how bright the wave is, Param.w: the swirl the wind-up left in them. Lit as mode 6, with the relief of a wall
        vec3 n = normalize(pos);
        vec2 spread = fwidth(uv) * vec2(textureSize(Sampler1, 0));
        float lod = max(0.0, log2(max(spread.x, spread.y) + 0.0001)) + 0.8;
        float c = pushedClouds(n, n, uv, lod);
        float shade = clamp(0.82 + (c - pushedClouds(normalize(n - SunDir * 0.012), n, uv, lod)) * 0.9, 0.45, 1.25);
        float ndl = dot(n, SunDir);
        float dayside = smoothstep(-0.12, 0.3, ndl);
        vec3 k = mix(vec3(0.55, 0.62, 0.78), vec3(1.0, 0.99, 0.97), smoothstep(0.0, 0.5, ndl)) * dayside * shade;
        float mu = max(dot(n, view), 0.0);
        k = mix(k, vec3(0.6, 0.76, 1.0) * dayside, (1.0 - exp(-0.12 / (mu + 0.1))) * 0.7);
        k = tone(k * 1.6) + vec3(0.015);
        float cover = min(c, 1.0) * (0.45 + 0.5 * dayside);
        // the wave: a bright front, two weaker ones close behind it, a fading sheen over what it has passed
        float d = acos(clamp(dot(n, PUSHED), -1.0, 1.0)) - Param.y;
        float wave = exp(-d * d * 2066.0) + 0.35 * exp(-(d + 0.07) * (d + 0.07) * 2500.0)
            + 0.16 * exp(-(d + 0.13) * (d + 0.13) * 2500.0) + 0.28 * smoothstep(-0.4, 0.0, d) * step(d, 0.0);
        wave = clamp(wave * Param.z * (0.3 + 0.7 * dayside), 0.0, 1.0);
        float a = 1.0 - (1.0 - cover) * (1.0 - wave);
        fragColor = vec4((k * cover * (1.0 - wave) + vec3(1.0, 0.95, 0.84) * wave) / max(a, 0.0001), a);
    } else {
        fragColor = color;
    }
}
