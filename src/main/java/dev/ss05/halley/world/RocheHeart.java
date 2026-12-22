package dev.ss05.halley.world;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Roche's heart (2026-12-22, Roche's polish, P3; Adam's pick): what is left of the ice world at the mark, as Halley leaves its heart and
 * Luna the Moon. A broken spire of dark rock and blue ice, 15 to 20 blocks high at power 1, leaning back the way the main piece came
 * down; its tip has snapped off and lies beside it, lesser splinters stand round its foot, and among them the Ring Shards.
 */
final class RocheHeart {
    /** The spire's length and its thickness at the foot, in blocks at power 1. */
    private static final double LENGTH = 21.0;
    private static final double THICK = 4.5;
    /** How far from upright it leans. */
    private static final double LEAN = Math.toRadians(17.0);

    private final RochePlan plan;
    private final RocheRock rock;
    private final Map<BlockPos, BlockState> out = new HashMap<>();
    private final double size;

    private RocheHeart(RochePlan plan, RocheRock rock) {
        this.plan = plan;
        this.rock = rock;
        // with the bowl below power 1, more slowly above it (it is built in one tick)
        double s = plan.params.mainRadius() / 60.0;
        this.size = Mth.clamp(s <= 1.0 ? s : Math.sqrt(s), 0.2, 2.0);
    }

    static boolean loaded(ServerLevel level, int x, int z, int reach) {
        for (int cx = x - reach >> 4; cx <= x + reach >> 4; cx++) {
            for (int cz = z - reach >> 4; cz <= z + reach >> 4; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Sets it down in the main bowl; false while the land there isn't loaded or cut ({@code cut}: the whole bowl is). {@code shards}:
     * with Ring Shards at its foot.
     */
    static boolean place(ServerLevel level, RochePlan plan, RocheRock rock, boolean shards, boolean cut) {
        RocheHeart heart = new RocheHeart(plan, rock);
        int x = Mth.floor(plan.target.x);
        int z = Mth.floor(plan.target.z);
        if (!loaded(level, x, z, Mth.ceil(16.0 * heart.size) + 1)) {
            return false;
        }
        int floor = ProximaStrike.groundAt(level, x, z);
        if (!cut && !RocheRock.isFloor(level.getBlockState(new BlockPos(x, floor, z)))) {
            return false;
        }
        heart.build(level, new Vec3(x + 0.5, floor + 0.5, z + 0.5));
        int stone = heart.keepClear(level);
        if (shards) {
            heart.shards(level, x, z);
        }
        if (!heart.out.isEmpty()) {
            StarBridge.paint(level, heart.out);
        }
        HalleyAddon.LOG.debug("SA-03A Roche: its heart set down at {} {} {}, {} blocks", x, floor, z, stone);
        return true;
    }

    private float noise(int i, int salt) {
        return this.plan.noise(i, 290 + salt, 17);
    }

    private void build(ServerLevel level, Vec3 foot) {
        Vec3 from = this.plan.fallDirection(this.plan.main());
        double yaw = Math.atan2(from.z, from.x);
        // the spire, in two pieces that no longer quite fit: the upper has slipped along the break
        double length = (LENGTH + 1.5 * (this.noise(0, 1) - 0.5)) * this.size;
        this.splinter(foot, yaw, LEAN, -3.0 * this.size, length * 0.56, THICK * this.size, THICK * 0.72 * this.size, 1, false);
        Vec3 slip = new Vec3(Math.cos(yaw + 1.3), 0.0, Math.sin(yaw + 1.3)).scale(0.9 * this.size);
        this.splinter(foot.add(slip), yaw + 0.12, LEAN + 0.05, length * 0.54, length, THICK * 0.74 * this.size, THICK * 0.42 * this.size, 2, true);
        // its tip, on the ground on the side it leans to, half sunk
        double fell = yaw + (this.noise(0, 2) < 0.5F ? 0.55 : -0.55);
        Vec3 tip = foot.add(Math.cos(fell) * 7.5 * this.size, 0.0, Math.sin(fell) * 7.5 * this.size);
        tip = new Vec3(tip.x, ProximaStrike.groundAt(level, Mth.floor(tip.x), Mth.floor(tip.z)) + 1.0, tip.z);
        this.splinter(tip, fell + 0.35, Math.toRadians(84.0), 0.0, 6.5 * this.size, 1.9 * this.size, 0.5 * this.size, 3, true);
        // lesser splinters round its foot, leaning away from it
        int n = 6;
        for (int i = 0; i < n; i++) {
            double a = fell + (i + 0.75 + 0.5 * this.noise(i, 3)) / (n + 0.5) * Math.PI * 2.0;
            double d = (5.2 + 2.0 * this.noise(i, 4)) * this.size;
            Vec3 at = foot.add(Math.cos(a) * d, 0.0, Math.sin(a) * d);
            at = new Vec3(at.x, ProximaStrike.groundAt(level, Mth.floor(at.x), Mth.floor(at.z)) + 0.5, at.z);
            this.splinter(at, a, Math.toRadians(16.0 + 26.0 * this.noise(i, 5)), -1.5 * this.size, (4.5 + 5.5 * this.noise(i, 6)) * this.size,
                (1.8 + 0.8 * this.noise(i, 7)) * this.size, 0.6 * this.size, 10 + i, true);
        }
    }

    /**
     * One splinter of rock and ice: a rough five-sided prism from {@code from} to {@code to} blocks along its axis, which leans
     * {@code lean} from upright toward {@code yaw}, as thick as {@code thick} at one end and {@code thin} at the other; {@code broken}: its
     * far end is a slanted, ragged break.
     */
    private void splinter(Vec3 foot, double yaw, double lean, double from, double to, double thick, double thin, int id, boolean broken) {
        Vec3 side = new Vec3(Math.cos(yaw), 0.0, Math.sin(yaw));
        Vec3 axis = side.scale(Math.sin(lean)).add(0.0, Math.cos(lean), 0.0);
        Vec3 v = new Vec3(-side.z, 0.0, side.x);
        Vec3 u = v.cross(axis);
        double[] cos = new double[5];
        double[] sin = new double[5];
        double[] face = new double[5];
        for (int i = 0; i < 5; i++) {
            double a = (i + 0.6 * this.noise(id * 8 + i, 8)) / 5.0 * Math.PI * 2.0;
            cos[i] = Math.cos(a);
            sin[i] = Math.sin(a);
            face[i] = 0.74 + 0.3 * this.noise(id * 8 + i, 9);
        }
        double pad = thick * 1.5 + 1.0;
        Vec3 a = foot.add(axis.scale(from));
        Vec3 b = foot.add(axis.scale(to));
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(Math.min(a.x, b.x) - pad); x <= Math.max(a.x, b.x) + pad; x++) {
            for (int y = Mth.floor(Math.min(a.y, b.y) - pad); y <= Math.max(a.y, b.y) + pad; y++) {
                for (int z = Mth.floor(Math.min(a.z, b.z) - pad); z <= Math.max(a.z, b.z) + pad; z++) {
                    Vec3 p = new Vec3(x + 0.5, y + 0.5, z + 0.5).subtract(foot);
                    double l = p.dot(axis);
                    double pu = p.dot(u);
                    double pv = p.dot(v);
                    double end = broken ? to - 0.8 * (pu + thin) - 1.6 * this.size * this.plan.noise(x >> 1, id, z >> 1) : to;
                    if (l < from || l > end) {
                        continue;
                    }
                    double w = Mth.lerp((l - from) / (to - from), thick, thin);
                    double out = 0.0;
                    for (int i = 0; i < 5; i++) {
                        out = Math.max(out, (pu * cos[i] + pv * sin[i]) / face[i]);
                    }
                    if (out > Math.max(0.55, w)) {
                        continue;
                    }
                    this.out.put(at.set(x, y, z).immutable(), this.stone(id, x, y, z, l, pu / Math.max(0.6, w), pv / Math.max(0.6, w)));
                }
            }
        }
    }

    /** Rock down one side of it, ice down the other, with veins of blue ice winding up through both. */
    private BlockState stone(int id, int x, int y, int z, double l, double u, double v) {
        double wind = Math.sin(l * 0.55 / this.size + Math.atan2(v, u) * 2.0 + id);
        double rough = this.plan.noise(x >> 1, y >> 1, z >> 1) - 0.5;
        if (Math.abs(wind + 0.4 * rough) < 0.3) {
            return Blocks.BLUE_ICE.defaultBlockState();
        }
        if (v * 0.8 - u * 0.6 + 0.7 * rough > 0.22 - 0.3 * Math.min(1.0, Math.max(0.0, -l))) {
            return this.rock.dark(x + y * 0.7, z - y * 0.5);
        }
        return (u * u + v * v < 0.2 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState();
    }

    /** Leaves out what may not be built over: anything but air, plants, water and the bowl's own floor, and where a player stands. */
    private int keepClear(ServerLevel level) {
        List<AABB> players = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            players.add(player.getBoundingBox().inflate(0.3));
        }
        this.out.keySet().removeIf(at -> {
            if (level.isOutsideBuildHeight(at) || StarBridge.spares(level, at.getX(), at.getZ())) {
                return true;
            }
            BlockState was = level.getBlockState(at);
            if (!was.isAir() && !was.canBeReplaced() && !RocheRock.isFloor(was)) {
                return true;
            }
            for (AABB player : players) {
                if (player.intersects(new AABB(at))) {
                    return true;
                }
            }
            return false;
        });
        return this.out.size();
    }

    /** Five to seven Ring Shards round its foot, on spikes of blue ice, where nothing of it stands. */
    private void shards(ServerLevel level, int x, int z) {
        int n = 5 + (int) (this.noise(0, 10) * 3.0F);
        for (int i = 0; i < n; i++) {
            double a = (i + 0.6 * this.noise(i, 11)) / n * Math.PI * 2.0;
            for (double d = (6.5 + 3.0 * this.noise(i, 12)) * this.size + 1.0; d < 14.0 * this.size + 2.0; d++) {
                int sx = Mth.floor(x + 0.5 + Math.cos(a) * d);
                int sz = Mth.floor(z + 0.5 + Math.sin(a) * d);
                BlockPos top = new BlockPos(sx, ProximaStrike.groundAt(level, sx, sz), sz);
                if (this.out.containsKey(top.above()) || this.out.containsKey(top.above(2)) || !RocheRock.isFloor(level.getBlockState(top))
                    || StarBridge.spares(level, sx, sz)) {
                    continue;
                }
                spike(level, this.out, top, this.size < 0.5 ? 1 : 1 + i % 3);
                break;
            }
        }
    }

    /**
     * A Ring Shard you can find (until 2026-12-22 it lay level with the ice, pale blue in pale blue): on a spike of blue ice {@code high}
     * blocks over the floor's top block {@code top}, with a stub or two against it when it is tall.
     */
    static void spike(ServerLevel level, Map<BlockPos, BlockState> blocks, BlockPos top, int high) {
        BlockState blue = Blocks.BLUE_ICE.defaultBlockState();
        for (int i = 0; i <= high; i++) {
            BlockPos at = top.above(i);
            BlockState was = level.getBlockState(at);
            if (i > 0 && !was.isAir() && !was.canBeReplaced()) {
                return;
            }
        }
        for (int i = 0; i < high; i++) {
            blocks.put(top.above(i), blue);
        }
        blocks.put(top.above(high), HalleyContent.RING_SHARD.get().defaultBlockState());
        if (high > 1) {
            Direction one = Direction.from2DDataValue(Math.floorMod(top.getX() * 31 + top.getZ() * 17, 4));
            stub(level, blocks, top.relative(one), high - 1);
            stub(level, blocks, top.relative(one.getClockWise()), 1);
        }
    }

    private static void stub(ServerLevel level, Map<BlockPos, BlockState> blocks, BlockPos at, int high) {
        for (int i = 0; i <= high; i++) {
            BlockPos p = at.above(i);
            BlockState was = level.getBlockState(p);
            // (level with the floor beside it, or filling the step down to it)
            if (was.isAir() || was.canBeReplaced()) {
                blocks.putIfAbsent(p, (i == high ? Blocks.PACKED_ICE : Blocks.BLUE_ICE).defaultBlockState());
            }
        }
    }
}
