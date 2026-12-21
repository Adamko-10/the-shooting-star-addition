package dev.ss05.halley.client.roche;

import dev.ss05.halley.RocheParams;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.StrikeMusic;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.render.GlowBatch;
import dev.ss05.halley.client.render.Shapes;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche on a client: what is heard and seen on the land (docs/2.0.0-PLAN.md, stage 1). The ice world, its
 * pieces and the ring are drawn in the sky by {@link RocheSky}; here: the far hum, the cracks like thunder as it is
 * pulled apart, the rumble as it unravels; the burning pieces coming down with their steam trails (each a tearing
 * whistle, a crack and a thump, ice and rock thrown up, steam); the hush; the main piece (a white-blue flash, impact
 * frames, a long roar); frost spreading; steam venting from the bowls. Its sounds are the addon's others, pitched,
 * until it has its own (stage 2, with its film). It talks to the remote through Luna's {@link MoonFx.Host} and
 * {@link MoonFx.Screen}, the same for every skill.
 */
public final class RocheFx {
    private static final List<RocheFx> ACTIVE = new ArrayList<>();
    /** A burning piece's head: white-hot, its edge orange; its trail of steam: blue-white. */
    private static final int HOT = 0xFFE6C2;
    private static final int FIRE = 0xFF9A4A;
    private static final int STEAM = 0xDDEEFF;
    private static final int ICE = 0xA9D8F2;
    /** Waves running out over water. */
    private static final int WAVE = 0xE6F4FF;
    /** The rings of dust running out along the ground. */
    private static final int DUST = 0xC9B49A;

    public final RochePlan plan;
    public final boolean mine;
    private final MoonFx.Host host;
    private final RandomSource random;
    private final float particles;
    /** Since when this game has watched it, and whether it shows its world at all. */
    public final RocheArrival arrival;
    /** How far from the mark (in blocks) a player outside the film still hears its music (its sky is seen far off). */
    private static final double MUSIC_RANGE = 1500.0;
    private StrikeMusic music;
    /** Whether its ring has been handed over to {@link RocheRings} (it stays in the sky after the strike). */
    boolean ringKept;
    /** The far fireballs (looks only), worked out once; each set down on the ground once its land is loaded here. */
    private final RochePlan.Impact[] far = new RochePlan.Impact[RochePlan.FAR_FALLS];
    private final boolean[] farGrounded = new boolean[RochePlan.FAR_FALLS];
    /**
     * The heavy pieces' impact frames (2026-12-01, his words: "not enough cool impact frames"): punchy runs of four or
     * five, a different run for each piece, one frame a tick (RimuLib's impact looks, as Halley's and Luna's use).
     */
    private static final int[][] HEAVY_FRAMES = {{9, 15, 2}, {3, 1, 3}, {10, 17, 9}, {16, 19, 2}, {9, 3, 15}};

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
        ACTIVE.add(this);
    }

    /** Far fireball {@code i}, set down on the ground the first time its land is loaded here (else at the mark's height). */
    private RochePlan.Impact far(int i) {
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
    }

    public void removed() {
        ACTIVE.remove(this);
        if (this.music != null) {
            Minecraft.getInstance().getSoundManager().stop(this.music);
            this.music = null;
        }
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

    // ---- Sounds and particles, tick by tick. ----------------------------------------------------------------------

    public void tick(Minecraft minecraft, ClientLevel level, int t) {
        if (!this.arrival.arrived(minecraft, t)) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        // the ring stays after the strike: handed over just before its end
        if (!this.ringKept && t >= RochePlan.RING_KEPT) {
            this.ringKept = true;
            RocheRings.add(level, this.plan);
        }
        // far fireballs out of the ring: a late, far thump each (looks only)
        for (int i = 0; i < RochePlan.FAR_FALLS; i++) {
            RochePlan.Impact far = this.far(i);
            if (far.tick() == t) {
                double d = camera.distanceTo(far.at());
                if (d < 400.0) {
                    this.play(HalleyContent.ROCHE_HIT.get(), far.at(), 0.6F, 0.55F + this.random.nextFloat() * 0.1F);
                } else if (d < 1000.0 && far.radius() > 9.0) {
                    this.play(HalleyContent.MOON_SHOCKWAVE.get(), far.at(), 0.5F, 0.7F);
                }
            }
        }
        if (t == RochePlan.PRESS && this.mine) {
            SoundEvent press = this.host.remoteSound(true);
            if (press != null) {
                this.play(press, camera, 0.06F, 1.0F);
            }
        }
        // the sky's sounds come from where the ice world hangs (far off, all round: heard by everyone in range)
        Vec3 sky = camera.add(this.plan.bodyDirection(t).scale(60.0));
        // its music (a recut of Luna's theme, art/make_roche_music.sh: its drop on the main piece), for the caster and
        // anyone near, with the Music switch on the remote's plate on
        if (t == RochePlan.HUM && HalleyClientConfig.lunaMusic() && (this.mine || camera.distanceTo(this.plan.target) <= MUSIC_RANGE)) {
            this.music = StrikeMusic.play("roche_music", this.host, RochePlan.HUM, () -> this.time(0.0F), () -> !ACTIVE.contains(this));
        }
        if (t == RochePlan.HUM || t == RochePlan.HUM + 120 || t == RochePlan.HUM + 240) {
            this.play(HalleyContent.ROCHE_HUM.get(), sky, 0.6F, 1.0F);
        }
        if (t == RochePlan.STRETCH_FROM + 20 || t == RochePlan.STRETCH_FROM + 100) {
            this.play(HalleyContent.ROCHE_GROAN.get(), sky, 0.6F, 0.9F + this.random.nextFloat() * 0.1F);
        }
        // 2.0.0 (Adam: the stretch "more cinematic with more sfx"): deeper groans between, a rumble under it all, the
        // roar of it giving way building to the break, and a breath in just before it blows
        if (t == RochePlan.STRETCH_FROM + 60 || t == RochePlan.STRETCH_FROM + 140) {
            this.play(HalleyContent.ROCHE_GROAN.get(), sky, 0.75F, t == RochePlan.STRETCH_FROM + 60 ? 0.7F : 0.8F);
        }
        if (t == RochePlan.STRETCH_FROM + 40) {
            this.play(HalleyContent.MOON_RUMBLE.get(), sky, 0.7F, 0.75F);
        }
        if (t == RochePlan.UNRAVEL - 50) {
            this.play(HalleyContent.MOON_BUILDUP.get(), sky, 0.9F, 0.8F);
        }
        if (t == RochePlan.UNRAVEL - 13) {
            this.play(HalleyContent.MOON_INHALE.get(), sky, 0.9F, 0.8F);
        }
        if (t >= RochePlan.UNRAVEL - 70 && t < RochePlan.UNRAVEL && t % 7 == 0) {
            float near = (t - (RochePlan.UNRAVEL - 70)) / 70.0F;
            this.play(HalleyContent.ROCHE_CRACK.get(), sky, 0.4F + 0.4F * near, 0.85F + 0.3F * near + this.random.nextFloat() * 0.1F);
        }
        if (t == RochePlan.UNRAVEL) {
            this.play(HalleyContent.MOON_SHOCKWAVE.get(), sky, 0.9F, 0.8F);
        }
        if (t == RochePlan.UNRAVEL + 10) {
            this.play(HalleyContent.MOON_DEBRIS.get(), sky, 0.8F, 0.8F);
        }
        if (t == RochePlan.RING_FROM + 20) {
            this.play(HalleyContent.ROCHE_RING.get(), sky, 0.7F, 1.0F);
        }
        // pulled apart: late cracks, like far thunder
        if (t >= RochePlan.STRETCH_FROM && t < RochePlan.GONE && t % 23 == 0) {
            this.play(HalleyContent.ROCHE_CRACK.get(), sky, 0.45F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        if (t == RochePlan.UNRAVEL) {
            this.play(HalleyContent.ROCHE_TEAR.get(), sky, 0.9F, 1.0F);
        }
        for (RochePlan.Impact c : this.plan.impacts()) {
            int left = c.tick() - t;
            // the tearing whistle as it comes down, then the landing
            if (left == (c.main() ? 40 : 24)) {
                this.play(HalleyContent.ROCHE_WHISTLE.get(), c.at(), c.main() ? 1.0F : 0.5F, c.main() ? 0.75F : 1.0F + this.random.nextFloat() * 0.25F);
            }
            if (left == 0) {
                this.land(level, c, camera);
                // the bigger pieces kick the camera too (The Shooting Star's own shake, by distance)
                if (this.plan.heavy(c) || this.plan.middling(c)) {
                    this.host.shake(c.at(), this.plan.heavy(c) ? 0.6F : 0.32F, c.radius() * 30.0);
                }
            }
            if (left < 0 && left > -300 && t % 5 == 0) {
                this.steam(level, c, -left);
            }
        }
        // the breath in before the main piece (as Luna's)
        if (t == RochePlan.IMPACT - 13) {
            this.play(HalleyContent.MOON_INHALE.get(), this.plan.target, 1.0F, 0.85F);
        }
        for (int jolt : RochePlan.FROST) {
            if (t == jolt) {
                this.play(HalleyContent.ROCHE_FROST.get(), this.plan.target, 0.8F, 1.0F);
            }
        }
    }

    /** A piece lands: its sounds, the ice and rock thrown up, the steam. */
    private void land(ClientLevel level, RochePlan.Impact c, Vec3 camera) {
        Vec3 at = c.at();
        if (c.water()) {
            this.splash(level, c);
            return;
        }
        if (c.main()) {
            this.play(HalleyContent.ROCHE_IMPACT.get(), at, 1.3F, 1.0F);
            this.play(HalleyContent.MOON_SHOCKWAVE.get(), at, 0.7F, 1.1F);
        } else {
            float size = (float) Mth.clamp(c.radius() / 10.0, 0.5, 2.0);
            this.play(HalleyContent.ROCHE_HIT.get(), at, 0.5F + 0.3F * size, 1.25F - 0.2F * size);
            if (this.plan.heavy(c)) {
                // a heavy piece: the main piece's boom, smaller and higher, and a shock wave under it
                this.play(HalleyContent.ROCHE_IMPACT.get(), at, 0.85F, 1.15F + this.random.nextFloat() * 0.1F);
                this.play(HalleyContent.MOON_SHOCKWAVE.get(), at, 0.55F, 1.2F);
            } else if (this.plan.middling(c)) {
                this.play(HalleyContent.ROCHE_IMPACT.get(), at, 0.5F, 1.35F + this.random.nextFloat() * 0.1F);
            }
        }
        this.play(HalleyContent.MOON_DEBRIS.get(), at, c.main() ? 0.9F : 0.4F, 0.9F + this.random.nextFloat() * 0.2F);
        this.play(HalleyContent.ROCHE_STEAM.get(), at, c.main() ? 0.8F : 0.35F, 0.9F + this.random.nextFloat() * 0.2F);
        double r = c.radius();
        BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
        BlockParticleOption rock = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState());
        int n = this.count((int) (40 + r * (c.main() ? 6 : 6)));
        for (int i = 0; i < n; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = this.random.nextDouble() * r;
            Vec3 p = at.add(Math.cos(a) * d, 1.0, Math.sin(a) * d);
            double out = 0.3 + this.random.nextDouble() * 0.8;
            this.particle(level, this.random.nextFloat() < 0.7F ? ice : rock, p, Math.cos(a) * out, 0.6 + this.random.nextDouble() * 1.4,
                Math.sin(a) * out);
        }
        int m = this.count((int) (20 + r * 3));
        for (int i = 0; i < m; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = this.random.nextDouble() * r * 1.3;
            Vec3 p = at.add(Math.cos(a) * d, 0.5 + this.random.nextDouble() * 3.0, Math.sin(a) * d);
            this.particle(level, this.random.nextFloat() < 0.5F ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, p,
                Math.cos(a) * 0.15, 0.1 + this.random.nextDouble() * 0.3, Math.sin(a) * 0.15);
        }
        if (c.main()) {
            for (int i = 0; i < this.count(60); i++) {
                Vec3 p = at.add(this.gauss(r * 0.4), 2.0 + this.random.nextDouble() * 8.0, this.gauss(r * 0.4));
                this.particle(level, ParticleTypes.EXPLOSION, p, 0.0, 0.0, 0.0);
            }
            return;
        }
        // (2026-12-01, his words: "the explosions should also be larger ... more screenshake and shockwaves") a burst of
        // explosions over the bigger pieces, and a ring of dust running out along the ground from every one
        if (this.plan.middling(c)) {
            for (int i = 0; i < this.count((int) (6 + r * 0.6)); i++) {
                Vec3 p = at.add(this.gauss(r * 0.35), 1.0 + this.random.nextDouble() * r * 0.3, this.gauss(r * 0.35));
                this.particle(level, ParticleTypes.EXPLOSION, p, 0.0, 0.0, 0.0);
            }
        }
        int dust = this.count((int) (24 + r * 2.5));
        for (int i = 0; i < dust; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            Vec3 p = at.add(Math.cos(a) * r * 0.9, 0.4 + this.random.nextDouble() * 1.2, Math.sin(a) * r * 0.9);
            double out = 0.55 + this.random.nextDouble() * 0.5;
            this.particle(level, ParticleTypes.CLOUD, p, Math.cos(a) * out, 0.02 + this.random.nextDouble() * 0.08, Math.sin(a) * out);
        }
    }

    /**
     * A piece coming down in water (2026-12-01, his pick "water hits"): a roar of steam and a spray of water thrown high,
     * the water boiling where it went in (its waves are drawn, {@link #waterBlast}).
     */
    private void splash(ClientLevel level, RochePlan.Impact c) {
        Vec3 at = c.at();
        double r = c.radius();
        this.play(net.minecraft.sounds.SoundEvents.GENERIC_SPLASH, at, 1.2F, 0.5F + this.random.nextFloat() * 0.1F);
        this.play(HalleyContent.ROCHE_STEAM.get(), at, 1.0F, 0.75F + this.random.nextFloat() * 0.1F);
        this.play(HalleyContent.ROCHE_HIT.get(), at, 0.5F, 0.8F);
        if (this.plan.heavy(c)) {
            this.play(HalleyContent.ROCHE_IMPACT.get(), at, 0.7F, 1.2F);
        }
        int spray = this.count((int) (60 + r * 8));
        for (int i = 0; i < spray; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = this.random.nextDouble() * r;
            Vec3 p = at.add(Math.cos(a) * d, 0.5, Math.sin(a) * d);
            double out = 0.2 + this.random.nextDouble() * 0.6;
            this.particle(level, ParticleTypes.SPLASH, p, Math.cos(a) * out, 0.8 + this.random.nextDouble() * 1.6, Math.sin(a) * out);
        }
        int steam = this.count((int) (50 + r * 5));
        for (int i = 0; i < steam; i++) {
            Vec3 p = at.add(this.gauss(r * 0.4), 0.5 + this.random.nextDouble() * r * 0.5, this.gauss(r * 0.4));
            this.particle(level, ParticleTypes.CLOUD, p, this.gauss(0.08), 0.3 + this.random.nextDouble() * 0.7, this.gauss(0.08));
        }
        for (int i = 0; i < this.count((int) (20 + r * 2)); i++) {
            Vec3 p = at.add(this.gauss(r * 0.5), 0.2, this.gauss(r * 0.5));
            this.particle(level, ParticleTypes.BUBBLE_POP, p, 0.0, 0.1, 0.0);
        }
    }

    /** Steam venting from a bowl for about fifteen seconds after its landing, then thinning out. */
    private void steam(ClientLevel level, RochePlan.Impact c, int since) {
        float k = since < 300 ? 1.0F - since / 300.0F : 0.0F;
        int n = this.count((int) (k * (c.main() ? 6 : 2)));
        for (int i = 0; i < n; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = Math.sqrt(this.random.nextDouble()) * c.radius() * 0.8;
            Vec3 p = c.at().add(Math.cos(a) * d, -c.depth() * 0.5, Math.sin(a) * d);
            this.particle(level, ParticleTypes.CLOUD, p, 0.0, 0.08 + this.random.nextDouble() * 0.12, 0.0);
        }
    }

    // ---- The burning pieces coming down (drawn by client/render/CometRenderer). -----------------------------------

    /**
     * Each piece as it comes down: a white-hot head with an orange edge and a long blue-white trail of steam, then a
     * flash and a ring of white air where it lands. Far off, things are pulled in along their line of sight (see
     * GlowBatch), so they are seen at any render distance.
     */
    public void render(GlowBatch world, GlowBatch glare, float partial) {
        if (!this.arrival.here()) {
            return;
        }
        float t = this.host.clock(partial);
        // the far ones first: long steam trails, landing far off: a flash, a column and a ring on the horizon (looks only)
        for (int i = 0; i < RochePlan.FAR_FALLS; i++) {
            RochePlan.Impact far = this.far(i);
            Vec3 head = this.plan.fireball(far, t);
            double size = far.radius();
            if (head != null) {
                Vec3 dir = this.plan.fallDirection(far);
                world.ribbon(head, head.add(dir.scale(size * 26.0)), Vec3.ZERO, size * 1.4, size * 4.0, 6, Shapes.STREAK, 0, STEAM, 0.6F);
                world.ribbon(head, head.add(dir.scale(size * 9.0)), Vec3.ZERO, size * 0.8, size * 0.3, 6, Shapes.STREAK, 0, FIRE, 0.7F);
                glare.billboard(head, size * 1.4, Shapes.GLOW, 0, HOT, 0.9F, 0.0);
                glare.billboard(head, size * 4.0, Shapes.GLOW, 0, FIRE, 0.2F, 0.0);
            }
            if (!this.arrival.seen(far.tick())) {
                continue;
            }
            double since = t - far.tick();
            if (far.water() && since >= 0.0 && since < 70.0) {
                this.waterBlast(world, glare, far.at(), size * 1.6, since);
            } else if (since >= 0.0 && since < 40.0) {
                float k = (float) (1.0 - since / 40.0);
                Vec3 at = far.at().add(0.0, 1.0, 0.0);
                glare.billboard(at.add(0.0, size * 1.5, 0.0), size * 6.0 * (0.6 + 0.4 * (1.0 - k)), Shapes.GLOW, 0, HOT, k * k, 0.0);
                double rise = size * 11.0 * Math.min(1.0, since / 8.0);
                world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, size * 1.3, size * 2.6, 6, Shapes.STREAK, 0, HOT, 0.7F * k);
                double ring = size * (2.0 + since * 0.55);
                world.flat(at, new Vec3(1.0, 0.0, 0.0), ring, ring, Shapes.SHOCK, 0, ICE, 0.55F * k);
                double dust = size * (1.5 + since * 0.4);
                world.flat(at.add(0.0, 0.3, 0.0), new Vec3(1.0, 0.0, 0.0), dust, dust, Shapes.SHOCK, 0, DUST, 0.3F * k);
            }
        }
        for (RochePlan.Impact c : this.plan.impacts()) {
            Vec3 head = this.plan.fireball(c, t);
            double size = c.main() ? 14.0 + c.radius() * 0.3 : 5.0 + c.radius() * 0.6;
            if (head != null) {
                Vec3 dir = this.plan.fallDirection(c);
                double left = c.tick() - t;
                float in = (float) Mth.clamp((RochePlan.FALL_TICKS - left) / 6.0, 0.0, 1.0);
                double trail = size * (c.main() ? 14.0 : 18.0);
                world.ribbon(head, head.add(dir.scale(trail)), Vec3.ZERO, size * 1.6, size * 4.5, 8, Shapes.STREAK, 0, STEAM, 0.75F * in);
                world.ribbon(head, head.add(dir.scale(trail * 0.35)), Vec3.ZERO, size * 0.9, size * 0.3, 6, Shapes.STREAK, 0, FIRE, 0.9F * in);
                world.billboard(head, size * 2.2, Shapes.GLOW, 0, FIRE, 0.8F * in, 0.0);
                glare.billboard(head, size * 1.1, Shapes.GLOW, 0, HOT, in, 0.0);
                // a soft halo round each burning piece, like Halley's coma but dimmer, and a longer tongue of fire
                glare.billboard(head, size * 4.5, Shapes.GLOW, 0, FIRE, 0.22F * in, 0.0);
                world.ribbon(head, head.add(dir.scale(trail * 0.6)), Vec3.ZERO, size * 1.3, size * 0.5, 6, Shapes.STREAK, 0, FIRE, 0.35F * in);
            }
            if (!this.arrival.seen(c.tick())) {
                continue;
            }
            double since = t - c.tick();
            if (c.water() && since >= 0.0 && since < 70.0) {
                this.waterBlast(world, glare, c.at(), c.radius(), since);
            } else if (!c.main() && !c.water() && since >= 0.0 && since < 40.0) {
                this.blast(world, glare, c, since);
            } else if (since >= 0.0 && since < 30.0) {
                float k = (float) (1.0 - since / 30.0);
                Vec3 at = c.at().add(0.0, 1.0, 0.0);
                glare.billboard(at.add(0.0, c.radius() * 0.3, 0.0), c.radius() * (c.main() ? 2.2 : 1.6) * (0.6 + 0.4 * (1.0 - k)),
                    Shapes.GLOW, 0, HOT, k * k, 0.0);
                // the ring of white air running out from it
                double ring = c.radius() * (1.0 + since * (c.main() ? 0.35 : 0.22));
                world.flat(at, new Vec3(1.0, 0.0, 0.0), ring, ring, Shapes.SHOCK, 0, ICE, 0.7F * k);
                // a column of white-hot rock and steam thrown up, and a second, slower ring of burning dust
                double rise = c.radius() * (c.main() ? 3.5 : 2.6) * Math.min(1.0, since / 6.0);
                world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, c.radius() * 0.5, c.radius() * 0.9, 6, Shapes.STREAK, 0, HOT, 0.8F * k);
                double ring2 = c.radius() * (0.8 + since * (c.main() ? 0.2 : 0.12));
                world.flat(at.add(0.0, 0.5, 0.0), new Vec3(1.0, 0.0, 0.0), ring2, ring2, Shapes.SHOCK, 0, FIRE, 0.45F * k);
            }
        }
    }

    /**
     * A piece in water: a short white flash, a tower of steam boiling up and spreading, and three waves running out over
     * the water one after another, slowing and fading (looks only: the water itself stays as it is).
     */
    private void waterBlast(GlowBatch world, GlowBatch glare, Vec3 water, double r, double since) {
        Vec3 at = water.add(0.0, 0.2, 0.0);
        if (since < 10.0) {
            float f = (float) (1.0 - since / 10.0);
            glare.billboard(at.add(0.0, r * 0.4, 0.0), r * 1.6, Shapes.GLOW, 0, HOT, f * f, 0.0);
        }
        float k = (float) (1.0 - since / 70.0);
        double rise = r * 6.0 * Math.min(1.0, since / 12.0);
        world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, r * 0.8, r * (1.2 + since / 25.0), 6, Shapes.STREAK, 0, STEAM, 0.75F * k);
        glare.billboard(at.add(0.0, rise, 0.0), r * (1.5 + since / 20.0), Shapes.GLOW, 0, STEAM, 0.35F * k, 0.0);
        for (int w = 0; w < 3; w++) {
            double s = since - w * 9.0;
            if (s < 0.0 || s > 55.0) {
                continue;
            }
            double ring = r * (0.6 + s * 0.32);
            world.flat(at, new Vec3(1.0, 0.0, 0.0), ring, ring, Shapes.SHOCK, 0, WAVE, 0.6F * (float) (1.0 - s / 55.0));
        }
    }

    /**
     * A smaller piece's landing (2026-12-01, bigger after his test: "the explosions should also be larger ... more
     * shockwaves"): a white flash and a ball of fire swelling up, a column of white-hot rock and steam, a ring of white air
     * racing out, a slower ring of burning dust and a wide brown ring of dust along the ground.
     */
    private void blast(GlowBatch world, GlowBatch glare, RochePlan.Impact c, double since) {
        float k = (float) (1.0 - since / 40.0);
        boolean heavy = this.plan.heavy(c);
        double r = c.radius();
        Vec3 at = c.at().add(0.0, 1.0, 0.0);
        glare.billboard(at.add(0.0, r * 0.3, 0.0), r * (heavy ? 2.6 : 2.0) * (0.6 + 0.4 * (1.0 - k)), Shapes.GLOW, 0, HOT, k * k, 0.0);
        if (since < 16.0) {
            float f = (float) (1.0 - since / 16.0);
            world.billboard(at.add(0.0, r * 0.5, 0.0), r * (heavy ? 2.4 : 1.8) * (0.5 + since / 16.0), Shapes.GLOW, 0, FIRE, 0.85F * f, 0.0);
        }
        // (sizes held back after the first look from above: forty-odd rings at once washed the screen white)
        double ring = r * (1.0 + since * 0.28);
        world.flat(at, new Vec3(1.0, 0.0, 0.0), ring, ring, Shapes.SHOCK, 0, ICE, 0.65F * k);
        double rise = r * (heavy ? 5.0 : 3.4) * Math.min(1.0, since / 6.0);
        world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, r * 0.6, r * 1.1, 6, Shapes.STREAK, 0, HOT, 0.8F * k);
        double ring2 = r * (0.8 + since * 0.16);
        world.flat(at.add(0.0, 0.5, 0.0), new Vec3(1.0, 0.0, 0.0), ring2, ring2, Shapes.SHOCK, 0, FIRE, 0.45F * k);
        double dust = r * (0.6 + since * 0.4);
        world.flat(at.add(0.0, 0.3, 0.0), new Vec3(1.0, 0.0, 0.0), dust, dust, Shapes.SHOCK, 0, DUST, 0.3F * k);
    }

    // ---- The screen, frame by frame. ------------------------------------------------------------------------------

    public void screen(MoonFx.Screen screen, float partial) {
        if (!this.arrival.watching()) {
            return;
        }
        float t = this.host.clock(partial);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        // each smaller piece: a jolt, by how near it landed
        for (RochePlan.Impact c : this.plan.impacts()) {
            float since = t - c.tick();
            if (c.main() || since < 0.0F || since > 24.0F || !this.arrival.seen(c.tick())) {
                continue;
            }
            boolean heavy = this.plan.heavy(c);
            boolean middling = this.plan.middling(c);
            float near = (float) Mth.clamp(1.0 - camera.distanceTo(c.at()) / (c.radius() * (heavy ? 45.0 : 30.0)), 0.0, 1.0);
            // (2026-12-01, his words: "more screenshake") every piece shakes the screen by how near it landed
            screen.shake((heavy ? 1.0F : middling ? 0.65F : 0.45F) * near * (1.0F - since / 24.0F));
            // the heavy pieces: a punchy run of impact frames each, its own, wherever they land in sight; the middling
            // ones two frames when they land near (2026-12-01, his words: "not enough cool impact frames")
            float frames = HalleyClientConfig.impactFrames().strength;
            if (heavy && near > 0.3F && frames > 0.0F) {
                int[] run = HEAVY_FRAMES[Math.floorMod(c.index(), HEAVY_FRAMES.length)];
                int step = (int) since;
                if (step < run.length) {
                    screen.impact(Math.min(1.0F, 0.4F + near) * frames * 0.85F, run[step], c.at());
                }
            } else if (middling && near > 0.55F && frames > 0.0F && since < 2.0F) {
                screen.impact(near * frames * 0.6F, since < 1.0F ? 9 : 2, c.at());
            }
            if (heavy && since < 8.0F) {
                screen.flash(0xEAF6FF, 0.35F * near * (1.0F - since / 8.0F));
                screen.zoomBlur(0.2F * near * (1.0F - since / 8.0F));
            }
        }
        // the hush: the colour drains out
        if (t >= RochePlan.HUSH && t < RochePlan.IMPACT) {
            screen.desaturate(0.5F * (t - RochePlan.HUSH) / (RochePlan.IMPACT - RochePlan.HUSH));
        }
        if (t >= RochePlan.IMPACT) {
            RochePlan.Impact main = this.plan.main();
            float near = (float) Mth.clamp(1.0 - camera.distanceTo(main.at()) / (main.radius() * 12.0), 0.15, 1.0);
            float since = (t - RochePlan.IMPACT) / 20.0F;
            boolean seen = this.arrival.seen(RochePlan.IMPACT);
            if (seen) {
                screen.flash(0xEAF6FF, Math.max(0.0F, 1.0F - since / 1.1F) * near);
                screen.zoomBlur(0.45F * (float) Math.exp(-since * 2.0) * near);
                screen.shake(window(since, 0.0F, 0.05F, 0.8F, 3.0F) * 0.85F * near);
            }
            // the cold after it, fading over the aftermath
            screen.vignette(ICE, 0.25F * near * (float) Math.exp(-since / 6.0));
            float strength = near * HalleyClientConfig.impactFrames().strength;
            int[] modes = {9, 15, 10, 17, 9, 2, 15, 2};
            int step = (int) (since / 0.05F);
            if (seen && strength > 0.0F && step < modes.length) {
                screen.impact(strength, modes[step], main.at());
            }
        }
    }

    // ---- Helpers. --------------------------------------------------------------------------------------------------

    /** {@code volume} as for the addon's other skills' sounds: heard far off, falling off with distance. */
    private void play(SoundEvent event, Vec3 at, float volume, float pitch) {
        float speed = Mth.clamp(this.host.speed(), 0.5F, 2.0F);
        SoundInstance sound = new SimpleSoundInstance(event.getLocation(), SoundSource.PLAYERS, volume * 16.0F, Mth.clamp(pitch * speed, 0.5F, 2.0F),
            SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false);
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    private int count(int n) {
        return n <= 0 ? 0 : Math.max(1, Math.round(n * this.particles));
    }

    private double gauss(double scale) {
        return this.random.nextGaussian() * scale;
    }

    private void particle(ClientLevel level, ParticleOptions options, Vec3 at, double vx, double vy, double vz) {
        level.addParticle(options, true, at.x, at.y, at.z, vx, vy, vz);
    }

    private static float window(float t, float in0, float in1, float out0, float out1) {
        return (float) (Mth.clamp((t - in0) / Math.max(in1 - in0, 0.001), 0.0, 1.0)
            * (1.0 - Mth.clamp((t - out0) / Math.max(out1 - out0, 0.001), 0.0, 1.0)));
    }
}
