package dev.ss05.halley;

import net.minecraft.util.Mth;

/**
 * <b>FABLE'S FILE.</b> SA-04B Proxima CME's sizes for one cast (2026-12-17, task C3; Adam's picks: "a huge wide bowl", radius about
 * 110 and 24 deep, char 240, scorch 440). The same idea as {@link ProximaParams}: the power slider scales every radius, and the
 * bowl's depth more gently, and they ride along in the effect packet so that every client draws the same strike.
 *
 * @param bowlRadius     the glassy bowl at ground zero, in blocks
 * @param charRadius     out to here trunks char and the ground turns black
 * @param scorchRadius   out to here plants burn away and the topsoil scorches; the wave of fire stops here
 * @param depth          the bowl's depth at its middle, in blocks
 * @param power100       the power slider, times 100
 * @param radiationTicks how long the bowl stays dangerous after the impact (0: not at all; {@link ProximaParams#PERMANENT}: for good)
 * @param bearing10      the way from the caster to the mark, in tenths of a degree (a player's yaw: 0 is south, 900 west). The gate
 *                       hangs on the caster's side of the mark and the film's cameras stand by it, so all must agree on it
 * @param stays          whether what it leaves in the sky stays for its time (the config's {@code keep_in_sky}) or ends with the strike
 * @param extended       whether the whole strike runs on the long film's clock ({@link ProximaCmeClock}): the caster's setting "Extended cutscenes"
 */
public record ProximaCmeParams(int bowlRadius, int charRadius, int scorchRadius, int depth, int power100, int radiationTicks, int bearing10,
                               boolean stays, boolean extended) {
    public static final int BOWL = 110;
    public static final int CHAR = 240;
    public static final int SCORCH = 440;
    public static final int DEPTH = 24;
    private static final int MAGIC = 0x50434D45;
    /** 2 (2026-12-17): {@code extended} after the rest (a world that keeps an older one in its sky still reads it). */
    private static final int VERSION = 2;

    /** The sizes at this power from the server's config ({@link ProximaCmeConfig}); {@code yaw}: from the caster to the mark, in degrees. */
    public static ProximaCmeParams of(float power, float yaw, boolean extended) {
        ProximaCmeConfig.Tuning t = ProximaCmeConfig.tuning();
        float p = Mth.clamp(power, CastTuning.MIN_POWER, CastTuning.MAX_POWER);
        int radiation = t.permanentRadiation() ? ProximaParams.PERMANENT
            : (int) Math.round(t.radiationMinutes() * 1200.0 * Math.max(0.5, Math.sqrt(p)));
        int bowl = Math.max(6, Math.round(t.bowlRadius() * p));
        int charred = Math.max(bowl + 4, Math.round(t.charRadius() * p));
        return new ProximaCmeParams(bowl, charred, Math.max(charred + 4, Math.round(t.scorchRadius() * p)),
            Math.max(2, Math.round(t.bowlDepth() * (float) Math.sqrt(p))), Math.round(p * 100.0F), radiation,
            Math.round(Mth.wrapDegrees(yaw) * 10.0F), t.keepInSky(), extended);
    }

    public float power() {
        return this.power100 / 100.0F;
    }

    public int[] encode() {
        return new int[] {MAGIC, VERSION, this.bowlRadius, this.charRadius, this.scorchRadius, this.depth, this.power100,
            this.radiationTicks, this.bearing10, this.stays ? 1 : 0, this.extended ? 1 : 0};
    }

    /** The same for someone who comes while the strike is on its way: its tick now after the sizes ({@link #startTick}). */
    public int[] encodeLate(int tick) {
        int[] data = java.util.Arrays.copyOf(this.encode(), 12);
        data[11] = tick;
        return data;
    }

    /** The plan's tick this client's strike starts at: 0, but for whoever came late. */
    public static int startTick(int[] data) {
        return data != null && data.length > 11 && data[0] == MAGIC ? Math.max(0, data[11]) : 0;
    }

    /** Reads what {@link #encode()} wrote; anything unexpected falls back to the default sizes. */
    public static ProximaCmeParams decode(int[] data) {
        if (data == null || data.length < 10 || data[0] != MAGIC || data[1] < 1 || data[1] > VERSION) {
            return of(1.0F, 0.0F, false);
        }
        return new ProximaCmeParams(Math.max(1, data[2]), Math.max(2, data[3]), Math.max(3, data[4]), Math.max(1, data[5]), data[6],
            data[7], data[8], data[9] != 0, data[1] >= 2 && data.length > 10 && data[10] != 0);
    }
}
