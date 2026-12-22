#version 330
#extension GL_ARB_separate_shader_objects : require

// SA-03A Roche's film, its space shots (client/roche/RocheCosmos, RochePlates): what Proxima's shared space shader has no
// material for. A program of its own, so that nothing here can touch SA-04A, JuMBO or the CME. See roche_space.fsh.
#include <minecraft:projection.glsl>
layout(std140) uniform RocheScene {
    mat4 ModelViewMat;
    vec4 CameraTime;
    vec4 SunMode;
    vec4 Param;
    vec4 CoreSize;
    vec4 AxisWay;
    vec4 RingUWay;
    vec4 RingVWay;
};
#define CamPos CameraTime.xyz
#define Time CameraTime.w
#define SunDir SunMode.xyz
#define Mode SunMode.w
#define Core CoreSize.xyz
#define Size CoreSize.w
#define Axis AxisWay.xyz
#define RingU RingUWay.xyz
#define RingV RingVWay.xyz

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec3 Normal;

layout(location = 0) out vec3 pos;
layout(location = 1) out vec2 uv;
layout(location = 2) out vec4 color;
layout(location = 3) out vec3 normal;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    pos = Position;
    uv = UV0;
    color = Color;
    normal = Normal;
}
