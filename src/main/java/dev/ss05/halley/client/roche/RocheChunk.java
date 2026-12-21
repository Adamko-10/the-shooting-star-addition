package dev.ss05.halley.client.roche;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

/**
 * The broken pieces of SA-03A Roche as solid things: six rough chunks, one model for the film's space shots and for the land
 * (one model for one thing everywhere). Only their shape and how they tumble: whoever asks for the faces lights and draws them.
 *
 * <p>Each is an icosahedron whose twelve corners are pushed in or out to between 0.65 and 1.2, always the same way (a fixed
 * seed), with flat faces. Every face looks outward and runs anticlockwise seen from outside.
 */
final class RocheChunk {
    /** How many different ones there are, and the triangles of each. */
    static final int SHAPES = 6;
    static final int FACES = 20;
    private static final float NEAR = 0.65F;
    private static final float FAR = 1.2F;
    /** The icosahedron's corners, three to a face, anticlockwise from outside. */
    private static final int[] CORNERS = {0, 11, 5, 0, 5, 1, 0, 1, 7, 0, 7, 10, 0, 10, 11, 1, 5, 9, 5, 11, 4, 11, 10, 2, 10, 7, 6, 7, 1, 8,
        3, 9, 4, 3, 4, 2, 3, 2, 6, 3, 6, 8, 3, 8, 9, 4, 9, 5, 2, 4, 11, 6, 2, 10, 8, 6, 7, 9, 8, 1};
    /** For each shape its faces, twelve numbers each: the three corners, then the way it looks (length 1). */
    private static final float[][] SHAPE = new float[SHAPES][];

    static {
        for (int i = 0; i < SHAPES; i++) {
            SHAPE[i] = shape(RandomSource.create(0x526F636865L + i * 7919L));
        }
    }

    private RocheChunk() {
    }

    /** Takes one face: its corners where they are, and the way it looks. */
    interface Out {
        void face(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float nx, float ny, float nz);
    }

    /**
     * The faces of chunk {@code which} (any number: the shapes repeat), turned by {@code turn}, {@code size} in radius (its
     * corners lie between 0.65 and 1.2 times that), its middle at (x, y, z).
     */
    static void faces(int which, Quaternionfc turn, float size, float x, float y, float z, Out out) {
        float[] f = SHAPE[Math.floorMod(which, SHAPES)];
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();
        Vector3f n = new Vector3f();
        for (int i = 0; i < f.length; i += 12) {
            turn.transform(a.set(f[i], f[i + 1], f[i + 2])).mul(size);
            turn.transform(b.set(f[i + 3], f[i + 4], f[i + 5])).mul(size);
            turn.transform(c.set(f[i + 6], f[i + 7], f[i + 8])).mul(size);
            turn.transform(n.set(f[i + 9], f[i + 10], f[i + 11]));
            out.face(x + a.x, y + a.y, z + a.z, x + b.x, y + b.y, z + b.z, x + c.x, y + c.y, z + c.z, n.x, n.y, n.z);
        }
    }

    /**
     * How chunk {@code key} is turned {@code ticks} into its tumble, put into {@code into}: each round its own axis from its own
     * start, a full turn in between two and seven seconds at {@code pace} 1. From the clock alone, as all of Roche is.
     */
    static Quaternionf tumble(int key, double ticks, double pace, Quaternionf into) {
        double up = unit(key, 1) * 2.0 - 1.0;
        double round = unit(key, 2) * Math.PI * 2.0;
        double flat = Math.sqrt(1.0 - up * up);
        double turns = unit(key, 3) + ticks * pace / Mth.lerp(unit(key, 4), 40.0, 140.0);
        return into.setAngleAxis((float) ((turns - Math.floor(turns)) * Math.PI * 2.0), (float) (Math.cos(round) * flat), (float) up,
            (float) (Math.sin(round) * flat));
    }

    private static float[] shape(RandomSource random) {
        float g = (float) ((1.0 + Math.sqrt(5.0)) / 2.0);
        Vector3f[] at = {new Vector3f(-1, g, 0), new Vector3f(1, g, 0), new Vector3f(-1, -g, 0), new Vector3f(1, -g, 0),
            new Vector3f(0, -1, g), new Vector3f(0, 1, g), new Vector3f(0, -1, -g), new Vector3f(0, 1, -g),
            new Vector3f(g, 0, -1), new Vector3f(g, 0, 1), new Vector3f(-g, 0, -1), new Vector3f(-g, 0, 1)};
        for (Vector3f corner : at) {
            // pushed along its own way out only: the faces can never fold through each other or look inward
            corner.normalize().mul(Mth.lerp(random.nextFloat(), NEAR, FAR));
        }
        float[] out = new float[FACES * 12];
        for (int i = 0; i < FACES; i++) {
            Vector3f a = at[CORNERS[i * 3]];
            Vector3f b = at[CORNERS[i * 3 + 1]];
            Vector3f c = at[CORNERS[i * 3 + 2]];
            Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).normalize();
            int k = i * 12;
            for (Vector3f v : new Vector3f[] {a, b, c, n}) {
                out[k++] = v.x;
                out[k++] = v.y;
                out[k++] = v.z;
            }
        }
        return out;
    }

    /** A steady random number in [0, 1) for a chunk. */
    private static double unit(int key, int salt) {
        long h = (key * 0x9E3779B97F4A7C15L) ^ (salt * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) / (double) (1L << 53);
    }
}
