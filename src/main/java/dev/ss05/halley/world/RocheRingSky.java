package dev.ss05.halley.world;

import dev.ss05.halley.RocheParams;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.compat.StarBridge;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

/**
 * The rings SA-03A Roche has left in this world's sky, as {@link ProximaCmeSky} keeps what a CME left. A ring is only
 * drawn, by every client from its strike's seed (client/roche/RocheRings), so the world keeps just which strike it was,
 * how long its ring stays and when it formed. {@link RocheStrike} adds one as its ring closes; it is saved with the world
 * and told to whoever joins, changes world or respawns (HalleyAddon), so it outlives a relog and a restart. The newest
 * {@link RocheParams#MAX_RINGS} only.
 */
public final class RocheRingSky extends SavedData {
    private static final String NAME = "shooting_star_addition_roche_rings";

    /** One ring: {@code ticks} it stays ({@link RocheParams#FOREVER}: for good), and the world's game time it formed at. */
    private record Ring(Vec3 target, long seed, int ticks, long formed) {
        private static final Codec<Ring> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("x", 0.0).forGetter(r -> r.target.x),
            Codec.DOUBLE.optionalFieldOf("y", 0.0).forGetter(r -> r.target.y),
            Codec.DOUBLE.optionalFieldOf("z", 0.0).forGetter(r -> r.target.z),
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(Ring::seed),
            Codec.INT.optionalFieldOf("ticks", 0).forGetter(Ring::ticks),
            Codec.LONG.optionalFieldOf("formed", 0L).forGetter(Ring::formed)
        ).apply(instance, (x, y, z, seed, ticks, formed) -> new Ring(new Vec3(x, y, z), seed, ticks, formed)));
    }

    private static final Codec<RocheRingSky> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Ring.CODEC.listOf().optionalFieldOf("rings", List.of()).forGetter(sky -> List.copyOf(sky.rings))
    ).apply(instance, RocheRingSky::new));
    private static final SavedDataType<RocheRingSky> TYPE = new SavedDataType<>(NAME, RocheRingSky::new, CODEC, null);

    /** The oldest first. */
    private final List<Ring> rings = new ArrayList<>();
    /**
     * Rings taken out of the sky ({@link #clear}) while their strike may still be running, not saved: a game that is sent that strike
     * after the clearing would leave its ring in the sky as it ends, so it is told of them too.
     */
    private final List<Ring> cleared = new ArrayList<>();
    /** How long after its ring closed a strike may still run, in the world's ticks (568 of the strike's own, at the slowest speed). */
    private static final long STILL_RUNS = 2400L;

    public RocheRingSky() {
    }

    private RocheRingSky(List<Ring> rings) {
        this.rings.addAll(rings);
    }

    private static RocheRingSky of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** A strike's ring has closed and stays: told to everyone in this world, however far from the mark (it spans the whole sky). */
    static void make(ServerLevel level, RochePlan plan) {
        RocheRingSky sky = of(level);
        sky.dropFaded(level.getGameTime());
        Ring ring = new Ring(plan.target, plan.seed, plan.params.ringTicks(), level.getGameTime());
        sky.rings.add(ring);
        while (sky.rings.size() > RocheParams.MAX_RINGS) {
            sky.rings.remove(0);
        }
        sky.setDirty();
        for (ServerPlayer player : level.players()) {
            tell(player, ring);
        }
    }

    /** A player joins, changes world or respawns: told of each ring still in this world's sky (nothing when there is none). */
    public static void tell(ServerPlayer player) {
        if (!StarBridge.installed()) {
            // (every player joins through here: with the remote missing or too new it must not throw)
            return;
        }
        ServerLevel level = player.level();
        RocheRingSky sky = of(level);
        sky.dropFaded(level.getGameTime());
        for (Ring ring : sky.rings) {
            tell(player, ring);
        }
        long now = level.getGameTime();
        sky.cleared.removeIf(ring -> now - ring.formed > STILL_RUNS);
        for (Ring ring : sky.cleared) {
            tell(player, ring);
        }
    }

    /**
     * {@code /ssa ring clear}: every ring in this world's sky is gone, for everyone in it (whoever is elsewhere is told of none on
     * coming back). The only way out for one kept for good. One whose strike is still closing it comes yet. Returns how many.
     */
    public static int clear(ServerLevel level) {
        RocheRingSky sky = of(level);
        sky.dropFaded(level.getGameTime());
        List<Ring> gone = List.copyOf(sky.rings);
        sky.rings.clear();
        sky.setDirty();
        List<Ring> words = gone.stream().map(ring -> new Ring(ring.target, ring.seed, RocheParams.CLEARED, ring.formed)).toList();
        sky.cleared.addAll(words);
        for (ServerPlayer player : level.players()) {
            for (Ring ring : words) {
                tell(player, ring);
            }
        }
        return gone.size();
    }

    private static void tell(ServerPlayer player, Ring ring) {
        StarBridge.rocheRing(player, player.level().dimension().identifier().toString(), ring.target, ring.seed, ring.ticks, ring.formed);
    }

    private void dropFaded(long now) {
        if (this.rings.removeIf(ring -> now > RocheParams.ringUntil(ring.formed, ring.ticks))) {
            this.setDirty();
        }
    }
}
