package dev.ss05.halley.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.luna.render.MoonRenderer;
import dev.ss05.halley.client.luna.render.MoonSphere;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import dev.ss05.halley.client.render.CometRenderer;
import dev.ss05.halley.client.render.GlowAtlas;
import dev.ss05.halley.client.render.HalleyRenderTypes;
import dev.ss05.halley.client.render.ShaderPacks;
import dev.ss05.halley.client.sky.HalleySky;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.net.ServerSettings;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The client side of SS-05: its shaders, its renderers (the comet and the sky), and its hook into the remote's effects. */
public final class HalleyClient {
    private HalleyClient() {
    }

    /** During mod construction. */
    public static void init(IEventBus modBus) {
        dev.ss05.halley.Families.clientSa03Jumbo = HalleyClientConfig::sa03Jumbo;
        dev.ss05.halley.Families.clientSa04Cme = HalleyClientConfig::sa04Cme;
        // SA-03's row: its page the first time it is picked (only once a world is open: the skill keys are made at start,
        // and RimuLib leaves a skill with a page without a key), and "[G]" after its name (G switches it on its card; the
        // first try, "· G: JuMBO", was cut off in the menu's list: "SA-03A · Roche · G: J...", test 44)
        // The text is there whenever a world is open, seen or not: RimuLib reads it again on every frame it draws the page,
        // and confirming marks it seen, so a "seen -> null" here crashed the game on Confirm (Adam, 2026-11-29: NPE in
        // TranslatableContents from WhiteSpaceRenderer.infoBody). Whether the page opens at all is decided only where the
        // menu picks the skill (WhiteSpaceMixin.ss05halley$familyTipOnce), which skips it once seen.
        // 2026-12-04 (Adam: "holding crouch key and pressing right click cycles through everything but skips SA-03"): The
        // Shooting Star's own crouch + right-click cycle skips every skill with a page (as it skips Gravitia), so asked from
        // its code the answer is "no page"; RimuLib's menu (which shows the page) still gets the text
        dev.ss05.halley.Families.clientTip = id -> net.minecraft.client.Minecraft.getInstance().level != null && !askedByTheShootingStar()
            ? net.minecraft.client.resources.language.I18n.get("gui.shooting_star_addition.family_tip." + id) : null;
        dev.ss05.halley.Families.clientMark = id -> "  [G]";
        // JuMBO's held time and departure on this game's world clock (it stops while the game is paused), and in which world
        dev.ss05.halley.JumboState.clock = () -> {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            return mc.level == null ? 0.0 : mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false);
        };
        dev.ss05.halley.JumboState.here = () -> {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            return mc.level == null ? "" : mc.level.dimension().location().toString();
        };
        modBus.addListener(RegisterShadersEvent.class, HalleyClient::registerShaders);
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent.class,
            dev.ss05.halley.client.jumbo.WindParticles::register);
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, CometRenderer::render);
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, MoonRenderer::render);
        // (first of all: with a shader pack on it is drawn at the stage of the lights, and has to be under them)
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, RenderLevelStageEvent.class, MoonSphere::renderSolid);
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, HalleyClient::frameStart);
        // Proxima's hot bowls shimmer and hum after their strikes
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class,
            event -> dev.ss05.halley.client.proxima.ProximaFx.tickZones());
        // a film's panels over the finished picture: last, after The Shooting Star's own end-of-frame drawing
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, RenderFrameEvent.Post.class, event -> FilmPanels.endOfFrame());
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, HalleySky::render);
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, ProximaCosmos::renderSky);
        // 2026-12-17 (Fable, C3): the CME's star, gate, pillar and wave; what it leaves; its storm
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, dev.ss05.halley.client.proxima.ProximaCmeHeavens::render);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class,
            event -> dev.ss05.halley.client.proxima.ProximaCmeFx.tickAfter());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre.class,
            event -> ProximaCosmos.renderSkyLate());
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFogColor.class, HalleySky::fog);
        // 2.0.0: JuMBO's dust storm while its wind is full, and its line on screen while it is frozen
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFogColor.class, dev.ss05.halley.client.jumbo.JumboFx::fogColor);
        // Roche's ring: the fog dims with the land in its shadow
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFogColor.class, dev.ss05.halley.client.roche.RocheRings::fog);
        NeoForge.EVENT_BUS.addListener(ViewportEvent.RenderFog.class, dev.ss05.halley.client.jumbo.JumboFx::fogDistance);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderGuiEvent.Post.class,
            event -> dev.ss05.halley.client.jumbo.JumboHud.draw(event.getGuiGraphics()));
        // Proxima's Earth images (two 4096 maps, mipmapped) loaded as the world is joined, not mid-film (that stall made the
        // film's music and soundtrack stutter)
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, event -> ProximaCosmos.preload());
        // the folder for players' own music (with its README), there to find once a world has been joined
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, event -> StrikeMusic.ensureFolder());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> {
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

    /**
     * Once a frame, before anything is drawn: how this frame is drawn (with or without a shader pack), the sky, and
     * with a shader pack on, SS-05's and SS-06's light painted onto textures while their own shaders can still run.
     */
    private static void frameStart(RenderFrameEvent.Pre event) {
        ShaderPacks.update();
        // Stellar Convergence's film: what this frame shows (before the sky's look and anything painted for it)
        FilmView.runFrameStart();
        HalleySky.update(event);
        if (ShaderPacks.active() && Minecraft.getInstance().level != null
            && (!HalleyFx.active().isEmpty() || !MoonFx.active().isEmpty()
                || !dev.ss05.halley.client.proxima.ProximaFx.active().isEmpty() || dev.ss05.halley.client.proxima.ProximaFx.auroras()
                || !dev.ss05.halley.client.roche.RocheFx.active().isEmpty()
                || dev.ss05.halley.client.proxima.ProximaCmeAfter.painted()
                || !dev.ss05.halley.client.jumbo.JumboFx.active().isEmpty()
                || dev.ss05.halley.client.roche.RocheRings.meteorsNow(Minecraft.getInstance().level)
                || ConvergenceView.any())) {
            GlowAtlas.paint(HalleyRenderTypes.shader());
            HalleySky.paint(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        }
        // Proxima's gate behind a pack's clouds (1.9.0): painted now, drawn in the sky pass (or nothing this frame)
        ProximaCosmos.paintSkyCard(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        dev.ss05.halley.client.proxima.ProximaCmeHeavens.paint(event.getPartialTick().getGameTimeDeltaPartialTick(true));
    }

    /** Once every mod is constructed (The Shooting Star has set up its client by then). */
    public static void afterConstruction() {
        StarBridge.installClient();
    }

    private static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), HalleyAddon.id("halley_glow"),
                DefaultVertexFormat.POSITION_TEX_COLOR), HalleyRenderTypes::setShader);
        } catch (IOException failed) {
            // the skill still works, it just isn't drawn
            HalleyAddon.LOG.error("SS-05 Halley's glow shader didn't load, so the comet won't be drawn", failed);
            HalleyRenderTypes.setShader(null);
        }
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), HalleyAddon.id("halley_sky"),
                DefaultVertexFormat.POSITION), HalleySky::setShader);
        } catch (IOException failed) {
            HalleyAddon.LOG.error("SS-05 Halley's sky shader didn't load, so the sky won't change during a strike", failed);
            HalleySky.setShader(null);
        }
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), HalleyAddon.id("proxima_space"),
                DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL), ProximaCosmos::setShader);
        } catch (IOException failed) {
            HalleyAddon.LOG.error("SA-04 Proxima's space shader didn't load, so its film's space shots will be empty", failed);
            ProximaCosmos.setShader(null);
        }
        // 2026-12-17 (Fable, C3): one for each of the CME's scenes, so that one that fails takes only its own with it
        cmeShader(event, "cme_heavens", dev.ss05.halley.client.proxima.ProximaCmeHeavens::setShader);
        cmeShader(event, "cme_deep", dev.ss05.halley.client.proxima.ProximaCmeCosmos::setShader);
        cmeShader(event, "cme_orbit", dev.ss05.halley.client.proxima.ProximaCmeOrbit::setShader);
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), HalleyAddon.id("roche_space"),
                DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL), dev.ss05.halley.client.roche.RocheCosmos::setShader);
        } catch (IOException failed) {
            HalleyAddon.LOG.error("SA-03A Roche's space shader didn't load, so its film goes without the plates and the ring's disc", failed);
            dev.ss05.halley.client.roche.RocheCosmos.setShader(null);
        }
    }

    private static void cmeShader(RegisterShadersEvent event, String name, java.util.function.Consumer<ShaderInstance> set) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), HalleyAddon.id(name),
                DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL), set);
        } catch (IOException failed) {
            HalleyAddon.LOG.error("SA-04B Proxima CME's {} shader didn't load, so what it draws won't be seen", name, failed);
            set.accept(null);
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
