package dev.ss05.halley.world;

import dev.ss05.halley.JumboPass;
import dev.ss05.halley.compat.StarBridge;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * <b>FABLE'S FILE.</b> The round bald spot JuMBO's push leaves in the clouds (2026-12-16, task L1; Adam: "shaping a bald
 * spot on the earth that has no clouds and is circular and after the cutscene its also that way still", his pick "One game
 * day"). Clouds are only drawn, so all the world keeps is where it is and when it was made (one to a world: a new one takes
 * the old one's place), saved with the world so that it is still there after a restart. The clients draw it
 * (client/jumbo/BaldClouds) and let it close by the same plan ({@link JumboPass#bald}).
 */
public final class BaldSky extends SavedData {
    private static final String NAME = "shooting_star_addition_bald_sky";

    private double x;
    private double z;
    /** How far the hole reaches: {@link JumboPass#BALD}, or a CME's own (2026-12-17 (Fable, C3)), which opens and closes by its own plan. */
    private double wide = JumboPass.BALD;
    /** The world's game time at the push; below 0: there is none. */
    private long made = -1L;

    private static BaldSky of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(BaldSky::new, BaldSky::load, null), NAME);
    }

    private static BaldSky load(CompoundTag tag, HolderLookup.Provider registries) {
        BaldSky sky = new BaldSky();
        sky.x = tag.getDouble("x");
        sky.z = tag.getDouble("z");
        sky.wide = tag.contains("wide") ? tag.getDouble("wide") : JumboPass.BALD;
        sky.made = tag.contains("made") ? tag.getLong("made") : -1L;
        return sky;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putDouble("x", this.x);
        tag.putDouble("z", this.z);
        tag.putDouble("wide", this.wide);
        tag.putLong("made", this.made);
        return tag;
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
        ServerLevel level = player.serverLevel();
        BaldSky sky = of(level);
        long age = sky.made < 0L ? -1L : level.getGameTime() - sky.made;
        if (age > JumboPass.BALD_LASTS) {
            age = -1L;
        }
        StarBridge.baldSky(player, level.dimension().location().toString(), sky.x, sky.z, sky.wide, (int) age);
    }
}
