#version 150

// SA-04B Proxima CME's film far from Earth (client/proxima/ProximaCmeCosmos), in the previz's units (the star's radius is 1).
// Most materials are drawn where their mesh puts them; four move their vertices here, so that their meshes are built once:
//  8 the 3,600 mirrors (Position: the mirror's middle, as a direction from the star; UV0: its corner; Color.rg: its number),
//    each trimmed toward the star, nodding slowly
// 15 the light falling in (Position: its direction; UV0: its corner, x along it 0 to 1, y across -1 to 1; Color.rg: its
//    number; Param.x: its clock)
// 17 the stars streaking past the camera (Position: the corner, x 0 to 1, y -0.5 to 0.5; UV0: its angle round the
//    picture's middle and its phase; Color.rg: its speed; Param.x: its clock, Param.y: its length), in the camera's own space
// 19 a quad over the whole picture (Position.xy: -1 to 1)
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
    if (mode == 8) {
        float w = seedOf(Color);
        vec3 d = normalize(Position);
        vec3 c1 = cross(d, vec3(0.31, 0.9, 0.3));
        vec3 t1 = c1 / max(length(c1), 0.00001);
        vec3 t2 = cross(d, t1);
        vec3 nn = normalize(-d + t1 * (w - 0.5) * 0.5 + t2 * (fract(w * 7.0) - 0.5) * 0.5 + t1 * 0.05 * sin(Time * 0.6 + w * 40.0));
        vec3 u1 = normalize(cross(nn, t2));
        vec3 u2 = cross(nn, u1);
        pos = d * 1.80 + (u1 * UV0.x + u2 * UV0.y) * 0.058;
        normal = nn;
    } else if (mode == 15) {
        // each streak runs in from far out toward the lens's middle, speeding up and thinning; dimmed right by the camera
        float w = seedOf(Color);
        vec3 mid = normalize(vec3(0.55, 0.32, 4.6)) * 3.1;
        float q = fract(w * 7.31 + Param.x * (0.55 + 0.5 * w));
        float far = 1.0 - q * q;
        float r = 0.12 + (1.6 + 4.6 * fract(w * 3.7)) * far;
        float len = 0.10 + 0.9 * q * far;
        vec3 p = mid + Position * (r + UV0.x * len);
        vec3 sc = cross(Position, CamPos - p);
        p += sc / max(length(sc), 0.000001) * UV0.y * 0.009 * (0.4 + far);
        float a = smoothstep(0.0, 0.25, q) * (1.0 - smoothstep(0.92, 1.0, q)) * smoothstep(0.7, 2.0, distance(p, CamPos));
        pos = p;
        normal = vec3(a, UV0.x, 0.0);
    } else if (mode == 17) {
        float s = seedOf(Color);
        float ph = fract(UV0.y + Param.x * (0.25 + 0.6 * s));
        float rad = mix(0.08, 2.6, ph * ph);
        vec2 dir = vec2(cos(UV0.x), sin(UV0.x));
        float len = Param.y * (0.3 + 2.2 * ph);
        vec2 p = dir * (rad + Position.x * len) + vec2(-dir.y, dir.x) * Position.y * 0.004 * (0.6 + ph);
        normal = vec3(smoothstep(0.0, 0.2, ph) * (1.0 - smoothstep(0.85, 1.0, ph)) * (0.3 + 0.7 * s), Position.x, 0.0);
        gl_Position = ProjMat * vec4(p, -2.0, 1.0);
        return;
    } else if (mode == 19) {
        gl_Position = vec4(Position.xy, 0.0, 1.0);
        return;
    }
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
}
