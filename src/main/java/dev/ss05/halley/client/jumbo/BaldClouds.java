package dev.ss05.halley.client.jumbo;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboPass;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.render.ShaderPacks;
import java.io.InputStream;
import javax.annotation.Nullable;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * <b>FABLE'S FILE.</b> The game's clouds while JuMBO's push is at work on them (2026-12-16, task L1): pulled in and turned
 * over whoever winds the push up, then blown out into a ring round a round bald spot, which stays for a game day
 * (Adam: "the clouds moving and shaping a bald spot on the earth that has no clouds and is circular and after the cutscene
 * its also that way still").
 *
 * <p><b>How.</b> The game draws its clouds from one picture (clouds.png, a dot for each 12 x 12 cloud block) and cannot
 * move one of them, and Sodium draws its own from the same picture. So near a bald spot neither is asked:
 * LevelRendererCloudMixin calls {@link #draw} in their place, which draws the very same cloud blocks, in the same places,
 * with the game's own cloud colours and shader, each then moved by {@link #place}. Far from the spot, and with no spot,
 * the game (or Sodium) draws its clouds as ever. Shader packs that draw clouds of their own (Complementary) are left
 * alone: no bald spot with them (Adam was told).
 */
public final class BaldClouds {
    private static final ResourceLocation PICTURE = ResourceLocation.withDefaultNamespace("textures/environment/clouds.png");
    /** Cloud blocks drawn this far round the camera, in cloud blocks of 12 (the game itself reaches 24 to 40). */
    private static final int REACH = 36;
    private static final double CELL = 12.0;
    /** Clouds are moved out to this many times the bald spot's radius; past it they are the game's, unmoved. */
    private static final double EDGE = 2.4;
    private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(1 << 20);

    private static String world = "";
    private static double spotX;
    private static double spotZ;
    /** How far it reaches at its widest: {@link JumboPass#BALD}, or a CME's (2026-12-17 (Fable, C3)), which opens and closes by its own plan. */
    private static double wide = JumboPass.BALD;
    /** This game's world clock at the push, or NaN: no bald spot known. */
    private static double made = Double.NaN;

    /** The picture's dots: a cloud or not. Null until read; read again after a visit to the title screen. */
    @Nullable
    private static boolean[][] dots;
    @Nullable
    private static VertexBuffer mesh;
    /** Where the camera was and what was drawn when the mesh was last built. */
    private static Vec3 builtAt = Vec3.ZERO;
    private static double builtDrift;
    private static double builtTick = Double.NaN;
    private static Vec3 builtColour = Vec3.ZERO;
    private static boolean failed;

    private BaldClouds() {
    }

    /** From the server: where this world's bald spot is, and how many ticks ago it was made (below 0: none). */
    public static void received(String where, double x, double z, double reach, int age) {
        wide = reach;
        world = where;
        spotX = x;
        spotZ = z;
        made = age < 0 ? Double.NaN : JumboState.clock.getAsDouble() - age;
        builtTick = Double.NaN;
    }

    /** Leaving the world. */
    public static void clear() {
        made = Double.NaN;
        dots = null;
        builtTick = Double.NaN;
        if (mesh != null) {
            mesh.close();
            mesh = null;
        }
    }

    // ---- What the clouds are doing now. ---------------------------------------------------------------------------------

    /** The clouds round (x, z): a bald spot {@code bald} blocks wide each way, or pulled in and turned by {@code pull}. */
    private record Work(double x, double z, double bald, double pull, boolean moving, @Nullable Work before) {
        /** Whether its clouds can be seen from here at all. */
        boolean near(double camX, double camZ) {
            return Math.hypot(camX - this.x, camZ - this.z) <= this.bald * EDGE + REACH * CELL + 64.0;
        }
    }

    @Nullable
    private static Work work(double camX, double camZ) {
        if (JumboState.pushed() && JumboState.skyPhase() == JumboState.PASSING) {
            double since = JumboState.sincePass();
            if (since >= JumboPass.PUSH + 400.0 && !Double.isNaN(made)) {
                return spot(camX, camZ);
            }
            Vec3 at = JumboState.pushAt();
            // what the wind-up turned swings back as the push throws it out, not in one frame
            double pull = since < JumboPass.PUSH ? JumboPass.charge(since) : 1.0 - JumboPass.smooth((since - JumboPass.PUSH) / 14.0);
            double bald = JumboPass.bald(since - JumboPass.PUSH);
            if (pull > 0.001 || since >= JumboPass.PUSH) {
                // an older push's bald spot closes over as this one winds up (a world has only the one)
                Work old = since < JumboPass.PUSH ? spot(camX, camZ) : null;
                double left = old == null ? 0.0 : old.bald * (1.0 - JumboPass.charge(since));
                return new Work(at.x, at.z, bald, pull, true, left > 1.0 ? new Work(old.x, old.z, left, 0.0, true, null) : null);
            }
        }
        return spot(camX, camZ);
    }

    @Nullable
    private static Work spot(double camX, double camZ) {
        // 2026-12-17 (Fable, C3): a Proxima CME coming down opens them itself, until the server's word of its own takes over
        // (one far away leaves the spot that can be seen from here alone)
        Work own = own();
        double[] cme = dev.ss05.halley.client.proxima.ProximaCmeAfter.clouds();
        if (cme != null) {
            Work down = new Work(cme[0], cme[1], cme[2], 0.0, true, null);
            if (own == null || down.near(camX, camZ) || !own.near(camX, camZ)) {
                return down;
            }
        }
        return own;
    }

    /** The world's own, as the server told it. */
    @Nullable
    private static Work own() {
        if (Double.isNaN(made) || !world.equals(JumboState.here.get())) {
            return null;
        }
        double age = JumboState.clock.getAsDouble() - made;
        double bald = wide == JumboPass.BALD ? JumboPass.bald(age) : dev.ss05.halley.ProximaCmePlan.Sky.clouds(age, wide);
        if (bald <= 1.0) {
            return null;
        }
        return new Work(spotX, spotZ, bald, 0.0, age < 400.0, null);
    }

    /**
     * Where the middle of the cloud block at (x, z) from the spot goes: {x, z, its turn, how far it is piled into the rim}.
     * The wind-up draws everything in and turns it; the push moves what was inside {@link #EDGE} bald radii out into a
     * ring, so nothing is taken away: it is crowded together round the edge (the previz's own sums, film.js clouds()).
     */
    private static double[] place(Work w, double x, double z) {
        double r = Math.hypot(x, z);
        double a = Math.atan2(z, x);
        double q = r;
        double turn = 0.0;
        double pile = 0.0;
        if (w.bald > 1.0) {
            if (r < w.bald * EDGE) {
                q = w.bald + r / (w.bald * EDGE) * (w.bald * (EDGE - 1.0));
            }
            double off = (q - w.bald * 1.1) / (w.bald * 0.28 + 1.0);
            pile = Math.exp(-off * off);
        }
        if (w.pull > 0.0) {
            q *= 1.0 - 0.34 * w.pull * Math.exp(-r / 280.0);
            turn = w.pull * w.pull * 1.5 * Math.exp(-r / 220.0);
        }
        return new double[]{Math.cos(a + turn) * q, Math.sin(a + turn) * q, turn, pile};
    }

    /**
     * How much of a cloud block is left: one drifting right over the middle of a bald spot would race round half its rim in a
     * few seconds, so those that come from there are small, down to nothing.
     */
    private static double whole(Work w, double x, double z) {
        return Mth.lerp(Math.min(1.0, Math.max(0.0, w.bald - 1.0) / 60.0), 1.0, JumboPass.smooth(Math.hypot(x, z) / 36.0));
    }

    /** Whether the cloud block at (x, z) from the spot comes to lie within the game's reach of (camX, camZ) from it. */
    private static boolean lands(Work w, double x, double z, double camX, double camZ) {
        double r = Math.sqrt(x * x + z * z);
        double out = r < w.bald * EDGE && r > 0.01 ? (w.bald + r / EDGE * (EDGE - 1.0)) / r : 1.0;
        // (the wind-up draws them up to a hundred blocks further in)
        double reach = (REACH + 1) * CELL + 100.0;
        return Math.abs(x * out - camX) <= reach && Math.abs(z * out - camZ) <= reach;
    }

    // ---- Drawing. -------------------------------------------------------------------------------------------------------

    /**
     * Draws the clouds in the game's place, when there is something to show from here; false: the game should draw them.
     * {@code ticks}: the renderer's count its clouds drift by (with JuMBO's wind already in it).
     */
    public static boolean draw(PoseStack pose, Matrix4f frustum, Matrix4f projection, int ticks, float partial, double camX,
                               double camY, double camZ) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        CloudStatus kind = minecraft.options.getCloudsType();
        if (failed || level == null || kind == CloudStatus.OFF || ShaderPacks.active()) {
            return false;
        }
        float height = level.effects().getCloudHeight();
        Work w = Float.isNaN(height) ? null : work(camX, camZ);
        if (w == null || !w.near(camX, camZ) && (w.before == null || !w.before.near(camX, camZ))) {
            return false;
        }
        try {
            if (dots == null) {
                dots = read(minecraft);
            }
            double drift = ((double) ticks + partial) * 0.03;
            Vec3 colour = level.getCloudColor(partial);
            double now = level.getGameTime() + partial;
            // rebuilt every frame while they move; a spot that only stands there every few ticks (its clouds still drift)
            if (mesh == null || Double.isNaN(builtTick) || w.moving || Math.abs(now - builtTick) >= 4.0
                || builtColour.distanceToSqr(colour) > 2.0E-4 || builtAt.distanceToSqr(camX, camY, camZ) > 36.0) {
                MeshData data = build(w, kind == CloudStatus.FANCY, drift, camX, camY, camZ, height, colour);
                if (data == null) {
                    return true;
                }
                if (mesh == null) {
                    mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
                }
                mesh.bind();
                mesh.upload(data);
                VertexBuffer.unbind();
                builtAt = new Vec3(camX, camY, camZ);
                builtDrift = drift;
                builtTick = now;
                builtColour = colour;
            }
            FogRenderer.levelFogColor();
            pose.pushPose();
            pose.mulPose(frustum);
            // between two builds the whole picture moves with the camera, and west with the drift
            pose.translate(builtAt.x - camX - (drift - builtDrift), builtAt.y - camY, builtAt.z - camZ);
            mesh.bind();
            for (int pass = kind == CloudStatus.FANCY ? 0 : 1; pass < 2; pass++) {
                RenderType type = pass == 0 ? RenderType.cloudsDepthOnly() : RenderType.clouds();
                type.setupRenderState();
                mesh.drawWithShader(pose.last().pose(), projection, RenderSystem.getShader());
                type.clearRenderState();
            }
            VertexBuffer.unbind();
            pose.popPose();
            return true;
        } catch (RuntimeException | LinkageError broken) {
            failed = true;
            HalleyAddon.LOG.error("JuMBO's bald spot in the clouds stopped drawing; the game draws its clouds again", broken);
            return false;
        }
    }

    @Nullable
    private static MeshData build(Work w, boolean fancy, double drift, double camX, double camY, double camZ, float height, Vec3 colour) {
        boolean[][] map = dots;
        int n = map.length;
        // the game's own grid: 12 blocks, moved by the drift in x and a third of a block's width in z
        int cx = Mth.floor((camX + drift) / CELL);
        int cz = Mth.floor(camZ / CELL + 0.33);
        float y0 = (float) (height - camY + 0.33);
        BufferBuilder b = new BufferBuilder(BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        int[] box = {-REACH, REACH, -REACH, REACH};
        // 2026-12-17 (Fable, C3): the rim of a CME's hole is made of clouds from deep inside it, further off than the game draws any: there every cloud of
        // the hole is looked at, and those kept that land near the camera
        // (or the hole that was there before, while LET IT PASS winds up over it)
        Work hole = w.bald > JumboPass.BALD * 1.1 ? w : w.before != null && w.before.bald > JumboPass.BALD * 1.1 ? w.before : null;
        if (hole != null) {
            int r = Mth.ceil(hole.bald * EDGE / CELL) + 1;
            int sx = Mth.floor((hole.x + drift) / CELL) - cx;
            int sz = Mth.floor(hole.z / CELL + 0.33) - cz;
            box = new int[]{Math.min(box[0], sx - r), Math.max(box[1], sx + r), Math.min(box[2], sz - r), Math.max(box[3], sz + r)};
        }
        for (int i = box[0]; i <= box[1]; i++) {
            for (int j = box[2]; j <= box[3]; j++) {
                int px = Math.floorMod(cx + i, n);
                int pz = Math.floorMod(cz + j, n);
                if (!map[px][pz]) {
                    continue;
                }
                double x = (cx + i + 0.5) * CELL - drift - w.x;
                double z = (cz + j + 0.5 - 0.33) * CELL - w.z;
                if (hole != null && !lands(hole, x + w.x - hole.x, z + w.z - hole.z, camX - hole.x, camZ - hole.z)) {
                    continue;
                }
                double size = whole(w, x, z);
                double hadPile = 0.0;
                double wasX = x;
                double wasZ = z;
                if (w.before != null) {
                    double[] first = place(w.before, x + w.x - w.before.x, z + w.z - w.before.z);
                    size *= whole(w.before, x + w.x - w.before.x, z + w.z - w.before.z);
                    hadPile = first[3];
                    x = first[0] + w.before.x - w.x;
                    z = first[1] + w.before.z - w.z;
                }
                double[] at = place(w, x, z);
                x = wasX;
                z = wasZ;
                boolean still = size > 0.999 && at[2] == 0.0 && Math.abs(at[0] - x) < 0.01 && Math.abs(at[1] - z) < 0.01;
                double pile = Math.max(at[3], hadPile);
                // in the rim they are crowded: each a little smaller, taller, and at heights of their own
                double half = CELL * 0.5 * size * (still ? 1.0 : 1.0 - 0.2 * pile);
                float lift = (float) (pile * 14.0 * ((px * 37 + pz * 91 & 63) / 63.0));
                float tall = (float) (4.0 + pile * 9.0);
                float u = (px + 0.5F) / n;
                float v = (pz + 0.5F) / n;
                double c = Math.cos(at[2]) * half;
                double s = Math.sin(at[2]) * half;
                double ox = w.x + at[0] - camX;
                double oz = w.z + at[1] - camZ;
                float[] xs = {(float) (ox - c + s), (float) (ox + c + s), (float) (ox + c - s), (float) (ox - c - s)};
                float[] zs = {(float) (oz - s - c), (float) (oz + s - c), (float) (oz + s + c), (float) (oz - s + c)};
                float lo = y0 + lift;
                float hi = lo + tall;
                if (!fancy) {
                    face(b, xs, zs, 0, 1, 2, 3, lo, lo, u, v, colour, 1.0F, 0.0F, -1.0F, 0.0F);
                    continue;
                }
                if (lo > -tall - 1.0F) {
                    face(b, xs, zs, 0, 1, 2, 3, lo, lo, u, v, colour, 0.7F, 0.0F, -1.0F, 0.0F);
                }
                if (hi < tall + 1.0F) {
                    face(b, xs, zs, 0, 1, 2, 3, hi, hi, u, v, colour, 1.0F, 0.0F, 1.0F, 0.0F);
                }
                // the sides: where nothing is moved, only those not covered by the next cloud block, as the game's look
                if (!still || !map[px][Math.floorMod(pz - 1, n)]) {
                    side(b, xs, zs, 0, 1, lo, hi, u, v, colour, 0.8F, 0.0F, -1.0F);
                }
                if (!still || !map[Math.floorMod(px + 1, n)][pz]) {
                    side(b, xs, zs, 1, 2, lo, hi, u, v, colour, 0.9F, 1.0F, 0.0F);
                }
                if (!still || !map[px][Math.floorMod(pz + 1, n)]) {
                    side(b, xs, zs, 2, 3, lo, hi, u, v, colour, 0.8F, 0.0F, 1.0F);
                }
                if (!still || !map[Math.floorMod(px - 1, n)][pz]) {
                    side(b, xs, zs, 3, 0, lo, hi, u, v, colour, 0.9F, -1.0F, 0.0F);
                }
            }
        }
        return b.build();
    }

    private static void face(BufferBuilder b, float[] xs, float[] zs, int i0, int i1, int i2, int i3, float ya, float yb, float u, float v,
                             Vec3 colour, float shade, float nx, float ny, float nz) {
        vertex(b, xs[i0], ya, zs[i0], u, v, colour, shade, nx, ny, nz);
        vertex(b, xs[i1], ya, zs[i1], u, v, colour, shade, nx, ny, nz);
        vertex(b, xs[i2], yb, zs[i2], u, v, colour, shade, nx, ny, nz);
        vertex(b, xs[i3], yb, zs[i3], u, v, colour, shade, nx, ny, nz);
    }

    private static void side(BufferBuilder b, float[] xs, float[] zs, int i0, int i1, float lo, float hi, float u, float v, Vec3 colour,
                             float shade, float nx, float nz) {
        vertex(b, xs[i0], lo, zs[i0], u, v, colour, shade, nx, 0.0F, nz);
        vertex(b, xs[i1], lo, zs[i1], u, v, colour, shade, nx, 0.0F, nz);
        vertex(b, xs[i1], hi, zs[i1], u, v, colour, shade, nx, 0.0F, nz);
        vertex(b, xs[i0], hi, zs[i0], u, v, colour, shade, nx, 0.0F, nz);
    }

    private static void vertex(BufferBuilder b, float x, float y, float z, float u, float v, Vec3 colour, float shade, float nx, float ny,
                               float nz) {
        b.addVertex(x, y, z).setUv(u, v).setColor((float) colour.x * shade, (float) colour.y * shade, (float) colour.z * shade, 0.8F)
            .setNormal(nx, ny, nz);
    }

    /** The cloud picture's dots (a resource pack's own, if it has one). */
    private static boolean[][] read(Minecraft minecraft) {
        try (InputStream in = minecraft.getResourceManager().open(PICTURE); NativeImage image = NativeImage.read(in)) {
            // the game lays the picture over 256 blocks of cloud whatever its size (a resource pack's may be bigger)
            int n = 256;
            boolean[][] map = new boolean[n][n];
            for (int x = 0; x < n; x++) {
                for (int z = 0; z < n; z++) {
                    map[x][z] = (image.getPixelRGBA((int) ((x + 0.5) * image.getWidth() / n), (int) ((z + 0.5) * image.getHeight() / n)) >>> 24) > 25;
                }
            }
            return map;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("could not read the game's cloud picture", e);
        }
    }
}
