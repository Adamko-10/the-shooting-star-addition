package dev.ss05.halley.compat.mixin;

import dev.ss05.halley.client.jumbo.JumboHud;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optional (vanilla target): once a frame, just before the GUI, Proxima's sky gate when a shader pack is on (it would
 * be masked in the world pass; ProximaCosmos.renderSkyLate, Fable's review B4), and just after the GUI, JuMBO's HUD
 * line and wave-back educational label ({@link JumboHud#draw}). Forge 1.21.1 has no RenderGuiEvent of its own, so this
 * is where main's RenderGuiEvent.Pre and RenderGuiEvent.Post listeners went.
 */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    private static final String GUI_RENDER =
        "Lnet/minecraft/client/gui/Gui;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V";

    // remap = false: Forge 1.21.1 runs with Mojang (official) names at runtime (see ClientLevelMixin)
    @Inject(method = "render(Lnet/minecraft/client/DeltaTracker;Z)V", at = @At(value = "INVOKE",
        target = GUI_RENDER, remap = false), require = 0, remap = false)
    private void ss05halley$beforeGui(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        ProximaCosmos.renderSkyLate();
    }

    @Inject(method = "render(Lnet/minecraft/client/DeltaTracker;Z)V", at = @At(value = "INVOKE",
        target = GUI_RENDER, shift = At.Shift.AFTER, remap = false), require = 0, remap = false)
    private void ss05halley$afterGui(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        GuiGraphics graphics = new GuiGraphics(minecraft, minecraft.renderBuffers().bufferSource());
        JumboHud.draw(graphics);
        graphics.flush();
    }
}
