#version 330
#extension GL_ARB_separate_shader_objects : require

// SA-04B Proxima CME's film far from Earth (client/proxima/ProximaCmeCosmos), in the previz's units (the star's radius is 1).
#include <minecraft:projection.glsl>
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

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec3 Normal;

layout(location = 0) out vec3 pos;
layout(location = 1) out vec2 uv;
layout(location = 2) out vec4 color;
layout(location = 3) out vec3 normal;

// a number 0 to 1 kept in two bytes of the colour (one byte is too coarse for the patterns it seeds)
float seedOf(vec4 c) {
    return (floor(c.r * 255.0 + 0.5) * 256.0 + floor(c.g * 255.0 + 0.5)) / 65535.0;
}

void main() {
    int mode = int(Mode + 0.5);
    pos = Position;
    uv = UV0;
    color = Color;
    normal = Normal;
    if (mode == 15) {
        float w = seedOf(Color);
        float q = fract(w * 7.31 + Param.x * (0.55 + 0.5 * w));
        float far = 1.0 - q * q;
        float r = 0.12 + (1.6 + 4.6 * fract(w * 3.7)) * far;
        float len = 0.10 + 0.9 * q * far;
        vec3 p = Position * (r + UV0.x * len);
        vec3 sc = cross(Position, CamPos - p);
        p += sc / max(length(sc), 0.000001) * UV0.y * 0.009 * (0.4 + far);
        float a = smoothstep(0.0, 0.25, q) * (1.0 - smoothstep(0.92, 1.0, q)) * smoothstep(0.7, 2.0, distance(p, CamPos));
        pos = p;
        normal = vec3(a, UV0.x, 0.0);
    } else if (mode == 19) {
        gl_Position = vec4(Position.xy, 0.0, 1.0);
        return;
    }
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
}
