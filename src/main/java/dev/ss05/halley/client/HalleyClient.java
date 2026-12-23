package dev.ss05.halley.client;

import com.mojang.blaze3d.shaders.BlendMode;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ss05.halley.Families;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.jumbo.JumboFx;
import dev.ss05.halley.client.jumbo.JumboHud;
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
import dev.ss05.halley.client.render.HalleyRenderTypes;
import dev.ss05.halley.client.render.ShaderPacks;
import dev.ss05.halley.client.render.WorldFrame;
import dev.ss05.halley.client.roche.RocheCosmos;
import dev.ss05.halley.client.roche.RocheFx;
import dev.ss05.halley.client.roche.RocheRings;
import dev.ss05.halley.client.sky.HalleySky;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.net.ServerSettings;
import dev.ss05.halley.net.SettingsPayload;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.resources.language.I18n;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/**
 * The client side of the SA Series addon: its shaders, its renderers (the comet, the moon, Roche, JuMBO, Proxima and
 * Proxima CME, the sky), its config, and the hook into the remote's effects. The hooks into the world rendering live
 * here and in {@code compat/mixin} (Fabric's own world render events have neither the after-sky nor the after-particles
 * stage).
 */
public final class HalleyClient implements ClientModInitializer {
    /** Whether the after-particles mixin drew the glow this frame (if not, LAST draws it instead). */
    private static boolean glowDrawn;

    /** The Shooting Star's package (put together at run time: only compat/tss may name it in the jar, TssPack checks). */
    private static final String TSS_PACKAGE = String.join(".", "cyou", "rimuru", "shootingstardemo", "");

    @Override
    public void onInitializeClient() {
        HalleyClientConfig.SPEC.load();
        Families.clientSa03Jumbo = HalleyClientConfig::sa03Jumbo;
        Families.clientSa04Cme = HalleyClientConfig::sa04Cme;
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
        Families.clientTip = id -> Minecraft.getInstance().level != null && !askedByTheShootingStar()
            ? I18n.get("gui.shooting_star_addition.family_tip." + id) : null;
        Families.clientMark = id -> "  [G]";
        // JuMBO's held time and departure on this game's world clock (it stops while the game is paused), and in which world
        JumboState.clock = () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? 0.0 : mc.level.getGameTime() + mc.getFrameTime();
        };
        JumboState.here = () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level == null ? "" : mc.level.dimension().location().toString();
        };

        WindParticles.register();

        CoreShaderRegistrationCallback.EVENT.register(context -> {
            try {
                context.register(HalleyAddon.id("halley_glow"), DefaultVertexFormat.POSITION_TEX_COLOR, shader -> {
                    if (shader.blend.isOpaque()) {
                        shader.blend = new BlendMode(GL11.GL_ONE, GL11.GL_ONE, GL14.GL_FUNC_ADD);
                    }
                    HalleyRenderTypes.setShader(shader);
                });
            } catch (Exception failed) {
                HalleyAddon.LOG.error("Halley's glow shader didn't load, so the comet won't be visible", failed);
                HalleyRenderTypes.setShader(null);
            }
            try {
                context.register(HalleyAddon.id("halley_sky"), DefaultVertexFormat.POSITION, shader -> {
                    if (shader.blend.isOpaque()) {
                        shader.blend = new BlendMode(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL14.GL_FUNC_ADD);
                    }
                    HalleySky.setShader(shader);
                });
            } catch (Exception failed) {
                HalleyAddon.LOG.error("Halley's sky shader didn't load, so the sky won't change during a strike", failed);
                HalleySky.setShader(null);
            }
            // Minecraft 1.20.1 applies a core shader's own JSON "blend" when it draws, and a JSON without one means "blending off":
            // the first thing such a shader drew after one of the game's own came out opaque, whatever the code had asked for
            // (a soft disc or a glow as a solid square: the box round Proxima's star in 2.0.0). proxima_space and the three cme_
            // shaders draw solid, added and blended things by turns, so no single blend of their own fits them (Halley's two
            // above each have one). Their JSONs carry the very blend all of the game's own core shaders carry instead: a blend
            // equal to the last one applied is skipped, so the game leaves blending alone and what ProximaCosmos.opaque() /
            // additive() / blended() set is what is drawn.
            try {
                context.register(HalleyAddon.id("proxima_space"), DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, ProximaCosmos::setShader);
            } catch (Exception failed) {
                HalleyAddon.LOG.error("SA-04 Proxima's space shader didn't load, so its film's space shots will be empty", failed);
                ProximaCosmos.setShader(null);
            }
            // 2026-12-17 (Fable, C3): one for each of the CME's scenes, so that one that fails takes only its own with it
            cmeShader(context, "cme_heavens", ProximaCmeHeavens::setShader);
            cmeShader(context, "cme_deep", ProximaCmeCosmos::setShader);
            cmeShader(context, "cme_orbit", ProximaCmeOrbit::setShader);
            try {
                context.register(HalleyAddon.id("roche_space"), DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, RocheCosmos::setShader);
            } catch (Exception failed) {
                HalleyAddon.LOG.error("SA-03A Roche's space shader didn't load, so its film goes without the plates and the ring's disc", failed);
                RocheCosmos.setShader(null);
            }
        });
        // the moon sphere among the entities, solid and depth-tested, so the glow drawn later tests against its depth
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            WorldFrame frame = frame(context);
            if (frame != null) {
                MoonSphere.renderSolid(frame);
            }
        });
        // the glow goes right after the world's particles (compat/mixin); should that hook be missing (another mod
        // reworking the level renderer), at the very end of the world instead
        WorldRenderEvents.LAST.register(context -> {
            WorldFrame frame = glowDrawn ? null : frame(context);
            if (frame != null) {
                drawGlow(frame);
            }
            glowDrawn = false;
        });
        HudRenderCallback.EVENT.register((graphics, tickDelta) -> JumboHud.draw(graphics));
        // once every mod's client has started, The Shooting Star's effect handling is in place to be hooked
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> StarBridge.installClient());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ProximaFx.tickZones();
            ProximaCmeFx.tickAfter();
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            HalleyClientConfig.SPEC.load();
            ProximaCosmos.preload();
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
            ServerSettings.forget();
        });
        // once the server has said what it allows, tell it this player's own no-cooldown switch
        ServerSettings.onReceived = AdditionPanel::sendChoice;
        // the server's settings (client-only receiver, so nothing of this loads on a dedicated server)
        ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.ID, (client, handler, buf, responseSender) -> {
            SettingsPayload payload = SettingsPayload.read(buf);
            client.execute(() -> ServerSettings.received(payload.noCooldown(), payload.survival(), payload.widths()));
        });
        // the same from a 2.0.0 server, without the sizes
        ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.OLD_ID, (client, handler, buf, responseSender) -> {
            SettingsPayload payload = SettingsPayload.readOld(buf);
            client.execute(() -> ServerSettings.received(payload.noCooldown(), payload.survival(), payload.widths()));
        });
    }

    private static void cmeShader(CoreShaderRegistrationCallback.RegistrationContext context, String name,
                                  Consumer<ShaderInstance> set) {
        try {
            context.register(HalleyAddon.id(name), DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, set);
        } catch (Exception failed) {
            HalleyAddon.LOG.error("SA-04B Proxima CME's {} shader didn't load, so what it draws won't be seen", name, failed);
            set.accept(null);
        }
    }

    @Nullable
    private static WorldFrame frame(WorldRenderContext context) {
        PoseStack pose = context.matrixStack();
        return pose == null ? null
            : new WorldFrame(context.camera(), context.projectionMatrix(), new Matrix4f(pose.last().pose()), context.tickDelta());
    }

    /**
     * From compat/mixin, once a frame before anything is drawn: how this frame is drawn (with or without a shader
     * pack), the sky, and with a shader pack on, the comet's and the moon's light painted onto textures while their own
     * shaders can still run.
     */
    public static void frameStart(float partial) {
        ShaderPacks.update();
        FilmView.runFrameStart();
        HalleySky.update(partial);
        if (ShaderPacks.active() && Minecraft.getInstance().level != null
            && (!HalleyFx.active().isEmpty() || !MoonFx.active().isEmpty() || !ProximaFx.active().isEmpty()
                || ProximaFx.auroras() || !RocheFx.active().isEmpty() || ProximaCmeAfter.painted()
                || !JumboFx.active().isEmpty() || RocheRings.meteorsNow(Minecraft.getInstance().level)
                || ConvergenceView.any())) {
            GlowAtlas.paint(HalleyRenderTypes.shader());
            HalleySky.paint(partial);
        }
        // Proxima's gate behind a pack's clouds (1.9.0): painted now, drawn in the sky pass (or nothing this frame)
        ProximaCosmos.paintSkyCard(partial);
        ProximaCmeHeavens.paint(partial);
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
        CometRenderer.render(frame);
        MoonRenderer.render(frame);
        ProximaCosmos.renderSky(frame);
        ProximaCmeHeavens.render(frame);
    }

    /** Whether The Shooting Star's own code (not RimuLib's menu) is asking, a few calls up. */
    private static boolean askedByTheShootingStar() {
        return StackWalker.getInstance().walk(frames -> frames.limit(8)
            .anyMatch(frame -> frame.getClassName().startsWith(TSS_PACKAGE)));
    }
}
