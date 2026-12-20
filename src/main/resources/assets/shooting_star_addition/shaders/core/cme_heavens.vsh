#version 330
#extension GL_ARB_separate_shader_objects : require

// SA-04B Proxima CME over the land (client/proxima/ProximaCmeHeavens): the star, the gate's glow and shock wave, the wall of fire, in
// blocks round the camera. ModelMat places a shape; ModelViewMat is only the camera's turn.
#include <minecraft:projection.glsl>
layout(std140) uniform CmeHeavensScene {
    mat4 ModelViewMat;
    mat4 ModelMat;
    vec4 ModeTimeFar;
    vec4 Param;
};
#define Far ModeTimeFar.z

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec3 Normal;

layout(location = 0) out vec3 pos;
layout(location = 1) out vec2 uv;
layout(location = 2) out vec4 color;
layout(location = 3) out vec3 normal;

void main() {
    vec4 world = ModelMat * vec4(Position, 1.0);
    vec4 seen = ModelViewMat * vec4(world.xyz, 1.0);
    float d = length(seen.xyz);
    if (Far > 0.0 && d > Far) {
        seen.xyz *= Far / d;
    }
    gl_Position = ProjMat * seen;
    pos = world.xyz;
    uv = UV0;
    color = Color;
    normal = mat3(ModelMat) * Normal;
}
