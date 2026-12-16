package dev.ss05.halley.client.film;

import dev.ss05.halley.JumboPass;
import dev.ss05.halley.client.film.MoonStoryboard.Pose;
import dev.ss05.halley.client.film.MoonStoryboard.Stage;
import dev.ss05.halley.client.film.MoonStoryboard.Take;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> The cameras of LET IT PASS's film in the world (2026-12-16, task L1; the 3D previz Adam said yes to,
 * {@code RETURN/previz/L1}): nine shots, 23 s, on the world ticks since L was pressed ({@link JumboPass} says when each
 * begins). Three of them are space (client/jumbo/JumboPassCosmos covers the screen; the camera only waits above the land).
 * The film centres on whoever pressed L; everyone near watches the same one.
 *
 * <p>As in JuMBO's main film ({@link JumboStoryboard}), "behind" means east of them, with JuMBO in the west in front of the
 * camera, whichever way they face; only the two shots of the remote in the hand use their own facing. {@code k} reaches a
 * shot eased, so what has to happen at a tick is written from {@code x.time(p)}. The numbers are the previz's.
 */
public final class JumboPassStoryboard {
    /** How far off a look-at point is put: a Pose looks at a world point, never along a direction. */
    private static final double FAR = 200.0;

    private JumboPassStoryboard() {
    }

    /** Whether the screen is the space scene at this tick. */
    public static boolean inSpace(double s) {
        return s >= JumboPass.SPACE_THAW && s < JumboPass.WINDUP || s >= JumboPass.SPACE_WAVE && s < JumboPass.DAY;
    }

    public static List<Take> takes() {
        List<Take> takes = new ArrayList<>();
        // 1. THE PRESS (0 to 30): close on the remote in their hand, a slow push in (JuMBO's own first shot's camera).
        takes.add(Take.cut(0, JumboPass.SPACE_THAW, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 pos = frame(x, feet, lerp(k, 1.15, 0.95), lerp(k, 1.66, 1.54), lerp(k, 1.75, 1.5));
            if (sunk(feet, frame(x, feet, 1.15, 1.66, 1.75), frame(x, feet, 0.95, 1.54, 1.5))) {
                return rim(x, p, k);
            }
            return new Pose(pos, frame(x, feet, 0.36, 1.32, 0.6), (float) lerp(k, 46.0, 42.0), 0.0F);
        }));
        // 2. TIME RETURNS (30 to 100): space.
        takes.add(Take.cut(JumboPass.SPACE_THAW, JumboPass.WINDUP, (x, p, k) -> aloft(x, p)));
        // 3. THE WIND-UP (100 to 165): low behind them, creeping closer and sinking, the sky over them full of JuMBO and of
        //    the clouds turning; it begins to roll as the charge fills.
        takes.add(Take.cut(JumboPass.WINDUP, JumboPass.HUSH, (x, p, k) -> {
            double s = x.time(p);
            double charge = JumboPass.charge(s);
            Vec3 pos = behind(x, p, lerp(k, 9.5, 5.0), lerp(k, 2.6, 0.9), lerp(k, -3.2, -1.5));
            // (seen in the first run: looking any higher, whoever stands there is under the frame's foot)
            return new Pose(pos, up(pos, s, 0.48), (float) lerp(k, 78.0, 86.0), (float) (1.7 * charge * Math.sin(s * 0.9)));
        }));
        // 4. THE HELD BREATH (165 to 187): close, from in front and below, the point of light at the remote between the
        //    camera and their face. Nothing moves but a slow drift in.
        takes.add(Take.cut(JumboPass.HUSH, JumboPass.PUSH, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 pos = frame(x, feet, lerp(k, 1.15, 0.95), 1.02, lerp(k, 1.75, 1.5));
            if (sunk(feet, frame(x, feet, 1.15, 1.02, 1.75), frame(x, feet, 0.95, 1.02, 1.5))) {
                return rim(x, p, k);
            }
            return new Pose(x.keep(pos, feet), frame(x, feet, 0.12, 1.42, 0.2), (float) lerp(k, 50.0, 43.0), 0.0F);
        }));
        // 5. THE PUSH (187 to 228): wide and low behind them, thrown back by it. The impact frames, the shake and the flash
        //    are the world's (JumboPush.screen); the camera's own kick dies away in a second.
        takes.add(Take.cut(JumboPass.PUSH, JumboPass.SPACE_WAVE, (x, p, k) -> {
            double s = x.time(p);
            double since = Math.max(0.0, s - JumboPass.PUSH);
            double back = 1.0 - Math.exp(-since / 7.0);
            Vec3 pos = behind(x, p, lerp(back, 5.0, 12.5), lerp(back, 1.1, 2.6), lerp(back, -1.6, -4.4));
            return new Pose(pos, up(pos, s, 0.50), (float) lerp(back, 100.0, 88.0),
                (float) (5.0 * Math.exp(-since / 9.0) * Math.sin(since * 1.9)));
        }));
        // 6 and 7. SEEN FROM SPACE, SENT OFF (228 to 368): space.
        takes.add(Take.cut(JumboPass.SPACE_WAVE, JumboPass.DAY, (x, p, k) -> aloft(x, p)));
        // 8. THE DAY TURNS AGAIN (368 to 436): a slow crane up and back, looking west: clear sky over them, the clouds in a
        //    wall all round it, JuMBO small and low, the sun moving.
        takes.add(Take.cut(JumboPass.DAY, JumboPass.HAND, (x, p, k) -> {
            Vec3 pos = behind(x, p, lerp(k, 6.5, 17.0), lerp(k, 1.8, 8.5), lerp(k, -2.6, -7.0));
            Vec3 to = jumboWay(x.time(p));
            double rise = Math.toRadians(lerp(k, 17.0, 5.0));
            return new Pose(pos, pos.add(to.scale(Math.cos(rise) * FAR)).add(0.0, Math.sin(rise) * FAR, 0.0), 76.0F, 0.0F);
        }));
        // 9. END BEAT (436 to 460): the remote in their hand again, from its other side, a tiny settle.
        takes.add(Take.cut(JumboPass.HAND, JumboPass.FILM_END, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 pos = frame(x, feet, lerp(k, 1.45, 1.38), lerp(k, 1.50, 1.44), lerp(k, 1.0, 0.95));
            if (sunk(feet, frame(x, feet, 1.45, 1.50, 1.0), frame(x, feet, 1.38, 1.44, 0.95))) {
                return rim(x, p, k);
            }
            return new Pose(pos, frame(x, feet, 0.36, 1.22, 0.55), (float) lerp(k, 44.0, 42.0), 0.0F);
        }));
        return takes;
    }

    /** A spot beside them: {@code right}, {@code up} and {@code ahead} of their feet, as they face. */
    private static Vec3 frame(Stage x, Vec3 feet, double right, double up, double ahead) {
        Vec3 f = x.forward();
        Vec3 r = new Vec3(-f.z, 0.0, f.x);
        return feet.add(r.scale(right)).add(f.scale(ahead)).add(0.0, up, 0.0);
    }

    /** Where JuMBO stands at this tick, along the ground. */
    private static Vec3 jumboWay(double s) {
        Vec3 d = JumboPass.direction(s);
        return new Vec3(d.x, 0.0, d.z).normalize();
    }

    /** {@code back} blocks from them on the side away from JuMBO, {@code up} up, {@code side} to the right of the way to it. */
    private static Vec3 behind(Stage x, float p, double back, double up, double side) {
        Vec3 feet = above(x.feet(p));
        // the way to it as the push is made, so the camera does not swing as JuMBO goes
        Vec3 to = jumboWay(JumboPass.PUSH);
        Vec3 right = new Vec3(-to.z, 0.0, to.x);
        return x.keep(feet.add(to.scale(-back)).add(right.scale(side)).add(0.0, up, 0.0), feet);
    }

    /** Their feet, or the land's own level over them when they stand well under it (the second run: in a quake's crack). */
    private static Vec3 above(Vec3 feet) {
        double land = FilmLand.level(feet);
        // (from a block and a half under it they are lifted little by little, so nothing jumps as someone falls in)
        double deep = JumboPass.smooth((land - feet.y - 1.5) / 2.5);
        return new Vec3(feet.x, Math.max(feet.y, land - 1.5 * (1.0 - deep)), feet.z);
    }

    /**
     * Whether they are at the bottom of a crack too narrow for a camera beside them, where the shot starts or where it ends
     * (asked for both, so that it never changes its mind half way): it would be in the wall, or in its lava. Where there is room for it, the shot is as ever.
     */
    private static boolean sunk(Vec3 feet, Vec3 from, Vec3 to) {
        Vec3 face = feet.add(0.0, 1.5, 0.0);
        return feet.y < FilmLand.level(feet) - 4.0 && !(FilmLand.sees(from, face) && FilmLand.sees(to, face));
    }

    /** The shots of the hand for someone in such a crack: from over them, down its middle, sinking closer; else from its edge. */
    private static Pose rim(Stage x, float p, double k) {
        Vec3 feet = x.feet(p);
        Vec3 face = feet.add(0.0, 1.5, 0.0);
        Vec3 pos = feet.add(jumboWay(JumboPass.PUSH).scale(-1.0)).add(0.0, lerp(k, 7.5, 6.0), 0.0);
        if (!FilmLand.sees(pos, face)) {
            pos = behind(x, p, lerp(k, 5.0, 3.5), lerp(k, 5.5, 4.5), 0.0);
        }
        return new Pose(pos, face, (float) lerp(k, 54.0, 48.0), 0.0F);
    }

    /** A point toward JuMBO, at {@code share} of its height in the sky, so the land stays in the frame's foot. */
    private static Vec3 up(Vec3 pos, double s, double share) {
        double rise = Math.toRadians(JumboPass.altitude(s) * share);
        return pos.add(jumboWay(s).scale(Math.cos(rise) * FAR)).add(0.0, Math.sin(rise) * FAR, 0.0);
    }

    /** Where the camera waits while the screen is space: over them, looking down (the land is ready when it comes back). */
    private static Pose aloft(Stage x, float p) {
        Vec3 feet = x.feet(p);
        Vec3 pos = feet.add(0.0, 90.0, 0.0);
        return new Pose(pos, feet.add(4.0, 0.0, 0.0), 60.0F, 0.0F);
    }

    private static double lerp(double k, double a, double b) {
        return a + (b - a) * k;
    }
}
