#version 150

// SA-04B Proxima CME over the land (client/proxima/ProximaCmeHeavens): the star, the gate's glow and shock wave, the wall of fire, in
// blocks round the camera. ModelMat places a shape (the shock wave's unit sphere, the gate's glow); ModelViewMat is only the camera's turn.
// Far > 0: whatever lies further off is pulled in along the line of sight to that distance, so that it stays inside the far
// plane at the same place on screen (the shock wave swells past the far plane, its rings run out past it).
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 ModelMat;
uniform float Far;

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

out vec3 pos;
out vec2 uv;
out vec4 color;
out vec3 normal;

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
