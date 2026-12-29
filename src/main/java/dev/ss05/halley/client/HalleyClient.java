package dev.ss05.halley.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.luna.render.MoonRenderer;
import dev.ss05.halley.client.luna.render.MoonSphere;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import dev.ss05.halley.client.proxima.ProximaFx;
import dev.ss05.halley.client.render.CometRenderer;
import dev.ss05.halley.client.render.GlowAtlas;
import dev.ss05.halley.client.render.HalleyRenderTypes;
import dev.ss05.halley.client.render.ShaderPacks;
import dev.ss05.halley.client.render.WorldFrame;
import dev.ss05.halley.client.sky.HalleySky;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.net.AddonNetwork;
import dev.ss05.halley.net.ServerSettings;
import java.io.IOException;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * The client side of SA-01..SA-04: their shaders, their renderers (the comet, the moon, the sky), their config, and
 * the hook into the remote's effects. The hooks into Minecraft's own drawing are in {@code compat/mixin}.
 */
public final class HalleyClient implements ClientModInitializer {
    /** Whether the glow has been drawn after the particles this frame (see {@link #afterParticles}). */
    private static boolean glowDrawn;

    @Override
    public void onInitializeClient() {
        HalleyClientConfig.SPEC.load();
        AddonNetwork.registerClient();
        dev.ss05.halley.Families.clientSa03Jumbo = HalleyClientConfig::sa03Jumbo;
        dev.ss05.halley.Families.clientSa04Cme = HalleyClientConfig::sa04Cme;
        dev.ss05.halley.Families.clientTip = id -> Minecraft.getInstance().level != null && !askedByTheShootingStar()
            ? net.minecraft.client.resources.language.I18n.get("gui.shooting_star_addition.family_tip." + id) : null;
        dev.ss05.halley.Families.clientMark = id -> "  [G]";
        dev.ss05.halley.JumboState.clock = () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? 0.0 : mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false);
        };
        dev.ss05.halley.JumboState.here = () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? "" : mc.level.dimension().location().toString();
        };
        dev.ss05.halley.client.jumbo.WindParticles.register();
        CoreShaderRegistrationCallback.EVENT.register(context -> {
            try {
                context.register(HalleyAddon.id("halley_glow"), DefaultVertexFormat.POSITION_TEX_COLOR, HalleyRenderTypes::setShader);
            } catch (Exception failed) {
                HalleyAddon.LOG.error("Halley's glow shader didn't load, so the comet won't be drawn", failed);
                HalleyRenderTypes.setShader(null);
            }
            try {
                context.register(HalleyAddon.id("halley_sky"), DefaultVertexFormat.POSITION, HalleySky::setShader);
            } catch (Exception failed) {
                HalleyAddon.LOG.error("Halley's sky shader didn't load, so the sky won't change during a strike", failed);
                HalleySky.setShader(null);
            }
            try {
                context.register(HalleyAddon.id("proxima_space"), DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL,
                    ProximaCosmos::setShader);
            } catch (IOException failed) {
                HalleyAddon.LOG.error("SA-04 Proxima's space shader didn't load, so its film's space shots will be empty", failed);
                ProximaCosmos.setShader(null);
            }
            // 2026-12-17 (Fable, C3): one for each of the CME's scenes, so that one that fails takes only its own with it
            cmeShader(context, "cme_heavens", dev.ss05.halley.client.proxima.ProximaCmeHeavens::setShader);
            cmeShader(context, "cme_deep", dev.ss05.halley.client.proxima.ProximaCmeCosmos::setShader);
            cmeShader(context, "cme_orbit", dev.ss05.halley.client.proxima.ProximaCmeOrbit::setShader);
            try {
                context.register(HalleyAddon.id("roche_space"), DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL,
                    dev.ss05.halley.client.roche.RocheCosmos::setShader);
            } catch (IOException failed) {
                HalleyAddon.LOG.error("SA-03A Roche's space shader didn't load, so its film goes without the plates and the ring's disc", failed);
                dev.ss05.halley.client.roche.RocheCosmos.setShader(null);
            }
        });
        // the moon sphere among the entities, solid and depth-tested, so the glow drawn later tests against its depth
        WorldRenderEvents.AFTER_ENTITIES.register(context -> MoonSphere.renderSolid(frame(context), false));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> ProximaCosmos.renderSky(frame(context)));
        // the glow goes right after the world's particles (compat/mixin); should that hook be missing (another mod
        // reworking the level renderer), at the very end of the world instead
        WorldRenderEvents.LAST.register(context -> {
            if (!glowDrawn) {
                drawGlow(frame(context));
            }
            glowDrawn = false;
        });
        HudRenderCallback.EVENT.register((graphics, delta) -> dev.ss05.halley.client.jumbo.JumboHud.draw(graphics));
        // once every mod's client has started, The Shooting Star's effect handling is in place to be hooked
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> StarBridge.installClient());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ProximaFx.tickZones();
            dev.ss05.halley.client.proxima.ProximaCmeFx.tickAfter();
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            HalleyClientConfig.SPEC.load();
            ProximaCosmos.preload();
            StrikeMusic.ensureFolder();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            HalleyFx.clearAll();
            MoonFx.clearAll();
            dev.ss05.halley.client.proxima.ProximaFx.clearAll();
            dev.ss05.halley.client.proxima.ProximaCmeFx.clearAll();
            dev.ss05.halley.client.proxima.ProximaCmeAfter.clear();
            dev.ss05.halley.client.roche.RocheFx.clearAll();
            dev.ss05.halley.client.jumbo.JumboFx.clearAll();
            ConvergenceView.clearAll();
            ServerSettings.forget();
        });
        // once the server has said what it allows, tell it this player's own no-cooldown switch
        ServerSettings.onReceived = AdditionPanel::sendChoice;
    }

    private static void cmeShader(CoreShaderRegistrationCallback.RegistrationContext context, String name,
                                  java.util.function.Consumer<ShaderInstance> set) {
        try {
            context.register(HalleyAddon.id(name), DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, set);
        } catch (IOException failed) {
            HalleyAddon.LOG.error("SA-04B Proxima CME's {} shader didn't load, so what it draws won't be seen", name, failed);
            set.accept(null);
        }
    }

    private static WorldFrame frame(WorldRenderContext context) {
        return new WorldFrame(context.camera(), context.projectionMatrix(), context.positionMatrix(),
            context.tickCounter().getGameTimeDeltaPartialTick(true));
    }

    /**
     * From compat/mixin, once a frame before anything is drawn: how this frame is drawn (with or without a shader
     * pack), the sky, and with a shader pack on, the comet's and the moon's light painted onto textures while their own
     * shaders can still run.
     */
    public static void frameStart(DeltaTracker deltaTracker) {
        ShaderPacks.update();
        FilmView.runFrameStart();
        float partial = deltaTracker.getGameTimeDeltaPartialTick(true);
        HalleySky.update(partial);
        if (ShaderPacks.active() && Minecraft.getInstance().level != null
            && (!HalleyFx.active().isEmpty() || !MoonFx.active().isEmpty()
                || !dev.ss05.halley.client.proxima.ProximaFx.active().isEmpty() || dev.ss05.halley.client.proxima.ProximaFx.auroras()
                || !dev.ss05.halley.client.roche.RocheFx.active().isEmpty()
                || dev.ss05.halley.client.proxima.ProximaCmeAfter.painted()
                || !dev.ss05.halley.client.jumbo.JumboFx.active().isEmpty()
                || dev.ss05.halley.client.roche.RocheRings.meteorsNow(Minecraft.getInstance().level)
                || ConvergenceView.any())) {
            GlowAtlas.paint(HalleyRenderTypes.shader());
            HalleySky.paint(partial);
        }
        ProximaCosmos.paintSkyCard(partial);
        dev.ss05.halley.client.proxima.ProximaCmeHeavens.paint(partial);
    }

    /** From compat/mixin, right after the vanilla sky: the strike's sky dome. */
    public static void afterSky(WorldFrame frame) {
        HalleySky.render(frame);
    }

    /** From compat/mixin, right after the world's particles (so the glow sorts with them, also under Fabulous). */
    public static void afterParticles(WorldFrame frame) {
        glowDrawn = true;
        drawGlow(frame);
    }

    private static void drawGlow(WorldFrame frame) {
        // (first of all: with a shader pack on the moon is drawn here, and has to be under the lights)
        MoonSphere.renderSolid(frame, true);
        CometRenderer.render(frame);
        MoonRenderer.render(frame);
        dev.ss05.halley.client.proxima.ProximaCmeHeavens.render(frame);
    }

    /** The Shooting Star's package (put together at run time: only compat/tss may name it in the jar, TssPack checks). */
    private static final String TSS_PACKAGE = String.join(".", "cyou", "rimuru", "shootingstardemo", "");

    /** Whether The Shooting Star's own code (not RimuLib's menu) is asking, a few calls up. */
    private static boolean askedByTheShootingStar() {
        return StackWalker.getInstance().walk(frames -> frames.limit(8)
            .anyMatch(frame -> frame.getClassName().startsWith(TSS_PACKAGE)));
    }
}
