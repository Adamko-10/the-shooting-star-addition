package dev.ss05.halley.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboPass;
import dev.ss05.halley.compat.StarBridge;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * <b>FABLE'S FILE.</b> The round bald spot JuMBO's push leaves in the clouds (2026-12-16, task L1; Adam: "shaping a bald
 * spot on the earth that has no clouds and is circular and after the cutscene its also that way still", his pick "One game
 * day"). Clouds are only drawn, so all the world keeps is where it is and when it was made (one to a world: a new one takes
 * the old one's place), saved with the world so that it is still there after a restart. The clients draw it
 * (client/jumbo/BaldClouds) and let it close by the same plan ({@link JumboPass#bald}).
 */
public final class BaldSky extends SavedData {
    private static final String NAME = "shooting_star_addition_bald_sky";
    private static final Codec<BaldSky> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.DOUBLE.optionalFieldOf("x", 0.0).forGetter(s -> s.x),
        Codec.DOUBLE.optionalFieldOf("z", 0.0).forGetter(s -> s.z),
        Codec.DOUBLE.optionalFieldOf("wide", JumboPass.BALD).forGetter(s -> s.wide),
        Codec.LONG.optionalFieldOf("made", -1L).forGetter(s -> s.made)
    ).apply(instance, BaldSky::new));
    private static final SavedDataType<BaldSky> TYPE = new SavedDataType<>(HalleyAddon.id("bald_sky"), BaldSky::new, CODEC, null);

    private double x;
    private double z;
    /** How far the hole reaches: {@link JumboPass#BALD}, or a CME's own (2026-12-17 (Fable, C3)), which opens and closes by its own plan. */
    private double wide = JumboPass.BALD;
    /** The world's game time at the push; below 0: there is none. */
    private long made = -1L;

    public BaldSky() {
    }

    private BaldSky(double x, double z, double wide, long made) {
        this.x = x;
        this.z = z;
        this.wide = wide;
        this.made = made;
    }

    private static BaldSky of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** The push: a new bald spot here, told to everyone in this world. */
    static void make(ServerLevel level, double x, double z) {
        make(level, x, z, JumboPass.BALD);
    }

    /** One this wide (2026-12-17 (Fable, C3): the CME's impact throws the clouds back much further). */
    static void make(ServerLevel level, double x, double z, double wide) {
        BaldSky sky = of(level);
        sky.x = x;
        sky.z = z;
        sky.wide = wide;
        sky.made = level.getGameTime();
        sky.setDirty();
        for (ServerPlayer player : level.players()) {
            tell(player);
        }
    }

    /** A player joins or changes world: told of this world's, if it has one that is not over (else that it has none). */
    public static void tell(ServerPlayer player) {
        if (!StarBridge.installed()) {
            // (every player joins through here: with the remote missing or too new it must not throw)
            return;
        }
        ServerLevel level = player.level();
        BaldSky sky = of(level);
        long age = sky.made < 0L ? -1L : level.getGameTime() - sky.made;
        if (age > JumboPass.BALD_LASTS) {
            age = -1L;
        }
        StarBridge.baldSky(player, level.dimension().identifier().toString(), sky.x, sky.z, sky.wide, (int) age);
    }
}
