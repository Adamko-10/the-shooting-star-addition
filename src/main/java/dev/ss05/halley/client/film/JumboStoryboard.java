package dev.ss05.halley.client.film;

import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboWeather;
import dev.ss05.halley.client.film.MoonStoryboard.Path;
import dev.ss05.halley.client.film.MoonStoryboard.Pose;
import dev.ss05.halley.client.film.MoonStoryboard.Stage;
import dev.ss05.halley.client.film.MoonStoryboard.Take;
import dev.ss05.halley.client.jumbo.JumboFx;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> SA-03B JuMBO's main film (the previz Adam approved on 2026-12-10: 13 shots, 60 s; the Fable
 * session's {@code RETURN/previz/J1}): when each shot begins, on the strike's clock, and its shots in the world in
 * Luna's film types (see {@link MoonStoryboard} for how {@code k} and {@code stage} work).
 *
 * <p><b>The one rule.</b> Film tick = the strike's world tick (20 a second from the cast, at the remote's speed
 * slider). The film is a camera path and a HUD over the world's fixed events and never moves one: every shot that
 * shows a world event is written from that event's own constant in {@link JumboPlan} or {@code JumboWeather}, so if
 * those are retuned the film follows. The ticks in the comments are what the sums come to today.
 *
 * <p><b>Who reads this.</b> {@code client/jumbo/JumboCosmos} draws the space scene while {@link #inOrbit} is true
 * (the world camera only waits high over the caster then); {@code client/jumbo/JumboFilmHud} lays the bars, the
 * punches that hide the cuts to and from orbit, captions, readouts and scene cards; {@code compat/tss/client/
 * FilmTitle.jumbo} the title card; {@code compat/tss/client/JumboCutscene} hands {@link #takes} to RimuLib.
 *
 * <p><b>Length.</b> The previz is 60 s (1200 ticks). {@link JumboPlan#FILM_END} is 1080 today (54 s) and is not
 * this film's to change: the last shot and the fade to black hang from {@link #END}, so the film is 54 s until the
 * home session raises FILM_END to 1200 (Adam's open question 5), and 60 s from then on, with no edit here.
 *
 * <p>2026-12-12 (Fable): written on a PC without The Shooting Star's jars. It was compiled with plain javac against
 * NeoForge and RimuLib. First built and run on 2026-12-16 (the test harness, 854 x 480): the cameras are first guesses
 * corrected where that run showed a fault; Adam has not judged them yet.
 */
public final class JumboStoryboard {
    /** When the last shot ends: the remote hands the view back to the caster from there. */
    public static final int END = JumboPlan.FILM_END;

    // ---- where each shot begins (shot 1, THE REMOTE, begins at 0) ---------------------------------------------------
    /** Shot 2, LIFT-OFF: the pull straight up off the caster's shoulder, through the clouds. */
    public static final int LIFT = 30;
    /**
     * Shot 3, CLOUD TOPS: the cut to orbit. From here to {@link #FILM_LAND} the screen is JumboCosmos's scene.
     * 2026-12-12 (Fable, the lead's design): the previz flashes white at 30 and draws the lift-off itself; in the game
     * the lift-off is the real world (a real camera rising through the real clouds, as Roche's film does), and the
     * white punch that hides the cut to the space scene is here, at 60.
     */
    public static final int FILM_ORBIT = 60;
    /**
     * Shot 4, THE MARBLE: JuMBO whole, Earth a marble in front of it; the title card is in this shot.
     * 2026-12-18 (Fable, round 5; Adam: "the very intro shot of the earth to scale lasts a little too long"): shot 3 runs
     * 4.5 s (was 6.0 s, ORBIT_MARBLE 180); the 1.5 s freed go to shot 5, so shot 4 keeps its 7 s.
     */
    public static final int ORBIT_MARBLE = 150;
    /** The title card "SA-03B JuMBO" (FilmTitle.jumbo). 2026-12-18 (round 5): 1.5 s earlier with the cut (were 190, 300). */
    public static final int TITLE_IN = 160;
    public static final int TITLE_OUT = 270;
    /**
     * Shot 5, THE BRAKE: close on Earth, JuMBO filling the frame behind; Earth's spin slows from JumboPlan.BRAKE.
     * 2026-12-18 (Fable, round 5; Adam: "if u have to extend the shot a bit to show the earth slowing down"): from 290
     * (was 320) to FILM_LAND, 10.5 s, 6 of them slowing (JumboPlan.BRAKE 380, was 440).
     */
    public static final int ORBIT_BRAKE = 290;
    /**
     * Shot 6, THE SUN STOPS: back on the land (500 today), 44 ticks before the sky lurches; the sun stops at IMPACT.
     */
    public static final int FILM_LAND = JumboPlan.LURCH - 44;
    /**
     * Shot 7, THE WALL COMES: high and to the side, the sea drawn back and the pressure wall crossing the land (600).
     */
    public static final int SHOT_WALL = JumboPlan.IMPACT + 20;
    /**
     * The first whole tick at which the pressure wall has reached the caster (689 today; JumboPlan.front crosses 0 at
     * 688.57). The world's own hush, stopped frame and impact frames (JumboFx) hang from this moment; the film adds
     * none of its own to them.
     */
    public static final int WALL = JumboPlan.IMPACT + (int) Math.ceil(JumboPlan.FRONT_START / JumboPlan.FRONT_SPEED);
    /** Shot 8, THE HIT: behind the caster, very low, locked off, from just before the hush (668). */
    public static final int SHOT_HIT = WALL - 21;
    /** Shot 9, TORN UP: side-on, panning east with the debris, once the stopped frame has let go (711). */
    public static final int SHOT_TORN = WALL + 22;
    /**
     * THE SPLIT (722, the second blast; Adam's pick on 2026-12-10, "B: at tick 722"): the film's own impact frames
     * and the card "THE SPLIT". The world's first fissures open on this beat only with the config's jumbo_split_beat
     * (JumboWeather.SPLIT, the same tick); JumboFx then draws the impact frames and the film leaves its own out.
     */
    public static final int SPLIT = JumboWeather.SPLIT;
    /** How long the film's impact frames at the split run. */
    public static final int SPLIT_FRAMES = 10;
    /** Shot 10, THE LAND SPLITS: a high wide vista along the fissures (764). */
    public static final int SHOT_SPLITS = JumboPlan.JOLTS[2] + 6;
    /**
     * Shot 10b, FLUNG PAST (778 to SHOT_LIMIT): low on the land, looking up east-south-east at JuMBO's moon racing past
     * Earth (JumboWeather.flungMoon), until it sets into the eastern land. 2026-12-18 (Fable, round 5; Adam: "make the
     * moon flinging past earth visible in both no cutscene and cutscene"): the fissure shot ends here; its closest pass
     * (JumboWeather.FLING_CLOSEST, 790) is 12 ticks in.
     */
    public static final int SHOT_FLING = JumboWeather.FLING_CLOSEST - 12;
    /**
     * The fissure shot runs at least this long: without the split beat it would begin at SHOT_SPLITS (764), only 14
     * ticks before SHOT_FLING, so it begins this far before SHOT_FLING then (746; shot 9 hands over 18 ticks sooner).
     */
    private static final int SPLITS_AT_LEAST = 32;
    /** How much of the flung moon's own speed the camera of FLUNG PAST follows it at (it crosses 41 degrees a second at closest). */
    private static final double FLING_FOLLOW = 0.55;
    /** Shot 11, AT ITS LIMIT: close on the remote held up at JuMBO, 50 ticks before the lock (830). */
    public static final int SHOT_LIMIT = JumboPlan.LOCK - 50;
    /**
     * Shot 12, TIME LOCK: 3 s in orbit as JuMBO freezes (884 to 944). Adam was asked whether to keep it and has not
     * said; the previz's recommended answer (keep it) is built. Set to false and the film stays on the land: shot 11
     * runs on to {@link #FREEZE_TO} and no space scene or punch is drawn then.
     */
    public static final boolean FREEZE_ORBIT = true;
    public static final int FREEZE_FROM = JumboPlan.LOCK + 4;
    /**
     * Shot 13, FROZEN, from here (944 today) to {@link #END}: low and wide behind the caster, frozen JuMBO filling the
     * sky.
     */
    public static final int FREEZE_TO = JumboPlan.LOCK + 64;
    /** The film fades to black over its last ticks (the previz: 1160 to 1200). */
    public static final int FADE = 40;

    // ---- the cameras' own numbers (first guesses; first seen running on 2026-12-16) ---------------------------------
    /** How high the pull up off the caster's shoulder goes (through the clouds) before the cut to orbit: Roche's. */
    private static final double RISE = 480.0;
    /** How far off a look-at point in the sky is put: a Pose looks at a world POINT, never along a direction. */
    private static final double FAR = 200.0;
    /** Where the wind front comes from: JumboPlan.front counts along x, so the wall's face stands across x. */
    private static final Vec3 WEST = new Vec3(-1.0, 0.0, 0.0);
    /**
     * How many ticks the world holds its stopped frame once the wall has reached the camera: JumboFx.screen's
     * {@code stoppedWorld(window(hit, 0, 0.03, 0.7, 1.1))} holds it 0.7 s and has let go by 1.1 s (which is why
     * {@link #SHOT_TORN} is WALL + 22). Copied by hand: JumboFx has no constant for it.
     */
    private static final int HELD = 14;
    /** How far a blast (JumboPlan.JOLTS) rolls the camera, in degrees: what Roche's film gives a heavy piece. */
    private static final double JOLT = 1.6;
    /** How many ticks the turn from the remote up to JuMBO takes; it ends on the lock, as the beam fires. */
    private static final int RACK = 8;
    /**
     * Shot 10 looks along a fissure whose middle is within this many blocks of the caster. 110 is where JumboWeather
     * puts the first two of every cast (50 to 110 out), and with the camera 38 blocks from that middle it keeps the
     * camera inside 150 blocks of the caster (Adam plays at render distance 20).
     */
    private static final double REACH = 110.0;
    /** How fast shot 11's camera sinks back once the flood it was lifted over is gone, in blocks a tick. */
    private static final double SINK = 0.1;

    private JumboStoryboard() {
    }

    /** Whether the screen is the space scene at film tick {@code ct}: shots 3 to 5, and shot 12 if it is kept. */
    public static boolean inOrbit(float ct) {
        return ct >= FILM_ORBIT && ct < FILM_LAND || FREEZE_ORBIT && ct >= FREEZE_FROM && ct < FREEZE_TO;
    }

    /**
     * The film's cameras in the world, tiling the clock from 0 to {@link #END} with no gap. {@code origin} and
     * {@code seed} are the strike's (JumboFx.origin, the strike's seed): only shot 10 uses them, to find a fissure.
     *
     * <p><b>West is fixed, the caster's facing is not.</b> JuMBO stands a little south of west and the wall comes
     * out of the west for every cast, whichever way the caster faced. So "behind the caster" in shots 6, 8 and 13
     * means east of them, the caster between the camera and what is coming. Only shots 1, 2 and 11 (the remote in
     * the hand) and the wait over the clouds use the caster's own facing.
     *
     * <p><b>The world times its hit on the CAMERA's x, not the caster's.</b> JumboFx.screen starts the hush 18 ticks
     * before the wall reaches the camera's x (JumboFx.frontReaches: a tick sooner for every 7 blocks further west),
     * stops the picture as it gets there and has let go 22 ticks later. So shot 7's camera is never more than 18
     * blocks west of the caster (the hush would start inside shot 7), shot 8's is 3.2 blocks east of them (the wall
     * reaches it at 689.03, on the tick of {@link #WALL}, half a tick after it reaches the caster at 688.57), and shot
     * 9's is not east of them (the stopped frame would still be letting go after the cut). Whoever moves these cameras
     * east or west moves those moments with them.
     *
     * <p><b>The storm's dust shortens the view.</b> From the wall's hit on, JumboFx.fogDistance pulls the far fog in
     * (to about 130 blocks at render distance 20, less at a lower one), so shots 9 to 11 stay close to what they show.
     */
    public static List<Take> takes(Vec3 origin, long seed) {
        List<Take> takes = new ArrayList<>();
        // 1. THE REMOTE (0 to 30): close on the remote in the caster's hand, a slight push in; the cover flips, the
        //    button goes down at JumboPlan.PRESS. The opening camera of Roche's film and of Luna's, with the previz's
        //    lens (50).
        takes.add(Take.cut(0, LIFT, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 hand = frame(x, feet, 0.36, 1.38, 0.62);
            Vec3 pos = frame(x, feet, l(k, 1.3, 1.08), l(k, 1.72, 1.56), l(k, 2.0, 1.75));
            return new Pose(pos, hand, (float) l(k, 50.0, 46.0), 0.0F);
        }));
        // 2. LIFT-OFF (30 to 60), as Roche's: a whip turn to look straight down, then the pull straight up, faster and
        //    faster through the real clouds; at FILM_ORBIT it cuts to JumboCosmos's scene under JumboFilmHud's white
        //    punch. 2026-12-16 (Fable, J2, after the first run): the climb lasts to the cut itself (Roche's is over 4
        //    ticks before it). It stood at its full height for those ticks, the land out of sight below it and the
        //    game's own moon in the middle of the frame. Now it enters the clouds about 7 ticks before the cut, as the
        //    punch begins. Timed on the clock, not on k: RimuLib hands k eased (slow, fast, slow), which had the climb
        //    at its top well before the end.
        takes.add(Take.cut(LIFT, FILM_ORBIT, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 fw = x.forward();
            Vec3 across = new Vec3(-fw.z, 0.0, fw.x);
            double secs = (x.time(p) - LIFT) / 20.0;
            double whip = smooth(secs / 0.15);
            double rise = Math.min(1.0, Math.max(0.0, (secs - 0.1) / 1.4));
            double height = 2.2 + (RISE - 2.2) * (Math.exp(5.0 * rise) - 1.0) / (Math.exp(5.0) - 1.0);
            Vec3 pos = feet.add(fw.scale(-1.2 * (1.0 - whip))).add(across.scale(20.0 * rise * rise))
                .add(0.0, height, 0.0);
            double pitch = Math.toRadians(l((float) whip, 20.0, 87.0));
            Vec3 look = pos.add(fw.scale(Math.cos(pitch))).add(0.0, -Math.sin(pitch), 0.0);
            return new Pose(x.keep(pos, feet), look, (float) l((float) rise, 70.0, 55.0), 0.0F);
        }));
        // 3 to 5. CLOUD TOPS, THE MARBLE, THE BRAKE (60 to 500): JumboCosmos covers the screen; the camera waits
        //    where the pull up ended. The land stays loaded (chunk loading follows the player, not the camera), but it
        //    is not cheap to draw: looking straight down from RISE at fov 55, the camera takes in most of the loaded
        //    land under the scene (all of it at a short render distance). If the orbit shots drop frames, look up
        //    instead (REVIEW-cameras.md, K5).
        takes.add(Take.cut(FILM_ORBIT, FILM_LAND, (x, p, k) -> aloft(x, p)));
        // 6. THE SUN STOPS (500 to 600): low behind the caster (east of them), a little to their left so they stand
        //    right of the middle, looking JuMBO's way and half as high as it stands, so the land, the caster and the
        //    stampede are in the lower half and JuMBO in the upper; a slow rise. The sky slides from JumboPlan.LURCH
        //    and stops dead at IMPACT; the ring of light and the quake are the world's.
        //    The sun itself is in this frame only if the hour of the cast has it in the western sky: the film does
        //    not read the hour (the Fable session's RETURN/parts/J1-film/A-notes.md, finding 2).
        takes.add(Take.cut(FILM_LAND, SHOT_WALL, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            double t = x.time(p);
            Vec3 to = jumboWay(t);
            Vec3 right = new Vec3(-to.z, 0.0, to.x);
            Vec3 pos = x.keep(feet.add(to.scale(-3.4)).add(right.scale(-1.3)).add(0.0, l(k, 0.7, 1.9), 0.0), feet);
            return new Pose(pos, aim(pos, to, JumboPlan.altitude(t) * 0.5), 70.0F, 0.0F);
        }));
        // 7. THE WALL COMES (600 to 668): high and to the side, the previz's 60 up and 90 south of the caster, looking
        //    north-west over the land the wall is crossing, the caster small in the lower right; a slow track east
        //    (from 14 blocks west of the caster to 16 east: see "the CAMERA's x" above). It looks at a fixed place by
        //    the caster and reads nothing of the world, so it is the same shot with a shore under it or without.
        takes.add(Take.cut(SHOT_WALL, SHOT_HIT, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 pos = feet.add(l(k, -14.0, 16.0), 60.0, 90.0);
            return new Pose(x.keep(pos, feet), feet.add(-80.0, 20.0, -25.0), 60.0F, 0.0F);
        }));
        // 8. THE HIT (668 to 711): behind the caster (3.2 blocks east), very low, looking west a little above level
        //    with a very wide lens, locked off: the caster stands against the wall as it fills the frame. The hush,
        //    the stopped frame, the impact frames and the flash are the world's (JumboFx.screen) and the camera does
        //    nothing under them. Only once the stopped frame starts to let go (WALL + HELD) it rolls once and the
        //    lens punches out a little, dying away before the cut.
        takes.add(Take.cut(SHOT_HIT, SHOT_TORN, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 pos = x.keep(feet.add(3.2, 0.7, 0.0), feet);
            double since = x.time(p) - (WALL + HELD);
            boolean loose = since >= 0.0 && since < 12.0;
            float roll = loose ? (float) (2.0 * Math.sin(since * 2.4) * (1.0 - since / 12.0)) : 0.0F;
            float fov = (float) (since >= 0.0 ? 100.0 + 6.0 * Math.exp(-since / 3.0) : 100.0);
            return new Pose(pos, aim(pos, WEST, 12.0), fov, roll);
        }));
        // 9. TORN UP (711 to 764): side-on, the previz's 30 blocks south of the caster and a little above the ground,
        //    looking north across the wind; it pans east with what the wind carries, the caster sliding off to the
        //    left. A jolt with the blasts at 722 and 758.
        //    2026-12-12 (Fable, Adam's pick "B: at tick 722"): at SPLIT the lens punches out a little under the
        //    film's impact frames and the card THE SPLIT (JumboFilmHud's); the camera adds nothing else to that beat.
        //    2026-12-16 (Fable, J2): with jumbo_split_beat on, shot 10 takes over 12 ticks after the split (734), to see
        //    the first crack run: it opens at 728.
        //    2026-12-18 (Fable, round 5): shot 10 now ends at SHOT_FLING (778), so without the split beat it begins at
        //    746 (SHOT_FLING - SPLITS_AT_LEAST), not 764: 1.6 s on the fissure instead of 0.7 s.
        final int splits = JumboConfig.tuning().splitBeat() ? SPLIT + 12 : Math.min(SHOT_SPLITS, SHOT_FLING - SPLITS_AT_LEAST);
        takes.add(Take.cut(SHOT_TORN, splits, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            double t = x.time(p);
            double split = t - SPLIT;
            float fov = (float) (split >= 0.0 && split < 8.0 ? 60.0 + 6.0 * Math.exp(-split / 3.0) : 60.0);
            Vec3 pos = feet.add(-4.0, 3.0, 30.0);
            return new Pose(x.keep(pos, feet), feet.add(l(k, 8.0, 28.0), 2.5, 0.0), fov, jolt(t));
        }));
        // 10. THE LAND SPLITS (734 or 746 to 778 since round 5; was 764 to 830): high over a fissure, looking west along
        //     it; a slow push.
        //     The fissure is picked by crack(...) as the shot begins. Its middle is where it is widest and where it
        //     opens from. With none in reach the same camera stands over the torn land round the caster, looking due
        //     west. The ground at the fissure is taken to be as high as the caster's feet.
        //     2026-12-12 (Fable): a fissure runs any way (JumboWeather gives each a random heading), so "west" and
        //     "along it" cannot both always hold: the camera looks between the two, the fissure's own line (the way
        //     of it that runs west) and due west weighed 1 to 0.8. It is then never more than about 50 degrees off
        //     west nor 40 off the fissure's line.
        //     2026-12-12 (Fable): 32 blocks up and 36 back, not the previz's 45 up: the storm's dust (see above)
        //     would hide a fissure seen from further off.
        //     2026-12-18 (Fable, round 5): it ends at SHOT_FLING (778), where FLUNG PAST takes over (was SHOT_LIMIT).
        final Vec3[] shot = new Vec3[2];
        takes.add(Take.cut(splits, SHOT_FLING, (x, p, k) -> {
            if (shot[1] == null) {
                // once, on the shot's first frame: by now the server has told of the fissures it tore next to players
                JumboWeather.Fissure pick = crack(origin, seed, splits);
                Vec3 run = pick == null ? WEST : new Vec3(pick.x1() - pick.x0(), 0.0, pick.z1() - pick.z0()).normalize();
                shot[0] = pick == null ? null : pick.at(0.5);
                // of its two ways the one that runs west (into the wind, JuMBO's side of the sky), then turned toward
                // due west
                shot[1] = (run.x > 0.0 ? run.scale(-1.0) : run).add(WEST.scale(0.8)).normalize();
            }
            Vec3 crack = shot[0];
            Vec3 view = shot[1];
            Vec3 feet = x.feet(p);
            Vec3 mid = crack == null ? feet : new Vec3(crack.x, feet.y, crack.z);
            Vec3 side = new Vec3(-view.z, 0.0, view.x);
            // a little off the line through its middle, to the caster's side of it (the land surest to be loaded)
            double near = (feet.x - mid.x) * side.x + (feet.z - mid.z) * side.z < 0.0 ? -10.0 : 10.0;
            Vec3 pos = mid.add(view.scale(-l(k, 36.0, 26.0))).add(side.scale(near)).add(0.0, l(k, 32.0, 28.0), 0.0);
            return new Pose(x.keep(pos, feet), mid.add(view.scale(40.0)), 75.0F, jolt(x.time(p)));
        }));
        // 10b. FLUNG PAST (778 to 830; 2026-12-18, Fable, round 5): low on the land a few blocks north-west of the caster,
        //     looking up east-south-east with a 70 lens at JuMBO's moon racing past Earth, drawn by the world's own sky
        //     (JumboSky: the film camera is the world camera). The camera aims along the moon's own path
        //     (JumboWeather.flungMoon) at FLING_FOLLOW of its speed, centred on its closest pass: the moon leads the frame
        //     a little, from upper right of the middle at 778 to the lower part as it sets into the eastern land (computed:
        //     the aim tilts from 54 degrees up to 14, about 15 degrees a second; F-notes.md). A jolt with the blast at 800.
        takes.add(Take.cut(SHOT_FLING, SHOT_LIMIT, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            double t = x.time(p);
            Vec3 pos = x.keep(feet.add(-4.0, l(k, 1.2, 1.5), -2.5), feet);
            double[] size = new double[1];
            Vec3 way = JumboWeather.flungMoon(JumboWeather.FLING_CLOSEST + (t - JumboWeather.FLING_CLOSEST) * FLING_FOLLOW, size);
            if (way == null) {
                // only if the moon's window were ever moved off this shot: look where it passes closest
                way = new Vec3(0.61, 0.70, 0.37).normalize();
            }
            return new Pose(pos, pos.add(way.scale(FAR)), 70.0F, jolt(t));
        }));
        // 11. AT ITS LIMIT (830 to 884): close on the remote, from low down, JuMBO filling the sky behind it; a slow
        //     push in, a jolt with the last blast (848), and over the last RACK ticks before the lock the camera
        //     turns up from the remote to JuMBO, so the beam (JumboFx.beam) leaves the bottom of the frame for it.
        //     The hand is where JumboFx.remoteAt roots the motes and the beam for a caster seen from outside and
        //     looking level. The camera is on the far side of the hand from JuMBO, and off that line to the side the
        //     hand is on, so the caster's body is never between the camera and the hand whichever way they face.
        //     It is kept out of the ground because it is that low; the other close shot (1) is not.
        //     With FREEZE_ORBIT off this shot runs on to FREEZE_TO, looking up at JuMBO freezing.
        //     2026-12-16 (Fable, J2, seen in two test runs): the blasts can dig the ground out from under the caster, and
        //     the sea's flood can still stand here as the shot begins. The camera then stands just over the land or
        //     the water (clear(...), closer to it than Stage.keep), and looks a little lower with a wider lens, so
        //     the caster and JuMBO are still in the frame (the remote hardly is); over deep water lower again (that last
        //     part is computed, not seen). Once the water leaves it sinks back, at SINK blocks a tick at most.
        final double[] over = {0.0, SHOT_LIMIT};
        takes.add(Take.cut(SHOT_LIMIT, FREEZE_ORBIT ? FREEZE_FROM : FREEZE_TO, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            double t = x.time(p);
            Vec3 hand = frame(x, feet, 0.36, 1.1, 0.45);
            Vec3 to = jumboWay(t);
            Vec3 across = new Vec3(-to.z, 0.0, to.x);
            double side = (hand.x - feet.x) * across.x + (hand.z - feet.z) * across.z < 0.0 ? -0.5 : 0.5;
            Vec3 low = new Vec3(hand.x, feet.y + 0.45, hand.z);
            Vec3 wanted = low.add(to.scale(-l(k, 1.3, 1.05))).add(across.scale(side));
            over[0] = Math.max(clear(wanted).y - wanted.y, over[0] - SINK * Math.max(0.0, t - over[1]));
            over[1] = t;
            Vec3 pos = wanted.add(0.0, Math.max(0.0, over[0]), 0.0);
            double rack = smooth((t - (JumboPlan.LOCK - RACK)) / RACK);
            // both ends of the turn are put equally far off, so it turns evenly
            double up = Math.min(1.0, over[0] / 0.9);
            Vec3 remote = pos.add(hand.subtract(wanted).add(0.0, -0.2 * up - 0.6 * Math.max(0.0, over[0] - 0.9), 0.0).normalize().scale(FAR));
            Vec3 look = remote.lerp(pos.add(JumboPlan.direction(t).scale(FAR)), rack);
            return new Pose(pos, look, (float) (l((float) rack, 40.0, 46.0) + 26.0 * up), jolt(t));
        }));
        // 12. TIME LOCK (884 to 944), only if it is kept: JumboCosmos covers the screen; the camera waits over the
        //     clouds again.
        if (FREEZE_ORBIT) {
            takes.add(Take.cut(FREEZE_FROM, FREEZE_TO, (x, p, k) -> aloft(x, p)));
        }
        // 13. FROZEN (944 to END): low and wide behind the caster (east of them, a little to their left), JuMBO
        //     frozen in its ring of clock marks filling the sky; a very slow pull back and rise to the end. Written
        //     on k, so it is the same move over 136 ticks today and over 256 once FILM_END is 1200.
        //     2026-12-12 (Fable): after the space scene it is a cut, as Roche's return to the land is (a sweep would
        //     blend in from the camera waiting 480 blocks up); with FREEZE_ORBIT off it sweeps in from shot 11, as
        //     Roche's last take does.
        Path frozen = (x, p, k) -> {
            Vec3 feet = x.feet(p);
            double t = x.time(p);
            float e = (float) smooth(k);
            Vec3 to = jumboWay(t);
            Vec3 right = new Vec3(-to.z, 0.0, to.x);
            Vec3 back = feet.add(to.scale(-l(e, 4.5, 12.0))).add(right.scale(-1.6)).add(0.0, l(e, 1.1, 3.0), 0.0);
            Vec3 pos = x.keep(back, feet);
            return new Pose(pos, aim(pos, to, JumboPlan.altitude(t) * l(e, 0.5, 0.42)), 80.0F, 0.0F);
        };
        takes.add(FREEZE_ORBIT ? Take.cut(FREEZE_TO, END, frozen) : Take.sweep(FREEZE_TO, END, 8, frozen));
        return takes;
    }

    /**
     * The fissure shot 10 looks at (2026-12-16, Fable, J2): one that opens by the time the shot has run half a second,
     * with its middle within REACH of the cast. One with water over its middle comes last (the server cuts nothing under
     * water: in a test run the shot showed the lake), one torn open next to a player comes first (close, and sure to be
     * cut), then the nearest. Null with none in reach.
     */
    @Nullable
    private static JumboWeather.Fissure crack(Vec3 origin, long seed, int from) {
        JumboFx fx = JumboFx.current();
        JumboWeather.Fissure pick = null;
        double best = Double.MAX_VALUE;
        for (JumboWeather.Fissure f : fx != null ? fx.fissures() : JumboWeather.fissures(seed, origin)) {
            Vec3 middle = f.at(0.5);
            double away = Math.hypot(middle.x - origin.x, middle.z - origin.z);
            if (f.opens() > from + 10 || away > REACH) {
                continue;
            }
            double cost = away + (f.index() >= 100 ? 0.0 : 200.0) + (wet(middle) ? 1000.0 : 0.0);
            if (cost < best) {
                best = cost;
                pick = f;
            }
        }
        return pick;
    }

    /**
     * {@code pos}, or a third of a block over the blocks or the water it is in (looked for at most four blocks up): for
     * shot 11, whose camera stands at knee height.
     */
    private static Vec3 clear(Vec3 pos) {
        ClientLevel level = Minecraft.getInstance().level;
        BlockPos at = BlockPos.containing(pos);
        if (level == null || !level.getChunkSource().hasChunk(at.getX() >> 4, at.getZ() >> 4)) {
            return pos;
        }
        for (int i = 0; i <= 4; i++) {
            BlockPos here = at.above(i);
            if (level.getBlockState(here).getCollisionShape(level, here).isEmpty() && level.getFluidState(here).isEmpty()) {
                return i == 0 ? pos : new Vec3(pos.x, here.getY() + 0.35, pos.z);
            }
        }
        return pos;
    }

    /** Whether the land's top here is water, as far as this client has the land. */
    private static boolean wet(Vec3 at) {
        ClientLevel level = Minecraft.getInstance().level;
        BlockPos column = BlockPos.containing(at);
        if (level == null || !level.getChunkSource().hasChunk(column.getX() >> 4, column.getZ() >> 4)) {
            return false;
        }
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column).below();
        return level.getFluidState(top).is(FluidTags.WATER);
    }

    /** Where the world camera waits while JumboCosmos's scene covers the screen: where shot 2's pull up ended. */
    private static Pose aloft(Stage x, float p) {
        Vec3 feet = x.feet(p);
        Vec3 fw = x.forward();
        Vec3 pos = feet.add(new Vec3(-fw.z, 0.0, fw.x).scale(20.0)).add(0.0, RISE, 0.0);
        return new Pose(x.keep(pos, feet), pos.add(fw.scale(0.05)).add(0.0, -1.0, 0.0), 55.0F, 0.0F);
    }

    /** The way to JuMBO along the ground at tick {@code t} (a level unit vector): a little south of west. */
    private static Vec3 jumboWay(double t) {
        Vec3 dir = JumboPlan.direction(t);
        return new Vec3(dir.x, 0.0, dir.z).normalize();
    }

    /**
     * A world point to look at: {@link #FAR} blocks from {@code pos} along the level unit vector {@code way}, raised
     * {@code pitch} degrees. With {@link #jumboWay} and JumboPlan.altitude it is JuMBO's middle in the sky.
     */
    private static Vec3 aim(Vec3 pos, Vec3 way, double pitch) {
        double rad = Math.toRadians(pitch);
        return pos.add(way.scale(FAR * Math.cos(rad))).add(0.0, FAR * Math.sin(rad), 0.0);
    }

    /** The camera's roll at tick {@code t}, in degrees: a short dying rock after each of the world's blasts. */
    private static float jolt(double t) {
        float roll = 0.0F;
        for (int blast : JumboPlan.JOLTS) {
            double since = t - blast;
            if (since >= 0.0 && since < 10.0) {
                roll += (float) (JOLT * Math.sin(since * 2.6) * (1.0 - since / 10.0));
            }
        }
        return roll;
    }

    private static double smooth(double x) {
        double k = Math.min(1.0, Math.max(0.0, x));
        return k * k * (3.0 - 2.0 * k);
    }

    private static double l(float k, double a, double b) {
        return a + (b - a) * k;
    }

    private static Vec3 frame(Stage x, Vec3 anchor, double r, double u, double f) {
        Vec3 fw = x.forward();
        Vec3 rt = new Vec3(-fw.z, 0.0, fw.x);
        return anchor.add(rt.x * r + fw.x * f, u, rt.z * r + fw.z * f);
    }
}
