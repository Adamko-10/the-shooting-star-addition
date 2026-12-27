package dev.ss05.halley.world;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.Evac;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.HalleyPlan;
import dev.ss05.halley.ProximaCmeConfig;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.ProximaParams;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.content.HalleyContent;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> SA-04B Proxima CME on the server: what it does to the world and to the living (2026-12-17, task C3). The solar
 * flare's way of doing things ({@link ProximaStrike}) at the CME's sizes:
 * <ul>
 *   <li>{@link ProximaCmePlan#FLASH}: what stands in the open out past the scorch catches fire and is hurt a little.</li>
 *   <li>{@link ProximaCmePlan#IMPACT}: the bowl, everything in it erased (or the damage slider's hit), a rim thrown up round it, its
 *   floor glass, obsidian, threads of magma and clusters of Solar Residue.</li>
 *   <li>The wall of fire from the rim to the scorch's edge: what it reaches is hurt, set alight and thrown as it passes, the land
 *   burns close behind it and houses are wrecked ({@link ProximaCmeLand}).</li>
 * </ul>
 * Only loaded land is touched; the rest as it loads. What it leaves in the sky is {@link ProximaCmeSky}'s.
 */
public final class ProximaCmeStrike {
    /** Lands still waiting for chunks to load, after their strike. */
    private static final List<ProximaCmeLand> LINGERING = new ArrayList<>();
    /** After the impact the bowl burns on this long: what comes into it (or falls in) is erased too. */
    private static final int BOWL_BURNS = 70;

    private final ServerLevel level;
    private final ProximaCmePlan plan;
    private final CastTuning cast;
    private final ProximaCmeConfig.Tuning config = ProximaCmeConfig.tuning();
    private final UUID casterId;
    /**
     * RimuLib leaves the 5 x 5 columns round this spot whole, for a caster's footing; in a bowl like this one that is a pillar of
     * untouched land (Roche had it), so it is a spot far outside, and a caster inside is warded.
     */
    private final BlockPos spared;
    @Nullable
    private Excavation bowl;
    @Nullable
    private ProximaCmeLand land;
    /** The columns whose floor is Solar Residue. */
    private final LongOpenHashSet residue = new LongOpenHashSet();
    /** How far out the wall of fire has hit (below 0: not yet). */
    private double fire = -1.0;
    private boolean landed;
    private long impactAt = Long.MAX_VALUE;
    private final Set<UUID> struck = new HashSet<>();

    public ProximaCmeStrike(ServerLevel level, ProximaCmePlan plan, @Nullable ServerPlayer caster, CastTuning cast) {
        this.level = level;
        this.plan = plan;
        this.cast = cast;
        this.casterId = caster != null ? caster.getUUID() : new UUID(0L, 0L);
        this.spared = BlockPos.containing(plan.target.add(plan.params.scorchRadius() * 4.0 + 2000.0, 0.0, 0.0));
    }

    public ProximaCmePlan plan() {
        return this.plan;
    }

    /** One tick of the plan (several a server tick at a high speed slider). */
    public void tick(int t, @Nullable ServerPlayer caster) {
        // (a ward lasts two seconds: every ten ticks of the plan is often enough at the slowest speed too, and the first comes before the flash)
        if (caster != null && t >= this.plan.at.FLASH - 5 && t <= this.plan.at.AFTER + 5 && (t - this.plan.at.FLASH + 5) % 10 == 0) {
            StarBridge.ward(caster);
        }
        if (t == this.plan.at.PILLAR && caster != null) {
            this.evacuate(caster);
        }
        if (t == this.plan.at.FLASH) {
            this.flash(caster);
        }
        if (t == this.plan.at.IMPACT) {
            this.impact(caster);
        }
        if (this.landed && t % 2 == 0) {
            // (every other tick: looking through a kilometre of land for creatures is not free)
            if (t < this.plan.at.IMPACT + BOWL_BURNS) {
                this.erase(caster);
            }
            double wave = this.plan.waveRadius(t);
            if (wave > Math.max(0.0, this.fire)) {
                this.wave(Math.max(this.fire, this.plan.params.bowlRadius() * 0.9), wave, caster);
                this.fire = wave;
            }
        }
    }

    /** Once every server tick, whatever the speed slider: the work kept to a budget a tick. */
    public void serverTick(int t) {
        if (this.bowl != null && !this.bowl.done()) {
            this.bowl.tick();
        }
        if (this.land != null) {
            this.land.tick(this.plan.waveRadius(t));
        }
    }

    /** Whether the world work that can be done now is done (unloaded land waits, after the spell, for its chunks). */
    public boolean worldDone() {
        return this.landed && this.fire >= this.plan.params.scorchRadius() - 0.5 && (this.land == null || this.land.loadedDone());
    }

    /** The spell is over: what is left is done as its land loads. */
    public void end() {
        if (this.bowl != null && !this.bowl.done()) {
            this.bowl.linger();
        }
        if (this.land != null && !this.land.finished()) {
            LINGERING.add(this.land);
        }
    }

    /** From the server tick: burns what loaded since its strike ended. */
    public static void tickLingering(MinecraftServer server) {
        LINGERING.removeIf(land -> {
            try {
                land.tick(Double.MAX_VALUE);
                return land.finished();
            } catch (RuntimeException | LinkageError failed) {
                HalleyAddon.LOG.error("A past CME's leftover land failed and was dropped", failed);
                return true;
            }
        });
    }

    public static void clearLingering() {
        LINGERING.clear();
    }

    // ---- Before it lands. --------------------------------------------------------------------------------------------------

    /** A creative caster standing where the bowl will be is taken out of it, as Luna's is (her switch, E on her card, says where to). */
    private void evacuate(ServerPlayer caster) {
        double zone = this.plan.params.bowlRadius() * 1.1;
        if (!HalleyConfig.tuning().evacuateCreative() || !caster.isCreative() && !caster.isSpectator()
            || this.plan.horizontal(caster.getX(), caster.getZ()) >= zone) {
            return;
        }
        Vec3 from = caster.position();
        if (StarBridge.liftClear(caster, this.plan.target, zone, zone + 36.0, this.plan.at.FILM_END - this.plan.at.PILLAR, Evac.lifts(caster))) {
            for (Vec3 at : new Vec3[] {from, caster.position()}) {
                this.level.playSound(null, at.x, at.y, at.z, HalleyContent.EVAC.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
            }
        }
    }

    private void flash(@Nullable ServerPlayer caster) {
        double reach = this.plan.params.scorchRadius() * 1.25;
        for (LivingEntity living : this.level.getEntitiesOfClass(LivingEntity.class, this.around(reach))) {
            double d = this.plan.horizontal(living.getX(), living.getZ());
            if (d > reach || this.immune(living, caster) || this.sheltered(living)) {
                continue;
            }
            double k = 1.0 - d / reach;
            living.setSecondsOnFire((int) Math.ceil(4.0 + 6.0 * k));
            living.hurt(this.burn(living == caster ? null : caster), this.cast.cap((float) (3.0 + 7.0 * k)));
        }
    }

    // ---- Ground zero. ------------------------------------------------------------------------------------------------------

    private void impact(@Nullable ServerPlayer caster) {
        this.landed = true;
        this.impactAt = this.level.getGameTime();
        this.erase(caster);
        double bowl = this.plan.params.bowlRadius();
        int radiation = this.plan.params.radiationTicks();
        if (radiation != 0) {
            // a zone reaches 16 under its middle and 24 over it: the first covers the land round the bowl and 28 down, a deep bowl (a strong
            // cast's is 76) takes more of them, one under the other
            long until = radiation == ProximaParams.PERMANENT ? Long.MAX_VALUE : this.impactAt + radiation;
            for (int down = 12; down - 24 <= this.plan.params.depth() + 1; down += 40) {
                ProximaStrike.addZone(this.level, this.plan.target.add(0.0, -down, 0.0), bowl + 40.0, until);
            }
        }
        if (this.plan.params.stays()) {
            ProximaCmeSky.make(this.level, this.plan);
            BaldSky.make(this.level, this.plan.target.x, this.plan.target.z, this.plan.cloudsWide());
        }
        if (!this.config.carveTerrain() || !dev.ss05.halley.Griefing.allowed(this.level)) {
            return;
        }
        this.clusters();
        this.bowl = StarBridge.excavate(this.level, this.plan.target, bowl * 1.08 + 3.0, this::bowlFloor,
            (x, y, z, was) -> this.bowlSurface(x, y, z), this.spared, "SA-04B Proxima CME bowl", HalleyConfig.chunksPerTick(), null);
        this.land = new ProximaCmeLand(this.level, this.plan, this.config.wreckBuildings());
    }

    /** Everything in the bowl erased (the damage slider below infinity: its hit instead), loose things burnt up. */
    private void erase(@Nullable ServerPlayer caster) {
        double bowl = this.plan.params.bowlRadius();
        for (Entity entity : this.level.getEntities((Entity) null, this.around(bowl), Entity::isAlive)) {
            if (this.plan.horizontal(entity.getX(), entity.getZ()) >= bowl) {
                continue;
            }
            if (entity instanceof LivingEntity living) {
                if (this.struck.add(entity.getUUID()) && !this.immune(living, caster)) {
                    StarBridge.hit(this.level, living, living == caster ? null : caster, this.cast.damage());
                }
            } else if (entity.getPassengers().isEmpty() && (caster == null || entity != caster.getVehicle()) && Protected.removable(entity)
                && !this.droppedSinceImpact(entity)) {
                entity.discard();
            }
        }
    }

    /** What a player killed in the bowl dropped must not burn up before anyone could pick it up (as with the flare). */
    private boolean droppedSinceImpact(Entity entity) {
        return (entity instanceof ItemEntity || entity instanceof ExperienceOrb)
            && entity.tickCount <= this.level.getGameTime() - this.impactAt + 1;
    }

    /** The wall of fire running from {@code from} to {@code to} blocks out: what it reaches is burnt and thrown, once. */
    private void wave(double from, double to, @Nullable ServerPlayer caster) {
        double bowl = this.plan.params.bowlRadius();
        double charred = this.plan.params.charRadius();
        double reach = this.plan.params.scorchRadius();
        for (Entity entity : this.level.getEntities((Entity) null, this.around(to), Entity::isAlive)) {
            double d = this.plan.horizontal(entity.getX(), entity.getZ());
            if (d > to || d <= from || !this.struck.add(entity.getUUID())) {
                continue;
            }
            boolean sheltered = entity instanceof LivingEntity living && this.sheltered(living);
            boolean heavy = d < charred;
            double k = net.minecraft.util.Mth.clamp(heavy ? 1.0 - 0.6 * (d - bowl) / Math.max(1.0, charred - bowl) : 0.4 * (1.0 - (d - charred) / Math.max(1.0, reach - charred)),
                0.0, 1.0);
            if (!sheltered) {
                this.knock(entity, caster, k);
            }
            if (entity instanceof LivingEntity living && !sheltered && !this.immune(living, caster)) {
                living.hurt(this.burn(living == caster ? null : caster), this.cast.cap((float) (heavy ? 16.0 + 44.0 * k : 4.0 + 30.0 * k)));
                if (heavy) {
                    living.setSecondsOnFire((int) Math.ceil(5.0 + 7.0 * k));
                } else {
                    living.setSecondsOnFire(2);
                    living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
                }
            }
        }
    }

    /** Thrown away from the mark: mobs hard, players only pushed (never creative ones, spectators or the caster). */
    private void knock(Entity entity, @Nullable ServerPlayer caster, double k) {
        if (entity == caster || entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return;
        }
        boolean player = entity instanceof Player;
        double scale = player ? this.config.playerKnockback() / 0.8 : this.config.mobKnockback();
        if (scale <= 0.0) {
            return;
        }
        Vec3 away = new Vec3(entity.getX() - this.plan.target.x, 0.0, entity.getZ() - this.plan.target.z);
        away = away.lengthSqr() < 1.0E-6 ? this.plan.forward : away.normalize();
        double push = scale * (player ? Math.min(0.8, 0.25 + 0.7 * k) : 1.2 + 3.4 * k);
        double lift = scale * (player ? 0.3 : 0.45 + 0.9 * k);
        entity.setDeltaMovement(entity.getDeltaMovement().add(away.scale(push)).add(0.0, lift, 0.0));
        entity.hurtMarked = true;
    }

    private boolean immune(LivingEntity living, @Nullable ServerPlayer caster) {
        if (living instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return true;
        }
        if (caster == null) {
            // the caster left or changed world: their pets and the armour stands are still spared
            return living instanceof ArmorStand || living instanceof OwnableEntity pet && this.casterId.equals(pet.getOwnerUUID());
        }
        return living != caster && !StarBridge.affects(living, caster);
    }

    /** {@code shelter_blocks} solid blocks overhead (a glass roof is no bunker). */
    private boolean sheltered(LivingEntity living) {
        BlockPos head = BlockPos.containing(living.getEyePosition());
        if (this.level.getChunkSource().getChunkNow(head.getX() >> 4, head.getZ() >> 4) == null) {
            return false;
        }
        int top = this.level.getHeight(Heightmap.Types.WORLD_SURFACE, head.getX(), head.getZ());
        int solid = 0;
        BlockPos.MutableBlockPos at = head.mutable();
        for (int y = head.getY() + 1; y < top && solid < this.config.shelterBlocks(); y++) {
            at.setY(y);
            if (this.level.getBlockState(at).isSolidRender(this.level, at)) {
                solid++;
            }
        }
        return solid >= this.config.shelterBlocks();
    }

    private AABB around(double reach) {
        Vec3 t = this.plan.target;
        return new AABB(t.x - reach, t.y - 64.0, t.z - reach, t.x + reach, t.y + 180.0, t.z + reach);
    }

    private DamageSource burn(@Nullable Entity attacker) {
        return new DamageSource(this.level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ProximaStrike.FLARE), attacker, attacker);
    }

    // ---- The bowl. ---------------------------------------------------------------------------------------------------------

    /** Where the Solar Residue lies: clusters of a handful of blocks, scattered over the bowl's inner three quarters. */
    private void clusters() {
        double bowl = this.plan.params.bowlRadius();
        for (int i = 0; i < this.config.residueClusters(); i++) {
            double a = this.plan.noise(i, 81, 1) * Math.PI * 2.0;
            double d = bowl * 0.75 * Math.sqrt(this.plan.noise(i, 82, 2));
            int x = (int) Math.floor(this.plan.target.x + Math.cos(a) * d);
            int z = (int) Math.floor(this.plan.target.z + Math.sin(a) * d);
            this.residue.add(BlockPos.asLong(x, 0, z));
            for (int n = 0; n < 8; n++) {
                if (this.plan.noise(i * 16 + n, 83, 3) < 0.5F) {
                    int turn = n < 4 ? n : n + 1;
                    this.residue.add(BlockPos.asLong(x + turn % 3 - 1, 0, z + turn / 3 - 1));
                }
            }
        }
    }

    /** The bowl's new floor in this column: the ground, less the bowl's depth there. */
    private int bowlFloor(int x, int z) {
        double depth = this.plan.bowlDepth(this.plan.horizontal(x + 0.5, z + 0.5) / this.plan.edge(x + 0.5, z + 0.5));
        if (depth < 0.5 || !this.level.hasChunk(x >> 4, z >> 4)) {
            return HalleyPlan.UNTOUCHED;
        }
        int minY = this.level.getMinBuildHeight();
        int ground = ProximaStrike.groundAt(this.level, x, z);
        // (never through the world's bottom, as in a flat world)
        return ground <= minY + 1 ? HalleyPlan.UNTOUCHED : Math.max(minY + 1, ground - (int) Math.round(depth));
    }

    /** Its glassy floor: tinted glass and obsidian, threads of magma running through it, blackstone toward the wall. */
    private BlockState bowlSurface(int x, int y, int z) {
        double k = this.plan.horizontal(x + 0.5, z + 0.5) / this.plan.params.bowlRadius();
        if (this.residue.contains(BlockPos.asLong(x, 0, z))) {
            return HalleyContent.SOLAR_RESIDUE.get().defaultBlockState();
        }
        // a thread runs where a smooth field crosses its middle: long winding lines, a block or two wide, two nets of them
        double thread = Math.min(Math.abs(this.plan.field(x, z, 21.0, 91) - 0.5), Math.abs(this.plan.field(x, z, 34.0, 92) - 0.5) * 1.6);
        float n = this.plan.noise(x, y, z);
        if (thread < 0.016 + 0.010 * (1.0 - k) || n < 0.012F) {
            return Blocks.MAGMA_BLOCK.defaultBlockState();
        }
        double patch = this.plan.field(x, z, 9.0, 93) * 0.7 + n * 0.3;
        if (k < 0.62) {
            return patch < 0.52 ? Blocks.TINTED_GLASS.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState();
        }
        return patch < 0.5 ? Blocks.OBSIDIAN.defaultBlockState() : n < 0.3F ? Blocks.BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
    }
}
