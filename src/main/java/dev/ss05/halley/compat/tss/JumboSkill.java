package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.skill.Power;
import cyou.rimuru.rimulib.mc1211.skill.Skill;
import dev.ss05.halley.CastTuning;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.net.ServerSettings;
import dev.ss05.halley.world.JumboInfo;

/** SA-03B JuMBO as an entry on the Stellar Remote. The values themselves live in {@link JumboInfo} and its plan. */
public final class JumboSkill implements Skill {
    JumboSkill() {
    }

    @Override
    public String id() {
        return JumboInfo.ID;
    }

    @Override
    public String tier() {
        return JumboInfo.TIER;
    }

    @Override
    public String title() {
        return JumboInfo.title();
    }

    @Override
    public int color() {
        return JumboInfo.COLOR;
    }

    @Override
    public int cooldown() {
        return JumboConfig.tuning().cooldownTicks();
    }

    @Override
    public int duration() {
        return JumboPlan.FILM_END;
    }

    /** The power slider: how far round the caster the wind strips the land (0.1x to 10x). The hint shows it across, in blocks. */
    @Override
    public Power power() {
        return new Power(CastTuning.MIN_POWER, CastTuning.MAX_POWER, 1.0F, true, ServerSettings.widths().jumbo() * 2.0F);
    }

    @Override
    public float warnAbove() {
        return 3.0F;
    }

    @Override
    public int defaultKey() {
        return JumboInfo.DEFAULT_KEY;
    }

    @Override
    public String toString() {
        return JumboInfo.title();
    }
}
