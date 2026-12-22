package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1201.skill.Power;
import cyou.rimuru.rimulib.mc1201.skill.Skill;
import dev.ss05.halley.CastTuning;
import dev.ss05.halley.RocheConfig;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.net.ServerSettings;
import dev.ss05.halley.world.RocheInfo;

/** SA-03A Roche as an entry on the Stellar Remote. The values themselves live in {@link RocheInfo} and its plan. */
public final class RocheSkill implements Skill {
    RocheSkill() {
    }

    @Override
    public String id() {
        return RocheInfo.ID;
    }

    @Override
    public String tier() {
        return RocheInfo.TIER;
    }

    @Override
    public String title() {
        return RocheInfo.title();
    }

    @Override
    public int color() {
        return RocheInfo.COLOR;
    }

    @Override
    public int cooldown() {
        return RocheConfig.tuning().cooldownTicks();
    }

    @Override
    public int duration() {
        return RochePlan.DURATION;
    }

    /** The power slider: the whole strike from 0.1x to 10x as wide. The menu's hint shows the main crater across, in blocks. */
    @Override
    public Power power() {
        return new Power(CastTuning.MIN_POWER, CastTuning.MAX_POWER, 1.0F, true, ServerSettings.widths().roche() * 2.0F);
    }

    /** Above this power the remote's menu warns that the cast is very heavy (thirteen craters and wide frost). */
    @Override
    public float warnAbove() {
        return 3.0F;
    }

    @Override
    public int defaultKey() {
        return RocheInfo.DEFAULT_KEY;
    }

    @Override
    public String toString() {
        return RocheInfo.title();
    }
}
