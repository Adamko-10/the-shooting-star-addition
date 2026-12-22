package dev.ss05.halley.compat.tss.client;

import cyou.rimuru.rimulib.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.client.cinematic.Subject;
import cyou.rimuru.rimulib.client.render.ScreenFx;
import cyou.rimuru.shootingstardemo.client.fx.FxManager;
import cyou.rimuru.shootingstardemo.client.fx.Frame;
import cyou.rimuru.shootingstardemo.client.fx.SpellFx;
import dev.ss05.halley.RocheParams;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.roche.RocheFx;
import dev.ss05.halley.compat.tss.StrikeFx;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

/** SA-03A's effects as one of The Shooting Star's spell effects: it ticks and draws its post-processing there. */
final class RocheFxAdapter extends SpellFx {
    private final RocheFx fx;
    /**
     * The plan's tick the strike was at when this effect began here: 0 for a cast, later for a player who came while it
     * ran. The Shooting Star counts every effect from 0, so the strike's clock is its count plus this.
     */
    private final int startTick;

    RocheFxAdapter(StrikeFx strike) {
        super(StarClientBridge.payload(strike));
        this.startTick = RocheParams.startTick(strike.targets());
        Subject subject = FxSubject.of(this);
        this.fx = new RocheFx(new MoonFx.Host() {
            @Override
            public float filmWeight() {
                return CutsceneDirector.weight(subject);
            }

            @Override
            public float filmTime(float partial) {
                return CutsceneDirector.time(subject, partial);
            }

            @Override
            public float clock(float partial) {
                return RocheFxAdapter.this.time(partial) + RocheFxAdapter.this.startTick;
            }

            @Override
            public float speed() {
                return RocheFxAdapter.this.speed;
            }

            @Override
            public void shake(Vec3 source, float amount, double range) {
                FxManager.shake(source, amount, range);
            }

            @Nullable
            @Override
            public SoundEvent remoteSound(boolean press) {
                return BuiltInRegistries.SOUND_EVENT.get(Identifier.fromNamespaceAndPath("shooting_star_demo", press ? "star_press" : "star_arm")).map(net.minecraft.core.Holder::value).orElse(null);
            }
        }, strike.casterId(), this.target, strike.seed(), strike.targets());
    }

    RocheFx roche() {
        return this.fx;
    }

    /** The film's subject: the caster, the strike's target and the way they faced. */
    Subject subject() {
        return FxSubject.of(this);
    }

    /** The remote's speed slider for this cast: the film's clock runs at it too. */
    float filmSpeed() {
        return this.speed;
    }

    @Override
    // The Shooting Star's tick (1.6.0 added the Minecraft argument; the name isn't mapped)
    public void liiillli1l(Minecraft minecraft, ClientLevel level, int t) {
        this.fx.tick(Minecraft.getInstance(), level, t + this.startTick);
    }

    @Override
    public int duration() {
        return RochePlan.DURATION - this.startTick;
    }

    @Override
    public void onRemoved() {
        this.fx.removed();
    }

    /**
     * Its ice world and its ring span the whole world's sky, as JuMBO does: whoever was sent it keeps it however far they go. Who is
     * sent it is the server's to say (RocheSpell.reach), and what is only for those near asks for the distance itself.
     */
    @Override
    public double range() {
        return 1.0E7;
    }

    @Override
    public void screen(Frame frame, ScreenFx screen) {
        this.fx.screen(new MoonFxAdapter.Screen(screen), Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
    }
}
