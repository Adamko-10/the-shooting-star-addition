package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.skill.Skill;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.world.JumboCasting;
import dev.ss05.halley.world.JumboInfo;

/**
 * One of SA-03B's two rows on the Stellar Remote, right after JuMBO: UNPAUSE? (the crash) and LET IT PASS?. Grey while
 * no JuMBO is held (they refuse), red with the count while one is (the menu reads the name and colour every frame).
 * No key, no sliders; left out of Stellar Convergence and {@code /ssa strike}. UNPAUSE? shows a warning page first.
 */
public final class JumboChoice implements Skill {
    private final boolean unpause;

    JumboChoice(boolean unpause) {
        this.unpause = unpause;
    }

    public boolean unpause() {
        return this.unpause;
    }

    @Override
    public String id() {
        return this.unpause ? JumboInfo.UNPAUSE_ID : JumboInfo.PASS_ID;
    }

    @Override
    public String tier() {
        return JumboInfo.TIER;
    }

    @Override
    public String title() {
        String name = this.unpause ? JumboCasting.UNPAUSE_TITLE : JumboCasting.PASS_TITLE;
        return JumboState.held() ? name + "  " + JumboState.count() : name;
    }

    @Override
    public int color() {
        return JumboState.held() ? JumboInfo.RED : JumboInfo.GREY;
    }

    @Override
    public int cooldown() {
        return 20;
    }

    @Override
    public int duration() {
        return 1;
    }

    /** None (GLFW's "unknown"): picked from the menu only, so UNPAUSE?'s warning page is never skipped. */
    @Override
    public int defaultKey() {
        return -1;
    }

    @Override
    public boolean powerSliders() {
        return false;
    }

    @Override
    public boolean speedSlider() {
        return false;
    }

    @Override
    public String selectWarning() {
        return this.unpause ? "SA-03B · UNPAUSE. JuMBO will crash into Earth. Every survival player in this world dies and respawns. "
            + "A crater 300 blocks wide is dug at the mark. JuMBO stays in the sky for 3 game days (or for good, by setting). "
            + "The land cannot be changed back." : null;
    }

    @Override
    public String toString() {
        return this.title();
    }
}
