package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.skill.Power;
import cyou.rimuru.rimulib.mc1211.skill.Skill;
import dev.ss05.halley.Families;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2.0.0 (Adam: "Group them"): one row on the remote for two skills, the card beside it picking which fires. The menu
 * reads its name, colour and sliders' range live, so the row shows the picked one; the cast goes to the caster's pick
 * ({@link Families}). Its id (key, icon) stays the family's. The two variants are never on the list themselves; Stellar
 * Convergence and /ssa strike still know them by their own ids.
 */
public final class FamilySkill implements Skill {
    private final String id;
    private final Skill a;
    private final Skill b;

    FamilySkill(String id, Skill a, Skill b) {
        this.id = id;
        this.a = a;
        this.b = b;
    }

    public Skill a() {
        return this.a;
    }

    public Skill b() {
        return this.b;
    }

    /** The variant this game shows (its own pick). */
    public Skill shown() {
        return Families.clientSa03Jumbo.getAsBoolean() ? this.b : this.a;
    }

    /** The variant this player fires. */
    public Skill forPlayer(ServerPlayer player) {
        return Families.sa03Jumbo(player) ? this.b : this.a;
    }

    @Override
    public String id() {
        return this.id;
    }

    @Override
    public String tier() {
        return this.a.tier();
    }

    @Override
    public String title() {
        return this.shown().title() + dev.ss05.halley.Families.clientMark.apply(this.id);
    }

    /** Its page in the menu: G on its card switches the two. Shown only the first time its row is picked
     * (WhiteSpaceMixin decides that), but the text is always there while a world is open: RimuLib draws it every frame. */
    @Override
    public String selectWarning() {
        return dev.ss05.halley.Families.clientTip.apply(this.id);
    }

    @Override
    public int color() {
        return this.shown().color();
    }

    @Override
    public int cooldown() {
        return this.shown().cooldown();
    }

    @Override
    public int duration() {
        return this.shown().duration();
    }

    @Override
    public Power power() {
        return this.shown().power();
    }

    @Override
    public float warnAbove() {
        return this.shown().warnAbove();
    }

    @Override
    public int defaultKey() {
        return this.a.defaultKey();
    }

    @Override
    public String toString() {
        return this.shown().title();
    }
}
