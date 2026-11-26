package dev.ss05.halley.compat.tss.client;

import cyou.rimuru.rimulib.mc1211.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.mc1211.client.cinematic.Subject;
import cyou.rimuru.rimulib.mc1211.client.render.ScreenFx;
import cyou.rimuru.shootingstardemo.mc1211.client.fx.FxManager;
import cyou.rimuru.shootingstardemo.mc1211.client.fx.Frame;
import cyou.rimuru.shootingstardemo.mc1211.client.fx.SpellFx;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.client.jumbo.JumboFx;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.compat.tss.StrikeFx;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03B's effects as one of The Shooting Star's spell effects: it ticks and draws its screen effects there. While
 * JuMBO is held in time it never runs out (The Shooting Star reads the duration every tick).
 */
final class JumboFxAdapter extends SpellFx {
    private final JumboFx fx;

    JumboFxAdapter(StrikeFx strike) {
        super(StarClientBridge.payload(strike));
        Subject subject = FxSubject.of(this);
        this.fx = new JumboFx(new MoonFx.Host() {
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
                return JumboFxAdapter.this.time(partial);
            }

            @Override
            public float speed() {
                return JumboFxAdapter.this.speed;
            }

            @Override
            public void shake(Vec3 source, float amount, double range) {
                FxManager.shake(source, amount, range);
            }

            @Nullable
            @Override
            public SoundEvent remoteSound(boolean press) {
                return BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath("shooting_star_demo", press ? "star_press" : "star_arm"));
            }
        }, strike.casterId(), strike.target(), strike.seed());
    }

    JumboFx jumbo() {
        return this.fx;
    }

    @Override
    // The Shooting Star's tick (1.6.0 added the Minecraft argument; the name isn't mapped)
    public void liiillli1l(Minecraft minecraft, ClientLevel level, int t) {
        this.fx.tick(Minecraft.getInstance(), level, t);
    }

    @Override
    public int duration() {
        return this.fx.keep() ? Integer.MAX_VALUE : JumboPlan.DURATION;
    }

    @Override
    public void onRemoved() {
        this.fx.removed();
    }

    /** Its giant fills the sky for everyone in the world. */
    @Override
    public double range() {
        return 1.0E7;
    }

    @Override
    public void screen(Frame frame, ScreenFx screen) {
        this.fx.screen(new MoonFxAdapter.Screen(screen), Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
    }
}
