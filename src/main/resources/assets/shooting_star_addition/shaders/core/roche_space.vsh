#version 150

// SA-03A Roche's film, its space shots (client/roche/RocheCosmos, RochePlates): what Proxima's shared space shader has no
// material for. A program of its own, so that nothing here can touch SA-04A, JuMBO or the CME. See roche_space.fsh.
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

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
