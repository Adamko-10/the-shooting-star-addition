package dev.ss05.halley.compat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * JuMBO's wind pushes the game's clouds east (2026-12-03, Adam: "it should push clouds in a realistic way aswell"; and
 * 2026-12-04, "clouds arent noticeably different"). The clouds' drift comes from the renderer's tick count ({@code ticks},
 * 0.03 blocks WEST a tick: more ticks carry them west), read inside {@code renderClouds} by the game and by Sodium alike (Sodium draws them from the
 * camera, so the first way, moving the camera's x passed in, did nothing with Sodium on). So round each call the count is
 * moved back by as many ticks as {@link dev.ss05.halley.client.jumbo.JumboFx#cloudShift} has carried them east, and put
 * back after (2026-12-04 round 3, Adam: "the clouds are going the wrong way": round 2 moved it on, so they raced west).
 * Shader packs that draw clouds of their own (Complementary's) don't read it, so theirs aren't moved (the storm's own
 * racing scud is drawn for everyone: JumboFx).
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererCloudMixin {
    @Shadow
    private int ticks;

    @Unique
    private int ss05halley$cloudTicks;
    @Unique
    private static boolean ss05halley$told;

    @Inject(method = "renderLevel", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/LevelRenderer;renderClouds(Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V"))
    private void ss05halley$windBefore(CallbackInfo ci) {
        float partial = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        double shift = dev.ss05.halley.client.jumbo.JumboFx.cloudShift(partial);
        this.ss05halley$cloudTicks = (int) Math.round(shift / 0.03);
        if (this.ss05halley$cloudTicks != 0 && !ss05halley$told) {
            ss05halley$told = true;
            dev.ss05.halley.HalleyAddon.LOG.info("SA-03B JuMBO: the wind is carrying the clouds east.");
        }
        this.ticks -= this.ss05halley$cloudTicks;
    }

    /**
     * 2026-12-16 (Fable, L1): near the bald spot JuMBO's push leaves in the clouds they are drawn by
     * {@link dev.ss05.halley.client.jumbo.BaldClouds} instead, the same cloud blocks moved out of the way. Wrapped round the
     * call, so neither the game's drawing nor Sodium's (which is inside it) runs then; with nothing to show they run as ever.
     */
    @WrapOperation(method = "renderLevel", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/LevelRenderer;renderClouds(Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V"))
    private void ss05halley$baldSpot(LevelRenderer renderer, PoseStack pose, Matrix4f frustum, Matrix4f projection, float partial,
                                     double camX, double camY, double camZ, Operation<Void> original) {
        if (dev.ss05.halley.client.roche.RocheFx.filmRides(net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true))) {
            return;
        }
        if (!dev.ss05.halley.client.jumbo.BaldClouds.draw(pose, frustum, projection, this.ticks, partial, camX, camY, camZ)) {
            original.call(renderer, pose, frustum, projection, partial, camX, camY, camZ);
        }
    }

    @Inject(method = "renderLevel", require = 0, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/client/renderer/LevelRenderer;renderClouds(Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V"))
    private void ss05halley$windAfter(CallbackInfo ci) {
        this.ticks += this.ss05halley$cloudTicks;
        this.ss05halley$cloudTicks = 0;
    }
}
