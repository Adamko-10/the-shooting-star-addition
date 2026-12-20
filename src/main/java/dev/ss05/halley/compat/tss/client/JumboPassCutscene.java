package dev.ss05.halley.compat.tss.client;

import cyou.rimuru.rimulib.mc1201.client.cinematic.CameraPose;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Cutscene;
import cyou.rimuru.rimulib.mc1201.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Shot;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Subject;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.film.FilmLand;
import dev.ss05.halley.client.film.JumboPassStoryboard;
import dev.ss05.halley.client.film.MoonStoryboard;
import dev.ss05.halley.compat.tss.TssLink;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> Turns {@link JumboPassStoryboard}'s takes into a cutscene for RimuLib's director: LET IT PASS's
 * film (2026-12-16, task L1), a copy of {@link JumboCutscene}. It belongs to no strike: StarClientBridge starts it when the
 * server says JuMBO is being pushed away, for everyone near whoever pressed L (Adam's pick), if they watch films at all.
 */
final class JumboPassCutscene {
    /** The furthest a shot's look-at point is handed to RimuLib, in blocks (see {@link JumboCutscene}). */
    private static final double NEAR = 1.5;

    private static Subject subject;

    private JumboPassCutscene() {
    }

    /** JumboState has just been told of the push: its film, if this player is near it and watches films. */
    static void start() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || !JumboState.pushed() || !CutsceneDirector.automatic()) {
            return;
        }
        // the same margin as JuMBO's own film for the people round the caster (StarClientBridge.near)
        double reach = Math.max(0, minecraft.options.getEffectiveRenderDistance() - 1) * 16.0;
        if (JumboState.skyPhase() != JumboState.PASSING || minecraft.player.position().distanceToSqr(JumboState.pushAt()) > reach * reach) {
            return;
        }
        int pusher = JumboState.pusher();
        Vec3 at = JumboState.pushAt();
        double yaw = Math.toRadians(JumboState.pushYaw());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        subject = new Subject() {
            @Override
            public Vec3 feet(float partial) {
                Minecraft mc = Minecraft.getInstance();
                Entity who = mc.level == null ? null : mc.level.getEntity(pusher);
                return who == null ? at : who.getPosition(partial);
            }

            @Override
            public Vec3 target() {
                return at;
            }

            @Override
            public Vec3 forward() {
                return forward;
            }
        };
        CutsceneDirector.play(of(subject));
    }

    /** How much of the view the film holds, 0 to 1; 0 too when it does not play. */
    static float weight(float partial) {
        return subject == null || Float.isNaN(CutsceneDirector.time(subject, partial)) ? 0.0F : CutsceneDirector.weight(subject);
    }

    private static Cutscene of(Subject who) {
        MoonStoryboard.Stage stage = new MoonStoryboard.Stage() {
            @Override
            public Vec3 feet(float partial) {
                return who.feet(partial);
            }

            @Override
            public Vec3 forward() {
                return who.forward();
            }

            @Override
            public float time(float partial) {
                return (float) JumboState.sincePass();
            }

            @Override
            public Vec3 keep(Vec3 pos, Vec3 home) {
                return FilmLand.keep(pos, home);
            }
        };
        List<MoonStoryboard.Take> takes = JumboPassStoryboard.takes();
        List<Shot> shots = new ArrayList<>();
        for (MoonStoryboard.Take own : takes) {
            shots.add(new Shot(own.start(), own.end(), own.blendIn(), (x, partial, k) -> {
                // the director counts from when the packet came in, a tick or more after the press: the shot is picked by the
                // world's own clock, so the camera cuts on the very frame the space scene does (JumboPassStoryboard.inSpace)
                double s = stage.time(partial);
                MoonStoryboard.Take take = takes.get(takes.size() - 1);
                for (MoonStoryboard.Take t : takes) {
                    if (s < t.end()) {
                        take = t;
                        break;
                    }
                }
                float done = (float) net.minecraft.util.Mth.clamp((s - take.start()) / (take.end() - take.start()), 0.0, 1.0);
                // the director's own easing of a shot
                float eased = done < 0.5F ? 4.0F * done * done * done : 1.0F - (float) Math.pow(2.0F - 2.0F * done, 3.0) / 2.0F;
                MoonStoryboard.Pose pose = take.path().pose(stage, partial, eased);
                Vec3 way = pose.look().subtract(pose.position());
                Vec3 look = way.length() > NEAR ? pose.position().add(way.normalize().scale(NEAR)) : pose.look();
                return new CameraPose(pose.position(), look, pose.fov(), pose.roll());
            }));
        }
        // over JuMBO's own film (2), which may still be on its last shots when L is pressed
        return new Cutscene(who, TssLink.JUMBO.tier(), TssLink.JUMBO.title(), TssLink.JUMBO.color(), 0, shots)
            .hardCut()
            .fullFrame()
            .priority(3);
    }
}
