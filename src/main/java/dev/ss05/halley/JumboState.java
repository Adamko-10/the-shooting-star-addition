package dev.ss05.halley;

import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * What this game knows of a JuMBO held in time (SA-03B, part 1): told by the server when it is frozen, when it is let
 * pass and when it is gone, and to players who join while it is held. Plain fields (safe on a dedicated server: the
 * remote's card reads it every frame).
 *
 * <p>Times are on this game's world clock ({@link #clock}: it stops while a single-player game is paused, as the server's
 * does; Codex C4), and the sky shows it only in the world it came to ({@link #skyPhase()}; C25). The two choices open
 * at {@link JumboPlan#ROWS}, a little after the freeze (C2).
 */
public final class JumboState {
    public static final int NONE = 0;
    public static final int HELD = 1;
    public static final int PASSING = 2;

    /** This game's world clock in ticks (the client sets it: its level's game time and the partial tick). */
    public static volatile DoubleSupplier clock = () -> 0.0;
    /** The world this game is in, by name (the client sets it). */
    public static volatile Supplier<String> here = () -> "";

    private static volatile int phase = NONE;
    private static volatile String dimension = "";
    private static volatile double lockedAt;
    private static volatile double passAt;
    private static volatile int timeOut;
    /** 2026-12-16 (Fable, L1), while it passes: the push (see {@link JumboPass}). Who makes it (-1: nobody is there), where. */
    private static volatile boolean pushed;
    private static volatile int pusher = -1;
    private static volatile net.minecraft.world.phys.Vec3 pushAt = net.minecraft.world.phys.Vec3.ZERO;
    private static volatile float pushYaw;
    /** How many JuMBOs have ended since this game started (an effect from before the last end is retired; C7). */
    private static volatile int ends;

    private JumboState() {
    }

    /** From the server: its phase, its world, the world ticks since the freeze and since it began to pass, the time-out. */
    public static void received(int newPhase, String world, int sinceLock, int sincePass, int timeOutTicks) {
        double now = clock.getAsDouble();
        if (newPhase == NONE && phase != NONE) {
            ends++;
        }
        lockedAt = now - Math.max(0, sinceLock);
        passAt = now - Math.max(0, sincePass);
        timeOut = timeOutTicks;
        dimension = world;
        phase = newPhase;
    }

    /** From the server with {@link #received}, as it begins to pass: whether it is pushed, by whom, where, facing where. */
    public static void push(boolean isPushed, int by, net.minecraft.world.phys.Vec3 at, float yaw) {
        pushed = isPushed;
        pusher = by;
        pushAt = at;
        pushYaw = yaw;
    }

    /** Whether the JuMBO passing here is pushed away (it was held in time); if not it only drifts off. */
    public static boolean pushed() {
        return phase == PASSING && pushed;
    }

    public static int pusher() {
        return pusher;
    }

    public static net.minecraft.world.phys.Vec3 pushAt() {
        return pushAt;
    }

    public static float pushYaw() {
        return pushYaw;
    }

    /** Leaving the world. */
    public static void clear() {
        phase = NONE;
        pushed = false;
    }

    public static int phase() {
        return phase;
    }

    public static boolean held() {
        return phase == HELD;
    }

    /** Whether its two choices (L, U on its card) are open: held, from {@link JumboPlan#ROWS}. */
    public static boolean choosable() {
        return phase == HELD && sinceLock() >= JumboPlan.ROWS - JumboPlan.LOCK;
    }

    /** Its phase as the sky here shows it: NONE in a world other than the one it came to. */
    public static int skyPhase() {
        return dimension.equals(here.get()) ? phase : NONE;
    }

    public static int ends() {
        return ends;
    }

    /** Whole seconds left before it lets itself pass (0 when not held). */
    public static int secondsLeft() {
        if (phase != HELD) {
            return 0;
        }
        return (int) Math.max(0L, (long) Math.ceil((timeOut - sinceLock()) / 20.0));
    }

    /** World ticks since it was frozen (0 when it is gone). */
    public static double sinceLock() {
        return phase == NONE ? 0.0 : Math.max(0.0, clock.getAsDouble() - lockedAt);
    }

    /** World ticks since it began to pass. */
    public static double sincePass() {
        return phase == PASSING ? Math.max(0.0, clock.getAsDouble() - passAt) : 0.0;
    }

    /** How much was left of the hold when L was pressed: "9:41" (2026-12-16, L1: the film's first shot shows it). */
    public static String countAtPass() {
        int s = (int) Math.max(0.0, Math.ceil((timeOut - (passAt - lockedAt)) / 20.0));
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    /** "9:41". */
    public static String count() {
        int s = secondsLeft();
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }
}
