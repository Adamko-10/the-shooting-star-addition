package dev.ss05.halley;

import net.minecraft.util.Mth;

/**
 * SA-03A Roche's sizes for one cast (docs/2.0.0-PLAN.md; the approved previz's "Sizes at power 1"): one main crater at
 * the crosshair and up to sixty smaller ones scattered round it, all of ice and dark rock, with frost spreading out
 * from the mark. The power slider scales every radius and distance, the depths by its square root. The small craters'
 * places are picked by the server when it is cast (never in water, never on the caster) and ride along in the effect
 * packet with the rest, so every client draws the same fireballs onto the same spots.
 *
 * @param mainRadius  the main crater's radius at the crosshair, in blocks
 * @param mainDepth   its depth in the middle, in blocks
 * @param frostRadius out to here frost and snow spread from the mark (in three surges)
 * @param power100    the power slider, times 100
 * @param ringTicks   how long the new ring stays in the sky after the strike, in game ticks ({@link #FOREVER}: for good)
 * @param craters     the small craters, four ints each: x and z from the mark, the ground's height there, the radius
 *                    times 10
 */
public record RocheParams(int mainRadius, int mainDepth, int frostRadius, int power100, int ringTicks, int[] craters) {
    /** At power 1: the main crater (radius 60, 20 deep; 2.0.0 after his first test: was 50 and 17) and the frost's reach. */
    public static final int MAIN = 60;
    public static final int DEPTH = 20;
    public static final int FROST = 180;
    /**
     * How many small craters at most (the previz's twelve; 22 after his first test; 40 since 2026-12-01, his words: "the
     * last part where there were impact frames and comets raining down, i kinda want more of that and on a larger scale");
     * 60 since his test of that (2026-12-01: "more comets/meteors like way more tbh").
     */
    public static final int SMALL = 60;
    private static final int MAGIC = 0x524F4348;
    private static final int VERSION = 2;
    /** The ring never fades ({@code keep_ring} in the server's config). */
    public static final int FOREVER = -1;
    /** In a ring's packet, in place of how long it stays: this ring is gone from the sky ({@code /ssa ring clear}). */
    public static final int CLEARED = -2;
    /** At most this many rings in a world's sky at once, the oldest goes (Codex C14: each one is drawn every frame). */
    public static final int MAX_RINGS = 3;
    /** Marks the two ints a late effect packet has after {@link #encode}'s: this, then the plan's tick ({@link #encodeLate}). */
    private static final int LATE = 0x4C415445;
    private static final int LATE_INTS = 2;

    /** The sizes at this power from the server's config ({@link RocheConfig}), with no small craters picked yet. */
    public static RocheParams of(float power) {
        RocheConfig.Tuning t = RocheConfig.tuning();
        float p = Mth.clamp(power, CastTuning.MIN_POWER, CastTuning.MAX_POWER);
        return new RocheParams(Math.max(4, Math.round(t.mainRadius() * p)), Math.max(2, Math.round(t.mainDepth() * (float) Math.sqrt(p))),
            Math.max(16, Math.round(t.frostRadius() * p)), Math.round(p * 100.0F), t.keepRing() ? FOREVER : t.ringDays() * 24000,
            new int[0]);
    }

    /** The same sizes with these small craters. */
    public RocheParams withCraters(int[] craters) {
        return new RocheParams(this.mainRadius, this.mainDepth, this.frostRadius, this.power100, this.ringTicks, craters);
    }

    /** The game time a ring that formed at {@code formed} is gone at ({@link Long#MAX_VALUE}: never). */
    public static long ringUntil(long formed, int ringTicks) {
        return ringTicks == FOREVER ? Long.MAX_VALUE : formed + Math.max(20, ringTicks);
    }

    /** For a ring that stayed after its strike: only its time in the sky is known then, the sizes are power 1's. */
    public static RocheParams ofRing(int ringTicks) {
        return new RocheParams(MAIN, DEPTH, FROST, 100, ringTicks, new int[0]);
    }

    public float power() {
        return this.power100 / 100.0F;
    }

    public int smallCount() {
        return this.craters.length / 4;
    }

    public int[] encode() {
        int[] out = new int[7 + this.craters.length];
        out[0] = MAGIC;
        out[1] = VERSION;
        out[2] = this.mainRadius;
        out[3] = this.mainDepth;
        out[4] = this.frostRadius;
        out[5] = this.power100;
        out[6] = this.ringTicks;
        System.arraycopy(this.craters, 0, out, 7, this.craters.length);
        return out;
    }

    /**
     * The same for a player who comes while the strike is running, with the plan's tick it is at now after the rest
     * ({@link #startTick}). {@link #decode} reads whole craters (four ints) only, so it passes over these two.
     */
    public int[] encodeLate(int tick) {
        int[] sizes = this.encode();
        int[] out = java.util.Arrays.copyOf(sizes, sizes.length + LATE_INTS);
        out[sizes.length] = LATE;
        out[sizes.length + 1] = tick;
        return out;
    }

    /** The plan's tick this game's effect starts at: 0 for a cast, the strike's tick then for a player who came after it. */
    public static int startTick(int[] data) {
        int n = data == null ? 0 : data.length;
        return n >= 7 + LATE_INTS && data[0] == MAGIC && data[n - LATE_INTS] == LATE ? Math.max(0, data[n - 1]) : 0;
    }

    /** Reads what {@link #encode()} wrote; anything unexpected falls back to the default sizes (and no small craters). */
    public static RocheParams decode(int[] data) {
        if (data == null || data.length < 7 || data[0] != MAGIC || data[1] != VERSION) {
            return of(1.0F);
        }
        int small = Math.min((data.length - 7) / 4, SMALL) * 4;
        int[] craters = new int[small];
        System.arraycopy(data, 7, craters, 0, small);
        return new RocheParams(data[2], data[3], data[4], data[5], data[6], craters);
    }
}
