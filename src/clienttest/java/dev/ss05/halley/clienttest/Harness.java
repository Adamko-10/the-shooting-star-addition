package dev.ss05.halley.clienttest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import cyou.rimuru.rimulib.mc1211.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.mc1211.client.magic.WhiteSpace;
import cyou.rimuru.shootingstardemo.mc1211.magic.Casting;
import cyou.rimuru.rimulib.mc1211.skill.Skill;
import cyou.rimuru.rimulib.mc1211.skill.Tuning;
import dev.ss05.halley.client.HalleyFx;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.compat.StarBridge;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.client.CameraType;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.event.TickEvent;

/**
 * The actual harness: creates a flat creative world, places the player, casts a skill for real through The
 * Shooting Star, and screenshots it at the requested ticks. Entirely driven by {@link HarnessParams}; see that
 * class for what each property does.
 *
 * <p>Two client-side event hooks drive it ({@link Ss05ClientTestMod}):
 * <ul>
 *   <li>{@link #onClientTick} - the slow state machine (create world, wait for it, place the player, settle,
 *       cast). Ticks are coarse; nothing here needs frame precision.</li>
 *   <li>{@link #onRenderFrame} - watches the level's game time and takes the screenshots, because a shot has to
 *       happen at the end of an actually-rendered frame, not merely "when a tick happens".</li>
 * </ul>
 */
final class Harness {
    private static final String LEVEL_ID = "ss05test";
    private static final double SPAWN_X = 0.5;
    private static final double SPAWN_Z = 0.5;

    private static boolean worldCreateRequested;
    private static boolean placed;
    private static long settleUntilTick = -1;
    private static volatile boolean castRequested;
    private static volatile long castGameTime = -1;
    private static int nextShotIndex;
    private static volatile boolean done;
    private static volatile double groundY;
    private static long sectionsWaitSince = -1;

    private Harness() {
    }

    // ---- The slow state machine: world creation, placement, settling, casting. --------------------------------

    private static long nextStatusLogMillis = 0;

    static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        if (done) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();

        // No human here to dismiss the "Move with W, A, S and D" tutorial toast or any other.
        mc.options.tutorialStep = TutorialSteps.NONE;
        // nobody is at the keyboard: losing focus (another window) must not pause the game mid-strike
        mc.options.pauseOnLostFocus = false;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
            mc.setScreen(null);
        }
        mc.getToasts().clear();

        if (System.currentTimeMillis() >= nextStatusLogMillis) {
            nextStatusLogMillis = System.currentTimeMillis() + 2000;
            log("status: screen=" + (mc.screen == null ? "null" : mc.screen.getClass().getName())
                + " level=" + (mc.level != null) + " player=" + (mc.player != null)
                + " singleplayerServer=" + (mc.getSingleplayerServer() != null)
                + " worldCreateRequested=" + worldCreateRequested + " placed=" + placed
                + " castRequested=" + castRequested);
        }

        if (mc.level == null) {
            if (!worldCreateRequested) {
                // Nothing here to click through a first-run screen: Minecraft's own accessibility onboarding,
                // The Shooting Star's GPU warning (GpuIncompatibleScreen, which only offers "Exit game"), or
                // anything else that isn't the title screen. The Shooting Star puts its GPU warning back every time
                // the title screen opens (a software renderer such as llvmpipe always fails its check), so the world
                // is created straight from whatever screen is up, once the game has finished loading. After that,
                // leave the screen alone - it is legitimately a loading screen (LevelLoadingScreen /
                // ReceivingLevelScreen) that clears itself once the level arrives.
                if (mc.getOverlay() != null || mc.screen == null) {
                    return;
                }
                if (!(mc.screen instanceof TitleScreen)) {
                    log("skipping screen " + mc.screen.getClass().getName() + " (no human here to click through it)");
                }
                worldCreateRequested = true;
                setGraphics(mc);
                createWorld(mc);
            }
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null) {
            return;
        }

        if (!placed) {
            placed = true;
            placePlayerAndSetUpWorld(mc);
            return;
        }
        // Still "Loading terrain..." (slow with a software renderer): the shots would only show that screen.
        if (mc.screen != null) {
            settleUntilTick = -1;
            return;
        }
        if (settleUntilTick < 0) {
            // "wait ~3s for the world to settle" = 60 ticks, counted from when the terrain screen went away.
            settleUntilTick = mc.level.getGameTime() + 60;
            return;
        }
        if (mc.level.getGameTime() < settleUntilTick) {
            return;
        }
        // and until the land round the mark has arrived and been built: a slow client (a software renderer on a small
        // machine) is sent its chunks slowly, and a shot of a strike over land that isn't there yet shows nothing.
        // Four minutes at the most.
        if (sectionsWaitSince < 0) {
            sectionsWaitSince = System.currentTimeMillis();
        }
        if (System.currentTimeMillis() - sectionsWaitSince < 240_000L
                && (!landArrived(mc) || !mc.levelRenderer.hasRenderedAllSections())) {
            return;
        }

        if (!castRequested) {
            castRequested = true;
            if ("third".equals(HarnessParams.VIEW)) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            castGameTime = mc.level.getGameTime();
            log("graphics: " + mc.options.graphicsMode().get() + ", particle layer (Fabulous): " + (mc.levelRenderer.getParticlesTarget() != null));
            castAndMaybeRepositionCamera(mc);
        }
    }

    /** The options' graphics mode before {@link #setGraphics} changed it, put back at the end; null: not changed. */
    @org.jetbrains.annotations.Nullable
    private static GraphicsStatus graphicsBefore;

    /** {@link HarnessParams#GRAPHICS}, set before the world is made (the game builds Fabulous graphics' layers as a world loads). */
    private static void setGraphics(Minecraft mc) {
        if (!HarnessParams.GRAPHICS.isEmpty()) {
            graphicsBefore = mc.options.graphicsMode().get();
            mc.options.graphicsMode().set(GraphicsStatus.valueOf(HarnessParams.GRAPHICS));
        }
    }

    /** Whether this client has every chunk within {@link HarnessParams#LAND} blocks of the mark. */
    private static boolean landArrived(Minecraft mc) {
        double markX = SPAWN_X + HarnessParams.DISTANCE;
        double markZ = SPAWN_Z;
        int r = (int) Math.ceil(HarnessParams.LAND / 16.0);
        int cx = (int) Math.floor(markX) >> 4;
        int cz = (int) Math.floor(markZ) >> 4;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                if (!mc.level.getChunkSource().hasChunk(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void createWorld(Minecraft mc) {
        try {
            Path savesDir = mc.gameDirectory.toPath().resolve("saves").resolve(LEVEL_ID);
            deleteRecursive(savesDir);
        } catch (IOException e) {
            log("couldn't delete the old test save (continuing anyway): " + e);
        }

        LevelSettings levelSettings = new LevelSettings(LEVEL_ID, GameType.CREATIVE, false, Difficulty.PEACEFUL,
            true, new GameRules(), WorldDataConfiguration.DEFAULT);
        WorldOptions worldOptions = WorldOptions.defaultWithRandomSeed();
        Function<RegistryAccess, WorldDimensions> dimensions = access ->
            world(access, access.registryOrThrow(Registries.WORLD_PRESET)
                .getOrThrow("normal".equals(HarnessParams.WORLD) ? WorldPresets.NORMAL : WorldPresets.FLAT).createWorldDimensions());
        Screen parent = new TitleScreen();

        log("creating world '" + LEVEL_ID + "'");
        mc.createWorldOpenFlows().createFreshLevel(LEVEL_ID, levelSettings, worldOptions, dimensions, parent);
    }

    /** The deep flat world: bedrock, a hundred blocks of stone, dirt and grass, plains (no trees, lakes or villages). */
    private static final String DEEP_FLAT = "{\"layers\":[{\"block\":\"minecraft:bedrock\",\"height\":1},"
        + "{\"block\":\"minecraft:stone\",\"height\":100},{\"block\":\"minecraft:dirt\",\"height\":3},"
        + "{\"block\":\"minecraft:grass_block\",\"height\":1}],\"biome\":\"minecraft:plains\"}";

    /**
     * The test world's land (see {@link HarnessParams#WORLD}): the preset's own, or for {@code deep} the flat preset's
     * with deep ground under it (the classic flat world is only four blocks deep: no room for a crater, or for most of a
     * buried moon).
     */
    private static WorldDimensions world(RegistryAccess access, WorldDimensions preset) {
        if (!"deep".equals(HarnessParams.WORLD)) {
            return preset;
        }
        FlatLevelGeneratorSettings deep = FlatLevelGeneratorSettings.CODEC
            .parse(RegistryOps.create(JsonOps.INSTANCE, access), JsonParser.parseString(DEEP_FLAT))
            .result().orElseThrow(() -> new IllegalStateException("the deep flat world's settings don't parse"));
        return preset.replaceOverworldGenerator(access, new FlatLevelSource(deep));
    }

    private static void deleteRecursive(Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(path)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.delete(p);
                } catch (IOException e) {
                    log("couldn't delete " + p + ": " + e);
                }
            });
        }
    }

    private static void placePlayerAndSetUpWorld(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        log("world ready, placing the player");
        server.execute(() -> {
            ServerLevel level = server.overworld();
            MinecraftServer mcServer = level.getServer();
            ServerPlayer player = mcServer.getPlayerList().getPlayers().get(0);

            level.setDayTime(HarnessParams.TIME);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, mcServer);
            level.setWeatherParameters(Integer.MAX_VALUE, 0, false, false);
            level.resetWeatherCycle();

            // Force the spawn column loaded so getHeight below is accurate, not a fallback guess.
            level.getChunk(0, 0);
            groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);

            double eyeHeight = Player.DEFAULT_EYE_HEIGHT;
            float pitch = (float) Math.toDegrees(Math.atan2(eyeHeight, HarnessParams.DISTANCE));
            player.teleportTo(level, SPAWN_X, groundY, SPAWN_Z, -90f, pitch);

            player.setGameMode(GameType.CREATIVE);
            player.getInventory().setItem(player.getInventory().selected, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tss", "stellar_remote"))));

            CutsceneDirector.setEnabled(HarnessParams.FILM);
        });
    }

    /** -Dss05.clienttest.<name>=<value> ("inf" for no limit), else {@code fallback}. */
    private static float slider(String name, float fallback) {
        String value = System.getProperty("ss05.clienttest." + name);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().equalsIgnoreCase("inf") ? Float.POSITIVE_INFINITY : Float.parseFloat(value.trim());
    }

    private static void castAndMaybeRepositionCamera(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        log("casting " + HarnessParams.SKILL);
        LinkCheck.run();
        // Gravitia's key: there (unbound) since the addon gives the remote's menu-only skills one (SkillKeysMixin)
        for (net.minecraft.client.KeyMapping key : mc.options.keyMappings) {
            if (key.getName().contains("gravitia")) {
                log("key " + key.getName() + " in " + key.getCategory() + ": " + key.saveString());
            }
        }
        server.execute(() -> {
            ServerLevel level = server.overworld();
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().get(0);

            Skill skill = (Skill) StarBridge.skill(HarnessParams.MOON);
            int index = HarnessParams.MOON ? StarBridge.moonIndex() : StarBridge.skillIndex();
            if (index < 0) {
                log("SS-05/SS-06 never attached to the Stellar Remote (StarBridge.problem(): " + StarBridge.problem() + ")");
                return;
            }
            if (Boolean.getBoolean("ss05.clienttest.eat")) {
                eatCheck(level, player);
            }
            // -Dss05.clienttest.protect=true: a protected block (a command block) on the ground near the mark, which the
            // strike must leave where it is (checked at the end, probeLand)
            if (Boolean.getBoolean("ss05.clienttest.protect")) {
                level.setBlockAndUpdate(protectedPos(), net.minecraft.world.level.block.Blocks.COMMAND_BLOCK.defaultBlockState());
                log("placed a protected block at " + protectedPos());
            }
            // -Dss05.clienttest.command=...: cast through a chat command (the operators' /ssa strike) instead of the remote
            String command = System.getProperty("ss05.clienttest.command", "");
            if (!command.isBlank()) {
                player.getServer().getPlayerList().op(player.getGameProfile());
                for (String one : command.split(";")) {
                    // "<command>@<ticks>": run that many ticks after the cast (e.g. a second strike after the first one's film)
                    int at = one.lastIndexOf('@');
                    if (at > 0 && one.substring(at + 1).trim().matches("[0-9]+")) {
                        LATER.add(new Object[] {one.substring(0, at).trim(), Long.parseLong(one.substring(at + 1).trim())});
                        continue;
                    }
                    server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), one.trim());
                }
                log("ran \"" + command + "\"");
                maintainCamera(level, player);
                return;
            }
            // the remote's sliders for this cast: their defaults, or -Dss05.clienttest.power / .damage / .speed
            Tuning initial = Tuning.initial(skill);
            Tuning tuning = new Tuning(slider("power", initial.power()), slider("damage", initial.damage()),
                slider("speed", initial.speed())).clampFor(skill);
            log("tuning: power " + tuning.power() + ", damage " + tuning.damage() + ", speed " + tuning.speed());
            // The Shooting Star 1.5.0's cast request (obfuscated, unmapped): player, index, power, damage, speed, width, for everyone
            Casting.liiillli1l(player, index, tuning.power(), tuning.damage(), tuning.speed(), tuning.width(), false, 0);
            // Filmed from a camera of its own: the caster is lifted high and clear, flying, so the ground Luna heaves up
            // never closes over their head (the overlay for a view blocked by a block is drawn from the player's eyes,
            // not the camera's)
            if (HarnessParams.MOON && HarnessParams.camera() != null) {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(player.getX(), player.getY() + 160.0, player.getZ());
            }

            // So the very first shot (offset 0) already has the right camera too.
            maintainCamera(level, player);
        });
    }

    /** -Dss05.clienttest.eat=true: eats one of each moon cheese through the real item path and logs what it did. */
    private static void eatCheck(ServerLevel level, ServerPlayer player) {
        player.getFoodData().setFoodLevel(5);
        new net.minecraft.world.item.ItemStack(dev.ss05.halley.content.HalleyContent.MOON_CHEESE_ITEM.get()).finishUsingItem(level, player);
        log("eat moon_cheese: food 5 -> " + player.getFoodData().getFoodLevel() + ", saturation " + player.getFoodData().getSaturationLevel());
        new net.minecraft.world.item.ItemStack(dev.ss05.halley.content.HalleyContent.MOLTEN_MOON_CHEESE_ITEM.get()).finishUsingItem(level, player);
        net.minecraft.world.effect.MobEffectInstance strength = player.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST);
        net.minecraft.world.effect.MobEffectInstance might = player.getEffect(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.wrapAsHolder(dev.ss05.halley.content.HalleyContent.MOLTEN_MIGHT.get()));
        log("eat molten_moon_cheese: maxHealth " + player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
            + " health " + player.getHealth()
            + " strength " + (strength == null ? "none" : "amplifier " + strength.getAmplifier() + " for " + strength.getDuration() + " ticks")
            + " molten_might " + (might == null ? "none" : might.getDuration() + " ticks"));
        // a relog, in miniature: save the player and load the data into a fresh player. (NeoForge's FakePlayerFactory
        // has no Forge equivalent, so this uses the plain vanilla ServerPlayer constructor instead - loader-agnostic.)
        net.minecraft.nbt.CompoundTag saved = player.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        ServerPlayer reloaded = new ServerPlayer(level.getServer(), level,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ss05reload"),
            net.minecraft.server.level.ClientInformation.createDefault());
        reloaded.load(saved);
        log("after a save/load: maxHealth " + reloaded.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
            + " health " + reloaded.getHealth()
            + " strength " + (reloaded.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST) == null ? "none"
                : "amplifier " + reloaded.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST).getAmplifier()));
        // and again after the effects are gone, as if they ran out
        player.removeEffect(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.wrapAsHolder(dev.ss05.halley.content.HalleyContent.MOLTEN_MIGHT.get()));
        log("after molten_might removed: maxHealth " + player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH));
        new net.minecraft.world.item.ItemStack(dev.ss05.halley.content.HalleyContent.MOLTEN_MOON_CHEESE_ITEM.get()).finishUsingItem(level, player);
    }

    /**
     * Re-applied every server tick from {@link #onServerTick} while a cast is in flight, because the spell (its
     * evacuation lift, or the caster's own cutscene) can otherwise pull the player back to the cast spot mid-shot.
     * Does nothing for view=first/third, which just ride along with wherever the caster ends up.
     */
    private static void maintainCamera(ServerLevel level, ServerPlayer player) {
        double markX = SPAWN_X + HarnessParams.DISTANCE;
        double markZ = SPAWN_Z;
        double markY = groundY;

        if ("up".equals(HarnessParams.VIEW)) {
            // Stay at the cast spot; just look back up along the line the moon (or comet) comes in on - toward
            // the mark horizontally, tipped up into the sky - so the fall is centred instead of looking at the
            // ground the whole time.
            float[] yawPitch = lookAt(player.getX(), player.getY(), player.getZ(), markX, markY, markZ);
            teleportAndFace(level, player, player.getX(), player.getY(), player.getZ(), yawPitch[0], -40f);
        }
    }

    /** Yaw/pitch (Minecraft convention: yaw = atan2(-dx, dz), pitch = -atan2(dy, horizontal)), {@code d = to - from}. */
    private static float[] lookAt(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[] {yaw, pitch};
    }

    /** teleportTo only sets yRot/xRot; the head (and body, for third person) has to be pointed explicitly too. */
    private static void teleportAndFace(ServerLevel level, ServerPlayer player, double x, double y, double z, float yaw, float pitch) {
        player.teleportTo(level, x, y, z, yaw, pitch);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        player.yRotO = yaw;
        player.xRotO = pitch;
        player.yHeadRotO = yaw;
        player.yBodyRotO = yaw;
    }

    /** Keeps view=wide/up honest for the rest of the strike (see {@link #maintainCamera}). */
    static void onServerTick(TickEvent.ServerTickEvent.Post event) {
        if (!castRequested || done) {
            return;
        }
        if (!"up".equals(HarnessParams.VIEW)) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (!(server instanceof IntegratedServer integrated) || server.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        maintainCamera(integrated.overworld(), server.getPlayerList().getPlayers().get(0));
    }

    // ---- Screenshots, frame-precise. -----------------------------------------------------------------------------

    /**
     * How far the strike has got, in ticks: its own clock on this client (the newest running HalleyFx/MoonFx), or -1
     * before it has started. Not the level's game time: a slow client (a software renderer) falls behind the server
     * and its game time then jumps ahead to catch up, while the strike's effects run tick by tick.
     */
    static long strikeAge() {
        int age = -1;
        if (HarnessParams.MOON) {
            for (MoonFx fx : MoonFx.active()) {
                age = fx.age();
            }
        } else {
            for (HalleyFx fx : HalleyFx.active()) {
                age = fx.age();
            }
        }
        long now = Minecraft.getInstance().level.getGameTime();
        if (age >= 0) {
            lastAge = age;
            lastAgeAt = now;
            return age;
        }
        // skill=other: a skill that isn't ours (cast by command=), timed from the cast itself
        if (HarnessParams.SKILL.equals("other")) {
            return castGameTime < 0 ? -1 : now - castGameTime;
        }
        // once the strike is over its effects are gone: carry on counting from where they left off
        return lastAge < 0 ? -1 : lastAge + (now - lastAgeAt);
    }

    @org.jetbrains.annotations.Nullable
    private static net.minecraft.world.phys.Vec3 lastMark;

    /** The running strike's mark, or the last one's, or null before there was one. */
    @org.jetbrains.annotations.Nullable
    private static net.minecraft.world.phys.Vec3 strikeMark() {
        if (HarnessParams.MOON) {
            for (MoonFx fx : MoonFx.active()) {
                lastMark = fx.plan.target;
            }
        } else {
            for (HalleyFx fx : HalleyFx.active()) {
                lastMark = fx.plan.target;
            }
        }
        return lastMark;
    }

    private static long lastAge = -1;
    private static long lastAgeAt;

    /** What the strike left in the world, as the server has it: the land's height along two lines out from the mark. */
    private static net.minecraft.core.BlockPos protectedPos() {
        return net.minecraft.core.BlockPos.containing(SPAWN_X + HarnessParams.DISTANCE + 6.0, groundY, SPAWN_Z + 6.0);
    }

    /** The land's height over the old ground, or "unloaded" (an unloaded chunk reads as the bottom of the world: once
     * mistaken for a crater, 2026-11-04). */
    private static String height(ServerLevel level, int x, int z) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return "unloaded";
        }
        // the blocks, not the heightmap: RimuLib leaves heightmaps as they were where it cuts to the bottom of the world
        int y = level.getMaxBuildHeight();
        net.minecraft.core.BlockPos.MutableBlockPos at = new net.minecraft.core.BlockPos.MutableBlockPos();
        while (y > level.getMinBuildHeight() && level.getBlockState(at.set(x, y - 1, z)).isAir()) {
            y--;
        }
        return String.valueOf(y - (int) groundY);
    }

    private static void probeLand(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            ServerLevel level = server.overworld();
            int mx = (int) Math.floor(SPAWN_X + HarnessParams.DISTANCE);
            int mz = (int) Math.floor(SPAWN_Z);
            StringBuilder east = new StringBuilder();
            StringBuilder south = new StringBuilder();
            for (int d = 0; d <= 140; d += 4) {
                east.append(d).append('=').append(height(level, mx + d, mz)).append(' ');
                south.append(d).append('=').append(height(level, mx, mz + d)).append(' ');
            }
            log("land east of the mark (height over the old ground): " + east);
            log("land south of the mark (height over the old ground): " + south);
            log("block at the mark's core: " + level.getBlockState(new net.minecraft.core.BlockPos(mx, (int) groundY - 5, mz)));
            log("the strike's mark: " + lastMark);
            // -Dss05.clienttest.probe=x,z: the land's height there over the old ground (e.g. where a command aimed)
            String[] probe = System.getProperty("ss05.clienttest.probe", "").split(",");
            if (probe.length == 2) {
                int px = (int) Math.floor(Double.parseDouble(probe[0].trim()));
                int pz = (int) Math.floor(Double.parseDouble(probe[1].trim()));
                log("land at " + px + "," + pz + ": " + height(level, px, pz)
                    + " over the old ground");
            }
            if (Boolean.getBoolean("ss05.clienttest.protect")) {
                log("protected block at " + protectedPos() + ": " + level.getBlockState(protectedPos()));
            }
        });
    }

    @org.jetbrains.annotations.Nullable
    private static Marker camera;

    /**
     * The views that film from a fixed spot (not through the caster's eyes) use a camera of their own on this client,
     * so nothing the strike does to the caster (lifting them clear, holding them while the remote fires) moves it.
     * {@code -Dss05.clienttest.cam=dx,dy,dz,lx,ly,lz} places it at the mark plus (dx, dy, dz), looking at the mark plus
     * (lx, ly, lz); the named views are presets of that.
     */
    static void onRenderFramePre(TickEvent.RenderTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        // (in place as soon as the player is, so the land the camera looks at is what gets built first)
        if (done || !placed || mc.screen != null || mc.level == null || mc.player == null) {
            return;
        }
        double[] cam = finalView >= 0 && finalView < HarnessParams.FINAL_VIEWS.length
            ? HarnessParams.camera(HarnessParams.FINAL_VIEWS[finalView]) : HarnessParams.camera();
        if (cam == null) {
            return;
        }
        // round the strike's real mark once it has one (the land can have put it somewhere else than aimed at)
        net.minecraft.world.phys.Vec3 mark = strikeMark();
        double markX = mark != null ? mark.x : SPAWN_X + HarnessParams.DISTANCE;
        double markY = mark != null ? mark.y : groundY;
        double markZ = mark != null ? mark.z : SPAWN_Z;
        double x = markX + cam[0], y = markY + cam[1], z = markZ + cam[2];
        float[] yawPitch = lookAt(x, y, z, markX + cam[3], markY + cam[4], markZ + cam[5]);
        if (camera == null || camera.level() != mc.level) {
            camera = new Marker(EntityType.MARKER, mc.level);
        }
        camera.setPos(x, y, z);
        camera.xo = x;
        camera.yo = y;
        camera.zo = z;
        camera.xOld = x;
        camera.yOld = y;
        camera.zOld = z;
        camera.setYRot(yawPitch[0]);
        camera.setXRot(yawPitch[1]);
        camera.yRotO = yawPitch[0];
        camera.xRotO = yawPitch[1];
        if (mc.getCameraEntity() != camera) {
            mc.setCameraEntity(camera);
        }
        mc.options.hideGui = !HarnessParams.HUD;
    }

    static void onRenderFrame(TickEvent.RenderTickEvent.Post event) {
        if (done || castGameTime < 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (Boolean.getBoolean("ss05.clienttest.filmlog") && CutsceneDirector.active()) {
            filmLog(mc);
        }
        long gameTime = strikeAge();
        if (gameTime < 0) {
            return;
        }
        pressKey(gameTime);
        runLater(mc, gameTime);
        long[] shots = HarnessParams.SHOTS;
        while (nextShotIndex < shots.length && gameTime >= shots[nextShotIndex]) {
            takeScreenshot(mc, shots[nextShotIndex]);
            nextShotIndex++;
        }
        if (nextShotIndex < shots.length) {
            return;
        }
        // the final views: once the strike is over, each from its own spot once everything in view is drawn again
        if (finalView < HarnessParams.FINAL_VIEWS.length) {
            if (finalView < 0) {
                // (a kept moon never ends: keep_moon on)
                if (MoonFx.active().isEmpty() && HalleyFx.active().isEmpty() || MoonFx.kept()) {
                    finalView = 0;
                    finalSince = System.currentTimeMillis();
                    finalFrames = 0;
                }
                return;
            }
            finalFrames++;
            String view = HarnessParams.FINAL_VIEWS[finalView].trim();
            // menu:<skill id>+<glfw key>+...: those keys pressed for real (through the game's keyboard handler, as a
            // player would) once the menu is open, before its screenshot (1.9.0: the plates' keys against skill keys)
            String[] keys = new String[0];
            if (view.contains("+")) {
                keys = view.substring(view.indexOf('+') + 1).split("\\+");
                view = view.substring(0, view.indexOf('+'));
            }
            if ((view.equals("menu") || view.startsWith("menu:")) && finalFrames == 30) {
                // click=<element id>: that element of RimuLib's menu clicked (its private leftClick), after the keys, e.g.
                // click=info:confirm = the Confirm button of a skill's page (2.0.0: SA-03's first-pick page crashed there)
                for (String code : keys) {
                    if (code.trim().startsWith("click=")) {
                        String element = code.trim().substring(6);
                        try {
                            java.lang.reflect.Method click = WhiteSpace.class.getDeclaredMethod("leftClick", String.class);
                            click.setAccessible(true);
                            click.invoke(null, element);
                            log("clicked " + element + " in the menu");
                        } catch (ReflectiveOperationException e) {
                            log("could not click " + element + ": " + e);
                        }
                    }
                }
            }
            if ((view.equals("menu") || view.startsWith("menu:")) && finalFrames == 20) {
                for (String code : keys) {
                    if (code.trim().startsWith("click=")) {
                        continue;
                    }
                    int key = Integer.parseInt(code.trim());
                    mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, 0, org.lwjgl.glfw.GLFW.GLFW_PRESS, 0);
                    mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, 0, org.lwjgl.glfw.GLFW.GLFW_RELEASE, 0);
                    log("pressed key " + key + " in the menu");
                }
            }
            if (view.equals("menu") || view.startsWith("menu:") || view.equals("skills")) {
                // the remote's menu (H), through the caster's own eyes: opened once, filmed once it has opened fully;
                // "skills" scrolls its list to the end first, where Halley and Luna are (with their sliders)
                if (finalFrames == 1) {
                    mc.setCameraEntity(mc.player);
                    // -Dss05.clienttest.select=<skill id>: that skill selected first (e.g. Stellar Convergence's plate)
                    // menu:<skill id> picks that skill for this view (several cards in one run)
                    String select = view.startsWith("menu:") ? view.substring(5) : System.getProperty("ss05.clienttest.select");
                    if (select != null) {
                        cyou.rimuru.rimulib.mc1211.skill.SkillSet.all().stream().flatMap(set -> set.skills.stream())
                            .filter(skill -> skill.id().equals(select)).findFirst()
                            .ifPresent(cyou.rimuru.rimulib.mc1211.client.magic.ClientSkills::select);
                    }
                    if (!WhiteSpace.capturesInput()) {
                        WhiteSpace.open(mc);
                    }
                }
                if (view.equals("skills") && finalFrames > 10 && finalFrames % 4 == 0 && WhiteSpace.listScroll() < WhiteSpace.maxScroll()) {
                    WhiteSpace.scroll(-1.0);
                }
                if (finalFrames > 30 && System.currentTimeMillis() - finalSince > (view.equals("skills") ? 7000L : 4000L)) {
                    takeScreenshot(mc, "final_" + view.replace(':', '-'));
                    finalView++;
                    finalSince = System.currentTimeMillis();
                    finalFrames = 0;
                }
                return;
            }
            boolean drawn = finalFrames > 30 && mc.levelRenderer.hasRenderedAllSections();
            if (drawn || System.currentTimeMillis() - finalSince > 300_000L) {
                takeScreenshot(mc, "final_" + HarnessParams.FINAL_VIEWS[finalView].trim());
                finalView++;
                finalSince = System.currentTimeMillis();
                finalFrames = 0;
            }
            return;
        }
        done = true;
        probeLand(mc);
        log("done");
        if (graphicsBefore != null) {
            mc.options.graphicsMode().set(graphicsBefore);
            mc.options.save();
        }
        mc.stop();
    }

    private static int finalView = -1;
    private static long finalSince;
    private static int finalFrames;

    private static boolean pressed;
    /** Commands to run later: {command, ticks after the cast}. */
    private static final java.util.List<Object[]> LATER = new java.util.ArrayList<>();
    private static boolean shadowSet;
    private static long lastShadeLog = -1;

    /** The land as it was when "land" ran first: block state ids of 384 x 384 columns round the spawn, the 90 blocks round the ground. */
    private static int[] landBefore;

    /**
     * 2.0.2: two steps of the harness's own among the commands. {@code cast <skill id>}: the remote's own cast request for
     * that skill, as when a player presses its key (so the Skill Tree and every other gate has its say). {@code land}:
     * the first time it keeps the land round the spawn, from then on it logs how many blocks are different.
     */
    private static boolean ownStep(net.minecraft.server.MinecraftServer server, String command) {
        if (command.startsWith("cast ")) {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            String id = command.substring(5).trim();
            Skill skill = cyou.rimuru.rimulib.mc1211.skill.SkillSet.all().stream().flatMap(set -> set.skills.stream()).filter(one -> one.id().equals(id)).findFirst().orElse(null);
            if (skill == null) {
                log("cast " + id + ": no such skill on the remote");
                return true;
            }
            Tuning tuning = Tuning.initial(skill).clampFor(skill);
            log("cast request for " + id + " (" + skill.title() + ") as " + player.gameMode.getGameModeForPlayer().getName());
            Casting.liiillli1l(player, cyou.rimuru.rimulib.mc1211.api.SkillApi.index(skill), tuning.power(), tuning.damage(), tuning.speed(),
                tuning.width(), false, 0);
            return true;
        }
        if (command.equals("land")) {
            ServerLevel level = server.overworld();
            int size = 384;
            int[] now = new int[size * size * 90];
            net.minecraft.core.BlockPos.MutableBlockPos at = new net.minecraft.core.BlockPos.MutableBlockPos();
            int n = 0;
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    int bx = (int) SPAWN_X - 130 + x;
                    int bz = (int) SPAWN_Z - size / 2 + z;
                    net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
                    for (int y = 0; y < 90; y++) {
                        now[n++] = chunk == null ? -1 : net.minecraft.world.level.block.Block.getId(chunk.getBlockState(at.set(bx, (int) groundY - 50 + y, bz)));
                    }
                }
            }
            if (landBefore == null) {
                landBefore = now;
                log("land: kept");
            } else {
                int changed = 0;
                int compared = 0;
                java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
                for (int i = 0; i < n; i++) {
                    if (now[i] >= 0 && landBefore[i] >= 0) {
                        compared++;
                        if (now[i] != landBefore[i]) {
                            changed++;
                            kinds.merge(net.minecraft.world.level.block.Block.stateById(landBefore[i]).getBlock().getDescriptionId() + " -> "
                                + net.minecraft.world.level.block.Block.stateById(now[i]).getBlock().getDescriptionId(), 1, Integer::sum);
                        }
                    }
                }
                log("land: " + changed + " of " + compared + " blocks are different: " + kinds.entrySet().stream().sorted((p, q) -> q.getValue() - p.getValue()).limit(6).toList());
            }
            return true;
        }
        return false;
    }

    private static void runLater(Minecraft mc, long age) {
        net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        // -Dss05.clienttest.rocheshadow=<ticks>: then, the day set to when the newest Roche ring's shadow is deepest
        String shadow = System.getProperty("ss05.clienttest.rocheshadow", "");
        if (!shadowSet && !shadow.isBlank() && age >= Long.parseLong(shadow.trim()) && mc.level != null) {
            shadowSet = true;
            int time = dev.ss05.halley.client.roche.RocheRings.shadowTime(mc.level);
            log("Roche ring shadow deepest at day time " + time);
            if (time >= 0) {
                server.execute(() -> server.overworld().setDayTime(time));
            }
        }
        if (mc.level != null && age % 20 == 0 && age != lastShadeLog) {
            lastShadeLog = age;
            float shade = dev.ss05.halley.client.roche.RocheRings.shade(mc.level, 0.0F);
            if (shade > 0.0F || dev.ss05.halley.client.roche.RocheRings.meteorsNow(mc.level)) {
                log("age " + age + ": ring shade " + String.format(java.util.Locale.ROOT, "%.2f", shade) + ", meteors " + dev.ss05.halley.client.roche.RocheRings.meteorsNow(mc.level));
            }
        }
        for (java.util.Iterator<Object[]> it = LATER.iterator(); it.hasNext(); ) {
            Object[] one = it.next();
            if (age >= (Long) one[1]) {
                it.remove();
                String command = (String) one[0];
                server.execute(() -> {
                    if (ownStep(server, command)) {
                        return;
                    }
                    if (!server.getPlayerList().getPlayers().isEmpty()) {
                        server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().get(0).createCommandSourceStack(), command);
                    }
                });
                log("ran \"" + command + "\" at " + age);
            }
        }
    }

    /**
     * -Dss05.clienttest.press=<key mapping name>@<tick>: presses that key once, that many ticks after the cast (e.g.
     * another mod's key: {@code key.star_quartet.cast@20} with the remote in hand).
     */
    private static void pressKey(long age) {
        String press = System.getProperty("ss05.clienttest.press", "");
        if (pressed || press.isBlank() || age < Long.parseLong(press.substring(press.indexOf('@') + 1).trim())) {
            return;
        }
        pressed = true;
        String name = press.substring(0, press.indexOf('@')).trim();
        for (net.minecraft.client.KeyMapping key : Minecraft.getInstance().options.keyMappings) {
            if (key.getName().equals(name)) {
                net.minecraft.client.KeyMapping.click(key.getKey());
                log("pressed " + name + " (" + key.saveString() + ")");
                return;
            }
        }
        log("no key mapping called " + name);
    }

    private static int lastFilmTick = Integer.MIN_VALUE;
    private static int lastFilmFrame = Integer.MIN_VALUE;

    /**
     * -Dss05.clienttest.filmlog=true: while any film plays (another mod's too, e.g. TSS's Railgun), the camera once a
     * tick of film time in the log ("film t=..."), and a frame every half second of film time, named by it. Timed by the
     * film's own clock, as the shot clock drifts from it when the server lags behind a big strike.
     */
    private static void filmLog(Minecraft mc) {
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        float seconds = CutsceneDirector.seconds(partial);
        int tick = (int) Math.floor(seconds * 20.0F);
        if (tick != lastFilmTick) {
            lastFilmTick = tick;
            net.minecraft.client.Camera camera = mc.gameRenderer.getMainCamera();
            net.minecraft.world.phys.Vec3 at = camera.getPosition();
            log("age " + strikeAge() + " " + String.format(java.util.Locale.ROOT, "film t=%.2f cam=%.1f,%.1f,%.1f yaw=%.1f pitch=%.1f fov=%.1f roll=%.1f player=%.1f,%.1f,%.1f",
                seconds, at.x, at.y, at.z, camera.getYRot(), camera.getXRot(), CutsceneDirector.fov(mc.options.fov().get()),
                CutsceneDirector.roll(), mc.player.getX(), mc.player.getY(), mc.player.getZ()));
        }
        int frame = (int) Math.floor(seconds * 2.0F);
        if (frame != lastFilmFrame) {
            lastFilmFrame = frame;
            takeScreenshot(mc, String.format(java.util.Locale.ROOT, "film_%05.2f", seconds));
        }
    }

    private static void takeScreenshot(Minecraft mc, long tick) {
        takeScreenshot(mc, String.format("%05d", tick));
    }

    private static void takeScreenshot(Minecraft mc, String name) {
        String fileName = HarnessParams.SKILL + "_" + name + ".png";
        try {
            Screenshot.grab(mc.gameDirectory, fileName, mc.getMainRenderTarget(),
                component -> log("shot " + new File(new File(mc.gameDirectory, "screenshots"), fileName)));
        } catch (Throwable t) {
            log("exception taking screenshot " + name + ": " + t);
        }
    }

    static void log(String message) {
        System.out.println("[SS05CLIENTTEST] " + message);
    }
}
