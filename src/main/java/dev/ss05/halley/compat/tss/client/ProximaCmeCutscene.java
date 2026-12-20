package dev.ss05.halley.compat.tss.client;

import cyou.rimuru.rimulib.mc1201.client.cinematic.CameraPose;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Cutscene;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Shot;
import cyou.rimuru.rimulib.mc1201.client.cinematic.Subject;
import dev.ss05.halley.client.film.FilmLand;
import dev.ss05.halley.client.film.MoonStoryboard;
import dev.ss05.halley.client.film.ProximaCmeStoryboard;
import dev.ss05.halley.client.proxima.ProximaCmeFx;
import dev.ss05.halley.compat.tss.TssLink;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> Turns {@link ProximaCmeStoryboard}'s takes into a cutscene for RimuLib's director (2026-12-17, task C3), as
 * {@link JumboCutscene}: a film tick is a tick of the strike, at the remote's speed slider.
 */
final class ProximaCmeCutscene {
    /** The furthest a shot's look-at point is handed to RimuLib, in blocks (see {@link JumboCutscene}). */
    private static final double NEAR = 1.5;

    private ProximaCmeCutscene() {
    }

    static Cutscene of(ProximaCmeFxAdapter adapter) {
        ProximaCmeFx fx = adapter.cme();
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
        for (MoonStoryboard.Take take : ProximaCmeStoryboard.takes(fx.plan)) {
            MoonStoryboard.Path path = take.path();
            shots.add(new Shot(take.start(), take.end(), take.blendIn(), (x, partial, k) -> {
                MoonStoryboard.Pose pose = path.pose(stage, partial, k);
                Vec3 way = pose.look().subtract(pose.position());
                Vec3 look = way.length() > NEAR ? pose.position().add(way.normalize().scale(NEAR)) : pose.look();
                return new CameraPose(pose.position(), look, pose.fov(), pose.roll());
            }));
        }
        return new Cutscene(subject, TssLink.PROXIMA_CME.tier(), TssLink.PROXIMA_CME.title(), TssLink.PROXIMA_CME.color(), 0, shots)
            .hardCut()
            .fullFrame()
            .priority(2)
            .speed(adapter.filmSpeed());
    }
}
