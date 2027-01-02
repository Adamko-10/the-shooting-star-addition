package dev.ss05.halley.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.FallingBlockEntity;

/**
 * One JuMBO's work on the world in a server tick, shared out (2026-12-08 round 5). His round 4 log had "Can't keep up"
 * 4.85 s while the last blast, the fissures, the sea and the mountain lumps all ran together: each had a budget of its own
 * (10 + 6 + 5 + 6 ms) on top of a server that was already slow (his log shows 2.5 s behind before any cast), with
 * thousands of flung blocks falling at once. Now they share one budget a tick, the blast first, and it shrinks when the
 * rest of the server is slow (so the land takes a little longer to strip instead of the server falling behind); and at
 * most {@link #MOST_FALLING} of its flung blocks fly at once (past that, what would be flung is just taken away).
 */
final class JumboLoad {
    /** What a whole server tick may come to with ours in it (a tick is 50 ms). */
    private static final long TARGET_NS = 42_000_000L;
    /** Ours, at most and at least (the least so the work goes on, slowly, even on a server that is already behind). */
    private static final long MOST_NS = 16_000_000L;
    private static final long LEAST_NS = 3_000_000L;
    /** Flung blocks of this JuMBO falling at once. */
    private static final int MOST_FALLING = 450;

    /** Our own share of the last ticks (smoothed), so the rest of the server's tick can be told from it. */
    private double ours;
    private long start;
    private long deadline;
    private final List<FallingBlockEntity> falling = new ArrayList<>();

    /** At the start of the tick's work: how much there is this tick. */
    void begin(MinecraftServer server) {
        double others = Math.max(0.0, (server.getAverageTickTime() * 1_000_000.0) - this.ours);
        long budget = Math.max(LEAST_NS, Math.min(MOST_NS, (long) (TARGET_NS - others)));
        this.start = System.nanoTime();
        this.deadline = this.start + budget;
        if (server.getTickCount() % 10 == 0) {
            // (one that flew out over land that doesn't tick would hang there for good and keep its place in the list: it goes)
            this.falling.removeIf(e -> {
                if (!e.isRemoved() && e.level() instanceof ServerLevel level && !level.isPositionEntityTicking(e.blockPosition())) {
                    e.discard();
                }
                return e.isRemoved();
            });
        }
    }

    /** The moment this part of the tick's work should stop: {@code share} of the budget from the start. */
    long until(double share) {
        return this.start + (long) ((this.deadline - this.start) * share);
    }

    /** The whole budget's end. */
    long deadline() {
        return this.deadline;
    }

    /** Whether anything of the budget is left. */
    boolean left() {
        return System.nanoTime() < this.deadline;
    }

    /** At the end of the tick's work. */
    void end() {
        this.ours = this.ours * 0.9 + 0.1 * (System.nanoTime() - this.start);
    }

    /** Whether one more block may be flung now. */
    boolean canFling() {
        return this.falling.size() < MOST_FALLING;
    }

    void flung(FallingBlockEntity block) {
        this.falling.add(block);
    }
}
