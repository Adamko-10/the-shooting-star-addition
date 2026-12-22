package dev.ss05.halley.clienttest;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import cyou.rimuru.rimulib.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.client.magic.WhiteSpace;
import cyou.rimuru.shootingstardemo.magic.Casting;
import cyou.rimuru.rimulib.skill.Skill;
import cyou.rimuru.rimulib.skill.Tuning;
import dev.ss05.halley.client.HalleyFx;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.compat.StarBridge;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.client.CameraType;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;

/**
 * The actual harness: creates a flat creative world, places the player, casts a skill for real through The
 * Shooting Star, and screenshots it at the requested ticks. Entirely driven by {@link HarnessParams}; see that
 * class for what each property does.
 *
 * <p>{@link #onClientTick} drives world setup, casting and the fixed-tick screenshots. It grabs a requested
 * tick on the next client tick so the game has had a chance to render it. The film recorder captures the
 * completed frame in FilmCaptureMixin instead, with the film time of that render.
 */
public final class Harness {
    private static final String LEVEL_ID = "ss05test";
    private static final double SPAWN_X = 0.5;
    private static final double SPAWN_Z = 0.5;

    private static boolean worldCreateRequested;
    private static boolean placed;
    private static long settleUntilTick = -1;
    private static volatile boolean castRequested;
    private static volatile long castGameTime = -1;
    private static int nextShotIndex;
    private static boolean shotPending;
    private static volatile boolean done;
    private static volatile double groundY;

    private Harness() {
    }

    // ---- The slow state machine: world creation, placement, settling, casting, screenshots. -------------------

    private static long nextStatusLogMillis = 0;

    static void onClientTick(Minecraft mc) {
        if (done) {
            return;
        }

        // No human here to dismiss the "Move with W, A, S and D" tutorial toast or any other.
        mc.options.tutorialStep = TutorialSteps.NONE;
        // nobody is at the keyboard: losing focus (another window) must not pause the game mid-strike
        mc.options.pauseOnLostFocus = false;
        if (mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
        mc.getToastManager().clear();

        if (System.currentTimeMillis() >= nextStatusLogMillis) {
            nextStatusLogMillis = System.currentTimeMillis() + 2000;
            log("status: screen=" + (mc.screen == null ? "null" : mc.screen.getClass().getName())
                + " level=" + (mc.level != null) + " player=" + (mc.player != null)
                + " singleplayerServer=" + (mc.getSingleplayerServer() != null)
                + " worldCreateRequested=" + worldCreateRequested + " placed=" + placed
                + " castRequested=" + castRequested);
        }

        if (shotPending) {
            shotPending = false;
            takeScreenshot(mc, pendingShot);
        }

        if (mc.level == null) {
            if (!worldCreateRequested) {
                // Nothing here to click through a first-run screen (The Shooting Star's GPU warning comes back every
                // time the title screen opens, as a software renderer always fails its check), so the world is created
                // straight from whatever screen is up, once the game has finished loading.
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
        placeCamera(mc);
        // Still "Loading terrain..." (slow with a software renderer): the shots would only show that screen.
        if (mc.screen != null) {
            settleUntilTick = -1;
            return;
        }
        if (settleUntilTick < 0) {
            settleUntilTick = mc.level.getGameTime() + 60;
            return;
        }
        if (mc.level.getGameTime() < settleUntilTick) {
            return;
        }
        // and until the land round the mark has arrived and been built (a slow client is sent its chunks slowly),
        // for four minutes at the most
        if (landWaitSince < 0) {
            landWaitSince = System.currentTimeMillis();
        }
        if (!castRequested && System.currentTimeMillis() - landWaitSince < 240_000L
                && (!landArrived(mc) || !mc.levelRenderer.hasRenderedAllSections())) {
            return;
        }

        if (!castRequested) {
            castRequested = true;
            if ("third".equals(HarnessParams.VIEW)) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            castGameTime = mc.level.getGameTime();
            log("graphics: " + mc.options.graphicsPreset().get() + ", particle layer (Fabulous): " + (mc.levelRenderer.getParticlesTarget() != null));
            castAndMaybeRepositionCamera(mc);
            return;
        }

        checkForShot(mc);
    }

    private static void checkForShot(Minecraft mc) {
        if (done || castGameTime < 0 || mc.level == null || shotPending) {
            return;
        }
        long age = strikeAge();
        if (age < 0) {
            return;
        }
        pressKey(age);
        long[] shots = HarnessParams.SHOTS;
        if (nextShotIndex < shots.length) {
            if (age >= shots[nextShotIndex]) {
                shotPending = true;
                pendingShot = String.format("%05d", shots[nextShotIndex]);
                nextShotIndex++;
            }
            return;
        }
        // the final views: once the strike is over, each from its own spot once everything in view is drawn again
        if (finalView < HarnessParams.FINAL_VIEWS.length) {
            if (finalView < 0) {
                // (a kept moon never ends: keep_moon on)
                if (MoonFx.active().isEmpty() && HalleyFx.active().isEmpty() || MoonFx.kept()) {
                    finalView = 0;
                    finalSince = System.currentTimeMillis();
                    finalTicks = 0;
                    IntegratedServer server = mc.getSingleplayerServer();
                    if (Boolean.getBoolean("ss05.clienttest.protect") && server != null) {
                        server.execute(() -> log("protected block at " + protectedPos() + ": " + server.overworld().getBlockState(protectedPos())));
                    }
                }
                return;
            }
            finalTicks++;
            String view = HarnessParams.FINAL_VIEWS[finalView].trim();
            // menu:<skill id>+<glfw key>+...: those keys pressed for real (through the game's keyboard handler, as a
            // player would) once the menu is open, before its screenshot (1.9.0: the plates' keys against skill keys)
            String[] keys = new String[0];
            if (view.contains("+")) {
                keys = view.substring(view.indexOf('+') + 1).split("\\+");
                view = view.substring(0, view.indexOf('+'));
            }
            if ((view.equals("menu") || view.startsWith("menu:")) && finalTicks == 10) {
                for (String code : keys) {
                    int key = Integer.parseInt(code.trim());
                    pressInMenu(mc, key, org.lwjgl.glfw.GLFW.GLFW_PRESS);
                    pressInMenu(mc, key, org.lwjgl.glfw.GLFW.GLFW_RELEASE);
                    log("pressed key " + key + " in the menu");
                }
            }
            if (view.equals("menu") || view.startsWith("menu:") || view.equals("skills")) {
                // the remote's menu (H), through the caster's own eyes: opened once, filmed once it has opened fully;
                // "skills" scrolls its list to the end first, where Halley and Luna are (with their sliders)
                if (finalTicks == 1) {
                    mc.setCameraEntity(mc.player);
                    // -Dss05.clienttest.select=<skill id>: that skill selected first (e.g. Stellar Convergence's plate)
                    // menu:<skill id> picks that skill for this view (several cards in one run)
                    String select = view.startsWith("menu:") ? view.substring(5) : System.getProperty("ss05.clienttest.select");
                    if (select != null) {
                        cyou.rimuru.rimulib.skill.SkillSet.all().stream().flatMap(set -> set.skills.stream())
                            .filter(skill -> skill.id().equals(select)).findFirst()
                            .ifPresent(cyou.rimuru.rimulib.client.magic.ClientSkills::select);
                    }
                    if (!WhiteSpace.capturesInput()) {
                        WhiteSpace.open(mc);
                    }
                }
                if (view.equals("skills") && finalTicks > 5 && finalTicks % 2 == 0 && WhiteSpace.listScroll() < WhiteSpace.maxScroll()) {
                    WhiteSpace.scroll(-1.0);
                }
                if (finalTicks > 20 && System.currentTimeMillis() - finalSince > (view.equals("skills") ? 7000L : 4000L)) {
                    shotPending = true;
                    pendingShot = "final_" + view.replace(':', '-');
                    finalView++;
                    finalSince = System.currentTimeMillis();
                    finalTicks = 0;
                }
                return;
            }
            if (finalTicks > 20 && mc.levelRenderer.hasRenderedAllSections() || System.currentTimeMillis() - finalSince > 300_000L) {
                shotPending = true;
                pendingShot = "final_" + HarnessParams.FINAL_VIEWS[finalView].trim();
                finalView++;
                finalSince = System.currentTimeMillis();
                finalTicks = 0;
            }
            return;
        }
        done = true;
        log("done");
        if (graphicsBefore != null) {
            mc.options.applyGraphicsPreset(graphicsBefore);
            mc.options.save();
        }
        mc.stop();
    }

    private static java.lang.reflect.Method keyPress;

    /**
     * A key event through the game's own keyboard handler (1.21.11: its keyPress(long, int, KeyEvent) is private, so it
     * is found by its parameter types, which hold in the dev names and in a player's game alike).
     */
    private static void pressInMenu(Minecraft mc, int key, int action) {
        try {
            if (keyPress == null) {
                for (java.lang.reflect.Method m : net.minecraft.client.KeyboardHandler.class.getDeclaredMethods()) {
                    Class<?>[] p = m.getParameterTypes();
                    if (p.length == 3 && p[0] == long.class && p[1] == int.class && p[2] == net.minecraft.client.input.KeyEvent.class) {
                        m.setAccessible(true);
                        keyPress = m;
                        break;
                    }
                }
            }
            if (keyPress == null) {
                log("no keyboard handler method to press keys with");
                return;
            }
            keyPress.invoke(mc.keyboardHandler, mc.getWindow().handle(), action, new net.minecraft.client.input.KeyEvent(key, 0, 0));
        } catch (ReflectiveOperationException | RuntimeException failed) {
            log("couldn't press key " + key + ": " + failed);
        }
    }

    /** The options' graphics mode before {@link #setGraphics} changed it, put back at the end; null: not changed. */
    @org.jetbrains.annotations.Nullable
    private static GraphicsPreset graphicsBefore;

    /** {@link HarnessParams#GRAPHICS}, set before the world is made (the game builds Fabulous graphics' layers as a world loads). */
    private static void setGraphics(Minecraft mc) {
        if (!HarnessParams.GRAPHICS.isEmpty()) {
            // 1.21.11: presets, each setting several options (Fabulous: "improved transparency")
            graphicsBefore = mc.options.graphicsPreset().get();
            mc.options.applyGraphicsPreset(GraphicsPreset.valueOf(HarnessParams.GRAPHICS));
        }
    }

    /** Whether this client has every chunk within {@link HarnessParams#LAND} blocks of the mark. */
    private static boolean landArrived(Minecraft mc) {
        int r = (int) Math.ceil(HarnessParams.LAND / 16.0);
        int cx = (int) Math.floor(SPAWN_X + HarnessParams.DISTANCE) >> 4;
        int cz = (int) Math.floor(SPAWN_Z) >> 4;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                if (!mc.level.getChunkSource().hasChunk(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * How far the strike has got, in ticks: its own clock on this client (the newest running HalleyFx/MoonFx), or -1
     * before it has started; once it is over, carried on from where its effects left off.
     */
    static long strikeAge() {
        int age = -1;
        if (HarnessParams.MOON) {
            for (MoonFx fx : MoonFx.active()) {
                age = fx.age();
                lastMark = fx.plan.target;
            }
        } else {
            for (HalleyFx fx : HalleyFx.active()) {
                age = fx.age();
                lastMark = fx.plan.target;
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
        return lastAge < 0 ? -1 : lastAge + (now - lastAgeAt);
    }

    private static net.minecraft.core.BlockPos protectedPos() {
        return net.minecraft.core.BlockPos.containing(SPAWN_X + HarnessParams.DISTANCE + 6.0, groundY, SPAWN_Z + 6.0);
    }

    private static boolean pressed;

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
                net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(key.saveString()));
                log("pressed " + name + " (" + key.saveString() + ")");
                return;
            }
        }
        log("no key mapping called " + name);
    }

    /** The views that film from a fixed spot use a camera of this client's own (see HarnessParams.camera()). */
    private static void placeCamera(Minecraft mc) {
        if (mc.screen != null) {
            return;
        }
        double[] cam = finalView >= 0 && finalView < HarnessParams.FINAL_VIEWS.length
            ? HarnessParams.camera(HarnessParams.FINAL_VIEWS[finalView]) : HarnessParams.camera();
        if (cam == null) {
            return;
        }
        if (finalView < 0 && CutsceneDirector.active()) {
            // Vanilla hides the local player when a marker owns the camera; the film moves the player's camera itself.
            if (mc.getCameraEntity() != mc.player) {
                mc.setCameraEntity(mc.player);
            }
            mc.options.hideGui = !HarnessParams.HUD;
            return;
        }
        double markX = lastMark != null ? lastMark.x : SPAWN_X + HarnessParams.DISTANCE;
        double markY = lastMark != null ? lastMark.y : groundY;
        double markZ = lastMark != null ? lastMark.z : SPAWN_Z;
        double x = markX + cam[0];
        double y = markY + cam[1];
        double z = markZ + cam[2];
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

    private static long landWaitSince = -1;
    private static long lastAge = -1;
    private static long lastAgeAt;
    private static net.minecraft.world.phys.Vec3 lastMark;
    private static Marker camera;
    private static int finalView = -1;
    private static long finalSince;
    private static int finalTicks;
    private static String pendingShot;

    private static void createWorld(Minecraft mc) {
        try {
            Path savesDir = mc.gameDirectory.toPath().resolve("saves").resolve(LEVEL_ID);
            deleteRecursive(savesDir);
        } catch (IOException e) {
            log("couldn't delete the old test save (continuing anyway): " + e);
        }

        LevelSettings levelSettings = new LevelSettings(LEVEL_ID, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
            new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
        WorldOptions worldOptions = WorldOptions.defaultWithRandomSeed();
        Function<HolderLookup.Provider, WorldDimensions> dimensions = access ->
            world(access, access.lookupOrThrow(Registries.WORLD_PRESET)
                .getOrThrow("normal".equals(HarnessParams.WORLD) ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions());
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
    private static WorldDimensions world(HolderLookup.Provider access, WorldDimensions preset) {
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
            level.getGameRules().set(GameRules.ADVANCE_TIME, false, mcServer);
            level.getGameRules().set(GameRules.ADVANCE_WEATHER, false, mcServer);
            level.setWeatherParameters(Integer.MAX_VALUE, 0, false, false);

            // Force the spawn column loaded so getHeight below is accurate, not a fallback guess.
            level.getChunk(0, 0);
            groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);

            double eyeHeight = Avatar.DEFAULT_EYE_HEIGHT;
            float pitch = (float) Math.toDegrees(Math.atan2(eyeHeight, HarnessParams.DISTANCE));
            player.teleportTo(level, SPAWN_X, groundY, SPAWN_Z, Set.of(), -90f, pitch, true);

            player.setGameMode(GameType.CREATIVE);
            player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.Identifier.fromNamespaceAndPath("shooting_star_demo", "stellar_remote")).map(net.minecraft.core.Holder::value).orElseThrow()));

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
                log("Halley/Luna never attached to the Stellar Remote (StarBridge.problem(): " + StarBridge.problem() + ")");
                return;
            }
            if (Boolean.getBoolean("ss05.clienttest.eat")) {
                eatCheck(level, player);
            }
            // -Dss05.clienttest.protect=true: a protected block (a command block) on the ground near the mark, which the
            // strike must leave where it is (logged as the final views start)
            if (Boolean.getBoolean("ss05.clienttest.protect")) {
                level.setBlockAndUpdate(protectedPos(), net.minecraft.world.level.block.Blocks.COMMAND_BLOCK.defaultBlockState());
                log("placed a protected block at " + protectedPos());
            }
            // -Dss05.clienttest.command=...: cast through a chat command (the operators' /ssa strike) instead of the remote
            String command = System.getProperty("ss05.clienttest.command", "");
            if (!command.isBlank()) {
                // as the player, from the server's own (operator) source: no op list to touch (its API moved in 1.21.9+)
                for (String one : command.split(";")) {
                    String run = one.trim().startsWith("/") ? one.trim().substring(1) : one.trim();
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                        "execute as " + player.getScoreboardName() + " run " + run);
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
        new ItemStack(dev.ss05.halley.content.HalleyContent.MOON_CHEESE_ITEM).finishUsingItem(level, player);
        log("eat moon_cheese: food 5 -> " + player.getFoodData().getFoodLevel() + ", saturation " + player.getFoodData().getSaturationLevel());
        new ItemStack(dev.ss05.halley.content.HalleyContent.MOLTEN_MOON_CHEESE_ITEM).finishUsingItem(level, player);
        MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
        MobEffectInstance might = player.getEffect(dev.ss05.halley.content.HalleyContent.MOLTEN_MIGHT);
        log("eat molten_moon_cheese: maxHealth " + player.getAttributeValue(Attributes.MAX_HEALTH)
            + " health " + player.getHealth()
            + " strength " + (strength == null ? "none" : "amplifier " + strength.getAmplifier() + " for " + strength.getDuration() + " ticks")
            + " molten_might " + (might == null ? "none" : might.getDuration() + " ticks"));
        // a relog, in miniature: save the player and load the data into a fresh player
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        player.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        ServerPlayer reloaded = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "ss05reload"),
            ClientInformation.createDefault());
        ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved);
        reloaded.load(input);
        log("after a save/load: maxHealth " + reloaded.getAttributeValue(Attributes.MAX_HEALTH)
            + " health " + reloaded.getHealth()
            + " strength " + (reloaded.getEffect(MobEffects.STRENGTH) == null ? "none"
                : "amplifier " + reloaded.getEffect(MobEffects.STRENGTH).getAmplifier()));
        // and again after the effects are gone, as if they ran out
        player.removeEffect(dev.ss05.halley.content.HalleyContent.MOLTEN_MIGHT);
        log("after molten_might removed: maxHealth " + player.getAttributeValue(Attributes.MAX_HEALTH));
        new ItemStack(dev.ss05.halley.content.HalleyContent.MOLTEN_MOON_CHEESE_ITEM).finishUsingItem(level, player);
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
        player.teleportTo(level, x, y, z, Set.of(), yaw, pitch, true);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        player.yRotO = yaw;
        player.xRotO = pitch;
        player.yHeadRotO = yaw;
        player.yBodyRotO = yaw;
    }

    /** Keeps view=wide/up honest for the rest of the strike (see {@link #maintainCamera}). */
    static void onServerTick(MinecraftServer server) {
        if (!castRequested || done) {
            return;
        }
        if (!"up".equals(HarnessParams.VIEW)) {
            return;
        }
        if (!(server instanceof IntegratedServer integrated) || server.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        maintainCamera(integrated.overworld(), server.getPlayerList().getPlayers().get(0));
    }

    // ---- Screenshots. ----------------------------------------------------------------------------------------

    private static int lastFilmFrame = -1;

    /** Record the completed frame under its film time. Cast ticks drift during heavy strikes. */
    public static void captureFilmFrame(float partial) {
        if (done || castGameTime < 0 || !HarnessParams.FILM_LOG || !CutsceneDirector.active()) {
            return;
        }
        float seconds = CutsceneDirector.seconds(partial);
        int frame = (int) Math.floor(seconds * 2.0F);
        if (frame != lastFilmFrame) {
            lastFilmFrame = frame;
            takeScreenshot(Minecraft.getInstance(), String.format(java.util.Locale.ROOT, "film_%05.2f", seconds));
        }
    }

    private static void takeScreenshot(Minecraft mc, String name) {
        String fileName = HarnessParams.SKILL + "_" + name + ".png";
        try {
            Screenshot.grab(mc.gameDirectory, fileName, mc.getMainRenderTarget(), 1,
                component -> log("shot " + new File(new File(mc.gameDirectory, "screenshots"), fileName)));
        } catch (Throwable t) {
            log("exception taking screenshot " + name + ": " + t);
        }
    }

    static void log(String message) {
        System.out.println("[SS05CLIENTTEST] " + message);
    }
}
