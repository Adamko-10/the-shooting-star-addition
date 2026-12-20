package dev.ss05.halley.compat.mixin;

import dev.ss05.halley.client.HalleyClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 2.0.0 (Adam, 2026-11-28: "a setting (disabled by default) that makes it so u can hold right click to summon skills cuz i
 * keep accidentally using too many but u can still spam right click"): while right-click is held, the game uses the held
 * item again every 4 ticks (the second {@code startUseItem} in {@code handleKeybinds}; the first is each fresh click). With
 * the Stellar Remote in hand and the client switch {@code hold_to_cast} off, that repeat is skipped: one cast per click.
 */
@Mixin(Minecraft.class)
abstract class HoldToCastMixin {
    private static final ResourceLocation REMOTE = ResourceLocation.fromNamespaceAndPath("shooting_star_demo", "stellar_remote");

    @Shadow(remap = false)
    private void startUseItem() {
        throw new AssertionError();
    }

    @Redirect(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;startUseItem()V",
        ordinal = 1, remap = false), require = 0, remap = false)
    private void ss05halley$holdRepeat(Minecraft self) {
        LocalPlayer player = self.player;
        if (player != null && !HalleyClientConfig.holdToCast()
            && (remote(player.getMainHandItem()) || player.getMainHandItem().isEmpty() && remote(player.getOffhandItem()))) {
            return;
        }
        this.startUseItem();
    }

    private static boolean remote(ItemStack stack) {
        return !stack.isEmpty() && REMOTE.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
}
