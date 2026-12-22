package dev.ss05.halley;

import com.mojang.logging.LogUtils;
import dev.ss05.halley.client.HalleyClient;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.content.HalleyContent;
import dev.ss05.halley.net.AddonNetwork;
import dev.ss05.halley.world.MoonStrike;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLConstructModEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

/**
 * The Shooting Star Addition: SA Series — an unofficial addon for The Shooting Star. Adds SA-01 · Halley, SA-02 · Luna,
 * SA-04 · Proxima and SA-00 · Stellar Convergence to the Stellar Remote (the code's "SS-05"/"SS-06"/"moon" names are
 * the old codenames).
 *
 * <p>Where things live:
 * <ul>
 *   <li>{@code compat/tss/}  — the ONLY code that touches The Shooting Star (and RimuLib's internals). When either
 *       updates, start there.</li>
 *   <li>{@link HalleyConfig}, {@link MoonConfig}, {@link ProximaConfig} — every number you might want to tune (written
 *       to config/shooting_star_addition-common.toml).</li>
 *   <li>{@link HalleyClientConfig} — how it looks on each player's screen and their switches in the remote's menu
 *       (config/shooting_star_addition-client.toml).</li>
 *   <li>{@link HalleyPlan}, {@link MoonPlan}, {@link ProximaPlan} — each skill's timeline and shape, shared by the server
 *       and the client film.</li>
 *   <li>{@code world/} — what the strikes do to the world (server side).</li>
 *   <li>{@code client/} — what they look and sound like (client side).</li>
 * </ul>
 *
 * <p>The server tick below runs the spells ({@code StarBridge.tick}), then the work each strike leaves behind (Luna's
 * leftover land, Proxima's land and radiation zones), then the random flares. Each of those catches its own failures
 * (one bad item is logged and dropped), so a broken strike can never stop the server.
 */
@Mod(HalleyAddon.MOD_ID)
public final class HalleyAddon {
    public static final String MOD_ID = "shooting_star_addition";
    public static final Logger LOG = LogUtils.getLogger();

    public HalleyAddon() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        Dist dist = FMLEnvironment.dist;

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, HalleyConfig.SPEC);
        dev.ss05.halley.world.JumboStrike.registerRule();
        HalleyContent.register(modBus);
        AddonNetwork.register(modBus);
        // 1.9.0's bigger Halley for files that still hold 1.8's sizes untouched
        modBus.addListener((ModConfigEvent.Loading event) -> {
            if (event.getConfig().getSpec() == HalleyConfig.SPEC) {
                HalleyConfig.upgrade();
            }
        });
        // the no-cooldown settings, to every player whenever the config file changes
        modBus.addListener((ModConfigEvent.Reloading event) -> {
            if (event.getConfig().getSpec() == HalleyConfig.SPEC && ServerLifecycleHooks.getCurrentServer() != null) {
                ServerLifecycleHooks.getCurrentServer().execute(() -> AddonNetwork.sendSettingsToAll(ServerLifecycleHooks.getCurrentServer()));
            }
        });

        // Mods are constructed in parallel. Hooking into The Shooting Star waits until every mod has been
        // constructed (the deferred queue runs on the main thread), but still runs before key bindings are
        // registered, so our skills get their own keys like the remote's own.
        modBus.addListener((FMLConstructModEvent event) -> event.enqueueWork(() -> {
            StarBridge.install();
            if (dist.isClient()) {
                HalleyClient.afterConstruction();
            }
        }));

        if (dist.isClient()) {
            ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, HalleyClientConfig.SPEC);
            HalleyClient.init(modBus);
        }

        MinecraftForge.EVENT_BUS.addListener(HalleyAddon::warnIfDetached);
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                AddonNetwork.sendSettings(player);
                NoCooldown.greet(player);
                dev.ss05.halley.world.JumboStrike.joined(player);
                dev.ss05.halley.world.BaldSky.tell(player);
                dev.ss05.halley.world.ProximaCmeSky.tell(player);
                dev.ss05.halley.world.RocheRingSky.tell(player);
                dev.ss05.halley.world.RocheStrike.joined(player);
            }
        });
        // 2026-12-16 (Fable, L1): each world has its own bald spot in the clouds, or none
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                StarBridge.changedWorld(player);
                // JuMBO's state again: a client decides on the push's effect when this packet comes, and one that was in
                // another world when REPEL was pressed had put it aside
                dev.ss05.halley.world.JumboStrike.joined(player);
                dev.ss05.halley.world.BaldSky.tell(player);
                // 2026-12-17 (Fable, C3): and what a CME left in its sky
                dev.ss05.halley.world.ProximaCmeSky.tell(player);
                dev.ss05.halley.world.RocheRingSky.tell(player);
            }
        });
        // (dying in one world and waking in another is not a change of world to the game)
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                dev.ss05.halley.world.JumboStrike.joined(player);
                dev.ss05.halley.world.BaldSky.tell(player);
                dev.ss05.halley.world.ProximaCmeSky.tell(player);
                dev.ss05.halley.world.RocheRingSky.tell(player);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                var server = ServerLifecycleHooks.getCurrentServer();
                StarBridge.tick(server);
                MoonStrike.tickLingering();
                dev.ss05.halley.world.ProximaStrike.tickLingering(server);
                dev.ss05.halley.world.ProximaCmeStrike.tickLingering(server);
                dev.ss05.halley.world.RocheStrike.tickLingering(server);
                dev.ss05.halley.world.JumboStrike.tickLingering(server);
                try {
                    dev.ss05.halley.world.SolarFlares.tick(server);
                } catch (RuntimeException | LinkageError failed) {
                    // random flares are a side feature: never let one stop the server
                    LOG.error("A random solar flare failed", failed);
                }
            }
        });
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> StarBridge.registerCommands(event.getDispatcher()));
        // (round 5: before the worlds are saved, JuMBO's sea is put back as it was)
        MinecraftForge.EVENT_BUS.addListener((ServerStoppingEvent event) ->
            dev.ss05.halley.world.JumboStrike.serverStopping());
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            StarBridge.clear();
            MoonStrike.clearLingering();
            dev.ss05.halley.world.ProximaStrike.clearLingering();
            dev.ss05.halley.world.ProximaCmeStrike.clearLingering();
            dev.ss05.halley.world.RocheStrike.clearLingering();
            dev.ss05.halley.world.JumboStrike.clearLingering();
            dev.ss05.halley.world.SolarFlares.clear();
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                NoCooldown.forget(player);
                Evac.forget(player);
                EpicMode.forget(player);
                dev.ss05.halley.Families.forget(player);
                StellarQuartet.forget(player);
            }
        });
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    /** If The Shooting Star changed under us, say so in chat instead of failing silently. */
    private static void warnIfDetached(PlayerEvent.PlayerLoggedInEvent event) {
        if (!StarBridge.installed() && event.getEntity() instanceof ServerPlayer player && player.hasPermissions(2)) {
            player.sendSystemMessage(Component.literal("[SA Series] Halley and Luna couldn't attach to The Shooting Star ("
                    + StarBridge.problem() + "). The skill is disabled until the addon is updated for this version - see the log.")
                .withStyle(ChatFormatting.RED));
        }
    }
}
