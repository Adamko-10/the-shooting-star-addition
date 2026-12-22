package dev.ss05.halley.client.roche;

import dev.ss05.halley.RocheParams;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.render.GlowBatch;
import dev.ss05.halley.client.render.Shapes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

/**
 * The rings Roche leaves in the sky after its strike ends (the previz: it stays 3 game days, thinning from its inner
 * edge, the last band fading at the end; a server setting keeps it for good), by the world's game time (so a stopped day
 * cycle doesn't hold it), drawn by {@link RocheSky}. A ring comes from the strike this game watched ({@link #add}) or from
 * the server, which keeps each world's (world/RocheRingSky) and tells them to whoever joins, changes world or respawns
 * ({@link #received}); a ring known from both is one, told by its seed. This list is only the world's now shown: leaving it
 * empties it, coming back the server tells them again.
 */
public final class RocheRings {
    /**
     * One ring: the strike that made it, and the game ticks it formed and goes ({@link Long#MAX_VALUE}: never). {@code grew}: this
     * game's own effect drew it as it formed and handed it over.
     */
    public record Ring(ClientLevel level, RochePlan plan, long from, long until, boolean grew) {
        /** How much of it has thinned away (0: whole, 1: gone). */
        public double thin(long now) {
            return this.until == Long.MAX_VALUE ? 0.0 : Mth.clamp((now - this.from) / (double) Math.max(1L, this.until - this.from), 0.0, 1.0);
        }

        /** 0 to 1 in the first three seconds, for a player who was only told of it as it closed: it must not pop in whole. */
        float shown(double now) {
            return this.grew ? 1.0F : (float) smooth((now - this.from) / 60.0);
        }
    }

    private static final List<Ring> RINGS = new ArrayList<>();
    /** The strikes whose rings the server took out of the sky, by seed: one of them still running here must not bring its ring back. */
    private static final Set<Long> CLEARED = new HashSet<>();

    private RocheRings() {
    }

    /** The strike this game watched is ending: its ring stays from now on (known already, if the server told of it). */
    static void add(ClientLevel level, RochePlan plan) {
        put(level, plan, level.getGameTime(), true);
    }

    /** Whether the server has taken this strike's ring out of the sky. */
    static boolean cleared(RochePlan plan) {
        return CLEARED.contains(plan.seed);
    }

    /**
     * Whether a strike still running here draws this ring itself: the server tells of it as it closes, half a minute before this
     * game's own effect hands it over ({@link RochePlan#RING_KEPT}). Drawn twice it would be twice as bright, and its meteors and
     * its shadow begin with the handover.
     */
    static boolean drawnByStrike(Ring ring, float partial) {
        for (RocheFx fx : RocheFx.active()) {
            if (!fx.ringKept && fx.plan.seed == ring.plan.seed && fx.arrival.here() && !fx.finished(partial)) {
                return true;
            }
        }
        return false;
    }

    /** How far the rings go round in a tick, in radians: a little slower than the Sun, so the sky is never quite still. */
    private static final double DRIFT = Math.toRadians(0.0125);

    /**
     * How far round a strike's ring has gone since it closed: by the world's clock, whoever draws it now (so nothing jumps at the
     * handover, whatever the speed slider). None before the ring is known here.
     */
    static double drift(RochePlan plan, ClientLevel level, float partial) {
        for (Ring ring : active(level)) {
            if (ring.plan.seed == plan.seed) {
                return Math.max(0.0, level.getGameTime() - ring.from + partial) * DRIFT % (2.0 * RocheRingBand.SPAN);
            }
        }
        return 0.0;
    }

    /**
     * How much light the rings throw on the land, 0 to 1: a soft light at night, growing as a ring closes, less as it thins, none
     * through rain clouds (client/sky/HalleySky's layers; only what is seen: monsters go by the server's own light).
     */
    public static float glow(ClientLevel level, float partial) {
        double most = 0.0;
        for (RocheFx fx : RocheFx.active()) {
            if (fx.arrival.here() && !fx.ringKept && !cleared(fx.plan)) {
                most = Math.max(most, smooth((fx.time(partial) - 620.0) / (RochePlan.RING_CLOSED - 620.0)));
            }
        }
        if (!RINGS.isEmpty()) {
            double now = level.getGameTime() + partial;
            for (Ring ring : active(level)) {
                most = Math.max(most, (1.0 - ring.thin((long) now)) * ring.shown(now));
            }
        }
        return (float) (most * (1.0 - level.getRainLevel(partial)) * (HalleyClientConfig.megalophobia() ? 0.5 : 1.0));
    }

    /** From the server: a ring in {@code world}'s sky that formed at game time {@code formed}, or that it is gone. */
    public static void received(String world, Vec3 target, long seed, int ticks, long formed) {
        ClientLevel level = Minecraft.getInstance().level;
        // (the server says it after this game has changed world; a ring of any other world is not for this sky)
        if (level == null || !level.dimension().identifier().toString().equals(world)) {
            return;
        }
        if (ticks == RocheParams.CLEARED) {
            RINGS.removeIf(ring -> ring.plan.seed == seed);
            // its strike may still be drawing it, or be sent to this game only after this word (someone who joins between the two),
            // and would leave it here as it ends
            CLEARED.add(seed);
        } else {
            put(level, new RochePlan(target, seed, RocheParams.ofRing(ticks)), formed, false);
        }
    }

    private static void put(ClientLevel level, RochePlan plan, long formed, boolean grew) {
        if (cleared(plan)) {
            return;
        }
        // (those of a world left behind must not count toward this one's few)
        List<Ring> rings = active(level);
        if (rings.stream().anyMatch(ring -> ring.plan.seed == plan.seed)) {
            return;
        }
        rings.add(new Ring(level, plan, formed, RocheParams.ringUntil(formed, plan.params.ringTicks()), grew));
        // by age, not by arrival: a strike's end here and the server's word of it do not come at the same tick
        rings.sort(Comparator.comparingLong(Ring::from));
        while (rings.size() > RocheParams.MAX_RINGS) {
            rings.remove(0);
        }
    }

    /** The rings still in this world's sky. */
    public static List<Ring> active(ClientLevel level) {
        long now = level.getGameTime();
        RINGS.removeIf(ring -> ring.level != level || now > ring.until);
        return RINGS;
    }

    public static boolean any() {
        return !RINGS.isEmpty();
    }

    /** Leaving the world. */
    public static void clearAll() {
        RINGS.clear();
        CLEARED.clear();
    }

    // ---- Meteor nights (2026-12-01, his pick): the ring sheds pieces at night as long as it is in the sky. ----------

    /** A meteor is tried every this many ticks (about four in five come). */
    private static final int SLOT = 12;
    /** A ring's first night (its first day of game time): this many are tried each time, a real meteor shower; one after that. */
    private static final int SHOWER = 3;
    private static final int HEAD = 0xFFF0D8;
    private static final int TRAIL = 0xCFE6FF;
    private static final int FIRE = 0xFF9A4A;

    /** Whether a ring sheds meteors now: night in its world (drawn by client/render/CometRenderer). */
    public static boolean meteorsNow(ClientLevel level) {
        if (RINGS.isEmpty()) {
            return false;
        }
        long day = Math.floorMod(level.getDefaultClockTime(), 24000L);
        if (day <= 12600L || day >= 23400L) {
            return false;
        }
        for (Ring ring : RINGS) {
            if (!drawnByStrike(ring, 0.0F)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The meteors: bits of the ring burning up as they fall out of it, streaking down across the sky from its band, a
     * few big bright ones with a glow round them; a shower of them in its first night, then fewer and
     * fewer as it thins. Looks only, the same for every player (from the world's clock and the strike's seed).
     */
    public static void renderMeteors(GlowBatch world, GlowBatch glare, ClientLevel level, float partial) {
        if (!meteorsNow(level)) {
            return;
        }
        long day = Math.floorMod(level.getDefaultClockTime(), 24000L);
        double night = smooth((day - 12600.0) / 900.0) * (1.0 - smooth((day - 22500.0) / 900.0));
        double now = level.getGameTime() + partial;
        // behind rain clouds they fade, as the game's stars do
        float dry = 1.0F - level.getRainLevel(partial);
        if (dry <= 0.02F) {
            return;
        }
        Vec3 eye = world.camera();
        for (Ring ring : active(level)) {
            if (drawnByStrike(ring, partial)) {
                continue;
            }
            double keep = 1.0 - ring.thin((long) now);
            long tries = now - ring.from() < 24000.0 ? SHOWER : 1;
            long first = (long) Math.floor((now - 60.0) / SLOT);
            for (long n = first * tries; n < ((long) Math.floor(now / SLOT) + 1) * tries; n++) {
                long slot = Math.floorDiv(n, tries);
                long h = mix(slot ^ ring.plan().seed * 0x9E3779B97F4A7C15L ^ Math.floorMod(n, tries) << 48);
                if (unit(h, 0) > 0.8 * keep * night) {
                    continue;
                }
                double start = slot * SLOT + unit(h, 1) * SLOT;
                double life = 16.0 + unit(h, 2) * 30.0;
                double k = (now - start) / life;
                if (k < 0.0 || k > 1.0) {
                    continue;
                }
                Vec3 from = ring.plan().ringDirection((unit(h, 3) - 0.5) * 2.6, (unit(h, 4) - 0.5) * 0.12);
                if (from.y < 0.15) {
                    continue;
                }
                // out of the band and down across the sky
                Vec3 to = from.add((unit(h, 5) - 0.5) * 0.6, -0.3 - 0.35 * unit(h, 6), (unit(h, 7) - 0.5) * 0.6).normalize();
                Vec3 dir = from.lerp(to, k).normalize();
                Vec3 back = from.lerp(to, Math.max(0.0, k - 0.3)).normalize();
                boolean big = unit(h, 8) < 0.12;
                float fade = dry * (float) (Math.min(1.0, k * 6.0) * Math.min(1.0, (1.0 - k) * 4.0));
                double size = big ? 22.0 : 9.0 + 6.0 * unit(h, 9);
                Vec3 head = eye.add(dir.scale(900.0));
                world.ribbon(head, eye.add(back.scale(900.0)), Vec3.ZERO, size * 0.6, size * 0.12, 6, Shapes.STREAK, 0, TRAIL, 0.75F * fade);
                glare.billboard(head, size * 1.2, Shapes.GLOW, 0, HEAD, fade, 0.0);
                if (big) {
                    glare.billboard(head, size * 4.0, Shapes.GLOW, 0, FIRE, 0.25F * fade, 0.0);
                }
            }
        }
    }

    // ---- The ring's shadow (2026-12-01, his pick). -----------------------------------------------------------------

    /**
     * How deep the land is in a ring's shadow now (0: none): once a day the sun passes behind the ring's band and the
     * daylight dims for about half a minute, flickering through the ring's gaps, less long as the ring thins (read by
     * client/sky/HalleySky for the land's light, the sky and the clouds, and by {@link #fogColor} for the fog).
     */
    public static float shade(ClientLevel level, float partial) {
        if (RINGS.isEmpty()) {
            return 0.0F;
        }
        // (from the level, not from the camera's probe: the land's light, the sky and the clouds ask this while that probe is working one of
        // them out, and it can't take a second question then; the Sun moves too little in a tick to matter)
        double a = level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE) * Mth.DEG_TO_RAD;
        Vec3 sun = new Vec3(-Math.sin(a), Math.cos(a), 0.0);
        if (sun.y <= 0.0) {
            return 0.0F;
        }
        long now = level.getGameTime();
        double best = 0.0;
        for (Ring ring : active(level)) {
            if (drawnByStrike(ring, partial)) {
                continue;
            }
            Vec3 normal = ring.plan().bodyDirection(RochePlan.UNRAVEL).cross(ring.plan().ringSide()).normalize();
            double off = Math.toDegrees(Math.asin(Mth.clamp(sun.dot(normal), -1.0, 1.0)));
            double wide = RochePlan.RING_WIDTH * (HalleyClientConfig.megalophobia() ? 0.4 : 1.0);
            double thin = ring.thin(now) * 0.9;
            double covered = 0.0;
            // what is in front of the Sun's middle, averaged over a small disc: its light flickers through the bands and the gap
            for (int i = -2; i <= 2; i++) {
                double v = 0.5 + (off + i * 0.22) / wide;
                covered += v < thin ? 0.0 : RocheRingBand.density(v) * 0.2;
            }
            best = Math.max(best, covered * ring.shown(now) * Math.min(1.0, sun.y * 5.0));
        }
        // (behind rain clouds there is no Sun to cover)
        return (float) (best * 0.6 * (1.0 - level.getRainLevel(partial)));
    }

    /** The day time (0 to 23,999) when the newest ring's shadow is deepest, or -1 (for tests). */
    public static int shadowTime(ClientLevel level) {
        if (RINGS.isEmpty()) {
            return -1;
        }
        Ring ring = RINGS.get(RINGS.size() - 1);
        Vec3 normal = ring.plan().bodyDirection(RochePlan.UNRAVEL).cross(ring.plan().ringSide()).normalize();
        int best = -1;
        double bestOff = Double.MAX_VALUE;
        for (int time = 0; time < 24000; time += 20) {
            // the game's own sun: noon at 6000
            double c = Mth.frac(time / 24000.0 - 0.25);
            double f = 0.5 - Math.cos(c * Math.PI) / 2.0;
            double a = (c * 2.0 + f) / 3.0 * Math.PI * 2.0;
            Vec3 sun = new Vec3(-Math.sin(a), Math.cos(a), 0.0);
            double off = Math.abs(sun.dot(normal));
            if (sun.y > 0.2 && off < bestOff) {
                bestOff = off;
                best = time;
            }
        }
        return best;
    }

    /** The fog dims with the land in the ring's shadow, and is lit with it as the ice world breaks up (called from FogRendererMixin). */
    public static void fogColor(Vector4f color, float partial) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        // (nor for a blinded player: that dark fog begins a few blocks off, and would turn the whole screen white)
        Camera camera = minecraft.gameRenderer.mainCamera();
        boolean blind = camera.entity() instanceof LivingEntity living
            && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
        float daylight = !blind && camera.getFluidInCamera() == FogType.NONE ? RocheBurst.daylight(minecraft.level, partial) : 0.0F;
        if (daylight > 0.0F) {
            color.set((float) Mth.lerp(daylight, color.x(), RocheBurst.SKY.x), (float) Mth.lerp(daylight, color.y(), RocheBurst.SKY.y),
                (float) Mth.lerp(daylight, color.z(), RocheBurst.SKY.z), color.w());
        }
        float k = 1.0F - 0.5F * shade(minecraft.level, partial);
        if (k < 1.0F) {
            color.set(color.x() * k, color.y() * k, color.z() * (0.15F + 0.85F * k), color.w());
        }
    }

    private static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    private static long mix(long h) {
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        return h ^ h >>> 33;
    }

    private static double unit(long h, int salt) {
        return (mix(h + salt * 0x632BE59BD9B4E019L) >>> 11) / (double) (1L << 53);
    }
}
