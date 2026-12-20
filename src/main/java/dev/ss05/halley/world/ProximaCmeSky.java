package dev.ss05.halley.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.ProximaParams;
import dev.ss05.halley.compat.StarBridge;
import java.util.stream.IntStream;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> What a Proxima CME left in this world's sky (2026-12-17, task C3): Proxima as a bright red star for a game day,
 * auroras for three nights, the magnetic storm ({@link ProximaCmePlan.Sky}).
 */
public final class ProximaCmeSky extends SavedData {
    private static final String NAME = "shooting_star_addition_cme_sky";
    private static final Codec<ProximaCmeSky> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.DOUBLE.optionalFieldOf("x", 0.0).forGetter(s -> s.target.x),
        Codec.DOUBLE.optionalFieldOf("y", 0.0).forGetter(s -> s.target.y),
        Codec.DOUBLE.optionalFieldOf("z", 0.0).forGetter(s -> s.target.z),
        Codec.LONG.optionalFieldOf("seed", 0L).forGetter(s -> s.seed),
        Codec.INT_STREAM.optionalFieldOf("params", IntStream.empty()).forGetter(s -> IntStream.of(s.params)),
        Codec.LONG.optionalFieldOf("landed", -1L).forGetter(s -> s.landed)
    ).apply(instance, (x, y, z, seed, params, landed) -> new ProximaCmeSky(new Vec3(x, y, z), seed, params.toArray(), landed)));
    private static final SavedDataType<ProximaCmeSky> TYPE = new SavedDataType<>(HalleyAddon.id("cme_sky"), ProximaCmeSky::new, CODEC, null);

    private Vec3 target = Vec3.ZERO;
    private long seed;
    private int[] params = new int[0];
    /** The world's game time at the impact; below 0: there was none. */
    private long landed = -1L;

    public ProximaCmeSky() {
    }

    private ProximaCmeSky(Vec3 target, long seed, int[] params, long landed) {
        this.target = target;
        this.seed = seed;
        this.params = params;
        this.landed = landed;
    }

    private static ProximaCmeSky of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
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
        ServerLevel level = player.level();
        ProximaCmeSky sky = of(level);
        long since = sky.landed < 0L ? -1L : level.getGameTime() - sky.landed;
        // (a bowl that stays hot for good shimmers for whoever comes years later too)
        boolean forGood = since >= 0L && ProximaCmeParams.decode(sky.params).radiationTicks() == ProximaParams.PERMANENT;
        if (since < 0L || since > ProximaCmePlan.Sky.AURORA_LASTS && !forGood) {
            since = -1L;
        }
        StarBridge.proximaCmeSky(player, level.dimension().identifier().toString(), sky.target, sky.seed,
            since < 0L ? ProximaCmeParams.of(1.0F, 0.0F, false).encode() : sky.params, (int) Math.min(since, Integer.MAX_VALUE));
    }
}
