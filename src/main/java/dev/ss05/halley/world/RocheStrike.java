package dev.ss05.halley.world;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.HalleyPlan;
import dev.ss05.halley.RocheConfig;
import dev.ss05.halley.RocheGround;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.compat.StarBridge;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche on the server: the burning pieces of the ice world landing round the mark (docs/2.0.0-PLAN.md). Each
 * piece, at its tick ({@link RochePlan#impacts}): what is under it is crushed (the main piece: the damage slider's hit,
 * ∞ erases), what is near is hurt, frozen and thrown (players only nudged; creative players, spectators and the caster
 * never); then its bowl is cut in one go (packed ice, blue ice and dark rock), its rim raised and frost laid round it
 * ({@link RocheLand}). The main piece leaves Roche's heart in its bowl ({@link RocheHeart}), and after it frost runs out from the mark
 * in three surges. Trees near a crater snap, animals run from the rain. Only loaded land is touched;
 * the rest as it loads.
 */
public final class RocheStrike {
    public static final ResourceKey<DamageType> DEBRIS = ResourceKey.create(Registries.DAMAGE_TYPE, HalleyAddon.id("roche_debris"));
    /** Lands still waiting for chunks to load, after their strike. */
    private static final List<RocheLand> LINGERING = new ArrayList<>();

    private final ServerLevel level;
    private final RochePlan plan;
    private final CastTuning cast;
    private final RocheConfig.Tuning config = RocheConfig.tuning();
    private final BlockPos spared;
    private final List<Excavation> craters = new ArrayList<>();
    @Nullable
    private Excavation mainCrater;
    private final RocheRock rock;
    /** Its land's work (none when the server's config leaves the terrain alone; Codex C5). */
    @Nullable
    private final RocheLand land;
    private final java.util.UUID casterId;
    private int last = -1;

    public RocheStrike(ServerLevel level, RochePlan plan, @Nullable ServerPlayer caster, CastTuning cast) {
        this.level = level;
        this.plan = plan;
        this.cast = cast;
        this.rock = new RocheRock(plan);
        // no footing kept for the caster: RimuLib leaves the 5x5 columns round this spot whole, and where
        // the caster stood when calling it means nothing 49 s later, when it lands (Adam, 2026-12-01: a pillar of land
        // with a spruce on it left standing in the main crater, where he had cast from). No landing hurts the caster ({@link #immune}), and
        // they are warded through the rain, the main hit and ten seconds after it ({@link #ward}), so a fall into the bowl does them no harm.
        this.spared = BlockPos.containing(plan.target.add(plan.params.frostRadius() * 4.0 + 2000.0, 0.0, 0.0));
        this.land = this.config.carveTerrain() ? new RocheLand(level, plan, this.config.ringShards()) : null;
        this.casterId = caster != null ? caster.getUUID() : new java.util.UUID(0L, 0L);
    }

    public RochePlan plan() {
        return this.plan;
    }

    public void tick(int t, @Nullable ServerPlayer caster) {
        for (RochePlan.Impact c : this.plan.impacts()) {
            if (c.tick() == t) {
                this.impact(c, caster);
            }
        }
        // as it closes, not as the strike ends: a world left in the half minute between them keeps its ring
        if (t == RochePlan.RING_CLOSED) {
            RocheRingSky.make(this.level, this.plan);
        }
        this.last = t;
    }

    /** Once every server tick, whatever the speed slider (Codex C20): the bowls being cut and the land round them. */
    public void serverTick(int t) {
        this.ward(t);
        if (this.level.getServer().getTickCount() % 20 == 0) {
            this.stampede(t);
        }
        if (this.land == null) {
            return;
        }
        // the bowls and the land round them share one budget (2026-12-22: each bowl cut its twelve chunks a tick whatever the time, and
        // up to fourteen pieces land in the rain's last second). The main bowl and the oldest other one are always cut on.
        JumboLoad load = RocheLand.load(this.level);
        if (this.mainCrater != null && !this.mainCrater.done()) {
            this.mainCrater.tick();
        }
        boolean first = true;
        for (Excavation crater : this.craters) {
            if (crater != this.mainCrater && !crater.done()) {
                if (!first && !load.left()) {
                    break;
                }
                crater.tick();
                first = false;
            }
        }
        this.land.tick(t);
    }

    /** The last of the plan's ticks a ward is given at (it lasts two seconds more). */
    private static final int LAST_WARD = RochePlan.IMPACT + 192;

    /**
     * The caster's ward against what a landing brings with it (falls, blocks, fire), from just before the first piece: renewed by the
     * server's ticks, as it runs out by them, whatever the speed slider; and at once for a caster who comes back or wakes again.
     */
    private void ward(int t) {
        if (t < RochePlan.FIRST_FALL - 10 || !(this.level.getPlayerByUUID(this.casterId) instanceof ServerPlayer caster)) {
            return;
        }
        if (t <= LAST_WARD) {
            MobEffectInstance ward = caster.getEffect(MobEffects.RESISTANCE);
            if (ward == null || ward.getAmplifier() < 4 || ward.endsWithin(30)) {
                StarBridge.ward(caster);
            }
        }
        // a big main bowl takes longer to cut than the ward lasts: then only the fall into it is taken off them
        if (this.land != null && this.land.cutting() && this.plan.horizontal(this.plan.main(), caster.getX(), caster.getZ()) < this.plan.main().radius() * 1.1) {
            RocheFooting.soften(caster);
        }
    }

    /** Most animals sent running at once (each one's way is worked out there and then), and how near a player they must be. */
    private static final int MAX_RUNNING = 80;
    private static final double RUN_NEAR = 128.0;

    /** The animals run from the mark while the pieces come down (as JuMBO's from its front, {@link JumboStorm}): once a second, near players only. */
    private void stampede(int t) {
        if (t < RochePlan.FIRST_FALL - 6 || t > RochePlan.IMPACT + 60) {
            return;
        }
        Vec3 mark = this.plan.target;
        AABB box = new AABB(mark.x - 480.0, mark.y - 64.0, mark.z - 480.0, mark.x + 480.0, mark.y + 96.0, mark.z + 480.0);
        int n = 0;
        for (Animal animal : this.level.getEntitiesOfClass(Animal.class, box)) {
            if (n >= MAX_RUNNING) {
                break;
            }
            if (animal.isLeashed() || animal.isPassenger() || animal.isVehicle() || this.level.getNearestPlayer(animal, RUN_NEAR) == null
                || animal instanceof TamableAnimal pet && pet.isInSittingPose()) {
                continue;
            }
            n++;
            Vec3 away = new Vec3(animal.getX() - mark.x, 0.0, animal.getZ() - mark.z);
            away = (away.lengthSqr() < 1.0 ? new Vec3(1.0, 0.0, 0.0) : away.normalize()).scale(24.0);
            animal.getNavigation().moveTo(animal.getX() + away.x + (this.level.getRandom().nextDouble() - 0.5) * 12.0, animal.getY(),
                animal.getZ() + away.z + (this.level.getRandom().nextDouble() - 0.5) * 12.0, 2.0);
            if (this.level.getRandom().nextInt(10) == 0) {
                animal.playAmbientSound();
            }
        }
    }

    /**
     * Whether the world work that can be done now is done (unloaded land waits, after the spell, for its chunks). The bowls are asked
     * through their land's work ({@link RocheLand}): one with a chunk that isn't loaded is never wholly cut, and until 2026-12-22 it kept
     * the strike, and a Stellar Convergence waiting for it, going for five minutes more.
     */
    public boolean worldDone() {
        if (this.last < RocheGround.FROST_STILL) {
            return false;
        }
        return this.land == null || this.land.loadedDone();
    }

    /** The spell is over: what is left is done as its land loads. */
    public void end() {
        for (Excavation crater : this.craters) {
            if (!crater.done()) {
                crater.linger();
            }
        }
        if (this.land != null && !this.land.finished()) {
            LINGERING.add(this.land);
        }
    }

    /** From the server tick: cuts rims and lays frost on what loaded since its strike ended. */
    public static void tickLingering(MinecraftServer server) {
        try {
            RocheFooting.tick(server);
        } catch (RuntimeException | LinkageError failed) {
            HalleyAddon.LOG.error("Looking after the players on Roche's land failed", failed);
            RocheFooting.forget();
        }
        LINGERING.removeIf(land -> {
            try {
                land.tick(Double.MAX_VALUE);
                return land.finished();
            } catch (RuntimeException | LinkageError failed) {
                HalleyAddon.LOG.error("A past Roche strike's leftover land failed and was dropped", failed);
                return true;
            }
        });
    }

    /** A player joins: they may have left where Roche's land has risen since. */
    public static void joined(ServerPlayer player) {
        RocheFooting.joined(player);
    }

    public static void clearLingering() {
        LINGERING.clear();
        RocheFooting.forget();
        RocheLand.forget();
    }

    // ---- A piece landing. ------------------------------------------------------------------------------------------

    private void impact(RochePlan.Impact c, @Nullable ServerPlayer caster) {
        double reach = c.radius() * 2.2 + 4.0;
        for (Entity entity : this.level.getEntities((Entity) null, around(c, reach), Entity::isAlive)) {
            double d = Math.hypot(entity.getX() - c.x(), entity.getZ() - c.z());
            if (d > reach) {
                continue;
            }
            if (!(entity instanceof LivingEntity living)) {
                this.push(entity, c, 1.0 - d / reach);
                continue;
            }
            boolean safe = this.immune(living, caster);
            if (d < c.radius()) {
                if (!safe) {
                    if (c.main()) {
                        StarBridge.hit(this.level, living, caster, this.cast.damage());
                    } else {
                        living.hurtServer(this.level, this.debris(caster), this.cast.cap((float) (10.0 + 14.0 * (1.0 - d / c.radius()))));
                    }
                }
                continue;
            }
            double k = 1.0 - (d - c.radius()) / Math.max(1.0, reach - c.radius());
            this.knock(living, c, caster, k);
            if (!safe) {
                living.hurtServer(this.level, this.debris(caster), this.cast.cap((float) (2.0 + (c.main() ? 10.0 : 5.0) * k)));
            }
            if (!safe) {
                // the cold of it: frozen for a while (the game's own freezing, as in powder snow), slowed
                living.setTicksFrozen(Math.max(living.getTicksFrozen(), (int) (180 + 200 * k)));
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) (60 + 80 * k), 1));
            }
        }
        // a piece in water digs nothing (its steam and waves are the clients', RocheFx), nor one where the main bowl will be
        if (this.land == null || !this.plan.digs(c)) {
            return;
        }
        this.ejecta(c);
        int minY = this.level.getMinY();
        Excavation crater = StarBridge.excavate(this.level, c.at(), c.radius() * 1.12 + 2.0, (x, z) -> this.floor(c, x, z, minY),
            (x, y, z, was) -> this.rock.floor(c, x, z), this.spared, (c.main() ? "SA-03A Roche crater" : "SA-03A Roche crater " + (c.index() + 1)),
            HalleyConfig.chunksPerTick(), null);
        this.craters.add(crater);
        if (c.main()) {
            this.mainCrater = crater;
        }
        this.land.add(c, crater);
    }

    /** Most ejecta blocks one strike throws. */
    private static final int MAX_EJECTA = 520;
    private int ejected;

    /**
     * Ejecta (2026-12-01, his pick): ice and dark rock of the ice world, and the land's own top blocks, thrown up and out
     * from where a piece lands as falling blocks, raining back down one to three radii out, where they stay (a scatter
     * of rubble round each bowl; they only land on what they could replace, as any falling block, and never drop as
     * items).
     */
    private void ejecta(RochePlan.Impact c) {
        int n = c.main() ? 60 : (int) Mth.clamp(c.radius() * 0.45, 3.0, 16.0);
        double r = c.radius();
        double reach = Math.sqrt(Math.max(1.0, r / 15.0));
        boolean rock = this.plan.ground.sort(c) == RocheGround.ROCK;
        JumboLoad load = RocheLand.load(this.level);
        for (int i = 0; i < n && this.ejected < MAX_EJECTA; i++) {
            double a = this.plan.noise(c.index(), i, 71) * Math.PI * 2.0;
            double d = r * (0.3 + 0.6 * this.plan.noise(c.index(), i, 73));
            int x = Mth.floor(c.x() + Math.cos(a) * d);
            int z = Mth.floor(c.z() + Math.sin(a) * d);
            // (the main one's always fly)
            if (!this.level.hasChunk(x >> 4, z >> 4) || !c.main() && !load.canFling()) {
                continue;
            }
            BlockPos at = new BlockPos(x, this.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + 1, z);
            if (!this.level.getBlockState(at).isAir()) {
                continue;
            }
            // (out of dark rock mostly dark rock flies)
            float pick = this.plan.noise(c.index(), i, 75) * (rock ? 0.55F : 1.0F) + (rock ? 0.35F : 0.0F);
            BlockState state = pick < 0.45F ? Blocks.PACKED_ICE.defaultBlockState() : pick < 0.6F ? Blocks.BLUE_ICE.defaultBlockState()
                : pick < 0.75F ? Blocks.DEEPSLATE.defaultBlockState() : pick < 0.85F ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                : this.landBlock(at.below());
            net.minecraft.world.entity.item.FallingBlockEntity block = net.minecraft.world.entity.item.FallingBlockEntity.fall(this.level, at, state);
            block.dropItem = false;
            double out = (0.35 + 0.5 * this.plan.noise(c.index(), i, 77)) * reach;
            block.setDeltaMovement(Math.cos(a) * out, 0.75 + 0.8 * this.plan.noise(c.index(), i, 79), Math.sin(a) * out);
            block.syncVelocity = true;
            load.flung(block);
            this.ejected++;
        }
    }

    /** The land's own block at this spot, thrown up with the ice (a plain full block only; else dark rock). */
    private BlockState landBlock(BlockPos at) {
        BlockState state = this.level.getBlockState(at);
        return !state.isAir() && !state.hasBlockEntity() && !Protected.is(state) && state.getFluidState().isEmpty()
            && state.isCollisionShapeFullBlock(this.level, at) ? state : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
    }

    /** Loose things near a landing are thrown too: items, boats and carts (none with a player in it). */
    private void push(Entity entity, RochePlan.Impact c, double k) {
        if (!(entity instanceof ItemEntity || entity instanceof AbstractBoat || entity instanceof AbstractMinecart) || !Protected.removable(entity)
            || entity.hasPassenger(rider -> rider instanceof Player) || this.config.mobKnockback() <= 0.0) {
            return;
        }
        Vec3 away = new Vec3(entity.getX() - c.x(), 0.0, entity.getZ() - c.z());
        away = away.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
        double size = this.config.mobKnockback() * (c.main() ? 1.0 : 0.6);
        entity.setDeltaMovement(entity.getDeltaMovement().add(away.scale((0.3 + 0.9 * k) * size)).add(0.0, (0.2 + 0.4 * k) * size, 0.0));
        entity.syncVelocity = true;
    }

    /** Thrown away from where it landed: mobs hard, players only nudged (never creative ones, spectators or the caster). */
    private void knock(LivingEntity entity, RochePlan.Impact c, @Nullable ServerPlayer caster, double k) {
        if (entity == caster || entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return;
        }
        double scale = entity instanceof Player ? this.config.playerKnockback() / 0.6 : this.config.mobKnockback();
        if (scale <= 0.0) {
            return;
        }
        Vec3 away = new Vec3(entity.getX() - c.x(), 0.0, entity.getZ() - c.z());
        away = away.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
        double size = c.main() ? 1.0 : 0.5;
        double push = scale * (entity instanceof Player ? Math.min(0.6, (0.2 + 0.6 * k) * size) : (0.8 + 2.5 * k) * size);
        double lift = scale * (entity instanceof Player ? 0.2 : (0.3 + 0.6 * k) * size);
        entity.setDeltaMovement(entity.getDeltaMovement().add(away.scale(push)).add(0.0, lift, 0.0));
        entity.syncVelocity = true;
    }

    /**
     * Whom no landing hurts: creative players and spectators, the caster, and what is theirs. (Until 2026-12-22 only the ward stood between
     * the caster and the pieces, and the main piece's hit at ∞ erases through any ward: one who stood inside its radius died.)
     */
    private boolean immune(LivingEntity living, @Nullable ServerPlayer caster) {
        if (living instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return true;
        }
        if (caster == null) {
            // the caster left or went through a portal: their pets and the armour stands are still spared (Codex C19)
            return living instanceof net.minecraft.world.entity.decoration.ArmorStand
                || living instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwnerReference() != null && this.casterId.equals(pet.getOwnerReference().getUUID());
        }
        return !StarBridge.affects(living, caster);
    }

    private static AABB around(RochePlan.Impact c, double reach) {
        return new AABB(c.x() - reach, c.y() - 32.0, c.z() - reach, c.x() + reach, c.y() + 96.0, c.z() + reach);
    }

    private DamageSource debris(@Nullable Entity attacker) {
        return new DamageSource(this.level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DEBRIS), attacker, attacker);
    }

    // ---- The bowls. ------------------------------------------------------------------------------------------------

    /** A bowl's new floor in this column: the ground, less the bowl's depth there. */
    private int floor(RochePlan.Impact c, int x, int z, int minY) {
        double depth = this.plan.ground.bowlDepth(c, x + 0.5, z + 0.5);
        if (depth < 0.5 || !this.level.hasChunk(x >> 4, z >> 4)) {
            return HalleyPlan.UNTOUCHED;
        }
        int ground = ProximaStrike.groundAt(this.level, x, z);
        // never through the bottom of the world (a flat world's land is only four blocks deep)
        int floor = Math.max(ground - (int) Math.round(depth), minY + 1);
        return floor >= ground ? HalleyPlan.UNTOUCHED : floor;
    }
}
