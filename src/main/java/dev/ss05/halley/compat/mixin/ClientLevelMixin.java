package dev.ss05.halley.compat.mixin;

import dev.ss05.halley.client.roche.RocheBurst;
import dev.ss05.halley.client.sky.HalleySky;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Optional (vanilla target, very unlikely to move): under SS-05's dark sky the land's daylight dims and the clouds
 * darken. Without it the sky still changes; the land just stays as bright as the time of day makes it. Roche's break-up does
 * the opposite for half a second ({@link RocheBurst#daylight}): cold daylight, whatever the time.
 */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    // remap = false: Forge 1.21.1 runs with Mojang (official) names at runtime, so there is no obfuscation mapping
    // for the Mixin annotation processor to look these vanilla targets up in - treat the names as final already.
    @Inject(method = "getSkyDarken(F)F", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void ss05halley$darkenLand(float partialTick, CallbackInfoReturnable<Float> cir) {
        float vanilla = cir.getReturnValueF();
        // Roche's ring at night: a little of its light on the land (0.2 is the game's darkest night, 1 its day)
        float ring = vanilla < 0.99F ? dev.ss05.halley.client.roche.RocheRings.glow((ClientLevel) (Object) this, partialTick) : 0.0F;
        float darkened = HalleySky.skyDarken(ring > 0.0F ? vanilla + 0.07F * ring * Mth.clamp((1.0F - vanilla) / 0.8F, 0.0F, 1.0F) : vanilla);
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
        float daylight = RocheBurst.daylight((ClientLevel) (Object) this, partialTick);
        if (daylight > 0.0F) {
            darkened = Mth.lerp(daylight, darkened, Math.max(darkened, 1.0F));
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
        float daylight = RocheBurst.daylight((ClientLevel) (Object) this, partialTick);
        if (daylight > 0.0F) {
            cir.setReturnValue(cir.getReturnValue().lerp(RocheBurst.SKY, daylight));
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
        float daylight = RocheBurst.daylight((ClientLevel) (Object) this, partialTick);
        if (daylight > 0.0F) {
            changed = changed.lerp(new Vec3(1.0, 1.0, 1.0), daylight);
        }
        if (changed != vanilla) {
            cir.setReturnValue(changed);
        }
    }

    /** No stars in that daylight. */
    @Inject(method = "getStarBrightness(F)F", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void ss05halley$daylightStars(float partialTick, CallbackInfoReturnable<Float> cir) {
        float daylight = RocheBurst.daylight((ClientLevel) (Object) this, partialTick);
        if (daylight > 0.0F) {
            cir.setReturnValue(cir.getReturnValueF() * (1.0F - daylight));
        }
    }
}
