package dev.ss05.halley.compat.tss.mixin;

import cyou.rimuru.rimulib.mc1211.skill.Skill;
import dev.ss05.halley.client.HalleyClientConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optional: the client switch "close on pick" (client config {@code close_menu_on_pick}, [ on our plate; the user,
 * 2026-11-12). RimuLib's remote menu (White Space) keeps itself open when a skill is clicked; with the switch on, it
 * leaves the way H or Esc does once the pick goes through. {@code commit} runs after a click, and after a skill's warning
 * page is confirmed (Gravitia), so a warning still shows first. If RimuLib renames either method, nothing happens.
 */
@Pseudo
@Mixin(targets = "cyou.rimuru.rimulib.mc1211.client.magic.WhiteSpace", remap = false)
abstract class WhiteSpaceMixin {
    @Shadow(remap = false)
    static void leave() {
        throw new AssertionError();
    }

    /**
     * 2.0.0: SA-03's "two skills in one" page opens only the first time its row is picked. RimuLib opens a skill's page
     * when {@code choose} finds a warning text; here that one read says "none" once the page was seen. The text itself
     * stays readable everywhere else (the page draws it again every frame, even while it closes after Confirm). If
     * RimuLib changes {@code choose}, the page just shows each time SA-03 is picked: no crash.
     */
    @Redirect(method = "choose(Lcyou/rimuru/rimulib/mc1211/skill/Skill;Ljava/lang/String;)V",
        at = @At(value = "INVOKE", target = "Lcyou/rimuru/rimulib/mc1211/skill/Skill;selectWarning()Ljava/lang/String;", remap = false),
        require = 0, remap = false)
    private static String ss05halley$familyTipOnce(Skill skill) {
        if (skill instanceof dev.ss05.halley.compat.tss.FamilySkill family && HalleyClientConfig.familyTipSeen(family.id())) {
            return null;
        }
        return skill.selectWarning();
    }

    @Inject(method = "commit(Lcyou/rimuru/rimulib/mc1211/skill/Skill;Ljava/lang/String;)V", at = @At("TAIL"), require = 0, remap = false)
    private static void ss05halley$closeOnPick(Skill skill, String id, CallbackInfo ci) {
        // 2.0.0: a family row's "two skills in one" page has been seen once it was picked
        if (skill instanceof dev.ss05.halley.compat.tss.FamilySkill family) {
            HalleyClientConfig.setFamilyTipSeen(family.id());
        }
        if (HalleyClientConfig.closeMenuOnPick()) {
            leave();
        }
    }
}
