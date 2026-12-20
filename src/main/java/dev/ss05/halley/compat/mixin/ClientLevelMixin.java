package dev.ss05.halley.compat.mixin;

import dev.ss05.halley.client.sky.HalleySky;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Optional (vanilla target, very unlikely to move): under SS-05's dark sky the land's daylight dims and the clouds
 * darken. Without it the sky still changes; the land just stays as bright as the time of day makes it.
 */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    // remap = false: Forge 1.21.1 runs with Mojang (official) names at runtime, so there is no obfuscation mapping
    // for the Mixin annotation processor to look these vanilla targets up in - treat the names as final already.
    @Inject(method = "getSkyDarken(F)F", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void ss05halley$darkenLand(float partialTick, CallbackInfoReturnable<Float> cir) {
        float vanilla = cir.getReturnValueF();
        float darkened = HalleySky.skyDarken(vanilla);
        // Roche's ring: the land in its shadow while the sun is behind it
        float shade = dev.ss05.halley.client.roche.RocheRings.shade((ClientLevel) (Object) this, partialTick);
        if (shade > 0.0F) {
            darkened *= 1.0F - 0.55F * shade;
        }
        // JuMBO pushed away (2026-12-16, L1): the wind-up dims the land, the sky and the clouds
        float windUp = dev.ss05.halley.client.jumbo.JumboFx.windUpDim();
        if (windUp > 0.0F) {
            darkened *= 1.0F - 0.6F * windUp;
        }
        if (darkened != vanilla) {
            cir.setReturnValue(darkened);
        }
    }

    @Inject(method = "getSkyColor(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void ss05halley$ringShadowSky(Vec3 camera, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        float shade = dev.ss05.halley.client.roche.RocheRings.shade((ClientLevel) (Object) this, partialTick);
        if (shade > 0.0F) {
            Vec3 c = cir.getReturnValue();
            cir.setReturnValue(new Vec3(c.x * (1.0 - 0.5 * shade), c.y * (1.0 - 0.45 * shade), c.z * (1.0 - 0.3 * shade)));
        }
        float windUp = dev.ss05.halley.client.jumbo.JumboFx.windUpDim();
        if (windUp > 0.0F) {
            cir.setReturnValue(cir.getReturnValue().scale(1.0 - windUp));
        }
    }

    @Inject(method = "getCloudColor(F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void ss05halley$darkenClouds(float partialTick, CallbackInfoReturnable<Vec3> cir) {
        Vec3 vanilla = cir.getReturnValue();
        Vec3 changed = HalleySky.cloudColor(vanilla);
        float shade = dev.ss05.halley.client.roche.RocheRings.shade((ClientLevel) (Object) this, partialTick);
        if (shade > 0.0F) {
            changed = changed.scale(1.0 - 0.45 * shade);
        }
        float windUp = dev.ss05.halley.client.jumbo.JumboFx.windUpDim();
        if (windUp > 0.0F) {
            changed = changed.scale(1.0 - 0.9 * windUp);
        }
        if (changed != vanilla) {
            cir.setReturnValue(changed);
        }
    }
}
