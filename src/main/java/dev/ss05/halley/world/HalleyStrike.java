package dev.ss05.halley.world;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.Evac;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.HalleyParams;
import dev.ss05.halley.HalleyPlan;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What SS-05 does to the world, tick by tick (server side). The look and sound of it is {@code client/HalleyFx}.
 *
 * <ol>
 *   <li>{@link HalleyPlan#EVAC}: a creative caster standing in the crater is lifted clear.</li>
 *   <li>{@link HalleyPlan#TOUCHDOWN}: the comet touches down at the far end of the corridor.</li>
 *   <li>Touchdown to impact: it ploughs the trench toward the mark; everything in the trench dies as the nucleus
 *       passes, things beside it are thrown aside and frosted.</li>
 *   <li>Impact: the crater is cut, everything in it dies, the comet heart is left in its floor and a shock wave
 *       throws, hurts and frosts everything out to {@code blast_reach} crater radii.</li>
 * </ol>
 */
public final class HalleyStrike {
    /** The most chunks round the mark held loaded at once, in chunks (The Shooting Star's own big strikes hold 12). */
    private static final int MAX_TICKET_RADIUS = 12;
    private static final TicketType<ChunkPos> TICKET = TicketType.create(HalleyAddon.MOD_ID + ":halley", Comparator.comparingLong(ChunkPos::toLong));
    /** The trench is cut in pieces this long, each started as the nucleus reaches it (a single circle round it all
     *  would visit hundreds of chunks that the trench never touches). */
    private static final double SEGMENT = 32.0;
    private static final int BLAST_TICKS = 36;
    /**
     * Ticks after the crater is finished at which the scar's chunks are sent to players again. The fast carver sends
     * each chunk the moment it is cut, before the light engine has caught up, so a fresh crater can look unlit.
     */
    private static final int[] RESEND_AFTER = {40, 140};
    private static final int EVAC_COLOR = 0x6FE8FF;

    // What the cut surfaces turn into: comet ice in the middle, frost and shattered rock toward the edges.
    // Each is pairs of (block, weight); null keeps whatever was there.
    private static final Palette TRENCH_CORE = Palette.of(Blocks.BLUE_ICE, 38, Blocks.PACKED_ICE, 34, Blocks.CALCITE, 16, Blocks.SNOW_BLOCK, 12);
    private static final Palette TRENCH_SLOPE = Palette.of(Blocks.PACKED_ICE, 25, Blocks.SNOW_BLOCK, 25, Blocks.TUFF, 20, Blocks.CALCITE, 15, Blocks.COBBLED_DEEPSLATE, 15);
    private static final Palette TRENCH_LIP = Palette.of(Blocks.SNOW_BLOCK, 30, Blocks.TUFF, 20, Blocks.GRAVEL, 12, null, 38);
    private static final Palette CRATER_CORE = Palette.of(Blocks.BLUE_ICE, 45, Blocks.PACKED_ICE, 35, Blocks.CALCITE, 20);
    private static final Palette CRATER_BOWL = Palette.of(Blocks.PACKED_ICE, 30, Blocks.SNOW_BLOCK, 22, Blocks.CALCITE, 18, Blocks.TUFF, 16, Blocks.SMOOTH_BASALT, 14);
    private static final Palette CRATER_RIM = Palette.of(Blocks.SNOW_BLOCK, 32, Blocks.TUFF, 23, Blocks.COBBLED_DEEPSLATE, 20, null, 25);

    private final ServerLevel level;
    private final HalleyPlan plan;
    /** The remote's sliders for this cast: its damage slider decides what each hit does. */
    private final CastTuning cast;
    private final HalleyParams params;
    private final UUID casterId;
    private final HalleyConfig.Tuning tuning;
    private final List<int[]> tickets = new ArrayList<>();
    private final Set<Integer> wakeThrown = new HashSet<>();
    private final Set<Integer> blastThrown = new HashSet<>();
    private boolean ticketsHeld = true;
    /** The single chunks the carver is streaming in (see {@link Excavation.Loader}), let go once cut or at the end. */
    private final Set<ChunkPos> streamed = new HashSet<>();
    private final Excavation.Loader loader = new Excavation.Loader() {
        @Override
        public void hold(ChunkPos pos) {
            if (HalleyStrike.this.streamed.add(pos)) {
                HalleyStrike.this.holdChunk(pos);
            }
        }

        @Override
        public void release(ChunkPos pos) {
            if (HalleyStrike.this.streamed.remove(pos)) {
                HalleyStrike.this.releaseChunk(pos);
            }
        }
    };
    private final List<Excavation> trench = new ArrayList<>();
    private int trenchSegments;
    @Nullable
    private Excavation crater;
    @Nullable
    private BlockPos spared;
    private boolean heartPlaced;
    /** The heart's blocks, kept to check a second later that they are still there (1.9.0, logged). */
    private java.util.List<BlockPos> heartBlocks = java.util.List.of();
    private int heartAt = -1;
    private int craterDoneAt = -1;
    private boolean raysPainted;
    private double ploughedBefore;
    private double blastBefore;

    /** {@code cast} is the remote's sliders for this cast (the sizes in the plan are already scaled by its power). */
    public HalleyStrike(ServerLevel level, HalleyPlan plan, ServerPlayer caster, CastTuning cast) {
        this.level = level;
        this.plan = plan;
        this.cast = cast;
        this.params = plan.params;
        this.casterId = caster.getUUID();
        this.tuning = HalleyConfig.tuning();
        this.holdChunks();
        HalleyAddon.LOG.debug("SS-05 called by {}: mark {}, touchdown {}, coming in from {}", caster.getScoreboardName(),
            plan.target, plan.touchdown, plan.touchdown.add(plan.incoming.scale(HalleyPlan.START_DISTANCE)));
    }

    public HalleyPlan plan() {
        return this.plan;
    }

    // ---- Chunk tickets: keep everything the strike touches loaded while it runs. ---------------------------------

    private void holdChunks() {
        Vec3 t = this.plan.target;
        // at most MAX_TICKET_RADIUS chunks round the mark and a narrow band down the trench at once: a bigger strike
        // (the power slider) streams the rest in as the carver reaches it, like The Shooting Star's own big strikes
        int craterRadius = Math.min(MAX_TICKET_RADIUS,
            (int) Math.ceil((this.params.craterRadius() * (this.params.rays() ? 2.4 : 1.3) + 16.0) / 16.0));
        this.ticket(t.x, t.z, craterRadius);
        int steps = Math.max(1, (int) Math.ceil(this.params.trenchLength() / 48.0));
        int lineRadius = Math.min(4, Math.max(2, (int) Math.ceil((this.params.trenchWidth() * 0.5 + 24.0) / 16.0)));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = this.plan.groundPoint(this.params.trenchLength() * (double) i / steps);
            this.ticket(p.x, p.z, lineRadius);
        }
        for (int[] ticket : this.tickets) {
            ChunkPos at = new ChunkPos(ticket[0], ticket[1]);
            this.level.getChunkSource().addRegionTicket(TICKET, at, ticket[2], at);
        }
    }

    private void ticket(double x, double z, int radius) {
        this.tickets.add(new int[]{Mth.floor(x) >> 4, Mth.floor(z) >> 4, radius});
    }

    private void releaseChunks() {
        if (this.ticketsHeld) {
            this.ticketsHeld = false;
            for (int[] ticket : this.tickets) {
                ChunkPos at = new ChunkPos(ticket[0], ticket[1]);
                this.level.getChunkSource().removeRegionTicket(TICKET, at, ticket[2], at);
            }
        }
        for (ChunkPos pos : this.streamed) {
            this.releaseChunk(pos);
        }
        this.streamed.clear();
    }

    /** One chunk the carver is waiting for, kept loaded (the way The Shooting Star's own carvings hold theirs). */
    private void holdChunk(ChunkPos pos) {
        this.level.getChunkSource().addRegionTicket(TICKET, pos, 0, pos);
    }

    private void releaseChunk(ChunkPos pos) {
        this.level.getChunkSource().removeRegionTicket(TICKET, pos, 0, pos);
    }

    // ---- The timeline. --------------------------------------------------------------------------------------------

    public void tick(int t, @Nullable ServerPlayer caster) {
        if (caster != null && t % 10 == 0) {
            StarBridge.ward(caster);
        }
        if (t == HalleyPlan.EVAC && caster != null) {
            this.evacuate(caster);
        }
        if (t == HalleyPlan.TOUCHDOWN - 1 && caster != null && this.spared == null && this.evacuates(caster)
                && this.plan.inScar(caster.getX(), caster.getZ(), 4.0)) {
            // A creative caster still standing in the scar keeps the ground under their feet.
            this.spared = BlockPos.containing(caster.getX(), caster.getY() - 1.0, caster.getZ());
        }
        if (t == HalleyPlan.TOUCHDOWN) {
            this.touchdown(caster);
        }
        if (t > HalleyPlan.TOUCHDOWN && t <= this.plan.impact) {
            this.plough(t, caster);
        }
        if (t == this.plan.impact) {
            this.detonate(caster);
        }
        if (t > this.plan.impact && t <= this.plan.impact + BLAST_TICKS) {
            this.blast(t, caster);
        }

        if (this.crater != null && !this.crater.done()) {
            this.crater.tick();
        }
        // the trench pieces still being cut after the detonation (a big strike's take longer) carry on a bit each tick,
        // once the crater is cut (as they did when they were all finished at the end): where the two overlap, round
        // the mark, the order must stay the same
        if (t > this.plan.impact && (this.crater == null || this.crater.done())) {
            for (Excavation cut : this.trench) {
                if (!cut.done()) {
                    cut.tick();
                }
            }
        }
        // 1.9.0 (Adam: "the comet heart blocks dont spawn correctly ... pretty frequent"): set down once all the land is
        // cut. It was set down two ticks after the impact, and whatever was cut after it erased it: the crater's own
        // chunks (RimuLib doesn't cut from the middle out) and above all the trench's last pieces, which meet the crater at
        // the mark and are cut once the crater is (everything over the trench's floor goes, most of the heart with it);
        // 1.9.0's wider trench overlaps it more often. (end() still sets it down if the strike ends first.)
        if (this.crater != null && this.params.heart() && !this.heartPlaced && t > this.plan.impact && this.allCut()) {
            this.placeHeart();
            this.heartAt = t;
            HalleyAddon.LOG.info("Halley: the comet heart set down {} ticks after the impact", t - this.plan.impact);
        }
        if (this.heartAt >= 0 && t == this.heartAt + 20) {
            this.countHeart("a second after it was set down");
        }
        if (this.crater != null && this.crater.done() && !this.raysPainted) {
            this.raysPainted = true;
            this.craterDoneAt = t;
            if (this.params.rays()) {
                this.paintRays();
            }
        }
        if (this.craterDoneAt >= 0) {
            for (int after : RESEND_AFTER) {
                if (t == this.craterDoneAt + after) {
                    this.resendScar();
                }
            }
        }
        if (this.ticketsHeld && t > this.plan.impact + 40 && this.allCut()) {
            this.releaseChunks();
        }
    }

    public void end() {
        this.cutTrenchUpTo(Double.MAX_VALUE);
        for (Excavation cut : this.trench) {
            cut.finish();
        }
        if (this.crater != null) {
            this.crater.finish();
        }
        if (this.crater != null && !this.heartPlaced && this.params.heart()) {
            this.placeHeart();
        }
        this.countHeart("as the strike ends");
        this.releaseChunks();
    }

    /**
     * Whether all the land it cuts has been cut. A big strike (the remote's power slider) can take longer than its film:
     * the spell then runs on until this is true, rather than cutting the rest in one go at the end.
     */
    public boolean worldDone() {
        return this.allCut();
    }

    private boolean allCut() {
        for (Excavation cut : this.trench) {
            if (!cut.done()) {
                return false;
            }
        }
        return this.crater == null || this.crater.done();
    }

    // ---- Evacuation. ----------------------------------------------------------------------------------------------

    private boolean evacuates(ServerPlayer caster) {
        return this.tuning.evacuateCreative() && (caster.isCreative() || caster.isSpectator());
    }

    private void evacuate(ServerPlayer caster) {
        if (!this.evacuates(caster)) {
            return;
        }
        double zone = this.params.craterRadius() + 20.0;
        if (Math.hypot(caster.getX() - this.plan.target.x, caster.getZ() - this.plan.target.z) >= zone) {
            return;
        }
        Vec3 from = caster.position();
        if (StarBridge.liftClear(caster, this.plan.target, zone, zone + 36.0, this.plan.duration - HalleyPlan.EVAC, Evac.lifts(caster))) {
            for (Vec3 at : new Vec3[]{from, caster.position()}) {
                this.level.playSound(null, at.x, at.y, at.z, HalleyContent.EVAC.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
            }
            caster.connection.send(new ClientboundSetTitlesAnimationPacket(2, 30, 12));
            caster.connection.send(new ClientboundSetSubtitleTextPacket(
                Component.literal("EVAC // CLEAR OF THE IMPACT ZONE").withStyle(style -> style.withColor(EVAC_COLOR))));
            caster.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        } else {
            this.spared = BlockPos.containing(caster.getX(), caster.getY() - 1.0, caster.getZ());
        }
    }

    // ---- Touchdown and the plough. --------------------------------------------------------------------------------

    private void touchdown(@Nullable ServerPlayer caster) {
        this.cutTrenchUpTo(12.0);
        // the touchdown itself: a burst as wide as the trench's end
        Vec3 p = this.plan.touchdown;
        double r = this.plan.trenchHalfWidth(this.params.trenchLength()) + 6.0;
        for (Entity entity : this.entitiesIn(new AABB(p.x - r, p.y - 24.0, p.z - r, p.x + r, this.top(), p.z + r))) {
            if (Math.hypot(entity.getX() - p.x, entity.getZ() - p.z) <= r) {
                this.hit(entity, caster, true);
            }
        }
    }

    private void plough(int t, @Nullable ServerPlayer caster) {
        double ploughed = this.plan.ploughed(t);
        this.cutTrenchUpTo(ploughed + 12.0);

        // everything in the trench between where the nucleus was last tick and where it is now
        double fromAlong = this.params.trenchLength() - ploughed - 4.0;
        double toAlong = this.params.trenchLength() - this.ploughedBefore + 6.0;
        this.ploughedBefore = ploughed;
        Vec3 a = this.plan.groundPoint(Mth.clamp(fromAlong, 0.0, this.params.trenchLength()));
        Vec3 b = this.plan.groundPoint(Mth.clamp(toAlong, 0.0, this.params.trenchLength()));
        double pad = this.params.trenchWidth() * 0.5 + 26.0;
        AABB box = new AABB(Math.min(a.x, b.x) - pad, this.level.getMinBuildHeight(), Math.min(a.z, b.z) - pad,
            Math.max(a.x, b.x) + pad, this.top(), Math.max(a.z, b.z) + pad);
        double headAlong = this.plan.frontAlong(t);
        Vec3 head = this.plan.comet(t);

        for (Entity entity : this.entitiesIn(box)) {
            double along = this.plan.along(entity.getX(), entity.getZ());
            double cross = this.plan.trenchCross(entity.getX(), entity.getZ());
            if (along >= fromAlong && along <= toAlong && cross <= 1.15
                    && entity.getY() > this.plan.groundLine(along) - this.params.trenchDepth() - 10.0) {
                this.hit(entity, caster, true);
            } else if (cross > 1.15 && cross < 2.6 && Math.abs(along - headAlong) < 18.0 && this.wakeThrown.add(entity.getId())) {
                // the wake: thrown clear of the trench, sideways and up, and frosted
                double lat = this.plan.across(entity.getX(), entity.getZ());
                Vec3 away = this.plan.side.scale(Math.signum(lat == 0.0 ? 1.0 : lat));
                double k = Mth.clamp(1.0 - (cross - 1.15) / 1.45, 0.0, 1.0);
                this.throwAndHurt(entity, caster, away.add(this.plan.dir.scale(-0.4)).normalize(), 0.9 + 1.6 * k,
                    0.5 + 0.7 * k, 3.0F + 10.0F * (float) (k * k), head);
            }
        }
    }

    /**
     * Starts cutting every trench piece the nucleus has reached ({@code ploughed} blocks from the touchdown point,
     * counting the rounded end beyond it), and keeps cutting the ones already started.
     */
    private void cutTrenchUpTo(double ploughed) {
        if (this.params.carve()) {
            int minY = this.level.getMinBuildHeight();
            double end = this.plan.trenchHalfWidth(this.params.trenchLength());
            double total = this.params.trenchLength() + end;
            int pieces = (int) Math.ceil(total / SEGMENT);
            while (this.trenchSegments < pieces && this.trenchSegments * SEGMENT - end <= ploughed) {
                double far = this.params.trenchLength() + end - this.trenchSegments * SEGMENT;
                double near = Math.max(0.0, far - SEGMENT);
                double middle = (far + near) * 0.5;
                double radius = (far - near) * 0.5 + this.plan.trenchHalfWidth(near) * 1.12 + 3.0;
                this.trench.add(StarBridge.excavate(this.level, this.plan.groundPoint(middle), radius,
                    (x, z) -> this.plan.trenchFloor(x, z, minY), this::trenchSurface, this.spared,
                    "SS-05 Halley trench " + (this.trenchSegments + 1) + "/" + pieces, HalleyConfig.chunksPerTick(), this.loader));
                this.trenchSegments++;
            }
        }
        for (Excavation cut : this.trench) {
            if (!cut.done()) {
                cut.tick();
            }
        }
    }

    private BlockState trenchSurface(int x, int y, int z, BlockState was) {
        if (!was.getFluidState().isEmpty() || was.is(HalleyContent.COMET_TRAIL.get()) || was.is(HalleyContent.COMET_HEART.get())) {
            return null;
        }
        double lat = Math.abs(this.plan.across(x + 0.5, z + 0.5));
        if (this.params.heart() && lat < 1.6) {
            return HalleyContent.COMET_TRAIL.get().defaultBlockState();
        }
        double cross = this.plan.trenchCross(x + 0.5, z + 0.5);
        double roll = this.plan.hash(x * 3 + 1, z * 5 - 2);
        return (cross < 0.45 ? TRENCH_CORE : cross < 0.8 ? TRENCH_SLOPE : TRENCH_LIP).pick(roll);
    }

    // ---- Impact. --------------------------------------------------------------------------------------------------

    private void detonate(@Nullable ServerPlayer caster) {
        this.cutTrenchUpTo(Double.MAX_VALUE);
        if (this.params.carve()) {
            int minY = this.level.getMinBuildHeight();
            this.crater = StarBridge.excavate(this.level, this.plan.target, this.params.craterRadius() * 1.22 + 10.0,
                (x, z) -> this.plan.craterFloor(x, z, minY), this::craterSurface, this.spared,
                "SS-05 Halley crater", 2 * HalleyConfig.chunksPerTick(), this.loader);
            // a start on the cut now; the heart is set down once the crater is cut (tick, where the rays are painted)
            this.crater.tick();
            this.crater.tick();
        }

        Vec3 t = this.plan.target;
        double r = this.params.craterRadius() * 1.22 + 4.0;
        double below = t.y - this.params.craterDepth() - 16.0;
        for (Entity entity : this.entitiesIn(new AABB(t.x - r, below, t.z - r, t.x + r, this.top(), t.z + r))) {
            if (this.plan.craterK(entity.getX(), entity.getZ()) <= 1.06) {
                this.hit(entity, caster, true);
            }
        }
        this.blastBefore = this.params.craterRadius();
    }

    private void blast(int t, @Nullable ServerPlayer caster) {
        double radius = this.params.craterRadius();
        double reach = radius * this.params.blastReach();
        double k = Math.pow((t - this.plan.impact) / (double) BLAST_TICKS, 0.6);
        double front = radius + (reach - radius) * k;
        double from = this.blastBefore;
        this.blastBefore = front;
        Vec3 c = this.plan.target;
        AABB box = new AABB(c.x - front, this.level.getMinBuildHeight(), c.z - front, c.x + front, this.top(), c.z + front);
        for (Entity entity : this.entitiesIn(box)) {
            double d = Math.hypot(entity.getX() - c.x, entity.getZ() - c.z);
            if (d > from && d <= front && this.blastThrown.add(entity.getId())) {
                double strength = 1.0 - (d - radius) / Math.max(1.0, reach - radius);
                Vec3 out = new Vec3(entity.getX() - c.x, 0.0, entity.getZ() - c.z);
                out = out.lengthSqr() < 1.0E-4 ? this.plan.dir : out.normalize();
                this.throwAndHurt(entity, caster, out, 1.0 + 2.6 * strength, 0.5 + 1.1 * strength,
                    (float) (4.0 + 24.0 * strength * strength), c);
            }
        }
    }

    private BlockState craterSurface(int x, int y, int z, BlockState was) {
        if (!was.getFluidState().isEmpty() || was.is(HalleyContent.COMET_HEART.get())) {
            return null;
        }
        double k = this.plan.craterK(x + 0.5, z + 0.5) + (this.plan.hash(x, z) - 0.5) * 0.16;
        double roll = this.plan.hash(z * 7 + 3, x * 11 - 5);
        return (k < 0.24 ? CRATER_CORE : k < 0.66 ? CRATER_BOWL : CRATER_RIM).pick(roll);
    }

    /** Logs how many of the heart's blocks are still there (1.9.0: Adam found it missing; checked on the server). */
    private void countHeart(String when) {
        if (this.heartBlocks.isEmpty()) {
            return;
        }
        int kept = 0;
        for (BlockPos pos : this.heartBlocks) {
            if (this.level.isLoaded(pos) && this.level.getBlockState(pos).is(HalleyContent.COMET_HEART.get())) {
                kept++;
            }
        }
        HalleyAddon.LOG.info("Halley: {} of the comet heart's {} blocks still there {}", kept, this.heartBlocks.size(), when);
    }

    /** The nucleus, left standing in the crater floor: a cluster of glowing ice crystals. */
    private void placeHeart() {
        this.heartPlaced = true;
        Map<BlockPos, BlockState> out = new HashMap<>();
        BlockState ice = HalleyContent.COMET_HEART.get().defaultBlockState();
        Vec3 t = this.plan.target;
        int floor = this.plan.craterFloor(Mth.floor(t.x), Mth.floor(t.z), this.level.getMinBuildHeight());
        double baseX = Mth.floor(t.x) + 0.5;
        double baseZ = Mth.floor(t.z) + 0.5;
        double baseY = floor + 0.5;
        // capped at 3x: it is built in one tick, and its cost grows with its size to the fourth power (a 10x heart
        // froze the server for seconds; Fable's review, B2)
        double size = Mth.clamp(this.params.craterRadius() / 56.0, 0.5, 3.0);
        int spikes = 6 + (int) (this.plan.hash(5, 9) * 3.0);

        for (int s = -1; s < spikes; s++) {
            double yaw = s < 0 ? 0.0 : (s + this.plan.hash(s * 13, 7) * 0.5) / spikes * Math.PI * 2.0;
            double lean = s < 0 ? 0.08 : 0.42 + this.plan.hash(s, 31) * 0.55;
            double length = (s < 0 ? 26.0 : 9.0 + this.plan.hash(s * 3, 17) * 11.0) * size;
            double thick = (s < 0 ? 3.4 : 1.7 + this.plan.hash(s, 5) * 0.9) * size;
            double ax = Math.cos(yaw) * Math.sin(lean);
            double ay = Math.cos(lean);
            double az = Math.sin(yaw) * Math.sin(lean);
            double step;
            for (double l = 0.0; l < length; l += step) {
                double w = thick * Math.pow(1.0 - l / length, 0.8) + 0.45;
                // each prism reaches w every way, so stepping half of that still leaves no gaps (and far fewer repeats)
                step = Math.max(0.5, w * 0.5);
                double px = baseX + ax * l;
                double py = baseY + ay * l;
                double pz = baseZ + az * l;
                int r = (int) Math.ceil(w);
                for (int dx = -r; dx <= r; dx++) {
                    for (int dy = -r; dy <= r; dy++) {
                        for (int dz = -r; dz <= r; dz++) {
                            // hexagonal prisms, roughly: a hex in xz, a box in y
                            double hx = Math.abs(dx);
                            double hz = Math.abs(dz);
                            if (Math.max(hx * 0.866 + hz * 0.5, hz) <= w && Math.abs(dy) <= w) {
                                out.put(BlockPos.containing(px + dx, py + dy, pz + dz), ice);
                            }
                        }
                    }
                }
            }
        }
        this.heartBlocks = new java.util.ArrayList<>(out.keySet());
        StarBridge.paint(this.level, out);
    }

    /** Rays of snow thrown out over the land, like the ejecta round a fresh crater on the Moon. */
    private void paintRays() {
        Map<BlockPos, BlockState> out = new HashMap<>();
        Vec3 c = this.plan.target;
        double radius = this.params.craterRadius();
        // 1.9.0: out across the blast zone (they stopped near the rim), more of them, wider at the rim
        double blast = radius * Math.max(1.3, this.params.blastReach()) - radius * 1.04;
        int rays = 16 + (int) (this.plan.hash(77, 3) * 8.0);
        for (int i = 0; i < rays; i++) {
            double angle = (i + this.plan.hash(i, 101) * 0.7) / rays * Math.PI * 2.0;
            double length = blast * (0.35 + this.plan.hash(i * 7, 13) * 0.55);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            for (double d = radius * 1.04; d < radius * 1.04 + length; d += 1.0) {
                double fade = 1.0 - (d - radius * 1.04) / length;
                double half = 0.8 + 3.2 * fade;
                for (double w = -half; w <= half; w += 1.0) {
                    int x = Mth.floor(c.x + cos * d - sin * w);
                    int z = Mth.floor(c.z + sin * d + cos * w);
                    if (this.plan.hash(x * 13, z * 17) > 0.25 + 0.6 * (1.0 - fade) || !this.level.hasChunk(x >> 4, z >> 4)) {
                        continue;
                    }
                    BlockPos top = new BlockPos(x, this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
                    BlockState was = this.level.getBlockState(top);
                    if (was.isAir() || !was.getFluidState().isEmpty() || was.is(BlockTags.LEAVES) || !was.isCollisionShapeFullBlock(this.level, top)
                            || was.hasBlockEntity() || was.is(HalleyContent.COMET_HEART.get()) || was.is(HalleyContent.COMET_TRAIL.get())) {
                        continue;
                    }
                    out.put(top, this.plan.hash(x, z * 3) < 0.18 ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState());
                }
            }
        }
        if (!out.isEmpty()) {
            StarBridge.paint(this.level, out);
        }
    }

    /** Sends the scar's chunks, with their now settled light, to everyone who has them loaded. */
    private void resendScar() {
        ThreadedLevelLightEngine light = this.level.getChunkSource().getLightEngine();
        double margin = this.params.craterRadius() * 0.25 + 16.0;
        double reach = this.params.craterRadius() * 1.3 + 16.0;
        Vec3 t = this.plan.target;
        Vec3 far = this.plan.groundPoint(this.params.trenchLength() + this.plan.trenchHalfWidth(this.params.trenchLength()));
        int x0 = Mth.floor(Math.min(t.x - reach, far.x - reach)) >> 4;
        int x1 = Mth.floor(Math.max(t.x + reach, far.x + reach)) >> 4;
        int z0 = Mth.floor(Math.min(t.z - reach, far.z - reach)) >> 4;
        int z1 = Mth.floor(Math.max(t.z + reach, far.z + reach)) >> 4;
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                if (!this.plan.inScar(cx * 16 + 8, cz * 16 + 8, margin)) {
                    continue;
                }
                ChunkPos pos = new ChunkPos(cx, cz);
                List<ServerPlayer> players = this.level.getChunkSource().chunkMap.getPlayers(pos, false);
                LevelChunk chunk = players.isEmpty() ? null : this.level.getChunkSource().getChunkNow(cx, cz);
                if (chunk != null) {
                    ClientboundLevelChunkWithLightPacket packet = new ClientboundLevelChunkWithLightPacket(chunk, light, null, null);
                    for (ServerPlayer player : players) {
                        player.connection.send(packet);
                    }
                }
            }
        }
    }

    // ---- Hitting things. ------------------------------------------------------------------------------------------

    private List<Entity> entitiesIn(AABB box) {
        return this.level.getEntities((Entity) null, box, entity -> true);
    }

    private double top() {
        return this.level.getMaxBuildHeight() + 64.0;
    }

    /**
     * Inside the zone: living things are erased (creative and spectator players excepted), loose things removed. With
     * the remote's damage slider below ∞, living things take that much instead (The Shooting Star's own hit).
     */
    private void hit(Entity entity, @Nullable ServerPlayer caster, boolean loose) {
        if (entity instanceof LivingEntity living) {
            if (living instanceof Player player && (player.isCreative() || player.isSpectator())) {
                return;
            }
            if (living.isAlive()) {
                StarBridge.hit(this.level, living, living == caster ? null : caster, this.cast.damage());
            }
        } else if (loose && !(entity instanceof Player) && entity.getPassengers().isEmpty()
                && (caster == null || entity != caster.getVehicle()) && !entity.isRemoved() && Protected.removable(entity)) {
            entity.discard();
        }
    }

    /** Outside the zone: thrown, hurt and frosted (players in creative are only thrown). */
    private void throwAndHurt(Entity entity, @Nullable ServerPlayer caster, Vec3 away, double push, double lift,
                              float damage, Vec3 from) {
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return;
        }
        entity.setDeltaMovement(entity.getDeltaMovement().add(away.scale(push)).add(0.0, lift, 0.0));
        entity.hurtMarked = true;
        if (entity instanceof LivingEntity living && (living == caster || (caster == null ? !Protected.theirs(living, this.casterId) : StarBridge.affects(living, caster)))) {
            living.hurt(this.wake(living == caster ? null : caster), this.cast.cap(damage));
            living.setTicksFrozen(Math.max(living.getTicksFrozen(), living.getTicksRequiredToFreeze() + 100));
        }
    }

    private DamageSource wake(@Nullable Entity attacker) {
        return new DamageSource(this.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(HalleyContent.WAKE),
            attacker, attacker);
    }

}
