package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1201.bulwark.Bulwark;
import cyou.rimuru.rimulib.mc1201.erase.ErasePolicy;
import cyou.rimuru.rimulib.mc1201.erase.Erasure;
import cyou.rimuru.rimulib.mc1201.api.NetApi;
import cyou.rimuru.rimulib.mc1201.api.RimulibApi;
import cyou.rimuru.rimulib.mc1201.api.SkillApi;
import cyou.rimuru.rimulib.mc1201.skill.Skill;
import cyou.rimuru.rimulib.mc1201.skill.SkillSet;
import cyou.rimuru.rimulib.mc1201.skill.Tuning;
import cyou.rimuru.rimulib.mc1201.terrain.Carving;
import cyou.rimuru.rimulib.mc1201.terrain.SectionSink;
import cyou.rimuru.shootingstardemo.mc1201.magic.Casting;
import cyou.rimuru.shootingstardemo.mc1201.spell.SpellEngine;
import dev.ss05.halley.CastTuning;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.HalleyParams;
import dev.ss05.halley.MoonParams;
import dev.ss05.halley.ProximaParams;
import dev.ss05.halley.compat.StarLink;
import dev.ss05.halley.compat.TssVersion;
import dev.ss05.halley.compat.mixin.ChunkAccessMixin;
import dev.ss05.halley.compat.tss.client.StarClientBridge;
import dev.ss05.halley.world.Excavation;
import dev.ss05.halley.world.HalleyCasting;
import dev.ss05.halley.world.MoonCasting;
import dev.ss05.halley.world.ProximaCasting;
import dev.ss05.halley.world.Protected;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import com.mojang.brigadier.CommandDispatcher;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The one place the addon reaches into The Shooting Star (server and common side; the client side is
 * {@link StarClientBridge}). The rest of the addon calls it through {@link dev.ss05.halley.compat.StarBridge}.
 *
 * <p>Everything in {@code compat/tss/} is built once per supported version of The Shooting Star: the release jar
 * holds one copy of this package for each (as {@code compat/v1_4_1/} and so on, mapped to that version's names), and
 * StarBridge picks the copy for the version that is running. See gradle/tss.gradle.
 *
 * <h2>When The Shooting Star updates</h2>
 * Put the new jar in libs/ next to the old ones and rebuild. If it no longer compiles, or the game logs "couldn't
 * attach", the fix is in this package:
 * <ul>
 *   <li>Renamed packages or classes - fix the imports at the top of the files in {@code compat/tss/}.</li>
 *   <li>The remote's skill list ({@code SkillSet}) changed shape - adjust {@link #install()}; it finds the fields it
 *       needs by their types.</li>
 *   <li>A helper moved (spells, carving, erasure, the evac lift) - fix the one-line wrapper for it at the bottom.</li>
 * </ul>
 * Nothing outside {@code compat/tss/} imports The Shooting Star, so nothing else should need to change.
 */
public final class TssLink implements StarLink {
    /** Halley as The Shooting Star sees it. */
    public static final HalleySkill SKILL = new HalleySkill();
    /** Luna as The Shooting Star sees it. */
    public static final MoonSkill MOON = new MoonSkill();
    /** Roche (2.0.0) as The Shooting Star sees it. */
    public static final RocheSkill ROCHE = new RocheSkill();
    /** JuMBO (2.0.0) and its two rows, shown right after it. */
    public static final JumboSkill JUMBO = new JumboSkill();
    /** 2.0.0 (Adam: "Group them"): SA-03 is one row, Roche or JuMBO as its card is set (G). */
    public static final FamilySkill SA03 = new FamilySkill("sa03", "SA-3", ROCHE, JUMBO,
        () -> dev.ss05.halley.Families.clientSa03Jumbo.getAsBoolean(), dev.ss05.halley.Families::sa03Jumbo);
    /** Proxima's solar flare as The Shooting Star sees it. */
    public static final ProximaSkill PROXIMA = new ProximaSkill();
    /** 2026-12-17 (Fable, C3): the Proxima CME. */
    public static final ProximaCmeSkill PROXIMA_CME = new ProximaCmeSkill();
    /**
     * 2026-12-17 (Fable, C3): SA-04 is one row, the flare or the CME as its card is set (G), as SA-03 is. The row keeps the flare's id on purpose: the
     * remote keeps a skill's key, sliders and icon by its row's id, so nobody's key or sliders are lost.
     */
    public static final FamilySkill SA04 = new FamilySkill(dev.ss05.halley.world.ProximaInfo.ID, "SA-4", PROXIMA, PROXIMA_CME,
        () -> dev.ss05.halley.Families.clientSa04Cme.getAsBoolean(), dev.ss05.halley.Families::sa04Cme);
    /** Stellar Convergence (every ticked weapon at once) as The Shooting Star sees it. */
    public static final ConvergenceSkill CONVERGENCE = new ConvergenceSkill();

    private static boolean installed;

    /**
     * Adds Halley, Luna and Stellar Convergence to the Stellar Remote, after its own skills, each with its own index, key
     * binding, menu row and cooldown, through RimuLib's public API (since RimuLib 1.2.2: {@code SkillApi.extend}, once
     * The Shooting Star has registered the remote; before that we wrote into RimuLib's private tables). Safe to call
     * more than once.
     */
    @Override
    public void install() {
        if (installed) {
            return;
        }
        installed = true;
        RimulibApi.connect(HalleyAddon.MOD_ID, HalleyAddon.class, "1.2.2");
        // the protected blocks are "cores" every carving that keeps cores leaves where they are: ours, and The Shooting
        // Star's that do (one of its skills, in 1.5.1)
        Carving.keepCores(Protected::is);
        // the packets: declared now, before RimuLib registers its packets with the loader. The strikes' effects, and for
        // Stellar Convergence each player's picks (their game to the server) and a convergence on its way (back)
        NetApi.toClient(StrikeFx.PACKET);
        NetApi.toServer(Convergence.Picks.PACKET);
        NetApi.toClient(ConvergenceFx.PACKET);
        NetApi.toClient(JumboStateFx.PACKET);
        NetApi.toClient(JumboLumpFx.PACKET);
        NetApi.toClient(JumboFissureFx.PACKET);
        NetApi.toClient(BaldSkyFx.PACKET);
        NetApi.toClient(ProximaCmeSkyFx.PACKET);
        NetApi.toClient(RocheRingFx.PACKET);
        NetApi.toServer(JumboChoiceFx.PACKET);
        NetApi.receive(JumboChoiceFx.PACKET, (choice, context) -> context.server().execute(() -> {
            if (context.player() != null) {
                if (choice.unpause()) {
                    dev.ss05.halley.world.JumboCasting.unpause(context.player());
                } else {
                    dev.ss05.halley.world.JumboCasting.pass(context.player());
                }
            }
        }));
        NetApi.receive(Convergence.Picks.PACKET, (picks, context) -> context.server().execute(() -> {
            if (context.player() != null) {
                Convergence.received(context.player(), picks);
            }
        }));
        SkillApi.whenRegistered(TssVersion.MOD_ID, set -> {
            // the remote is The Shooting Star's set that holds its own skills (an enum of them)
            if (set.hidden || set.skills.stream().noneMatch(skill -> skill instanceof Enum<?>) || SkillApi.setOf(SKILL) != null) {
                return;
            }
            // The remote hands every cast a Tuning: the sliders under the skill in its menu (power, damage, speed),
            // clamped to the skill's range. Halley and Luna get theirs as the addon's own CastTuning; Stellar
            // Convergence scales every weapon it fires (each with its own sliders) by its own.
            SkillApi.extend(set, new Skill[]{SKILL, MOON, SA03, SA04, CONVERGENCE}, TssLink::castOurs);
            // 1.9.0: TON 618 Addition's skills, locked, while it isn't installed (they say what to install)
            List<LockedSkill> locked = LockedSkill.toList();
            if (!locked.isEmpty()) {
                SkillApi.extend(set, locked.toArray(new LockedSkill[0]), (player, skill, tuning) -> {
                    dev.ss05.halley.compat.StarBridge.deny(player, skill.refusal());
                    return false;
                });
            }
            showInMenu(set);
            for (Skill ours : List.<Skill>of(SKILL, MOON, SA03, SA04, CONVERGENCE)) {
                HalleyAddon.LOG.info("{} joined the Stellar Remote as skill #{} (key slot {}).", ours.title(), set.skills.indexOf(ours) + 1,
                    SkillApi.index(ours));
            }
        });
    }

    /**
     * The remote's menu lists {@code SkillSet.skills}, a live view of the set's rows that {@code SkillApi.extend} adds
     * to. An add-on that joins by swapping that field for a frozen copy (SS-21 Quasar 1.8.0) hides every skill added
     * after it: castable, but missing from the menu (ours, SX-01 Solar Flare's). This puts back every skill either list
     * holds (the shown order first) as a live view again, so add-ons that join later show too. RimuLib internals: if
     * they change, only a warning.
     */
    private static void showInMenu(SkillSet set) {
        try {
            Field rowsField = SkillSet.class.getDeclaredField("rows");
            Field skillsField = SkillSet.class.getDeclaredField("skills");
            rowsField.setAccessible(true);
            skillsField.setAccessible(true);
            synchronized (SkillSet.class) {
                @SuppressWarnings("unchecked")
                List<Skill> rows = (List<Skill>) rowsField.get(set);
                List<Skill> all = new ArrayList<>(set.skills);
                int shown = all.size();
                for (Skill skill : rows) {
                    if (!all.contains(skill)) {
                        all.add(skill);
                    }
                }
                rows.clear();
                rows.addAll(all);
                skillsField.set(set, Collections.unmodifiableList(rows));
                if (all.size() > shown) {
                    HalleyAddon.LOG.info("Another add-on had frozen the Stellar Remote's menu list; {} hidden skill(s) shown again.",
                        all.size() - shown);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            HalleyAddon.LOG.warn("Couldn't check the Stellar Remote's menu list; with some other add-ons our skills may not show in it: {}",
                e.toString());
        }
    }

    /** Casts one of ours: a family (SA-03, SA-04) as the caster's pick, a variant (Roche, JuMBO...) as itself. */
    static boolean castOurs(ServerPlayer player, Skill skill, Tuning tuning) {
        if (skill instanceof FamilySkill family) {
            skill = family.forPlayer(player);
        }
        return skill == SKILL ? HalleyCasting.cast(player, tune(tuning)) : skill == MOON ? MoonCasting.cast(player, tune(tuning))
            : skill == ROCHE ? dev.ss05.halley.world.RocheCasting.cast(player, tune(tuning))
            : skill == JUMBO ? dev.ss05.halley.world.JumboCasting.cast(player, tune(tuning))
            : skill == PROXIMA ? ProximaCasting.cast(player, tune(tuning))
            : skill == PROXIMA_CME ? dev.ss05.halley.world.ProximaCmeCasting.cast(player, tune(tuning)) : Convergence.cast(player, tuning);
    }

    /** Casts any remote skill: a family's variant (not on the list itself) through ours, the rest through the remote. */
    static boolean castAny(SkillSet set, ServerPlayer player, Skill skill, Tuning tuning) {
        return tuned(skill) != skill ? castOurs(player, skill, tuning) : set.cast(player, skill, tuning);
    }

    /** The skill whose sliders a variant uses (its family row's; RimuLib keeps sliders per row). */
    public static Skill tuned(Skill skill) {
        return skill == ROCHE || skill == JUMBO ? SA03 : skill == PROXIMA || skill == PROXIMA_CME ? SA04 : skill;
    }

    /** The remote's skills, each family opened into its variants (what Stellar Convergence and /ssa strike list). */
    static java.util.stream.Stream<Skill> opened(Skill skill) {
        return skill instanceof FamilySkill family ? java.util.stream.Stream.of(family.a(), family.b()) : java.util.stream.Stream.of(skill);
    }

    /** The remote's sliders for one cast, as the addon's own type (the defaults if there are none). */
    static CastTuning tune(Tuning tuning) {
        return tuning == null ? CastTuning.DEFAULT : new CastTuning(tuning.power(), tuning.damage(), tuning.speed());
    }

    /** And back: what The Shooting Star's spell engine takes, so it runs the spell (and its film) at that speed. */
    static Tuning tuning(CastTuning tune) {
        return new Tuning(tune.power(), tune.damage(), tune.speed());
    }

    @Override
    public void tick(MinecraftServer server) {
        Spell.tickAll();
        Convergence.tick(server);
    }

    @Override
    public void clear() {
        Spell.clear();
        Convergence.clear();
    }

    /**
     * Clears one player's cooldowns on the remote (the no-cooldown option): The Shooting Star keeps, per player, the
     * game time each skill is ready again, in a static map of Casting's from UUID to long[]; without an entry there,
     * every skill is ready. Its names (and, since 1.5.0, its generic types) are obfuscated, so the map is the static
     * one whose entry for this player is a long[].
     */
    public static void clearCooldowns(ServerPlayer player) {
        try {
            for (Field field : Casting.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && Map.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    Map<?, ?> map = (Map<?, ?>) field.get(null);
                    if (map != null && map.get(player.getUUID()) instanceof long[]) {
                        map.remove(player.getUUID());
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException failed) {
            if (!warnedCooldowns) {
                warnedCooldowns = true;
                HalleyAddon.LOG.warn("No cooldown: couldn't reach The Shooting Star's cooldowns ({}), so they stay on", failed.toString());
            }
        }
    }

    private static boolean warnedCooldowns;

    @Override
    public void installClient() {
        StarClientBridge.install();
    }

    @Override
    public int skillIndex() {
        return SkillApi.index(SKILL);
    }

    @Override
    public int moonIndex() {
        return SkillApi.index(MOON);
    }

    @Override
    public Object skill(boolean moon) {
        return moon ? MOON : SKILL;
    }

    // ---- Thin wrappers over The Shooting Star's helpers. One line each, so an update only touches these. ----------

    @Override
    public void startHalley(ServerPlayer caster, Vec3 target, long seed, HalleyParams params, CastTuning tuning) {
        Spell.start(new HalleySpell(caster, target, seed, params, tuning));
    }

    @Override
    public void startMoon(ServerPlayer caster, Vec3 target, long seed, MoonParams params, CastTuning tuning) {
        Spell.start(new MoonSpell(caster, target, seed, params, tuning));
    }

    @Override
    public void startRoche(ServerPlayer caster, Vec3 target, long seed, dev.ss05.halley.RocheParams params, CastTuning tuning) {
        Spell.start(new RocheSpell(caster, target, seed, params, tuning));
    }

    @Override
    public void startJumbo(ServerPlayer caster, long seed, CastTuning tuning) {
        Spell.start(new JumboSpell(caster, seed, tuning));
    }

    @Override
    public void jumboFissure(net.minecraft.server.level.ServerLevel level, dev.ss05.halley.JumboWeather.Fissure f) {
        JumboFissureFx fx = new JumboFissureFx((float) f.x0(), (float) f.z0(), (float) f.x1(), (float) f.z1(), (float) f.width(),
            (float) f.depth(), f.lava(), f.opens(), f.index());
        for (ServerPlayer player : level.players()) {
            if (NetApi.canSend(player, JumboFissureFx.PACKET)) {
                NetApi.send(player, fx);
            }
        }
    }

    @Override
    public void jumboLump(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float radius, float vx, float vy, float vz,
                          net.minecraft.world.level.block.state.BlockState block, int seed) {
        JumboLumpFx lump = new JumboLumpFx((float) x, (float) y, (float) z, radius, vx, vy, vz,
            net.minecraft.world.level.block.Block.getId(block), seed);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, player.getY(), z) < 480.0 * 480.0 && NetApi.canSend(player, JumboLumpFx.PACKET)) {
                NetApi.send(player, lump);
            }
        }
    }

    @Override
    public void jumboState(ServerPlayer player, int phase, String world, int sinceLock, int sincePass, int timeOut, boolean pushed,
                           int pusher, Vec3 at, float yaw, boolean film) {
        if (NetApi.canSend(player, JumboStateFx.PACKET)) {
            NetApi.send(player, new JumboStateFx(phase, world, sinceLock, sincePass, timeOut, pushed, pusher, at.x, at.y, at.z, yaw, film));
        }
    }

    @Override
    public void baldSky(ServerPlayer player, String world, double x, double z, double wide, int age) {
        if (NetApi.canSend(player, BaldSkyFx.PACKET)) {
            NetApi.send(player, new BaldSkyFx(world, x, z, wide, age));
        }
    }

    @Override
    public void proximaCmeSky(ServerPlayer player, String world, Vec3 target, long seed, int[] params, int since) {
        if (NetApi.canSend(player, ProximaCmeSkyFx.PACKET)) {
            NetApi.send(player, new ProximaCmeSkyFx(world, target, seed, params, since));
        }
    }

    @Override
    public void rocheRing(ServerPlayer player, String world, Vec3 target, long seed, int ticks, long formed) {
        if (NetApi.canSend(player, RocheRingFx.PACKET)) {
            NetApi.send(player, new RocheRingFx(world, target, seed, ticks, formed));
        }
    }

    @Override
    public void changedWorld(ServerPlayer player) {
        Spell.forget(player);
    }

    @Override
    public void startProximaCme(ServerPlayer caster, Vec3 target, long seed, dev.ss05.halley.ProximaCmeParams params, CastTuning tuning) {
        Spell.start(new ProximaCmeSpell(caster, target, seed, params, tuning));
    }

    @Override
    public boolean proximaCmeRunning(ServerPlayer player) {
        // 2026-12-17 (Fable, C3 review): until the film of the strike's own clock ends, not always the long one's
        return Spell.onItsWay(PROXIMA_CME, player.getUUID(), ProximaCmeSpell.filmEnd(player.getUUID()));
    }

    @Override
    public boolean rocheRunning(ServerPlayer player) {
        // only while it is on its way: finishing its land after the strike (unloaded chunks) never holds the next cast (Codex C3)
        return Spell.onItsWay(ROCHE, player.getUUID(), dev.ss05.halley.RochePlan.DURATION);
    }

    @Override
    public void startProxima(ServerPlayer caster, Vec3 target, long seed, ProximaParams params, CastTuning tuning) {
        Spell.start(new ProximaSpell(caster, target, seed, params, tuning));
    }

    @Override
    public void startFlare(ServerPlayer near, Vec3 target, long seed, ProximaParams params, CastTuning tuning) {
        Spell.start(new ProximaSpell(near, target, seed, params, tuning, true));
    }

    @Override
    public boolean proximaRunning(ServerPlayer player) {
        return Spell.running(PROXIMA, player.getUUID());
    }

    @Override
    public boolean alreadyFlying(boolean moon, ServerPlayer player) {
        return Spell.running(moon ? MOON : SKILL, player.getUUID());
    }

    @Override
    public dev.ss05.halley.compat.StrikeInfo activeStrike(boolean moon, java.util.UUID caster) {
        Spell spell = Spell.find(moon ? MOON : SKILL, caster);
        return spell == null ? null : new dev.ss05.halley.compat.StrikeInfo(spell.origin, spell.target, spell.seed);
    }

    @Override
    public Vec3 aimGround(ServerPlayer player, double reach, double fallback) {
        // SpellEngine.aimGround (unmapped in 1.5.1, mapped again since 1.5.2)
        return SpellEngine.aimGround(player, reach, fallback);
    }

    @Override
    public void deny(ServerPlayer player, String message) {
        Casting.deny(player, message);
    }

    @Override
    public void ward(ServerPlayer caster) {
        // as The Shooting Star's own spells ward their caster (1.4.x SpellUtil.ward)
        caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 4, true, false, true));
        caster.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, true, false, true));
    }

    @Override
    public boolean affects(Entity entity, ServerPlayer caster) {
        // as The Shooting Star's own spells choose (1.4.x SpellUtil.affects)
        if (!(entity instanceof LivingEntity living) || !living.isAlive() || entity instanceof ArmorStand || entity.isSpectator()) {
            return false;
        }
        if (caster == null) {
            return true;
        }
        if (entity == caster || entity.isPassengerOfSameVehicle(caster)) {
            return false;
        }
        return !(entity instanceof OwnableEntity pet && caster.getUUID().equals(pet.getOwnerUUID()));
    }

    @Override
    public void erase(ServerLevel level, LivingEntity victim, ServerPlayer attacker) {
        Erasure.strike(policy(), level, victim, attacker);
    }

    @Override
    public void hit(ServerLevel level, LivingEntity victim, ServerPlayer attacker, float damage) {
        Erasure.hit(policy(), level, victim, attacker, damage);
    }

    /** How The Shooting Star's skills erase: its own two damage types, and its "force kill" settings. */
    private static ErasePolicy policy() {
        return ErasePolicy.unmake(damage("shooting_star"), damage("shooting_star_hit"))
            .forceKill(Tuning.forceKill(TssVersion.MOD_ID), Tuning.maxDamage(TssVersion.MOD_ID));
    }

    private static ResourceKey<DamageType> damage(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(TssVersion.MOD_ID, name));
    }

    @Override
    public boolean liftClear(ServerPlayer caster, Vec3 target, double zone, double refuge, int ticks, boolean lift) {
        // The Shooting Star 1.5.0 has no lift to call any more: take the caster out of the zone, falling slowly. Never
        // onto land that isn't loaded: its height reads as the bottom of the world (bedrock), and the teleport waits for
        // it to load, behind the strike's own chunks (a 40 s freeze at 10x, 2026-11-03)
        ServerLevel level = caster.serverLevel();
        Vec3 to = null;
        if (!lift) {
            Vec3 away = caster.position().subtract(target).multiply(1.0, 0.0, 1.0);
            Vec3 dir = away.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            BlockPos edge = BlockPos.containing(target.add(dir.scale(refuge)));
            if (level.hasChunkAt(edge)) {
                to = new Vec3(edge.getX() + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, edge.getX(), edge.getZ()) + 1.0,
                    edge.getZ() + 0.5);
            }
        }
        if (to == null) {
            // straight up, above the strike: the caster's own chunk is loaded
            double y = Math.min(Math.max(target.y + zone, caster.getY() + 24.0), level.getMaxBuildHeight() + 16.0);
            to = new Vec3(caster.getX(), y, caster.getZ());
        }
        caster.teleportTo(to.x, to.y, to.z);
        caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ticks, 0, true, false, true));
        return true;
    }

    @Override
    public void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        StrikeCommand.register(dispatcher);
    }

    @Override
    public void paint(ServerLevel level, Map<BlockPos, BlockState> blocks) {
        // paint looks at each block's block entity first, which loads saved ones the crater left behind (MoonLand's rim
        // and cracks: 244 warnings at 10x, 2026-11-03); and it would write over protected blocks
        LongSet chunks = new LongOpenHashSet();
        LongSet kept = new LongOpenHashSet();
        for (BlockPos at : blocks.keySet()) {
            if (chunks.add(ChunkPos.asLong(at))) {
                dropStaleBlockEntities(level, at.getX() >> 4, at.getZ() >> 4);
                LevelChunk chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
                var found = chunk == null ? null : Protected.scan(chunk);
                if (found != null) {
                    kept.addAll(found.keySet());
                }
            }
        }
        if (!kept.isEmpty()) {
            blocks.keySet().removeIf(at -> kept.contains(at.asLong()));
        }
        Carving.paint(level, blocks);
        // (and those whose block went just now: each would be told as an error when the world is saved)
        for (long at : chunks) {
            dropStaleBlockEntities(level, ChunkPos.getX(at), ChunkPos.getZ(at));
        }
    }

    /**
     * Drops a chunk's saved block entities not loaded yet whose block is gone (cut by a carving, covered by the moon):
     * loading one fails with a warning or a stack trace each ("Tried to load a DUMMY block entity").
     */
    private static void dropStaleBlockEntities(ServerLevel level, int x, int z) {
        if (level.getChunkSource().getChunkNow(x, z) instanceof ChunkAccessMixin chunk) {
            LevelChunk live = (LevelChunk) chunk;
            chunk.ss05halley$pendingBlockEntities().keySet().removeIf(at -> !live.getBlockState(at).hasBlockEntity());
        }
    }

    @Override
    public Excavation.Sink sink(ServerLevel level, ChunkPos pos, int fromY, int toY, int clearFrom) {
        Long2ObjectMap<int[]> range = new Long2ObjectOpenHashMap<>();
        range.put(pos.toLong(), new int[]{fromY, toY});
        // the cell is the chunk itself, so whole sections from clearFrom up (to the top) start empty
        SectionSink sink = SectionSink.snapshot(level, range, pos.getMinBlockX(), pos.getMinBlockZ(), 16,
            clearFrom, Integer.MAX_VALUE);
        return new Excavation.Sink() {
            @Override
            public void prepare() {
                sink.prepare();
            }

            @Override
            public void put(int x, int y, int z, BlockState state) {
                sink.put(x, y, z, state);
            }

            @Override
            public void clear(int x, int z, int y0, int y1) {
                sink.clear(x, z, y0, y1);
            }

            @Override
            public boolean stale() {
                return sink.stale(level);
            }

            @Override
            public void apply() {
                sink.apply(level);
                dropStaleBlockEntities(level, pos.x, pos.z);
            }

            @Override
            public void release() {
                sink.release(level);
            }
        };
    }

    @Override
    public void relight(ServerLevel level, List<ChunkPos> chunks) {
        List<LevelChunk> loaded = new ArrayList<>(chunks.size());
        for (ChunkPos pos : chunks) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk != null) {
                loaded.add(chunk);
            }
        }
        Carving.relightAll(level, loaded);
    }

    /**
     * Codex C22: RimuLib keeps a protected block where it stands but removes the block entity of everything above a
     * column's new floor, so a command block lost its command (a chest in the tag, its things). Each column's floor stays
     * at or above its highest protected block entity, which keeps it whole.
     */
    private static Excavation.Floor keepProtectedData(ServerLevel level, Excavation.Floor floor) {
        it.unimi.dsi.fastutil.longs.Long2ObjectMap<it.unimi.dsi.fastutil.ints.Int2IntMap> byChunk =
            new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
        return (x, z) -> {
            int f = floor.floor(x, z);
            if (f == dev.ss05.halley.HalleyPlan.UNTOUCHED) {
                return f;
            }
            long key = ChunkPos.asLong(x >> 4, z >> 4);
            it.unimi.dsi.fastutil.ints.Int2IntMap columns = byChunk.get(key);
            if (columns == null) {
                net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) {
                    return f;
                }
                columns = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
                for (net.minecraft.world.level.block.entity.BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (dev.ss05.halley.world.Protected.is(entity.getBlockState())) {
                        BlockPos at = entity.getBlockPos();
                        columns.merge((at.getX() & 15) | (at.getZ() & 15) << 4, at.getY(), Math::max);
                    }
                }
                byChunk.put(key, columns);
            }
            int column = (x & 15) | (z & 15) << 4;
            return columns.containsKey(column) ? Math.max(f, columns.get(column)) : f;
        };
    }

    @Override
    public boolean spares(ServerLevel level, int x, int z) {
        return Bulwark.spares(level, x, z);
    }

    @Override
    public Excavation excavate(ServerLevel level, Vec3 centre, double radius, Excavation.Floor floor,
                               Excavation.Surface surface, BlockPos spared, String name, int chunksPerTick,
                               Excavation.Loader loader) {
        // keepsCores: the protected blocks (a "core", see install) stay where they are, and what they hold too
        Excavation.Floor kept = keepProtectedData(level, floor);
        Carving base = Carving.flatten(level, centre, radius, kept::floor, surface::at, spared)
            .perTick(chunksPerTick)
            .keepsCores()
            .named(name);
        // with a loader it streams the chunks it is waiting for in (as the built-in skills' carvings do), else it cuts
        // the ones that are loaded and waits for the rest to be
        Carving carving = loader == null ? base.lazy() : base.streaming(new Carving.Tickets() {
            @Override
            public void hold(ChunkPos pos) {
                loader.hold(pos);
            }

            @Override
            public void release(ChunkPos pos) {
                loader.release(pos);
            }
        });
        return new Excavation() {
            @Override
            public void tick(double front) {
                carving.tick(front);
            }

            @Override
            public boolean done() {
                return carving.done();
            }

            @Override
            public void finish() {
                carving.finish();
            }

            @Override
            public void linger() {
                Carving.linger(carving);
            }
        };
    }
}
