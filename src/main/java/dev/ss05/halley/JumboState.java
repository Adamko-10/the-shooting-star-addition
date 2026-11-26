package dev.ss05.halley;

/**
 * What this game knows of a JuMBO held in time (SA-03B, part 1): told by the server when it is frozen, when it is let
 * pass and when it is gone, and to players who join while it is held. Plain fields (safe on a dedicated server: the
 * remote's two choice rows read it for their names and colours, which the menu reads every frame).
 */
public final class JumboState {
    public static final int NONE = 0;
    public static final int HELD = 1;
    public static final int PASSING = 2;

    private static volatile int phase = NONE;
    /** When (System.nanoTime) the time-out lets it pass by itself. */
    private static volatile long timeOutAt;
    /** When (System.nanoTime) it was frozen, as near as this game can tell (for the wind and the sky). */
    private static volatile long lockedAt;
    /** When (System.nanoTime) it began to pass. */
    private static volatile long passAt;

    private JumboState() {
    }

    /** From the server: its phase, the world ticks left before the time-out and how long the time-out is. */
    public static void received(int newPhase, int ticksLeft, int timeOut) {
        long now = System.nanoTime();
        if (newPhase == HELD) {
            timeOutAt = now + ticksLeft * 50_000_000L;
            lockedAt = now - Math.max(0, timeOut - ticksLeft) * 50_000_000L;
        } else if (newPhase == PASSING && phase != PASSING) {
            passAt = now;
        }
        phase = newPhase;
    }

    /** Leaving the world. */
    public static void clear() {
        phase = NONE;
    }

    public static int phase() {
        return phase;
    }

    public static boolean held() {
        return phase == HELD;
    }

    /** Whole seconds left before it lets itself pass (0 when not held). */
    public static int secondsLeft() {
        if (phase != HELD) {
            return 0;
        }
        return (int) Math.max(0L, (timeOutAt - System.nanoTime() + 999_999_999L) / 1_000_000_000L);
    }

    /** World ticks since it was frozen (0 when not held). */
    public static double sinceLock() {
        return phase == NONE ? 0.0 : Math.max(0.0, (System.nanoTime() - lockedAt) / 50_000_000.0);
    }

    /** World ticks since it began to pass. */
    public static double sincePass() {
        return phase == PASSING ? Math.max(0.0, (System.nanoTime() - passAt) / 50_000_000.0) : 0.0;
    }

    /** "9:41". */
    public static String count() {
        int s = secondsLeft();
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }
}
