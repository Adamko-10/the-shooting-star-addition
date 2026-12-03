package dev.ss05.halley.compat.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * JuMBO's wind pushes the game's clouds east (2026-12-03, Adam: "it should push clouds in a realistic way aswell"): the
 * clouds are drawn from the camera's x, so reading it that much further west moves the whole layer east by
 * {@link dev.ss05.halley.client.jumbo.JumboFx#cloudShift}, which speeds up and slows with the wind. Shader packs that draw
 * clouds of their own (Complementary's) don't use this, so theirs aren't moved.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererCloudMixin {
    @ModifyVariable(method = "renderClouds", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private double ss05halley$windCamX(double camX) {
        float partial = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        return camX - dev.ss05.halley.client.jumbo.JumboFx.cloudShift(partial);
    }
}
