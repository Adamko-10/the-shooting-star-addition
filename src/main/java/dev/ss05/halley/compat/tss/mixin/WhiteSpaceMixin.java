package dev.ss05.halley.compat.tss.mixin;

import cyou.rimuru.rimulib.skill.Skill;
import dev.ss05.halley.client.HalleyClientConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optional: "close on pick" and first-time SA-03/SA-04 family tip page suppression once seen.
 * 26.3: RimuLib's Fabric 26.3 build has no version tag in its package ({@code cyou.rimuru.rimulib.client.magic.WhiteSpace}).
 */
@Pseudo
@Mixin(targets = "cyou.rimuru.rimulib.client.magic.WhiteSpace", remap = false)
abstract class WhiteSpaceMixin {
    @Shadow(remap = false)
    static void leave() {
        throw new AssertionError();
    }

    @Redirect(method = "choose(Lcyou/rimuru/rimulib/skill/Skill;Ljava/lang/String;)V",
        at = @At(value = "INVOKE", target = "Lcyou/rimuru/rimulib/skill/Skill;selectWarning()Ljava/lang/String;"),
        require = 0, remap = false)
    private static String ss05halley$familyTipOnce(Skill skill) {
        if (skill instanceof dev.ss05.halley.compat.tss.FamilySkill family && HalleyClientConfig.familyTipSeen(family.id())) {
            return null;
        }
        return skill.selectWarning();
    }

    @Inject(method = "commit(Lcyou/rimuru/rimulib/skill/Skill;Ljava/lang/String;)V", at = @At("TAIL"), require = 0, remap = false)
    private static void ss05halley$closeOnPick(Skill skill, String id, CallbackInfo ci) {
        if (skill instanceof dev.ss05.halley.compat.tss.FamilySkill family) {
            HalleyClientConfig.setFamilyTipSeen(family.id());
        }
        if (HalleyClientConfig.closeMenuOnPick()) {
            leave();
        }
    }
}
