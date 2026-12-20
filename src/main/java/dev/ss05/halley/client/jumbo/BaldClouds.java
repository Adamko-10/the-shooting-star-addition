package dev.ss05.halley.client.jumbo;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboPass;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.render.ShaderPacks;
import java.io.InputStream;
import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * <b>FABLE'S FILE.</b> The game's clouds while JuMBO's push is at work on them (2026-12-16, task L1): blown out into a ring
 * round a round bald spot, which stays for a game day (Adam: "the clouds moving and shaping a bald spot on the earth that
 * has no clouds and is circular and after the cutscene its also that way still").
 *
 * <p><b>How.</b> The game draws its clouds from one picture (clouds.png, a dot for each 12 x 12 cloud block) and cannot
 * move one of them, and Sodium draws its own from the same picture. So near a bald spot neither is asked:
 * LevelRendererCloudMixin calls {@link #draw} in their place, which draws the very same cloud blocks, in the same places,
 * with the game's own cloud colours and shader, each then moved by {@link #place}. Far from the spot, and with no spot,
 * the game (or Sodium) draws its clouds as ever. Shader packs that draw clouds of their own (Complementary) are left
 * alone: no bald spot with them (Adam was told).
 *
 * <p><b>2026-12-18 (Fable, round 5)</b>, Adam after CME 7: "make the clouds not re allign right before repel shoots
 * (happens right after u trigger repel)" and "after the repel and cme the clouds are really jittery stuttery and glitchy".
 * <ul>
 * <li>Nothing moves in REPEL's wind-up any more (the pull and turn toward whoever winds it up are gone), and an older hole
 * stays just as it is until the push; it closes over the first {@link #OLD_CLOSES} ticks after it, under the push's flash,
 * while the new one opens.</li>
 * <li>Only the cloud blocks that can land near the camera are looked at ({@link #sources}: the push's sums turned round),
 * not every block of a CME's hole (about 55,000 at power 1, every frame).</li>
 * <li>Two meshes. The <i>slow</i> one holds every cloud block that, over one tick, moves within {@link #FAST} of how the
 * whole picture moves with the drift: it is built at most once a client tick and slid with the drift in between, as the
 * game slides its own (so where nothing moves a block it looks exactly like the game's). The <i>fast</i> one holds the
 * few that do not (blocks racing round the rim from deep inside a hole, the rim while a hole opens): those are placed
 * again every frame. So nothing steps any more (it did every 4 ticks, and a standing hole was rebuilt whole 5 times a
 * second).</li>
 * <li>A CME's hole only counts as moving while it opens or closes, and its size is eased between ticks (it is worked out
 * once a tick, ProximaCmeAfter.clouds).</li>
 * </ul>
 */
public final class BaldClouds {
    private static final ResourceLocation PICTURE = new ResourceLocation("textures/environment/clouds.png");
    /** Cloud blocks drawn this far round the camera, in cloud blocks of 12 (the game itself reaches 24 to 40). */
    private static final int REACH = 36;
    private static final double CELL = 12.0;
    /** Clouds are moved out to this many times the bald spot's radius; past it they are the game's, unmoved. */
    private static final double EDGE = 2.4;
    /** 2026-12-18 (round 5): over how many ticks after the push an older hole closes (it stays as it is before). */
    private static final double OLD_CLOSES = 20.0;
    /**
     * 2026-12-18 (round 5): a cloud block that strays further than this (blocks, over one tick) from where sliding the
     * whole picture with the drift would put it is placed again every frame (the fast mesh).
     */
    private static final double FAST = 0.05;
    /** How far past the drawn reach the fast ones are kept in mind (they may come into it within the tick). */
    private static final double FAST_MARGIN = 3.0 * CELL;
    /**
     * The slow mesh is built again before its moved blocks could have strayed this far from their true places (blocks: at
     * the 128 or more blocks up to the clouds, under a pixel at 1080p), at most once a tick. With FAST that is every 2 ticks.
     */
    private static final double STRAY_LIMIT = 0.1;
    /** At most this many cloud blocks along a side are looked at for one build (a guard; a CME's widest needs about 470). */
    private static final int MAX_SPAN = 560;
    private static final BufferBuilder BUILDER = new BufferBuilder(1 << 20);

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
    /** The slow mesh (built at most once a tick, slid with the drift) and the fast one (built every frame). */
    private static final Mesh SLOW = new Mesh();
    private static final Mesh FAST_MESH = new Mesh();
    /** What the slow mesh was built for: the game tick, the colour, the hole, whether anything in it was moved. */
    private static long builtTick = Long.MIN_VALUE;
    private static Vec3 builtColour = Vec3.ZERO;
    @Nullable
    private static Work builtWork;
    private static boolean builtMoved;
    /** The most any moved block in the slow mesh strays from the slide in one tick (blocks; at most FAST). */
    private static double builtStray;
    /** The wind's push on the clouds (JumboFx.cloudSpeedNow) when the slow mesh was built. */
    private static double builtSpeed;
    /** The cloud blocks (the game's grid, x and z) of the fast mesh, found when the slow one was built. */
    private static int[] fastCells = new int[256];
    private static int fastCount;
    private static boolean failed;

    /** 2026-12-18 (round 5): an older hole as it was just before the push, so it can close over after it (or null). */
    @Nullable
    private static Work held;
    /** A CME's hole size the last two ticks (worked out once a tick): eased between them by the partial tick. */
    private static double cmeNow;
    private static double cmePrev;
    private static long cmeTick = Long.MIN_VALUE;

    private BaldClouds() {
    }

    /** From the server: where this world's bald spot is, and how many ticks ago it was made (below 0: none). */
    public static void received(String where, double x, double z, double reach, int age) {
        wide = reach;
        world = where;
        spotX = x;
        spotZ = z;
        made = age < 0 ? Double.NaN : JumboState.clock.getAsDouble() - age;
        builtTick = Long.MIN_VALUE;
    }

    /** Leaving the world. */
    public static void clear() {
        made = Double.NaN;
        dots = null;
        builtTick = Long.MIN_VALUE;
        builtWork = null;
        held = null;
        fastCount = 0;
        cmeTick = Long.MIN_VALUE;
        SLOW.close();
        FAST_MESH.close();
    }

    // ---- What the clouds are doing now. ---------------------------------------------------------------------------------

    /**
     * The clouds round (x, z): a bald spot {@code bald} blocks wide each way, growing by {@code grow} a tick (shrinking if
     * below 0), and the older hole they were moved by first ({@code before}), or null. 2026-12-18 (round 5): the wind-up's
     * pull is gone (Adam: "make the clouds not re allign right before repel shoots").
     */
    private record Work(double x, double z, double bald, double grow, @Nullable Work before) {
        /** Whether its clouds can be seen from here at all. */
        boolean near(double camX, double camZ) {
            return Math.hypot(camX - this.x, camZ - this.z) <= this.bald * EDGE + REACH * CELL + 64.0;
        }

        /** The same a tick on. */
        Work next() {
            return new Work(this.x, this.z, Math.max(0.0, this.bald + this.grow), this.grow, this.before == null ? null : this.before.next());
        }

        /** Whether it is the same hole (or holes) as {@code o}, whatever their sizes now. */
        boolean same(@Nullable Work o) {
            if (o == null || Math.abs(o.x - this.x) > 0.5 || Math.abs(o.z - this.z) > 0.5) {
                return false;
            }
            return this.before == null ? o.before == null : this.before.same(o.before);
        }
    }

    @Nullable
    private static Work work(double camX, double camZ, float partial, long tick) {
        if (JumboState.pushed() && JumboState.skyPhase() == JumboState.PASSING) {
            double since = JumboState.sincePass();
            if (since < JumboPass.PUSH) {
                // 2026-12-18 (round 5): nothing moves in the wind-up (the pull and turn are gone), and an older hole is kept
                // just as it is until the push (it closed over during the wind-up, which read as the clouds "re-aligning")
                Work old = spot(camX, camZ, partial, tick);
                if (old != null) {
                    held = new Work(old.x, old.z, old.bald, 0.0, null);
                }
                return old;
            }
            if (since >= JumboPass.PUSH + 400.0 && !Double.isNaN(made)) {
                held = null;
                return spot(camX, camZ, partial, tick);
            }
            Vec3 at = JumboState.pushAt();
            double s = since - JumboPass.PUSH;
            double bald = JumboPass.bald(s);
            // the older hole (a world has only the one: the server swaps it at the push) closes over as this one opens
            Work before = null;
            if (held != null && s < OLD_CLOSES) {
                double left = held.bald * (1.0 - JumboPass.smooth(s / OLD_CLOSES));
                double then = held.bald * (1.0 - JumboPass.smooth((s + 1.0) / OLD_CLOSES));
                if (left > 1.0) {
                    before = new Work(held.x, held.z, left, then - left, null);
                }
            }
            return new Work(at.x, at.z, bald, JumboPass.bald(s + 1.0) - bald, before);
        }
        held = null;
        return spot(camX, camZ, partial, tick);
    }

    @Nullable
    private static Work spot(double camX, double camZ, float partial, long tick) {
        // 2026-12-17 (Fable, C3): a Proxima CME coming down opens them itself, until the server's word of its own takes over
        // (one far away leaves the spot that can be seen from here alone)
        Work own = own();
        double[] cme = dev.ss05.halley.client.proxima.ProximaCmeAfter.clouds();
        // 2026-12-18 (round 5): its size is worked out once a tick (at the tick's start), so it stepped every tick while it
        // opened (about 20 blocks a tick at first): eased here between the last two ticks' sizes, a tick behind
        if (tick != cmeTick) {
            double size = cme == null ? 0.0 : cme[2];
            cmePrev = cmeTick == tick - 1 ? cmeNow : size;
            cmeNow = size;
            cmeTick = tick;
        }
        if (cme != null) {
            double bald = Mth.lerp(partial, cmePrev, cmeNow);
            Work down = new Work(cme[0], cme[1], bald, cmeNow - cmePrev, null);
            if (bald > 1.0 && (own == null || down.near(camX, camZ) || !own.near(camX, camZ))) {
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
        double bald = size(age);
        if (bald <= 1.0) {
            return null;
        }
        return new Work(spotX, spotZ, bald, size(age + 1.0) - bald, null);
    }

    /** The world's own hole's size this many ticks after it was made (REPEL's or a CME's). */
    private static double size(double age) {
        return wide == JumboPass.BALD ? JumboPass.bald(age) : dev.ss05.halley.ProximaCmePlan.Sky.clouds(age, wide);
    }

    /**
     * Where the middle of the cloud block at (x, z) from the spot goes: {x, z, how far it is piled into the rim}. The push
     * moves what was inside {@link #EDGE} bald radii out into a ring, so nothing is taken away: it is crowded together round
     * the edge (the previz's own sums, film.js clouds()). Straight out from the middle, so no angles are needed.
     */
    private static double[] place(Work w, double x, double z) {
        double r = Math.sqrt(x * x + z * z);
        double q = r;
        double pile = 0.0;
        if (w.bald > 1.0) {
            if (r < w.bald * EDGE) {
                q = w.bald + r / (w.bald * EDGE) * (w.bald * (EDGE - 1.0));
            }
            double off = (q - w.bald * 1.1) / (w.bald * 0.28 + 1.0);
            pile = Math.exp(-off * off);
        }
        if (r < 1.0E-9) {
            return new double[]{q, 0.0, pile};
        }
        double k = q / r;
        return new double[]{x * k, z * k, pile};
    }

    /** How far from the middle a cloud block came from that lands {@code q} from it (place turned round). */
    private static double unplace(Work w, double q) {
        if (w.bald <= 1.0 || q >= w.bald * EDGE) {
            return q;
        }
        return Math.max(0.0, (q - w.bald) * EDGE / (EDGE - 1.0));
    }

    /**
     * The box (world {x0, x1, z0, z1}) round every cloud block's middle that {@link #place} puts inside the box {@code b};
     * null: none (all of {@code b} is in the hole). 2026-12-18 (round 5): so only what can be seen is looked at.
     */
    @Nullable
    private static double[] sources(@Nullable Work w, @Nullable double[] b) {
        if (b == null || w == null || w.bald <= 1.0) {
            return b;
        }
        double x0 = b[0] - w.x;
        double x1 = b[1] - w.x;
        double z0 = b[2] - w.z;
        double z1 = b[3] - w.z;
        double qmin = Math.hypot(Mth.clamp(0.0, x0, x1), Mth.clamp(0.0, z0, z1));
        double qmax = Math.max(Math.max(Math.hypot(x0, z0), Math.hypot(x1, z0)), Math.max(Math.hypot(x0, z1), Math.hypot(x1, z1)));
        if (qmax < w.bald) {
            return null;
        }
        double rmin = unplace(w, Math.max(qmin, w.bald));
        double rmax = unplace(w, qmax);
        if (qmin <= 0.0) {
            // the box holds the middle: every way out
            return new double[]{w.x - rmax, w.x + rmax, w.z - rmax, w.z + rmax};
        }
        // the middle is outside the box, so the box is seen within less than half a turn: the corners give its two sides
        double mid = Math.atan2((z0 + z1) * 0.5, (x0 + x1) * 0.5);
        double lo = 0.0;
        double hi = 0.0;
        double[][] corners = {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}};
        for (double[] c : corners) {
            double d = Mth.wrapDegrees(Math.toDegrees(Math.atan2(c[1], c[0]) - mid));
            lo = Math.min(lo, d);
            hi = Math.max(hi, d);
        }
        double a0 = mid + Math.toRadians(lo);
        double a1 = mid + Math.toRadians(hi);
        double[] box = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double r : new double[]{rmin, rmax}) {
            grow(box, r * Math.cos(a0), r * Math.sin(a0));
            grow(box, r * Math.cos(a1), r * Math.sin(a1));
        }
        // the far arc bulges out where it crosses an axis
        for (int k = -4; k <= 4; k++) {
            double axis = k * Math.PI * 0.5;
            if (axis > a0 && axis < a1) {
                grow(box, rmax * Math.cos(axis), rmax * Math.sin(axis));
            }
        }
        return new double[]{box[0] + w.x, box[1] + w.x, box[2] + w.z, box[3] + w.z};
    }

    private static void grow(double[] box, double x, double z) {
        box[0] = Math.min(box[0], x);
        box[1] = Math.max(box[1], x);
        box[2] = Math.min(box[2], z);
        box[3] = Math.max(box[3], z);
    }

    /**
     * How much of a cloud block is left: one drifting right over the middle of a bald spot would race round half its rim in a
     * few seconds, so those that come from there are small, down to nothing.
     */
    private static double whole(Work w, double x, double z) {
        return Mth.lerp(Math.min(1.0, Math.max(0.0, w.bald - 1.0) / 60.0), 1.0, JumboPass.smooth(Math.hypot(x, z) / 36.0));
    }

    /**
     * Where the cloud block at (x, z) from w's middle comes to lie, through the older hole first: {x, z from w's middle,
     * pile, size, 1 if nothing moved it at all (then it is the game's own, as the game draws it)}.
     */
    private static double[] land(Work w, double x, double z) {
        double size = whole(w, x, z);
        double hadPile = 0.0;
        double fx = x;
        double fz = z;
        if (w.before != null) {
            double bx = x + w.x - w.before.x;
            double bz = z + w.z - w.before.z;
            double[] first = place(w.before, bx, bz);
            size *= whole(w.before, bx, bz);
            hadPile = first[2];
            fx = first[0] + w.before.x - w.x;
            fz = first[1] + w.before.z - w.z;
        }
        double[] at = place(w, fx, fz);
        boolean still = size > 0.999 && Math.abs(at[0] - x) < 0.01 && Math.abs(at[1] - z) < 0.01;
        return new double[]{at[0], at[1], Math.max(at[2], hadPile), size, still ? 1.0 : 0.0};
    }

    // ---- Drawing. -------------------------------------------------------------------------------------------------------

    /** One mesh of cloud blocks, and where the camera and the drift were when it was built (it is drawn slid from there). */
    private static final class Mesh {
        @Nullable
        VertexBuffer buffer;
        boolean empty = true;
        Vec3 at = Vec3.ZERO;
        double drift;

        void upload(@Nullable BufferBuilder.RenderedBuffer data, double camX, double camY, double camZ, double drift) {
            this.at = new Vec3(camX, camY, camZ);
            this.drift = drift;
            if (data == null) {
                this.empty = true;
                return;
            }
            if (this.buffer == null) {
                this.buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            }
            this.buffer.bind();
            this.buffer.upload(data);
            VertexBuffer.unbind();
            this.empty = false;
        }

        void draw(Matrix4f base, Matrix4f projection, double camX, double camY, double camZ, double drift) {
            if (this.empty || this.buffer == null) {
                return;
            }
            // between two builds the whole picture moves with the camera, and west with the drift
            Matrix4f view = new Matrix4f(base).translate((float) (this.at.x - camX - (drift - this.drift)), (float) (this.at.y - camY),
                (float) (this.at.z - camZ));
            this.buffer.bind();
            this.buffer.drawWithShader(view, projection, RenderSystem.getShader());
        }

        void close() {
            if (this.buffer != null) {
                this.buffer.close();
                this.buffer = null;
            }
            this.empty = true;
        }
    }

    /**
     * Draws the clouds in the game's place, when there is something to show from here; false: the game should draw them.
     * {@code ticks}: the renderer's count its clouds drift by (with JuMBO's wind already in it).
     */
    public static boolean draw(PoseStack pose, Matrix4f projection, int ticks, float partial, double camX,
                               double camY, double camZ) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        CloudStatus kind = minecraft.options.getCloudsType();
        if (failed || level == null || kind == CloudStatus.OFF || ShaderPacks.active()) {
            return false;
        }
        float height = level.effects().getCloudHeight();
        long tick = level.getGameTime();
        Work w = Float.isNaN(height) ? null : work(camX, camZ, partial, tick);
        if (w == null || !w.near(camX, camZ) && (w.before == null || !w.before.near(camX, camZ))) {
            return false;
        }
        try {
            if (dots == null) {
                dots = read(minecraft);
            }
            boolean fancy = kind == CloudStatus.FANCY;
            double drift = ((double) ticks + partial) * 0.03;
            Vec3 colour = level.getCloudColor(partial);
            // the slow mesh: at most once a tick (sooner only for a new hole, a jump of the camera or the colour), and then
            // only if something in it moves against the picture or its look changed; the fast one every frame
            boolean fresh = builtTick == Long.MIN_VALUE || builtWork == null || !w.same(builtWork)
                || SLOW.at.distanceToSqr(camX, camY, camZ) > 64.0 * 64.0 || builtColour.distanceToSqr(colour) > 0.01;
            // (its moved blocks stray from the slide by at most builtStray a tick: rebuilt once that could add up to STRAY_LIMIT)
            // (and every half second anyway, or when the wind's speed changed, so the fast and slow blocks are sorted again)
            boolean due = !fresh && tick != builtTick && (builtMoved && ((tick - builtTick) * builtStray >= STRAY_LIMIT || tick - builtTick >= 10
                || Math.abs(JumboFx.cloudSpeedNow() - builtSpeed) > 0.01)
                || Math.abs(w.bald - builtWork.bald) > 2.0 || builtColour.distanceToSqr(colour) > 2.0E-4
                || SLOW.at.distanceToSqr(camX, camY, camZ) > 16.0 * 16.0);
            if (fresh || due) {
                buildSlow(w, fancy, drift, camX, camY, camZ, height, colour);
                builtTick = tick;
                builtColour = colour;
                builtWork = w;
            }
            if (fastCount > 0) {
                FAST_MESH.upload(buildFast(w, fancy, drift, camX, camY, camZ, height, colour), camX, camY, camZ, drift);
            } else {
                FAST_MESH.empty = true;
            }
            FogRenderer.levelFogColor();
            Matrix4f base = new Matrix4f(pose.last().pose());
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            RenderSystem.depthMask(true);
            RenderSystem.setShader(GameRenderer::getPositionTexColorNormalShader);
            RenderSystem.setShaderTexture(0, PICTURE);
            try {
                if (fancy) {
                    RenderSystem.colorMask(false, false, false, false);
                    SLOW.draw(base, projection, camX, camY, camZ, drift);
                    FAST_MESH.draw(base, projection, camX, camY, camZ, drift);
                    RenderSystem.colorMask(true, true, true, true);
                }
                SLOW.draw(base, projection, camX, camY, camZ, drift);
                FAST_MESH.draw(base, projection, camX, camY, camZ, drift);
            } finally {
                VertexBuffer.unbind();
                RenderSystem.colorMask(true, true, true, true);
                RenderSystem.enableCull();
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            }
            return true;
        } catch (RuntimeException | LinkageError broken) {
            if (BUILDER.building()) {
                BUILDER.end().release();
            }
            failed = true;
            HalleyAddon.LOG.error("JuMBO's bald spot in the clouds stopped drawing; the game draws its clouds again", broken);
            return false;
        }
    }

    /** Half the width of the square round the camera that cloud blocks are drawn in. */
    private static double reach() {
        return (REACH + 1) * CELL;
    }

    /**
     * Builds the slow mesh and finds the fast cloud blocks. Only the cloud blocks that can land near the camera are looked
     * at: the square round it turned back through the holes ({@link #sources}).
     */
    private static void buildSlow(Work w, boolean fancy, double drift, double camX, double camY, double camZ, float height, Vec3 colour) {
        boolean[][] map = dots;
        int n = map.length;
        float y0 = (float) (height - camY + 0.33);
        double reach = reach();
        double keep = reach + FAST_MARGIN;
        double[] box = sources(w.before, sources(w, new double[]{camX - keep, camX + keep, camZ - keep, camZ + keep}));
        fastCount = 0;
        builtMoved = false;
        builtStray = 0.0;
        if (box == null) {
            SLOW.upload(null, camX, camY, camZ, drift);
            return;
        }
        // the game's own grid: 12 blocks, moved by the drift in x and a third of a block's width in z (a block's middle at
        // ((i + 0.5) * 12 - drift, (j + 0.5 - 0.33) * 12))
        int i0 = Mth.ceil((box[0] + drift) / CELL - 0.5) - 1;
        int i1 = Mth.floor((box[1] + drift) / CELL - 0.5) + 1;
        int j0 = Mth.ceil(box[2] / CELL - 0.17) - 1;
        int j1 = Mth.floor(box[3] / CELL - 0.17) + 1;
        if (i1 - i0 > MAX_SPAN || j1 - j0 > MAX_SPAN) {
            // (a guard: never more than this, centred where the camera's own blocks are)
            int ci = Mth.floor((camX + drift) / CELL);
            int cj = Mth.floor(camZ / CELL + 0.33);
            i0 = Math.max(i0, ci - MAX_SPAN / 2);
            i1 = Math.min(i1, ci + MAX_SPAN / 2);
            j0 = Math.max(j0, cj - MAX_SPAN / 2);
            j1 = Math.min(j1, cj + MAX_SPAN / 2);
        }
        // how far the picture slides in one tick (west with the game's drift, less what JuMBO's wind carries east), and the
        // holes a tick on: a block that strays from that slide by more than FAST over the tick goes in the fast mesh
        builtSpeed = JumboFx.cloudSpeedNow();
        double step = 0.03 - builtSpeed;
        Work next = w.next();
        BufferBuilder b = BUILDER;
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        boolean any = false;
        for (int i = i0; i <= i1; i++) {
            int px = Math.floorMod(i, n);
            double x = (i + 0.5) * CELL - drift - w.x;
            for (int j = j0; j <= j1; j++) {
                int pz = Math.floorMod(j, n);
                if (!map[px][pz]) {
                    continue;
                }
                double z = (j + 0.5 - 0.33) * CELL - w.z;
                double[] l = land(w, x, z);
                double lx = w.x + l[0] - camX;
                double lz = w.z + l[1] - camZ;
                if (Math.abs(lx) > keep || Math.abs(lz) > keep || l[3] < 0.02) {
                    continue;
                }
                if (l[4] == 0.0) {
                    builtMoved = true;
                    double[] then = land(next, x - step, z);
                    double stray = Math.hypot(then[0] - (l[0] - step), then[1] - l[1]) + 14.0 * Math.abs(then[2] - l[2])
                        + 6.0 * Math.abs(then[3] - l[3]);
                    if (stray > FAST) {
                        if (fastCount * 2 + 2 > fastCells.length) {
                            fastCells = Arrays.copyOf(fastCells, fastCells.length * 2);
                        }
                        fastCells[fastCount * 2] = i;
                        fastCells[fastCount * 2 + 1] = j;
                        fastCount++;
                        continue;
                    }
                    builtStray = Math.max(builtStray, stray);
                }
                if (Math.abs(lx) > reach || Math.abs(lz) > reach) {
                    continue;
                }
                emit(b, map, n, px, pz, l, lx, lz, fancy, y0, colour);
                any = true;
            }
        }
        BufferBuilder.RenderedBuffer data = b.endOrDiscardIfEmpty();
        SLOW.upload(any ? data : null, camX, camY, camZ, drift);
        if (!any && data != null) {
            data.release();
        }
    }

    /** Places the fast cloud blocks again, as they are this frame. */
    @Nullable
    private static BufferBuilder.RenderedBuffer buildFast(Work w, boolean fancy, double drift, double camX, double camY, double camZ, float height, Vec3 colour) {
        boolean[][] map = dots;
        int n = map.length;
        float y0 = (float) (height - camY + 0.33);
        double reach = reach();
        BufferBuilder b = BUILDER;
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        boolean any = false;
        for (int k = 0; k < fastCount; k++) {
            int i = fastCells[k * 2];
            int j = fastCells[k * 2 + 1];
            int px = Math.floorMod(i, n);
            int pz = Math.floorMod(j, n);
            double[] l = land(w, (i + 0.5) * CELL - drift - w.x, (j + 0.5 - 0.33) * CELL - w.z);
            double lx = w.x + l[0] - camX;
            double lz = w.z + l[1] - camZ;
            if (Math.abs(lx) > reach || Math.abs(lz) > reach || l[3] < 0.02) {
                continue;
            }
            emit(b, map, n, px, pz, l, lx, lz, fancy, y0, colour);
            any = true;
        }
        BufferBuilder.RenderedBuffer data = b.endOrDiscardIfEmpty();
        if (!any && data != null) {
            data.release();
            return null;
        }
        return data;
    }

    /** One cloud block's faces, at (lx, lz) from the camera ({@code l}: from {@link #land}). */
    private static void emit(BufferBuilder b, boolean[][] map, int n, int px, int pz, double[] l, double lx, double lz, boolean fancy,
                             float y0, Vec3 colour) {
        boolean still = l[4] != 0.0;
        double pile = l[2];
        // in the rim they are crowded: each a little smaller, taller, and at heights of their own
        double half = CELL * 0.5 * l[3] * (still ? 1.0 : 1.0 - 0.2 * pile);
        float lift = (float) (pile * 14.0 * ((px * 37 + pz * 91 & 63) / 63.0));
        float tall = (float) (4.0 + pile * 9.0);
        float u = (px + 0.5F) / n;
        float v = (pz + 0.5F) / n;
        float[] xs = {(float) (lx - half), (float) (lx + half), (float) (lx + half), (float) (lx - half)};
        float[] zs = {(float) (lz - half), (float) (lz - half), (float) (lz + half), (float) (lz + half)};
        float lo = y0 + lift;
        float hi = lo + tall;
        if (!fancy) {
            face(b, xs, zs, 0, 1, 2, 3, lo, lo, u, v, colour, 1.0F, 0.0F, -1.0F, 0.0F);
            return;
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
        b.vertex(x, y, z).uv(u, v).color((float) colour.x * shade, (float) colour.y * shade, (float) colour.z * shade, 0.8F)
            .normal(nx, ny, nz).endVertex();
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
