#version 150

// SA-04B Proxima CME's film far from Earth (client/proxima/ProximaCmeCosmos), in the previz's units (the star's radius is 1): what
// the CME adds to SA-04A's sphere (which is drawn with SA-04A's own proxima_space). Most materials are drawn where their mesh puts
// them; two move their vertices here, so that their meshes are built once:
// 15 the light falling into the star (Position: its direction; UV0: its corner, x along it 0 to 1, y across -1 to 1; Color.rg: its
//    number; Param.x: its clock)
// 19 a quad over the whole picture (Position.xy: -1 to 1)
// (2026-12-17, Fable, C3, round 3: the stars streaking past are SA-04A's backdrop's now, as in SA-04A's film; mode 17 is gone)
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float Mode;
uniform float Time;
uniform vec3 CamPos;
uniform vec4 Param;

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

out vec3 pos;
out vec2 uv;
out vec4 color;
out vec3 normal;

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
        // each streak runs in from far out toward the star's middle, speeding up and thinning; dimmed right by the camera
        // (2026-12-17, Fable, C3: everything falls into the star itself now, not into the lens)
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
