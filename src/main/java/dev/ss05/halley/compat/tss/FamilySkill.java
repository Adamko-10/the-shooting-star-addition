package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.skill.Power;
import cyou.rimuru.rimulib.skill.Skill;
import dev.ss05.halley.Families;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2.0.0 (Adam: "Group them"): one row on the remote for two skills, the card beside it picking which fires. The menu
 * reads its name, colour and sliders' range live, so the row shows the picked one; the cast goes to the caster's pick
 * ({@link Families}). Its id (key, icon) stays the family's. The two variants are never on the list themselves; Stellar
 * Convergence and /ssa strike still know them by their own ids.
 */
public final class FamilySkill implements Skill {
    private final String id;
    /** The family's code on the remote's own screen, without its letter ("SA-3": the screen fits five characters). */
    private final String screen;
    private final Skill a;
    private final Skill b;
    /** 2026-12-17 (Fable, C3): whose pick counts, per family (it was SA-03's for every one): on this client, and for a player on the server. */
    private final BooleanSupplier clientB;
    private final Predicate<ServerPlayer> playerB;

    FamilySkill(String id, String screen, Skill a, Skill b, BooleanSupplier clientB, Predicate<ServerPlayer> playerB) {
        this.id = id;
        this.screen = screen;
        this.a = a;
        this.b = b;
        this.clientB = clientB;
        this.playerB = playerB;
    }

    public Skill a() {
        return this.a;
    }

    public Skill b() {
        return this.b;
    }

    /** The variant this game shows (its own pick). */
    public Skill shown() {
        return this.clientB.getAsBoolean() ? this.b : this.a;
    }

    /** The variant this player fires. */
    public Skill forPlayer(ServerPlayer player) {
        return this.playerB.test(player) ? this.b : this.a;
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
        Skill shown = this.shown();
        if (onRemoteScreen()) {
            // 2026-12-08 (Adam's pick "SA-3A / SA-3B"): the remote's own screen shows the title's code before " · " in at
            // most 27 pixels (letters 5 wide, "-" 3, a pixel between): "SA-03" fills it, so "SA-03A" was cut to "SA-03"
            String title = shown.title();
            int dot = title.indexOf(" · ");
            return this.screen + (shown == this.b ? "B" : "A") + (dot < 0 ? "" : title.substring(dot));
        }
        return shown.title() + dev.ss05.halley.Families.clientMark.apply(this.id);
    }

    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /**
     * Whether The Shooting Star's remote screen is asking (1.6.1: its item renderer reads the title directly; the H menu
     * and everything else keep the full code). Re-check after every Shooting Star update: if its screen moves elsewhere
     * this just answers false and the screen shows the cut "SA-03" again.
     */
    private static boolean onRemoteScreen() {
        Class<?> itemRenderer = Families.clientItemRenderer;
        Class<?> dynamicRenderer = Families.clientDynamicItemRenderer;
        if (itemRenderer == null && dynamicRenderer == null) {
            return false;
        }
        return WALKER.walk(frames -> frames.skip(2).limit(3).anyMatch(frame -> {
            Class<?> type = frame.getDeclaringClass();
            return (itemRenderer != null && itemRenderer.isAssignableFrom(type))
                || (dynamicRenderer != null && dynamicRenderer.isAssignableFrom(type));
        }));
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
