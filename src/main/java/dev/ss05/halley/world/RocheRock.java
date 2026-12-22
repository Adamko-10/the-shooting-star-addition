package dev.ss05.halley.world;

import dev.ss05.halley.RocheGround;
import dev.ss05.halley.RochePlan;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the ice world was made of, block by block: the floors of Roche's craters and their rims (2026-12-22, Roche's polish, P3). Until
 * then every block drew its own lot, and a bowl looked like static. Now smooth fields decide, as in the Proxima CME's bowl: patches,
 * long cracks, streaks running outward, drifts.
 */
final class RocheRock {
    private final RochePlan plan;
    private final RocheGround land;

    RocheRock(RochePlan plan) {
        this.plan = plan;
        this.land = plan.ground;
    }

    /** Dark rock in beds: deepslate, broken here and there, with seams of basalt. */
    BlockState dark(double x, double z) {
        double bed = this.land.field(x, z, 6.0, 211);
        return (bed < 0.36 ? Blocks.COBBLED_DEEPSLATE : bed < 0.66 ? Blocks.DEEPSLATE : bed < 0.8 ? Blocks.BASALT : Blocks.TUFF).defaultBlockState();
    }

    /** A bowl's new top block in this column. */
    BlockState floor(RochePlan.Impact c, int bx, int bz) {
        double x = bx + 0.5;
        double z = bz + 0.5;
        double k = this.plan.horizontal(c, x, z) / c.radius();
        double wide = Math.max(9.0, c.radius() * 0.24);
        int sort = this.land.sort(c);
        if (sort != RocheGround.ICE) {
            return this.other(sort == RocheGround.ROCK, c, x, z, k, wide);
        }
        // its peak is rock from under the ice (at the mark, Roche's heart stands on it)
        if (this.land.stepped(c) && k < 0.17 && !this.land.crack(x, z, 7.0, 1.2, 215)) {
            return this.dark(x, z);
        }
        // two nets of cracks, a wide one with blue ice deep in it and a fine one between
        if (this.land.crack(x, z, wide, 1.7, 213) || k < 0.8 && this.land.crack(x, z, 7.0, 0.8, 215)) {
            return Blocks.BLUE_ICE.defaultBlockState();
        }
        // dark rock, dragged outward: more of it toward the wall
        double streak = this.land.outward(c, x, z, Math.max(24.0, c.radius() * 1.1), 217);
        if (streak + 0.45 * (this.land.field(x, z, 4.0, 219) - 0.5) > 0.88 - 0.22 * RocheGround.smooth((k - 0.15) / 0.7)) {
            return this.dark(x, z);
        }
        // snow settles in drifts, out of the middle
        if (k > 0.3 && this.land.field(x, z, 8.0, 221) > 0.76) {
            return Blocks.SNOW_BLOCK.defaultBlockState();
        }
        // the old deep ice shows in the middle, its edge in patches
        return (k < 0.42 * (0.5 + this.land.field(x, z, wide * 0.8, 223)) ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState();
    }

    /** The floor under a piece of dark rock (ice in its cracks and patches), or of old snow (ice under it, dirt dragged outward). */
    private BlockState other(boolean rock, RochePlan.Impact c, double x, double z, double k, double wide) {
        if (this.land.crack(x, z, wide, rock ? 2.2 : 1.6, 213) || rock && this.land.crack(x, z, 7.0, 0.8, 215)) {
            return (rock && k < 0.7 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState();
        }
        double patch = this.land.field(x, z, 9.0, 221);
        if (rock) {
            return patch > 0.74 ? Blocks.PACKED_ICE.defaultBlockState() : this.dark(x, z);
        }
        if (this.land.outward(c, x, z, Math.max(24.0, c.radius() * 1.1), 217) > 0.72 - 0.12 * k) {
            return (this.land.field(x, z, 4.0, 219) < 0.5 ? Blocks.TUFF : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
        }
        return (patch > 0.62 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK).defaultBlockState();
    }

    /** A block thrown out over the land along a crater's rays. */
    BlockState thrown(RochePlan.Impact c, int x, int z) {
        double lump = this.land.field(x + 0.5, z + 0.5, 3.0, 245);
        boolean rock = this.land.sort(c) == RocheGround.ROCK;
        return lump > 0.7 ? (rock ? Blocks.PACKED_ICE.defaultBlockState() : this.dark(x, z))
            : lump > 0.42 ? (rock ? this.dark(x, z) : Blocks.PACKED_ICE.defaultBlockState()) : Blocks.SNOW_BLOCK.defaultBlockState();
    }

    /** A rim's block, {@code under} blocks under its top (0: the top itself): solid dark rock, with ice lying on it. */
    BlockState rim(int bx, int bz, int under) {
        double x = bx + 0.5;
        double z = bz + 0.5;
        double ice = this.land.field(x, z, 5.0, 225);
        if (under == 0 && ice > 0.46 || under == 1 && ice > 0.72) {
            return (this.land.crack(x, z, 8.0, 1.1, 227) ? Blocks.BLUE_ICE : ice > 0.8 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE).defaultBlockState();
        }
        return this.dark(x, z);
    }

    /** Whether a block is of the dark rock (a rim's, or lying in a ray): the frost covers it only in its deepest drifts, or no rock would show. */
    static boolean isDark(BlockState state) {
        Block b = state.getBlock();
        return b == Blocks.DEEPSLATE || b == Blocks.COBBLED_DEEPSLATE || b == Blocks.BASALT || b == Blocks.TUFF;
    }

    /** Whether a block is one a bowl's floor is made of (so its bowl has been cut there). */
    static boolean isFloor(BlockState state) {
        Block b = state.getBlock();
        return b == Blocks.PACKED_ICE || b == Blocks.BLUE_ICE || b == Blocks.SNOW_BLOCK || isDark(state);
    }
}
