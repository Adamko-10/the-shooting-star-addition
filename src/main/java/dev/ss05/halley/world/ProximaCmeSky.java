package dev.ss05.halley.world;

import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.ProximaParams;
import dev.ss05.halley.compat.StarBridge;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> What a Proxima CME left in this world's sky (2026-12-17, task C3): Proxima as a bright red star for a game day,
 * auroras for three nights, the magnetic storm ({@link ProximaCmePlan.Sky}). (2026-12-17, Fable, C3, round 3: no gate. It folds up a few
 * seconds after the impact and is only ever drawn for a running strike, client/proxima/ProximaCmeAfter.gate, so nothing here can bring
 * one back for whoever joins later.) All of it is only drawn, by
 * every client from the one plan, so the world keeps just which strike it was and when it landed (one to a world: a new one takes the old
 * one's place), saved with the world, so that it is still there after a restart and for whoever joins later. As {@link BaldSky}.
 */
public final class ProximaCmeSky extends SavedData {
    private static final String NAME = "shooting_star_addition_cme_sky";

    private Vec3 target = Vec3.ZERO;
    private long seed;
    private int[] params = new int[0];
    /** The world's game time at the impact; below 0: there was none. */
    private long landed = -1L;

    private static ProximaCmeSky of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(ProximaCmeSky::new, ProximaCmeSky::load, null), NAME);
    }

    private static ProximaCmeSky load(CompoundTag tag, HolderLookup.Provider registries) {
        ProximaCmeSky sky = new ProximaCmeSky();
        sky.target = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
        sky.seed = tag.getLong("seed");
        sky.params = tag.getIntArray("params");
        sky.landed = tag.contains("landed") ? tag.getLong("landed") : -1L;
        return sky;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putDouble("x", this.target.x);
        tag.putDouble("y", this.target.y);
        tag.putDouble("z", this.target.z);
        tag.putLong("seed", this.seed);
        tag.putIntArray("params", this.params);
        tag.putLong("landed", this.landed);
        return tag;
    }

    /** It has landed: told to everyone in this world, however far from it they are. */
    static void make(ServerLevel level, ProximaCmePlan plan) {
        ProximaCmeSky sky = of(level);
        sky.target = plan.target;
        sky.seed = plan.seed;
        sky.params = plan.params.encode();
        sky.landed = level.getGameTime();
        sky.setDirty();
        for (ServerPlayer player : level.players()) {
            tell(player);
        }
    }

    /** A player joins or changes world: told of this world's, if something of it is still to be seen (else that there is none). */
    public static void tell(ServerPlayer player) {
        if (!StarBridge.installed()) {
            // (every player joins through here: with the remote missing or too new it must not throw)
            return;
        }
        ServerLevel level = player.serverLevel();
        ProximaCmeSky sky = of(level);
        long since = sky.landed < 0L ? -1L : level.getGameTime() - sky.landed;
        // (a bowl that stays hot for good shimmers for whoever comes years later too)
        boolean forGood = since >= 0L && ProximaCmeParams.decode(sky.params).radiationTicks() == ProximaParams.PERMANENT;
        if (since < 0L || since > ProximaCmePlan.Sky.AURORA_LASTS && !forGood) {
            since = -1L;
        }
        StarBridge.proximaCmeSky(player, level.dimension().location().toString(), sky.target, sky.seed,
            since < 0L ? ProximaCmeParams.of(1.0F, 0.0F, false).encode() : sky.params, (int) Math.min(since, Integer.MAX_VALUE));
    }
}
