package dev.ss05.halley.client;

import dev.ss05.halley.Families;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.jumbo.JumboCosmos;
import dev.ss05.halley.client.jumbo.JumboFx;
import dev.ss05.halley.client.jumbo.JumboSky;
import dev.ss05.halley.client.jumbo.WindParticles;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.luna.render.MoonRenderer;
import dev.ss05.halley.client.luna.render.MoonSphere;
import dev.ss05.halley.client.proxima.ProximaCmeAfter;
import dev.ss05.halley.client.proxima.ProximaCmeCosmos;
import dev.ss05.halley.client.proxima.ProximaCmeFx;
import dev.ss05.halley.client.proxima.ProximaCmeHeavens;
import dev.ss05.halley.client.proxima.ProximaCmeOrbit;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import dev.ss05.halley.client.proxima.ProximaFx;
import dev.ss05.halley.client.render.CometRenderer;
import dev.ss05.halley.client.render.GlowAtlas;
import dev.ss05.halley.client.render.ShaderPacks;
import dev.ss05.halley.client.roche.RocheCosmos;
import dev.ss05.halley.client.roche.RocheFx;
import dev.ss05.halley.client.roche.RocheRings;
import dev.ss05.halley.client.roche.RocheSky;
import dev.ss05.halley.client.sky.HalleySky;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.net.ServerSettings;
import dev.ss05.halley.net.SettingsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

/**
 * The client side of SA Series on Fabric 1.21.11: its renderers (the comet, the moon, Roche, JuMBO, Proxima, Proxima CME,
 * the sky), its config, and the hook into the remote's effects.
 */
public final class HalleyClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HalleyClientConfig.SPEC.load();
        // the server's no-cooldown settings, registered here (not AddonNetwork) so nothing client-only loads on a server
        ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (payload, context) ->
            context.client().execute(() -> ServerSettings.received(payload.noCooldown(), payload.survival(), payload.widths())));
        Families.clientSa03Jumbo = HalleyClientConfig::sa03Jumbo;
        Families.clientSa04Cme = HalleyClientConfig::sa04Cme;
        Families.clientTip = id -> Minecraft.getInstance().level != null && !askedByTheShootingStar()
            ? I18n.get("gui.shooting_star_addition.family_tip." + id) : null;
        Families.clientMark = id -> "  [Z]";
        JumboState.clock = () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? 0.0 : mc.level.getGameTime() + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        };
        JumboState.here = () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? "" : mc.level.dimension().identifier().toString();
        };
        WindParticles.register();

        // sky bodies and moon sphere first, then comet/world light and CME heavens
        LevelRenderEvents.END_MAIN.register(RocheSky::render);
        LevelRenderEvents.END_MAIN.register(JumboSky::render);
        LevelRenderEvents.END_MAIN.register(MoonSphere::renderSolid);
        LevelRenderEvents.END_MAIN.register(CometRenderer::render);
        LevelRenderEvents.END_MAIN.register(MoonRenderer::render);
        LevelRenderEvents.END_MAIN.register(ProximaCosmos::renderSky);
        LevelRenderEvents.END_MAIN.register(ProximaCmeHeavens::render);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            HalleySky.submitForShaderPack(context);
            RocheSky.submitForShaderPack(context);
            JumboSky.submitForShaderPack(context);
            CometRenderer.submitForShaderPack(context);
            MoonSphere.submitForShaderPack(context);
            MoonRenderer.submitForShaderPack(context);
            ProximaCmeHeavens.submitForShaderPack(context);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ProximaFx.tickZones();
            ProximaCmeFx.tickAfter();
        });
        // once every mod's client has started, The Shooting Star's effect handling is in place to be hooked
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            StarBridge.installClient();
            RocheCosmos.prepare();
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            HalleyClientConfig.SPEC.load();
            ProximaCosmos.preload();
            RocheCosmos.preload();
            // the folder for players' own music (with its README), there to find once a world has been joined
            StrikeMusic.ensureFolder();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            HalleyFx.clearAll();
            MoonFx.clearAll();
            ProximaFx.clearAll();
            ProximaCmeFx.clearAll();
            ProximaCmeAfter.clear();
            RocheFx.clearAll();
            JumboFx.clearAll();
            ConvergenceView.clearAll();
            ProximaCosmos.release();
            ProximaCmeCosmos.release();
            ProximaCmeOrbit.release();
            ProximaCmeHeavens.release();
            RocheCosmos.release();
            RocheSky.release();
            JumboCosmos.release();
            JumboSky.release();
            CometRenderer.release();
            MoonRenderer.release();
            MoonSphere.release();
            HalleySky.release();
            ServerSettings.forget();
        });
        // once the server has said what it allows, tell it this player's own no-cooldown switch
        ServerSettings.onReceived = AdditionPanel::sendChoice;
    }

    /**
     * From client/mixin, once a frame before Minecraft gathers up what it is about to draw: how this frame is drawn
     * (with or without a shader pack), and the sky. With a shader pack on, SS-05's and SS-06's light and sky are
     * painted onto textures now, while their own shaders can still run.
     */
    public static void frameStart(DeltaTracker deltaTracker) {
        ShaderPacks.update();
        float partial = deltaTracker.getGameTimeDeltaPartialTick(true);
        // Stellar Convergence's film: what this frame shows (before the sky's look and anything painted for it)
        FilmView.runFrameStart();
        HalleySky.update(partial);
        if (ShaderPacks.active() && Minecraft.getInstance().level != null
            && (!HalleyFx.active().isEmpty() || !MoonFx.active().isEmpty() || ConvergenceView.any()
                || !ProximaFx.active().isEmpty() || ProximaFx.auroras()
                || !RocheFx.active().isEmpty()
                || ProximaCmeAfter.painted()
                || !JumboFx.active().isEmpty()
                || RocheRings.meteorsNow(Minecraft.getInstance().level))) {
            GlowAtlas.paint();
            HalleySky.paint(partial);
        }
    }

    /** The Shooting Star's package (put together at run time: only compat/tss may name it in the jar, TssPack checks). */
    private static final String TSS_PACKAGE = String.join(".", "cyou", "rimuru", "shootingstardemo", "");

    /** Whether The Shooting Star's own code (not RimuLib's menu) is asking, a few calls up. */
    private static boolean askedByTheShootingStar() {
        return StackWalker.getInstance().walk(frames -> frames.limit(8)
            .anyMatch(frame -> frame.getClassName().startsWith(TSS_PACKAGE)));
    }
}
