package dev.ss05.halley.compat.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * JuMBO's night side lights the land red while it is held (2026-12-03, Adam: "the night side lights the land red while
 * held"): before the light map goes to the screen, its sky-lit part is turned red, the more the more sky light (so the land
 * in the open, not caves), as strong as {@link dev.ss05.halley.client.jumbo.JumboFx#landRed} says.
 */
@Mixin(LightTexture.class)
abstract class LightTextureMixin {
    @Shadow(remap = false)
    @Final
    private NativeImage lightPixels;

    @Inject(method = "updateLightTexture(F)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/texture/DynamicTexture;upload()V", remap = false), require = 0, remap = false)
    private void ss05halley$jumboRed(float partialTick, CallbackInfo ci) {
        float red = dev.ss05.halley.client.jumbo.JumboFx.landRed(partialTick);
        if (red <= 0.001F) {
            return;
        }
        for (int sky = 0; sky < 16; sky++) {
            float k = red * sky / 15.0F;
            for (int block = 0; block < 16; block++) {
                int abgr = this.lightPixels.getPixelRGBA(block, sky);
                int r = abgr & 0xFF;
                int g = abgr >> 8 & 0xFF;
                int b = abgr >> 16 & 0xFF;
                // (test 48: the land read as saturated red at night: a little less)
                r = Math.min(255, Math.round(r + (255 - r) * 0.45F * k + 50.0F * k));
                g = Math.round(g * (1.0F - 0.42F * k));
                b = Math.round(b * (1.0F - 0.55F * k));
                this.lightPixels.setPixelRGBA(block, sky, 0xFF000000 | b << 16 | g << 8 | r);
            }
        }
    }
}
