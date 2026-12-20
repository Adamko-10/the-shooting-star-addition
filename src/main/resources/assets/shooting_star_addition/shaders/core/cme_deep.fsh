#version 330
#extension GL_ARB_separate_shader_objects : require

// SA-04B Proxima CME's film far from Earth (client/proxima/ProximaCmeCosmos): what the CME adds to SA-04A's sphere, one material per
// Mode (the sphere, its star, rings, lens and the windup's lines are SA-04A's own proxima_space).
layout(std140) uniform ProximaScene {
    mat4 ModelViewMat;
    vec4 CameraTime;
    vec4 SunMode;
    vec4 Param;
};
#define CamPos CameraTime.xyz
#define Time CameraTime.w
#define CamDir SunMode.xyz
#define Mode SunMode.w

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
