package dev.ss05.halley.compat.tss.client;

import cyou.rimuru.rimulib.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.client.cinematic.Subject;
import cyou.rimuru.rimulib.client.render.ScreenFx;
import cyou.rimuru.shootingstardemo.client.fx.FxManager;
import cyou.rimuru.shootingstardemo.client.fx.Frame;
import cyou.rimuru.shootingstardemo.client.fx.SpellFx;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.proxima.ProximaCmeFx;
import dev.ss05.halley.compat.tss.StrikeFx;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

/** <b>FABLE'S FILE.</b> SA-04B's effects as one of The Shooting Star's spell effects (2026-12-17, task C3), as {@link ProximaFxAdapter}. */
final class ProximaCmeFxAdapter extends SpellFx {
    private final ProximaCmeFx fx;
    /** The plan's tick it starts at here (0, but for whoever came while it was on its way). */
    private final int start;

    ProximaCmeFxAdapter(StrikeFx strike) {
        super(StarClientBridge.payload(strike));
        this.start = dev.ss05.halley.ProximaCmeParams.startTick(strike.targets());
        Subject subject = FxSubject.of(this);
        this.fx = new ProximaCmeFx(new MoonFx.Host() {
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
                return ProximaCmeFxAdapter.this.time(partial) + ProximaCmeFxAdapter.this.start;
            }

            @Override
            public float speed() {
                return ProximaCmeFxAdapter.this.speed;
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

    /** Whether this client came while it was on its way: no film then (it would start at its beginning). */
    boolean late() {
        return this.start > 0;
    }

    ProximaCmeFx cme() {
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
    // The Shooting Star's tick (the name isn't mapped)
    public void liiillli1l(Minecraft minecraft, ClientLevel level, int t) {
        this.fx.tick(Minecraft.getInstance(), level, t + this.start);
    }

    @Override
    public int duration() {
        // 2026-12-17 (Fable, C3): the strike's own clock, 59 s or 102 s of film (the caster's Extended cutscenes)
        return this.fx.plan.at.DURATION - this.start;
    }

    @Override
    public void onRemoved() {
        this.fx.removed();
    }

    @Override
    public double range() {
        return 2600.0 + this.fx.plan.params.scorchRadius() * 3.0;
    }

    @Override
    public void screen(Frame frame, ScreenFx screen) {
        this.fx.screen(new MoonFxAdapter.Screen(screen), Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
    }
}
