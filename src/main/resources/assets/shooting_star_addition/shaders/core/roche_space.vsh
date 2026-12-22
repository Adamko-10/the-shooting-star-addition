#version 330

// SA-03A Roche's film, its space shots (client/roche/RocheCosmos, RochePlates): what Proxima's shared space shader has no
// material for. A program of its own, so that nothing here can touch SA-04A, JuMBO or the CME. See roche_space.fsh.
#moj_import <minecraft:projection.glsl>
layout(std140) uniform RocheScene {
    mat4 ModelViewMat;
    vec4 CameraTime;
    vec4 SunMode;
    vec4 Param;
    vec4 CoreSize; // Core: where the light inside is. Size: 0, 1: the world's radius in this draw's units; 6: the ring's
    vec4 AxisWay;  // from the ice world toward Earth
    vec4 RingWayU;
    vec4 RingWayV;
};
#define CamPos CameraTime.xyz
#define Time CameraTime.w
#define SunDir SunMode.xyz
#define Mode SunMode.w
#define Core CoreSize.xyz
#define Size CoreSize.w
#define Axis AxisWay.xyz
#define RingU RingWayU.xyz
#define RingV RingWayV.xyz

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

out vec3 pos;
out vec2 uv;
out vec4 color;
out vec3 normal;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    pos = Position;
    uv = UV0;
    color = Color;
    normal = Normal;
}
