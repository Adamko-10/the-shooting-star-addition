package dev.ss05.halley.client.roche;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.RocheParams;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.film.RocheStoryboard;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.render.CometVisuals;
import dev.ss05.halley.client.render.GlowBatch;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche on a client: what is heard and seen on the land (docs/2.0.0-PLAN.md, stage 1). The ice world, its
 * pieces and the ring are drawn in the sky by {@link RocheSky}; the rest is split by kind: {@link RocheSounds} (all that is
 * heard), {@link RocheRain} (the burning pieces, their landings, particles), {@link RocheScreen} (jolts, impact frames, the
 * hush) and {@link RocheBurst} (the break-up's light on the land). This class keeps what they share: the plan, the clock, the
 * far fireballs, and when each is called. It talks to the remote through Luna's {@link MoonFx.Host} and
 * {@link MoonFx.Screen}, the same for every skill.
 */
public final class RocheFx {
    private static final List<RocheFx> ACTIVE = new ArrayList<>();

    public final RochePlan plan;
    public final boolean mine;
    final MoonFx.Host host;
    /** One steady run of random numbers for all its parts (the strike's seed). */
    final RandomSource random;
    /** The share of particles the player's setting asks for (1: all). */
    final float particles;
    /** Since when this game has watched it, and whether it shows its world at all. */
    public final RocheArrival arrival;
    private final RocheSounds sounds;
    private final RocheRain rain;
    private final RocheScreen onScreen;
    private final RocheBurst burst;
    /**
     * Whether its ring is no longer its own to draw: handed over to {@link RocheRings} (it stays in the sky after the strike), or
     * taken out of the sky by the server.
     */
    boolean ringKept;
    /** The far fireballs (looks only), worked out once; each set down on the ground once its land is loaded here. */
    private final RochePlan.Impact[] far = new RochePlan.Impact[RochePlan.FAR_FALLS];
    private final boolean[] farGrounded = new boolean[RochePlan.FAR_FALLS];
    /** The plan's last tick before this one that was counted, and this one (see {@link #crossed}). */
    private int fromT = Integer.MIN_VALUE;
    private int lastT = Integer.MIN_VALUE;

    public RocheFx(MoonFx.Host host, int casterId, Vec3 target, long seed, int[] data) {
        this.host = host;
        this.plan = new RochePlan(target, seed, RocheParams.decode(data));
        Minecraft minecraft = Minecraft.getInstance();
        this.mine = minecraft.player != null && minecraft.player.getId() == casterId;
        this.arrival = new RocheArrival(data);
        this.random = RandomSource.create(seed);
        ParticleStatus status = minecraft.options.particles().get();
        this.particles = status == ParticleStatus.ALL ? 1.0F : status == ParticleStatus.DECREASED ? 0.45F : 0.12F;
        for (int i = 0; i < this.far.length; i++) {
            this.far[i] = this.plan.far(i);
        }
        this.sounds = new RocheSounds(this);
        this.rain = new RocheRain(this);
        this.onScreen = new RocheScreen(this);
        this.burst = new RocheBurst(this);
        ACTIVE.add(this);
    }

    /** Far fireball {@code i}, set down on the ground the first time its land is loaded here (else at the mark's height). */
    RochePlan.Impact far(int i) {
        RochePlan.Impact f = this.far[i];
        if (!this.farGrounded[i]) {
            ClientLevel level = Minecraft.getInstance().level;
            int x = Mth.floor(f.x());
            int z = Mth.floor(f.z());
            if (level != null && level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                this.farGrounded[i] = true;
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
                boolean water = level.getBlockState(new net.minecraft.core.BlockPos(x, y - 1, z)).getFluidState()
                    .is(net.minecraft.tags.FluidTags.WATER);
                f = new RochePlan.Impact(f.x(), y, f.z(), f.radius(), 0.0, 0.0, f.tick(), false, f.index(), water);
                this.far[i] = f;
            }
        }
        return f;
    }

    public static List<RocheFx> active() {
        return ACTIVE;
    }

    /** Leaving the world: every running Roche stops, as Halley's and Luna's do. */
    public static void clearAll() {
        for (RocheFx fx : List.copyOf(ACTIVE)) {
            fx.removed();
        }
        ACTIVE.clear();
        RocheRings.clearAll();
        RocheSky.tryAgain();
    }

    public void removed() {
        ACTIVE.remove(this);
        this.sounds.removed();
    }

    /** Whether it is still one of the running ones (its music stops once it is not). */
    boolean running() {
        return ACTIVE.contains(this);
    }

    /** The strike's clock (ticks since the cast, at the remote's speed slider). */
    public float time(float partial) {
        return this.host.clock(partial);
    }

    /** How much of the screen the caster's film has (0: none). */
    public float filmWeight() {
        return this.host.filmWeight();
    }

    /** The film's clock, or NaN when no film plays. */
    public float filmTime(float partial) {
        return this.host.filmTime(partial);
    }

    public boolean finished(float partial) {
        return this.host.clock(partial) > RochePlan.DURATION;
    }

    /** Whether this client's screen shows a Roche film's space shots now: nothing of the land is seen then. */
    public static boolean filmInSpace(float partial) {
        for (RocheFx fx : ACTIVE) {
            // (no film: its clock is NaN, which covers nothing)
            if (fx.filmWeight() > 0.5F && RocheCosmos.covers(fx.filmTime(partial))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether this client's screen is riding down with the main piece now (its film's {@link RocheStoryboard#RIDE}): that piece hangs
     * over the cloud layer, and a cloud stood right in front of it, so none are drawn for this second (client/sky/HalleySky.addLayers: with clear clouds the game skips them).
     * They go and come back under the white that hides the shot's two cuts.
     */
    public static boolean filmRides(float partial) {
        for (RocheFx fx : ACTIVE) {
            float t = fx.filmTime(partial);
            if (fx.filmWeight() > 0.5F && t >= RocheStoryboard.RIDE && t < RochePlan.IMPACT) {
                return true;
            }
        }
        return false;
    }

    // ---- Tick by tick. ---------------------------------------------------------------------------------------------

    /**
     * Whether the plan's tick {@code x} came with this client tick: what starts at a tick asks this, never {@code t == x}. The
     * Shooting Star's clock runs at the remote's speed slider, so it can step over ticks (3x) or stand on one for several client
     * ticks (0.3x); so each is crossed once, whatever the speed. Not one from before this game came ({@link RocheArrival#seen}).
     */
    boolean crossed(int x) {
        return this.fromT < x && x <= this.lastT && this.arrival.seen(x);
    }

    /** For what goes on every {@code every} ticks: the multiple of it that came with this client tick, or -1 for none. */
    int beat(int every) {
        int beat = Math.floorDiv(this.lastT, every) * every;
        return beat > this.fromT ? beat : -1;
    }

    public void tick(Minecraft minecraft, ClientLevel level, int t) {
        boolean here = this.arrival.arrived(minecraft, t);
        if (t <= this.lastT) {
            // no new tick of the plan yet (a slow cast): nothing twice
            return;
        }
        // counted in another world too, so that what went by meanwhile does not all go off on the way back
        this.fromT = this.lastT == Integer.MIN_VALUE ? t - 1 : this.lastT;
        this.lastT = t;
        if (!here) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.mainCamera().position();
        // the ring stays after the strike: handed over just before its end
        if (!this.ringKept && t >= RochePlan.RING_KEPT) {
            this.ringKept = true;
            RocheRings.add(level, this.plan);
        }
        // far fireballs out of the ring (looks only)
        for (int i = 0; i < RochePlan.FAR_FALLS; i++) {
            RochePlan.Impact far = this.far(i);
            if (this.crossed(far.tick())) {
                this.sounds.farLanded(far, camera);
            }
        }
        this.sounds.tick(camera, t);
        this.burst.tick(camera, t);
        for (RochePlan.Impact c : this.plan.impacts()) {
            if (this.crossed(c.tick())) {
                // (in debug.log: one line a landing, whatever the speed)
                HalleyAddon.LOG.debug("SA-03A Roche: piece {} of {} landed, plan tick {} at {}{}", c.index() + 1, this.plan.impacts().size(),
                    c.tick(), t, c.main() ? " (the main one)" : "");
                this.sounds.landed(c);
                this.rain.landed(level, c);
                this.onScreen.landed(c);
            }
        }
        this.rain.tick(level, t);
    }

    // ---- Frame by frame. -------------------------------------------------------------------------------------------

    /** Before any of the world's added light is drawn (client/render/CometRenderer): what has to cover what is behind it. */
    public void cover(LevelRenderContext frame, float partial, CometVisuals.Land land) {
        if (this.arrival.here()) {
            this.rain.cover(frame, partial, land);
        }
    }

    /** Its light in the world (client/render/CometRenderer): the burning pieces and their landings, the break-up's. */
    public void render(GlowBatch world, GlowBatch glare, float partial, CometVisuals.Land land) {
        if (this.arrival.here()) {
            this.rain.render(world, glare, partial, land);
            this.burst.render(world, glare, partial, land);
        }
    }

    public void screen(MoonFx.Screen screen, float partial) {
        if (this.arrival.watching()) {
            this.onScreen.screen(screen, partial);
            this.burst.screen(screen, partial);
        }
    }
}
