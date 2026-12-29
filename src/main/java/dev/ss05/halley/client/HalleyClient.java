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
import dev.ss05.halley.client.sky.HalleySky;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.net.ServerSettings;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.EventPriority;

/**
 * The client side of SS-05 and SS-06: their shaders, their renderers (the comet, the moon and the sky), and their
 * hook into the remote's effects.
 */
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
        dev.ss05.halley.Families.clientTip = id -> Minecraft.getInstance().level != null && !askedByTheShootingStar()
            ? net.minecraft.client.resources.language.I18n.get("gui.shooting_star_addition.family_tip." + id) : null;
        dev.ss05.halley.Families.clientMark = id -> "  [G]";
        // JuMBO's held time and departure on this game's world clock (it stops while the game is paused), and in which world
        dev.ss05.halley.JumboState.clock = () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? 0.0 : mc.level.getGameTime() + mc.getPartialTick();
        };
        dev.ss05.halley.JumboState.here = () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? "" : mc.level.dimension().location().toString();
        };
        modBus.addListener(HalleyClient::registerShaders);
        modBus.addListener(dev.ss05.halley.client.jumbo.WindParticles::register);
        MinecraftForge.EVENT_BUS.addListener(CometRenderer::render);
        MinecraftForge.EVENT_BUS.addListener(MoonRenderer::render);
        // (first of all: with a shader pack on it is drawn at the stage of the lights, and has to be under them)
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, MoonSphere::renderSolid);
        MinecraftForge.EVENT_BUS.addListener(HalleyClient::frameStart);
        // Proxima's hot bowls shimmer and hum after their strikes, and CME's after-effects tick too.
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                ProximaFx.tickZones();
                dev.ss05.halley.client.proxima.ProximaCmeFx.tickAfter();
            }
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (TickEvent.RenderTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                FilmPanels.endOfFrame();
            }
        });
        MinecraftForge.EVENT_BUS.addListener(HalleySky::render);
        MinecraftForge.EVENT_BUS.addListener(ProximaCosmos::renderSky);
        // 2026-12-17 (Fable, C3): the CME's star, gate, pillar and wave; what it leaves; its storm
        MinecraftForge.EVENT_BUS.addListener(dev.ss05.halley.client.proxima.ProximaCmeHeavens::render);
        // with a shader pack on, Proxima's sky gate is drawn here, before the GUI (Fable's review, B4)
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderGuiEvent.Pre event) -> ProximaCosmos.renderSkyLate());
        MinecraftForge.EVENT_BUS.addListener(HalleySky::fog);
        // 2.0.0: JuMBO's dust storm while its wind is full, and its line on screen while it is frozen
        MinecraftForge.EVENT_BUS.addListener(dev.ss05.halley.client.jumbo.JumboFx::fogColor);
        // Roche's ring: the fog dims with the land in its shadow
        MinecraftForge.EVENT_BUS.addListener(dev.ss05.halley.client.roche.RocheRings::fog);
        MinecraftForge.EVENT_BUS.addListener(dev.ss05.halley.client.jumbo.JumboFx::fogDistance);
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderGuiEvent.Post event) ->
            dev.ss05.halley.client.jumbo.JumboHud.draw(event.getGuiGraphics()));
        // Load Proxima's Earth textures before the film needs them.
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> ProximaCosmos.preload());
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> StrikeMusic.ensureFolder());
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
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
     *
     * <p>Forge 1.20.1 has no {@code RenderFrameEvent.Pre}: {@code TickEvent.RenderTickEvent} fires twice a frame
     * (before and after rendering), so this only runs on the {@code START} phase, which lands at the same point.
     */
    private static void frameStart(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        ShaderPacks.update();
        // Stellar Convergence's film: what this frame shows (before the sky's look and anything painted for it)
        FilmView.runFrameStart();
        HalleySky.update(event);
        if (ShaderPacks.active() && Minecraft.getInstance().level != null
            && (!HalleyFx.active().isEmpty() || !MoonFx.active().isEmpty()
                || !ProximaFx.active().isEmpty() || ProximaFx.auroras()
                || !dev.ss05.halley.client.roche.RocheFx.active().isEmpty()
                || dev.ss05.halley.client.proxima.ProximaCmeAfter.painted()
                || !dev.ss05.halley.client.jumbo.JumboFx.active().isEmpty()
                || dev.ss05.halley.client.roche.RocheRings.meteorsNow(Minecraft.getInstance().level)
                || ConvergenceView.any())) {
            GlowAtlas.paint(HalleyRenderTypes.shader());
            HalleySky.paint(event.renderTickTime);
        }
        // Proxima's gate behind a pack's clouds (1.9.0): painted now, drawn in the sky pass (or nothing this frame)
        ProximaCosmos.paintSkyCard(event.renderTickTime);
        dev.ss05.halley.client.proxima.ProximaCmeHeavens.paint(event.renderTickTime);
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
        // Minecraft 1.20.1 applies a core shader's own JSON "blend" when it draws, and a JSON without one means "blending off":
        // the first thing such a shader drew after one of the game's own came out opaque, whatever the code had asked for
        // (a soft disc or a glow as a solid square: the box round Proxima's star in 2.0.0). proxima_space and the three cme_
        // shaders draw solid, added and blended things by turns, so no single blend of their own fits them. Their JSONs carry
        // the very blend all of the game's own core shaders carry instead: a blend equal to the last one applied is skipped,
        // so the game leaves blending alone and what ProximaCosmos.opaque() / additive() / blended() set is what is drawn.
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
