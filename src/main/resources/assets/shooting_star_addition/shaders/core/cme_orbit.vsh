#version 330

// SA-04B the Proxima CME's film near Earth (client/proxima/ProximaCmeOrbit): the gate's shock wave, the burning point, the waves
// and the auroras, in the Earth scene's own units (Earth's radius is 1, on the origin). The gate and its beams are proxima_space's.
#moj_import <minecraft:projection.glsl>
layout(std140) uniform ProximaScene {
    mat4 ModelViewMat;
    vec4 CameraTime;
    vec4 SunMode;
    vec4 Param;
};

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
