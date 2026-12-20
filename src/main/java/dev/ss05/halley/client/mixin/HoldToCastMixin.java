package dev.ss05.halley.client.mixin;

import dev.ss05.halley.client.HalleyClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 2.0.0: while right-click is held, skip the repeat use for the Stellar Remote unless hold_to_cast is on.
 */
@Mixin(Minecraft.class)
abstract class HoldToCastMixin {
    private static final Identifier REMOTE = Identifier.fromNamespaceAndPath("shooting_star_demo", "stellar_remote");

    @Shadow
    private void startUseItem() {
        throw new AssertionError();
    }

    @Redirect(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;startUseItem()V", ordinal = 1), require = 0)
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
