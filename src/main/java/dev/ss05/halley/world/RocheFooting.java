package dev.ss05.halley.world;

import dev.ss05.halley.RocheGround;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.compat.StarBridge;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Nobody ends up inside Roche's new land (2026-12-22: in a test game the main crater's rim was set down on the caster, who was then seven
 * blocks deep in rock). Luna and Halley have no way of their own for this: they only take a creative caster out of the crater beforehand.
 *
 * <ul>
 *   <li>Where a rim is about to rise, players are thrown up as the ground heaves, and that chunk's rim waits until they are over it
 *   ({@link #waits}), so that they land on it.</li>
 *   <li>Everything Roche builds is written through {@link #paint}: whoever would be inside is set on top of it in the same tick. Under a
 *   ceiling the new land leaves them their room instead.</li>
 *   <li>What comes down by itself (thrown lumps, the bowls the remote's carver cuts) is looked for each tick ({@link #sweep}).</li>
 *   <li>Where Roche has been is saved ({@link Lands}): whoever left the game before the land rose is freed as they come back.</li>
 * </ul>
 * None of them is hurt by the fall that follows ({@link #soften}). Spectators are left alone.
 */
final class RocheFooting {
    /** The furthest up anyone is set (Roche's heart at the highest power is about 43 blocks high). */
    private static final double MOST = 48.0;
    /** How long a chunk's rim waits for who is on the way up, in server ticks; longer and they are set on it. */
    private static final int WAIT = 24;
    /** How long a fall does no harm after someone was lifted, in server ticks. */
    static final int SOFT = 100;
    /** What is added to where the player's own game has them, by nothing: their place across, their look, and their way on (1.21.2+: that too). */
    private static final Set<Relative> KEEP =
        Set.of(Relative.X, Relative.Z, Relative.X_ROT, Relative.Y_ROT, Relative.DELTA_X, Relative.DELTA_Z);

    /** When each player was last thrown up. */
    private static final Map<UUID, Integer> THROWN = new HashMap<>();
    /** Until when each player's falls do no harm, and who has just joined (until when they are looked after). */
    private static final Map<UUID, Integer> SOFTENED = new HashMap<>();
    private static final Map<UUID, Integer> JOINED = new HashMap<>();

    private RocheFooting() {
    }

    // ---- Built land. -----------------------------------------------------------------------------------------------

    /** Writes {@code blocks} (all of it on loaded land) and sets whoever would be inside them on top. */
    static void paint(ServerLevel level, Map<BlockPos, BlockState> blocks) {
        int x0 = Integer.MAX_VALUE;
        int y0 = Integer.MAX_VALUE;
        int z0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE;
        int y1 = Integer.MIN_VALUE;
        int z1 = Integer.MIN_VALUE;
        for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet()) {
            if (!entry.getValue().isAir()) {
                BlockPos at = entry.getKey();
                x0 = Math.min(x0, at.getX());
                y0 = Math.min(y0, at.getY());
                z0 = Math.min(z0, at.getZ());
                x1 = Math.max(x1, at.getX());
                y1 = Math.max(y1, at.getY());
                z1 = Math.max(z1, at.getZ());
            }
        }
        Map<Entity, Double> lifts = new HashMap<>();
        if (x0 <= x1) {
            Built land = new Built(level, blocks);
            for (Entity root : standing(level, new AABB(x0, y0, z0, x1 + 1, y1 + 1, z1 + 1))) {
                List<AABB> boxes = boxes(root);
                double up = RocheLift.rise(boxes, land, MOST);
                if (Double.isNaN(up)) {
                    // a roof over them: their room stays open
                    for (AABB box : boxes) {
                        for (BlockPos at : around(box.inflate(0.3, 0.0, 0.3))) {
                            if (land.fresh(at)) {
                                blocks.remove(at.immutable());
                            }
                        }
                    }
                } else if (up > 0.0) {
                    lifts.put(root, up);
                }
            }
        }
        if (!blocks.isEmpty()) {
            StarBridge.paint(level, blocks);
        }
        lifts.forEach(RocheFooting::lift);
    }

    /** Who and what stands in this part of the world, each with all it carries as one (by the lowest: the horse, the boat). */
    private static Set<Entity> standing(ServerLevel level, AABB part) {
        Set<Entity> roots = new LinkedHashSet<>();
        for (Entity entity : level.getEntities((Entity) null, part, e -> e instanceof LivingEntity || e instanceof AbstractBoat || e instanceof AbstractMinecart)) {
            Entity root = entity.getRootVehicle();
            if (entity.isAlive() && !entity.isSpectator() && !root.noPhysics) {
                roots.add(root);
            }
        }
        return roots;
    }

    private static List<AABB> boxes(Entity root) {
        List<AABB> boxes = new ArrayList<>();
        root.getSelfAndPassengers().filter(e -> !e.isSpectator()).forEach(e -> boxes.add(e.getBoundingBox()));
        return boxes;
    }

    /** Sets it {@code up} blocks higher, with a hop when it is more than a step: the ground came up under it. */
    private static void lift(Entity root, double up) {
        boolean hop = up > 1.0;
        if (root instanceof ServerPlayer player) {
            // (their look and their way on stay as they are in their own game)
            // (since 1.21.2 the numbers of what is kept are added to theirs, not taken as the place itself: nothing, then)
            player.connection.teleport(new PositionMoveRotation(new Vec3(0.0, player.getY() + up, 0.0), Vec3.ZERO, 0.0F, 0.0F), KEEP);
            if (hop && !player.getAbilities().flying) {
                fling(player, 0.42);
            }
        } else {
            root.teleportTo(root.getX(), root.getY() + up, root.getZ());
            if (root.getControllingPassenger() instanceof ServerPlayer driver) {
                // a horse or a boat goes where its rider's game says it is
                driver.connection.send(ClientboundMoveVehiclePacket.fromEntity(root));
            }
        }
        root.getSelfAndPassengers().forEach(e -> {
            e.resetFallDistance();
            if (hop && e instanceof ServerPlayer player) {
                soften(player);
            }
        });
    }

    private static void fling(ServerPlayer player, double speed) {
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x, speed, v.z);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    // ---- A rim about to rise. ----------------------------------------------------------------------------------------

    /** How high the land will be in a column; below the world where nothing rises. */
    interface Top {
        double at(int x, int z);
    }

    /**
     * Whether this chunk's rim has to wait a moment: a player stands where it rises and is on the way up. The first time it is asked for
     * them it throws them, just high enough to come down on it.
     */
    static boolean waits(ServerLevel level, LevelChunk chunk, Top top) {
        boolean wait = false;
        int now = level.getServer().getTickCount();
        int cx = chunk.getPos().getMinBlockX();
        int cz = chunk.getPos().getMinBlockZ();
        for (ServerPlayer player : level.players()) {
            AABB box = player.getBoundingBox();
            if (box.maxX <= cx || box.minX >= cx + 16 || box.maxZ <= cz || box.minZ >= cz + 16 || !player.isAlive() || player.isSpectator()
                || player.noPhysics || player.isPassenger() || player.isSleeping() || player.isInWater() || player.getAbilities().flying) {
                continue;
            }
            double high = Double.NEGATIVE_INFINITY;
            for (int x = Math.max(cx, Mth.floor(box.minX)); x <= Math.min(cx + 15, Mth.floor(box.maxX)); x++) {
                for (int z = Math.max(cz, Mth.floor(box.minZ)); z <= Math.min(cz + 15, Mth.floor(box.maxZ)); z++) {
                    high = Math.max(high, top.at(x, z));
                }
            }
            double need = high - box.minY;
            Integer thrown = THROWN.get(player.getUUID());
            if (thrown != null && now - thrown < WAIT) {
                wait |= need > 0.0;
                continue;
            }
            // (a step up, or far over their heads as in a cave: no throw; nor again right after one that wasn't enough)
            if (need <= 1.0 || need > 30.0 || thrown != null && now - thrown < WAIT * 2
                || !level.noCollision(player, box.deflate(1.0E-4).expandTowards(0.0, need + 1.0, 0.0))) {
                continue;
            }
            THROWN.put(player.getUUID(), now);
            fling(player, RocheLift.speed(need + 0.8));
            soften(player);
            wait = true;
        }
        return wait;
    }

    // ---- What comes down by itself, and who comes back. --------------------------------------------------------------

    /** Every tick while a Roche's land is at work: players a lump came down on, or whom a bowl's new floor caught in a cave. */
    static void sweep(ServerLevel level, RochePlan plan, double reach) {
        for (ServerPlayer player : level.players()) {
            if (plan.horizontal(plan.main(), player.getX(), player.getZ()) > reach) {
                continue;
            }
            free(player);
            if (JOINED.containsKey(player.getUUID())) {
                // the bowl they come back over may only be cut now that its land loads
                for (RochePlan.Impact c : plan.impacts()) {
                    if (plan.digs(c) && plan.horizontal(c, player.getX(), player.getZ()) < c.radius() * 1.1) {
                        soften(player);
                        break;
                    }
                }
            }
        }
    }

    /** Lets a player out who is inside land that Roche made, or inside a lump of it. */
    private static void free(ServerPlayer player) {
        Entity root = player.getRootVehicle();
        if (!player.isAlive() || player.isSpectator() || root.noPhysics || player.isSleeping()) {
            return;
        }
        ServerLevel level = player.level();
        Lying land = new Lying(level);
        List<AABB> boxes = new ArrayList<>();
        if (root != player) {
            // (carts on a slope and riders under a low roof are partly in blocks in this game anyway: only the rider's eyes count)
            boxes.add(AABB.ofSize(player.getEyePosition(), 0.2, 0.2, 0.2));
            if (RocheLift.rise(boxes, land, MOST) == 0.0) {
                return;
            }
        }
        boxes.add(root.getBoundingBox());
        double up = RocheLift.rise(boxes, land, MOST);
        if (up == 0.0) {
            return;
        }
        // (further than a step only onto the top of the land, never into a cave over their heads)
        if (up > 1.3 && !onTop(level, root.getBoundingBox(), up)) {
            up = Double.NaN;
        }
        if (!Double.isNaN(up)) {
            lift(root, up);
            return;
        }
        // no way up: what holds them goes, as far as it is of Roche's rock and ice
        Map<BlockPos, BlockState> gone = new HashMap<>();
        for (AABB box : boxes) {
            for (BlockPos at : around(box.deflate(1.0E-4))) {
                BlockState state = state(level, at);
                if (state != null && RocheRock.isFloor(state)) {
                    gone.put(at.immutable(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                }
            }
        }
        if (!gone.isEmpty()) {
            StarBridge.paint(level, gone);
        }
    }

    private static boolean onTop(ServerLevel level, AABB box, double up) {
        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
            for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null || chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1 > box.minY + up + 1.0E-3) {
                    return false;
                }
            }
        }
        return true;
    }

    /** A player has joined: they may have left where the land has risen since. */
    static void joined(ServerPlayer player) {
        JOINED.put(player.getUUID(), player.level().getServer().getTickCount() + SOFT);
    }

    /** From now on a fall does this player no harm, for {@link #SOFT} ticks. */
    static void soften(ServerPlayer player) {
        SOFTENED.put(player.getUUID(), player.level().getServer().getTickCount() + SOFT);
    }

    /** Every server tick. */
    static void tick(MinecraftServer server) {
        if (JOINED.isEmpty() && SOFTENED.isEmpty() && THROWN.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
        THROWN.values().removeIf(at -> now - at > WAIT * 4);
        SOFTENED.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                player.resetFallDistance();
            }
            return now >= entry.getValue();
        });
        JOINED.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                return true;
            }
            // (every tick for a while: their land may only just be loading)
            if (Lands.of(player.level()).near(player.getX(), player.getZ())) {
                free(player);
            }
            return now >= entry.getValue();
        });
    }

    static void forget() {
        THROWN.clear();
        SOFTENED.clear();
        JOINED.clear();
    }

    // ---- The land, as boxes. -------------------------------------------------------------------------------------------

    private static Iterable<BlockPos> around(AABB box) {
        return BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY),
            Mth.floor(box.maxZ));
    }

    /** What is there now; null where the land isn't loaded (it is never loaded for this). */
    @Nullable
    private static BlockState state(ServerLevel level, BlockPos at) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(at);
    }

    private static void solid(ServerLevel level, BlockPos at, BlockState state, List<AABB> out) {
        if (!state.isAir()) {
            for (AABB box : state.getCollisionShape(level, at).toAabbs()) {
                out.add(box.move(at));
            }
        }
    }

    /** Land about to be written: new is what will reach higher than what is there now. */
    private record Built(ServerLevel level, Map<BlockPos, BlockState> blocks) implements RocheLift.Land {
        boolean fresh(BlockPos at) {
            BlockState then = this.blocks.get(at);
            BlockState now = then == null || then.isAir() ? null : state(this.level, at);
            return now != null && now != then && height(at, then) > height(at, now);
        }

        private double height(BlockPos at, BlockState state) {
            var shape = state.getCollisionShape(this.level, at);
            return shape.isEmpty() ? 0.0 : shape.max(net.minecraft.core.Direction.Axis.Y);
        }

        @Override
        public List<AABB> solids(AABB box, boolean fresh) {
            List<AABB> out = new ArrayList<>();
            // (from a block lower: a fence is higher than its block)
            for (BlockPos at : around(box.expandTowards(0.0, -1.0, 0.0))) {
                if (this.fresh(at) == fresh) {
                    BlockState then = this.blocks.get(at);
                    BlockState state = then != null ? then : state(this.level, at);
                    if (state != null) {
                        solid(this.level, at, state, out);
                    }
                }
            }
            return out;
        }
    }

    /** Land that lies there already: taken for new is what Roche builds and throws (rock, ice, the land's own soil, logs). */
    private record Lying(ServerLevel level) implements RocheLift.Land {
        @Override
        public List<AABB> solids(AABB box, boolean fresh) {
            List<AABB> out = new ArrayList<>();
            for (BlockPos at : around(box.expandTowards(0.0, -1.0, 0.0))) {
                BlockState state = state(this.level, at);
                if (state != null && !state.isAir() && fresh(state) == fresh) {
                    solid(this.level, at, state, out);
                }
            }
            return out;
        }

        private static boolean fresh(BlockState state) {
            return RocheRock.isFloor(state) || ProximaCmeLand.natural(state) || state.is(BlockTags.LOGS);
        }
    }

    // ---- Where Roche has been. -----------------------------------------------------------------------------------------

    /** A strike's land begins to be made: from now on whoever comes back to the game there is looked after. */
    static void remember(ServerLevel level, RochePlan plan) {
        Lands.of(level).add(new Lands.Land(plan.target.x, plan.target.z, reach(plan)));
    }

    /** How far from the mark this strike changes the land. */
    static double reach(RochePlan plan) {
        double reach = plan.params.frostRadius();
        for (RochePlan.Impact c : plan.impacts()) {
            reach = Math.max(reach, plan.horizontal(c, plan.target.x, plan.target.z) + c.radius() * RocheGround.RAYS + 4.0);
        }
        return reach;
    }

    /** The lands of a world's last strikes, saved with it: someone may come back to one long after, or after a restart. */
    private static final class Lands extends SavedData {
        private static final String NAME = "shooting_star_addition_roche_lands";
        private static final int KEPT = 64;

        private record Land(double x, double z, double reach) {
            private static final Codec<Land> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.optionalFieldOf("x", 0.0).forGetter(Land::x),
                Codec.DOUBLE.optionalFieldOf("z", 0.0).forGetter(Land::z),
                Codec.DOUBLE.optionalFieldOf("reach", 0.0).forGetter(Land::reach)
            ).apply(instance, Land::new));
        }

        private static final Codec<Lands> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Land.CODEC.listOf().optionalFieldOf("lands", List.of()).forGetter(lands -> List.copyOf(lands.lands))
        ).apply(instance, Lands::new));
        private static final SavedDataType<Lands> TYPE = new SavedDataType<>(NAME, Lands::new, CODEC, null);

        /** The oldest first. */
        private final List<Land> lands = new ArrayList<>();

        Lands() {
        }

        private Lands(List<Land> lands) {
            this.lands.addAll(lands);
        }

        static Lands of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(TYPE);
        }

        void add(Land land) {
            // (cast on the same spot again and again, it is one)
            this.lands.removeIf(old -> Math.hypot(old.x - land.x, old.z - land.z) + old.reach <= land.reach + 1.0);
            this.lands.add(land);
            while (this.lands.size() > KEPT) {
                this.lands.remove(0);
            }
            this.setDirty();
        }

        boolean near(double x, double z) {
            for (Land land : this.lands) {
                if (Math.hypot(x - land.x, z - land.z) <= land.reach) {
                    return true;
                }
            }
            return false;
        }
    }
}
