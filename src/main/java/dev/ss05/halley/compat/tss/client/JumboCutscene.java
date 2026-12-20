package dev.ss05.halley.compat.tss.client;

import cyou.rimuru.rimulib.mc1201.client.cinematic.CameraPose;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Cutscene;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Shot;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Subject;
import dev.ss05.halley.client.film.FilmLand;
import dev.ss05.halley.client.film.JumboStoryboard;
import dev.ss05.halley.client.film.MoonStoryboard;
import dev.ss05.halley.client.jumbo.JumboFx;
import dev.ss05.halley.compat.tss.TssLink;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> Turns {@link JumboStoryboard}'s takes into a cutscene for RimuLib's director: a copy of
 * {@link RocheCutscene}, for SA-03B JuMBO. The film's clock is the strike's own ({@code JumboFx.time}), at the remote's
 * speed slider, so a film tick is always a world tick.
 *
 * <p>2026-12-12 (Fable, J1): written on a PC without The Shooting Star's jars. Compiled with plain javac against
 * NeoForge and RimuLib (no errors). First built and run on 2026-12-16 (RETURN/parts/J1-film/FIRST-RUN.md).
 */
final class JumboCutscene {
    /** The furthest a shot's look-at point is handed to RimuLib, in blocks (see {@link #of}). */
    private static final double NEAR = 1.5;

    private JumboCutscene() {
    }

    static Cutscene of(JumboFxAdapter adapter) {
        JumboFx fx = adapter.jumbo();
        Subject subject = adapter.subject();
        MoonStoryboard.Stage stage = new MoonStoryboard.Stage() {
            @Override
            public Vec3 feet(float partial) {
                return subject.feet(partial);
            }

            @Override
            public Vec3 forward() {
                return subject.forward();
            }

            @Override
            public float time(float partial) {
                return fx.time(partial);
            }

            @Override
            public Vec3 keep(Vec3 pos, Vec3 home) {
                return FilmLand.keep(pos, home);
            }
        };
        List<Shot> shots = new ArrayList<>();
        for (MoonStoryboard.Take take : JumboStoryboard.takes(fx.origin, adapter.seed())) {
            MoonStoryboard.Path path = take.path();
            shots.add(new Shot(take.start(), take.end(), take.blendIn(), (x, partial, k) -> {
                MoonStoryboard.Pose pose = path.pose(stage, partial, k);
                // 2026-12-16 (Fable, J2, seen in two test runs): the look-at point is drawn in to at most NEAR blocks,
                // the direction stays the same. With blocks between the camera and a far point (a tree in shot 9, the
                // ground behind the remote in shot 11) the camera was moved forward along its look, past them, once
                // into the ground
                Vec3 way = pose.look().subtract(pose.position());
                Vec3 look = way.length() > NEAR ? pose.position().add(way.normalize().scale(NEAR)) : pose.look();
                return new CameraPose(pose.position(), look, pose.fov(), pose.roll());
            }));
        }
        return new Cutscene(subject, TssLink.JUMBO.tier(), TssLink.JUMBO.title(), TssLink.JUMBO.color(), 0, shots)
            .hardCut()
            .fullFrame()
            .priority(2)
            .speed(adapter.filmSpeed());
    }
}
