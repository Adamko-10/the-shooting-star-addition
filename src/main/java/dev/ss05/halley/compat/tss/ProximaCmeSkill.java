package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1201.skill.Power;
import cyou.rimuru.rimulib.mc1201.skill.Skill;
import dev.ss05.halley.CastTuning;
import dev.ss05.halley.ProximaCmeConfig;
import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.world.ProximaCmeInfo;
import dev.ss05.halley.world.ProximaInfo;

/**
 * <b>FABLE'S FILE.</b> SA-04B Proxima CME as the remote sees it (2026-12-17, task C3): never on its list itself, the SA-04 row
 * ({@link TssLink#SA04}) shows and casts it while its card is set to it. The values live in {@link ProximaCmeInfo} and its plan.
 */
public final class ProximaCmeSkill implements Skill {
    ProximaCmeSkill() {
    }

    @Override
    public String id() {
        return ProximaCmeInfo.ID;
    }

    @Override
    public String tier() {
        return ProximaInfo.TIER;
    }

    @Override
    public String title() {
        return ProximaCmeInfo.title();
    }

    @Override
    public int color() {
        return ProximaCmeInfo.COLOR;
    }

    @Override
    public int cooldown() {
        return ProximaCmeConfig.tuning().cooldownTicks();
    }

    @Override
    public int duration() {
        // (the longer of its two clocks: the menu asks before anyone casts)
        return ProximaCmeClock.LONG.DURATION;
    }

    /** The power slider: the whole strike from 0.1x to 10x as wide. The menu's hint shows the scorch across, in blocks. */
    @Override
    public Power power() {
        return new Power(CastTuning.MIN_POWER, CastTuning.MAX_POWER, 1.0F, true, ProximaCmeConfig.tuning().scorchRadius() * 2.0F);
    }

    /** It is four times the flare's land at 1x already: the menu warns sooner. */
    @Override
    public float warnAbove() {
        return 1.5F;
    }

    @Override
    public int defaultKey() {
        return ProximaInfo.DEFAULT_KEY;
    }

    @Override
    public String toString() {
        return ProximaCmeInfo.title();
    }
}
