#version 330
#extension GL_ARB_separate_shader_objects : require

// SA-04 Proxima's film, its space and Earth shots (client/proxima/ProximaCosmos): a scene of its own, in its own units
// (the star's radius is 1, Earth's is 1), drawn over the world while those shots play.
// 2026-12-17 (Fable, C3): mode 1 with Param.z over 0 is SA-04B's star squeezed by the CME's windup (client/proxima/ProximaCmeCosmos):
// thin at its waist, long toward its two ends, about the axis in SunDir (the star has no other use for SunDir).
#include <minecraft:projection.glsl>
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

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec3 Normal;

layout(location = 0) out vec3 pos;
layout(location = 1) out vec2 uv;
layout(location = 2) out vec4 color;
layout(location = 3) out vec3 normal;
layout(location = 4) out vec3 sphere;

// a point of the unit sphere, squeezed k of the way (the previz's sq())
vec3 squeezed(vec3 p, vec3 ax, float k) {
    float z = dot(p, ax);
    return (p - ax * z) * (1.0 - 0.56 * k * exp(-z * z / 0.2)) + ax * z * (1.0 + 0.24 * k);
}

void main() {
    vec3 p = Position;
    vec3 n = Normal;
    if (int(Mode + 0.5) == 1 && Param.z > 0.0) {
        vec3 ax = normalize(SunDir);
        p = squeezed(Position, ax, Param.z);
        // the new normal from two points a step away along the sphere
        vec3 c1 = cross(Position, vec3(0.31, 0.9, 0.3));
        vec3 t1 = c1 / max(length(c1), 0.00001);
        vec3 t2 = cross(Position, t1);
        n = normalize(cross(squeezed(normalize(Position + t1 * 0.01), ax, Param.z) - p, squeezed(normalize(Position + t2 * 0.01), ax, Param.z) - p));
        if (dot(n, Position) < 0.0) {
            n = -n;
        }
    }
    gl_Position = ProjMat * ModelViewMat * vec4(p, 1.0);
    pos = p;
    uv = UV0;
    color = Color;
    normal = n;
    sphere = Position;
}
