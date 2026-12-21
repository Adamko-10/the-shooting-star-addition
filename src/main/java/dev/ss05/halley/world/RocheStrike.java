package dev.ss05.halley.world;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.HalleyPlan;
import dev.ss05.halley.RocheConfig;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.compat.StarBridge;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche on the server: the burning pieces of the ice world landing round the mark (docs/2.0.0-PLAN.md). Each
 * piece, at its tick ({@link RochePlan#impacts}): what is under it is crushed (the main piece: the damage slider's hit,
 * ∞ erases), what is near is hurt, frozen and thrown (players only nudged; creative players, spectators and the caster
 * never); then its bowl is cut in one go (packed ice, blue ice and dark rock), its rim raised and frost laid round it
 * ({@link RocheLand}). After the main piece, frost spreads from the mark in three jolts. Only loaded land is touched;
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
    /** Its land's work (none when the server's config leaves the terrain alone; Codex C5). */
    @Nullable
    private final RocheLand land;
    private final java.util.UUID casterId;
    private int last = -1;

    public RocheStrike(ServerLevel level, RochePlan plan, @Nullable ServerPlayer caster, CastTuning cast) {
        this.level = level;
        this.plan = plan;
        this.cast = cast;
        // no footing kept for the caster: RimuLib (and RocheLand) leave the 5x5 columns round this spot whole, and where
        // the caster stood when calling it means nothing 49 s later, when it lands (Adam, 2026-12-01: a pillar of land
        // with a spruce on it left standing in the main crater, where he had cast from). The caster is warded through
        // the rain, the main hit and ten seconds after it ({@link #tick}), so a fall into the bowl does them no harm.
        this.spared = BlockPos.containing(plan.target.add(plan.params.frostRadius() * 4.0 + 2000.0, 0.0, 0.0));
        this.land = this.config.carveTerrain() ? new RocheLand(level, plan, this.spared, this.config.ringShards()) : null;
        this.casterId = caster != null ? caster.getUUID() : new java.util.UUID(0L, 0L);
    }

    public RochePlan plan() {
        return this.plan;
    }

    public void tick(int t, @Nullable ServerPlayer caster) {
        if (caster != null && t >= RochePlan.FIRST_FALL - 10 && t <= RochePlan.IMPACT + 200 && t % 30 == 0) {
            StarBridge.ward(caster);
        }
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
        for (Excavation crater : this.craters) {
            if (!crater.done()) {
                crater.tick();
            }
        }
        if (this.land != null) {
            this.land.tick(t);
        }
    }

    /** Whether the world work that can be done now is done (unloaded land waits, after the spell, for its chunks). */
    public boolean worldDone() {
        if (this.last < RochePlan.FROST[2]) {
            return false;
        }
        for (Excavation crater : this.craters) {
            if (!crater.done()) {
                return false;
            }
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

    public static void clearLingering() {
        LINGERING.clear();
    }

    // ---- A piece landing. ------------------------------------------------------------------------------------------

    private void impact(RochePlan.Impact c, @Nullable ServerPlayer caster) {
        double reach = c.radius() * 2.2 + 4.0;
        for (Entity entity : this.level.getEntities((Entity) null, around(c, reach), Entity::isAlive)) {
            double d = Math.hypot(entity.getX() - c.x(), entity.getZ() - c.z());
            if (d > reach || !(entity instanceof LivingEntity living)) {
                continue;
            }
            boolean safe = this.immune(living, caster);
            if (d < c.radius()) {
                if (!safe) {
                    if (c.main()) {
                        StarBridge.hit(this.level, living, living == caster ? null : caster, this.cast.damage());
                    } else {
                        living.hurt(this.debris(living == caster ? null : caster), this.cast.cap((float) (10.0 + 14.0 * (1.0 - d / c.radius()))));
                    }
                }
                continue;
            }
            double k = 1.0 - (d - c.radius()) / Math.max(1.0, reach - c.radius());
            this.knock(living, c, caster, k);
            if (!safe) {
                living.hurt(this.debris(living == caster ? null : caster), this.cast.cap((float) (2.0 + (c.main() ? 10.0 : 5.0) * k)));
                // the cold of it: frozen for a while (the game's own freezing, as in powder snow), slowed
                living.setTicksFrozen(Math.max(living.getTicksFrozen(), (int) (180 + 200 * k)));
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) (60 + 80 * k), 1));
            }
        }
        // a piece in water digs nothing: its steam and waves are the clients' (RocheFx)
        if (this.land == null || c.water()) {
            return;
        }
        this.ejecta(c);
        int minY = this.level.getMinBuildHeight();
        Excavation crater = StarBridge.excavate(this.level, c.at(), c.radius() * 1.12 + 2.0, (x, z) -> this.floor(c, x, z, minY),
            (x, y, z, was) -> this.bowlSurface(c, x, y, z), this.spared, (c.main() ? "SA-03A Roche crater" : "SA-03A Roche crater " + (c.index() + 1)),
            HalleyConfig.chunksPerTick(), null);
        this.craters.add(crater);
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
        for (int i = 0; i < n && this.ejected < MAX_EJECTA; i++) {
            double a = this.plan.noise(c.index(), i, 71) * Math.PI * 2.0;
            double d = r * (0.3 + 0.6 * this.plan.noise(c.index(), i, 73));
            int x = Mth.floor(c.x() + Math.cos(a) * d);
            int z = Mth.floor(c.z() + Math.sin(a) * d);
            if (!this.level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            BlockPos at = new BlockPos(x, this.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + 1, z);
            if (!this.level.getBlockState(at).isAir()) {
                continue;
            }
            float pick = this.plan.noise(c.index(), i, 75);
            BlockState state = pick < 0.45F ? Blocks.PACKED_ICE.defaultBlockState() : pick < 0.6F ? Blocks.BLUE_ICE.defaultBlockState()
                : pick < 0.75F ? Blocks.DEEPSLATE.defaultBlockState() : pick < 0.85F ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                : this.landBlock(at.below());
            net.minecraft.world.entity.item.FallingBlockEntity block = net.minecraft.world.entity.item.FallingBlockEntity.fall(this.level, at, state);
            block.dropItem = false;
            double out = (0.35 + 0.5 * this.plan.noise(c.index(), i, 77)) * reach;
            block.setDeltaMovement(Math.cos(a) * out, 0.75 + 0.8 * this.plan.noise(c.index(), i, 79), Math.sin(a) * out);
            block.hurtMarked = true;
            this.ejected++;
        }
    }

    /** The land's own block at this spot, thrown up with the ice (a plain full block only; else dark rock). */
    private BlockState landBlock(BlockPos at) {
        BlockState state = this.level.getBlockState(at);
        return !state.isAir() && !state.hasBlockEntity() && !Protected.is(state) && state.getFluidState().isEmpty()
            && state.isCollisionShapeFullBlock(this.level, at) ? state : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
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
        entity.hurtMarked = true;
    }

    private boolean immune(LivingEntity living, @Nullable ServerPlayer caster) {
        if (living instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return true;
        }
        if (caster == null) {
            // the caster left or went through a portal: their pets and the armour stands are still spared (Codex C19)
            return living instanceof net.minecraft.world.entity.decoration.ArmorStand
                || living instanceof net.minecraft.world.entity.OwnableEntity pet && this.casterId.equals(pet.getOwnerUUID());
        }
        return living != caster && !StarBridge.affects(living, caster);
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

    /** A bowl's floor: packed ice, blue ice toward the middle, about a quarter dark rock (deepslate, basalt). */
    private BlockState bowlSurface(RochePlan.Impact c, int x, int y, int z) {
        float n = this.plan.noise(x, y, z);
        double k = this.plan.horizontal(c, x + 0.5, z + 0.5) / c.radius();
        if (n < 0.13F) {
            return Blocks.DEEPSLATE.defaultBlockState();
        }
        if (n < 0.25F) {
            return n < 0.19F ? Blocks.BASALT.defaultBlockState() : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        }
        if (k < 0.45 && n < 0.62F) {
            return Blocks.BLUE_ICE.defaultBlockState();
        }
        return n < 0.93F ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState();
    }
}
