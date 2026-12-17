package dev.ss05.halley.client.film;

import dev.ss05.halley.ProximaCmePlan;
import java.util.ArrayList;
import java.util.List;

/** <b>FABLE'S FILE.</b> The Proxima CME's film, its shots in the world (2026-12-17, task C3). */
public final class ProximaCmeStoryboard {
    private ProximaCmeStoryboard() {
    }

    public static List<MoonStoryboard.Take> takes(ProximaCmePlan plan) {
        List<MoonStoryboard.Take> takes = new ArrayList<>();
        takes.add(MoonStoryboard.Take.cut(0, ProximaCmePlan.FILM_END, (x, p, k) -> new MoonStoryboard.Pose(x.feet(p).add(0.0, 4.0, 0.0),
            plan.target, 70.0F, 0.0F)));
        return takes;
    }
}
