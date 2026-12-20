package dev.ss05.halley.client.jumbo;

import com.mojang.blaze3d.platform.Window;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboWeather;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.film.JumboStoryboard;
import dev.ss05.halley.client.proxima.ProximaHud;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;

/**
 * <b>FABLE'S FILE.</b> SA-03B JuMBO's film overlay, the flat layer of the film Adam approved as a previz on
 * 2026-12-10 ({@code RETURN/previz/J1}), modelled on Roche's ({@code client/roche/RocheHud}): the letterbox closing
 * in, corner marks in JuMBO's tan, the white punches that hide the cuts to and from the space scene, the film's own
 * impact frames at THE SPLIT, the fade to black at the end, and what the captions and readouts say and where they
 * stand.
 *
 * <p><b>How it sits in the film.</b> {@code compat/tss/client/StarClientBridge.renderFilmHud} calls
 * {@code JumboCosmos.render} first (the space scene, outside RimuLib's overlay, in window pixels), then inside
 * UiApi.overlay, in RimuLib's overlay units and in this order: {@link #film} (everything here that is a plain fill),
 * {@code FilmTitle.caption} with {@link #caption}, then {@code FilmTitle.jumbo}, which draws
 * {@link #readouts} and the title and scene cards. This file may not name RimuLib (only compat/tss may), and the
 * films' lettering is RimuLib's, so the words are only listed here ({@link Readout}) and drawn there.
 *
 * <p><b>The one rule</b> ({@link JumboStoryboard}): film tick = the strike's world tick. Nothing here moves or adds
 * a world event. The hush, the stopped frame, the impact frames and the white flash as the pressure wall hits are
 * {@code JumboFx}'s own, and from {@link JumboStoryboard#SHOT_HIT} to {@link JumboStoryboard#SHOT_TORN} this file
 * puts no word on the screen (the previz: "silence on screen too").
 *
 * <p>2026-12-12 (Fable): written on a PC without The Shooting Star's jars. It was compiled with plain javac against
 * NeoForge and RimuLib, never built as a mod and NEVER RUN IN A GAME: nobody has seen a frame of it. Every place,
 * size, colour and fade time below is a first guess taken from the previz page (a 1280 x 720 drawing).
 */
public final class JumboFilmHud {
    /** The film's ink: the tan of JuMBO's bands (the previz's labels), and a pale cream for the readouts. */
    public static final int INK = 0xE2C49C;
    public static final int PALE = 0xFFF4E2;
    /** A readout that has reached its limit: the spin at nought, the remote's load past 400% (the previz's red). */
    private static final int ALARM = 0xFF8A66;
    /**
     * The cold pale of frozen JuMBO (the same as FilmTitle.JUMBO_COLD, the TIME LOCK card's), for the punches at the
     * cut to orbit and back as it is locked in time.
     */
    private static final int COLD = 0xE6F0FF;

    /**
     * The ground's speed at the equator as Earth turns once in 24 hours: 40,075 km round / 24 h = 1,670 km/h. The
     * film's spin readout starts from it.
     */
    private static final double EQUATOR_KMH = 1670.0;
    private static final double MILE_KM = 1.609344;
    /**
     * The pressure wall's height in blocks. It is a local number in JumboFx.wall ("double height = 240.0", read on
     * 2026-12-12), not a constant this file can name: if the wall is retuned there, this must follow by hand.
     */
    private static final int WALL_HEIGHT = 240;
    /**
     * The remote's load at the start and the end of its overload, in percent: JumboPlan.OVERLOAD's own comment
     * ("LOAD 100% to 480%"). JumboFx shows no number for it; it drives its charge-up with the same fraction of the
     * way from OVERLOAD to LOCK that {@link #load} uses, so the readout climbs in step with the glow.
     */
    private static final int LOAD_FROM = 100;
    private static final int LOAD_TO = 480;
    private static final int LOAD_ALARM = 400;

    // ---- where the lettering stands, as fractions of the frame (x of its width, y of its height) -------------------
    /** The readouts' right edge and their lines' baselines, top right under the bar: the previz's, unseen. */
    private static final float READ_X = 0.925F;
    private static final float LABEL_Y = 0.158F;
    private static final float VALUE_Y = 0.219F;
    private static final float LABEL2_Y = 0.275F;
    private static final float VALUE2_Y = 0.33F;
    private static final float NOTE_Y = 0.369F;
    /** The lettering's cap heights, as fractions of the frame's height (the previz's sizes, unseen). */
    private static final float LABEL_CAP = 0.016F;
    private static final float VALUE_CAP = 0.042F;
    private static final float VALUE2_CAP = 0.035F;
    private static final float NOTE_CAP = 0.014F;
    /**
     * Where "EARTH, TO SCALE" stands in shot 3: just over the top of the Earth-size ring JumboCosmos holds at
     * (RING_X, RING_Y) = (0.33, 0.60), about 0.17 of the height in radius. Move them together.
     */
    public static final float SCALE_X = JumboCosmos.RING_X;
    public static final float SCALE_Y = JumboCosmos.RING_Y - 0.21F;

    private JumboFilmHud() {
    }

    /**
     * One piece of the film's lettering for FilmTitle.jumbo to draw: where it stands ({@code x}, {@code y}: fractions
     * of the frame, y its baseline), how it is set about x ({@code align}: 0 from its left end, 0.5 centred, 1 from
     * its right end), its cap height as a fraction of the frame's height, whether it is a number (the fixed-width
     * face, so that changing figures do not shuffle) or a label, its colour and how strongly it shows.
     */
    public record Readout(String text, float x, float y, float align, float cap, boolean number, int rgb, float alpha) {
    }

    /** The bars, the corner marks, the punches at the cuts, the impact frames at the split and the last fade. */
    public static void film(GuiGraphicsExtractor g, float ct, float weight, int w, int h) {
        if (!FilmView.shows(FilmView.JUMBO)) {
            return;
        }
        if (Float.isNaN(ct)) {
            return;
        }
        float fade = fade(weight);
        if (fade <= 0.01F) {
            return;
        }
        int a = (int) (fade * 255.0F);
        // the white punch through the cloud layer that hides the cut to orbit, and the one back down to the land
        fill(g, w, h, 0xFFFFFF, toOrbit(ct) * fade);
        fill(g, w, h, PALE, toLand(ct) * 0.9F * fade);
        // 2026-12-12 (Fable): the two cuts round shot 12 only when that shot is kept. The previz's second helper
        // found three seconds of white screen with the orbit cut switched off; here no punch is drawn then
        if (JumboStoryboard.FREEZE_ORBIT) {
            fill(g, w, h, COLD, toFreeze(ct) * fade);
            fill(g, w, h, COLD, fromFreeze(ct) * 0.9F * fade);
        }
        split(g, ct, fade, w, h);
        int bar = (int) (h * 0.055F * Mth.clamp(ct / 12.0F, 0.0F, 1.0F) * fade);
        if (bar > 0) {
            g.fill(0, 0, w, bar, (int) (a * 0.92F) << 24);
            g.fill(0, h - bar, w, h, (int) (a * 0.92F) << 24);
        }
        int ink = a << 24 | INK;
        int m = 12 + bar;
        corner(g, 12, m, 22, 1, 1, ink);
        corner(g, w - 12, m, 22, -1, 1, ink);
        corner(g, 12, h - m, 22, 1, -1, ink);
        corner(g, w - 12, h - m, 22, -1, -1, ink);
        // the remote's load as a bar under its number (the number itself is one of the readouts)
        float load = loadShown(ct) * fade;
        if (load > 0.01F) {
            int x1 = Math.round(w * READ_X);
            int x0 = x1 - Math.round(w * 0.156F);
            int y0 = Math.round(h * 0.236F);
            int y1 = y0 + Math.max(2, Math.round(h * 0.007F));
            double full = (load(ct) - LOAD_FROM) / (double) (LOAD_TO - LOAD_FROM);
            g.fill(x0, y0, x1, y1, (int) (load * 0.25F * 255.0F) << 24 | 0xFFFFFF);
            g.fill(x0, y0, x0 + (int) Math.round((x1 - x0) * full), y1,
                (int) (load * 255.0F) << 24 | (load(ct) > LOAD_ALARM ? ALARM : PALE));
        }
        // the film goes out to black over its last ticks (it hangs from END: 54 s today, 60 s if FILM_END is raised)
        float out = smooth((ct - (JumboStoryboard.END - JumboStoryboard.FADE)) / JumboStoryboard.FADE);
        fill(g, w, h, 0x000000, out * fade);
    }

    /**
     * The film's caption this frame (the previz's five, each held three seconds or more, none across a cut to or from
     * orbit and none from SHOT_HIT to SHOT_TORN), with how strongly it shows; null for none. Like Roche's they are
     * English in the code and always on: the previz's "Educational captions" switch is not built, because the mod has
     * no such setting yet and HalleyClientConfig is not this file's to change.
     */
    public static ProximaHud.@Nullable Caption caption(float ct, float weight) {
        if (!FilmView.shows(FilmView.JUMBO) || Float.isNaN(ct)) {
            return null;
        }
        float fade = fade(weight);
        if (fade <= 0.01F) {
            return null;
        }
        String caption;
        String detail;
        float from;
        float to;
        if (ct >= JumboStoryboard.FILM_ORBIT + 10 && ct < JumboStoryboard.ORBIT_MARBLE - 10) {
            // shot 3, over the cloud tops (70 to 140 since round 5, 2026-12-18; was 70 to 170)
            from = JumboStoryboard.FILM_ORBIT + 10;
            to = JumboStoryboard.ORBIT_MARBLE - 10;
            caption = "JuMBO · a Jupiter-Mass Binary Object";
            detail = "candidate planet pairs with no star, reported in the Orion Nebula (JWST, 2023)";
        } else if (ct >= JumboStoryboard.ORBIT_BRAKE + 10 && ct < JumboPlan.BRAKE - 10) {
            // shot 5, before the brake bites (300 to 370 since round 5, 2026-12-18; was 330 to 430). Its sound under the cut
            // is now one soft deep swell (art/make_jumbo_film.sh), not the metal pass and drag Adam asked to have removed
            from = JumboStoryboard.ORBIT_BRAKE + 10;
            to = JumboPlan.BRAKE - 10;
            caption = "Its tides grip the Earth";
            detail = "the Moon slows our spin by 2 ms a century · JuMBO does it in seconds";
        } else if (ct >= JumboPlan.IMPACT + 4 && ct < JumboStoryboard.SHOT_HIT - 8) {
            // from the sun stopping to just before the hush (584 to 660): gone before SHOT_HIT's silence
            from = JumboPlan.IMPACT + 4;
            to = JumboStoryboard.SHOT_HIT - 8;
            caption = "The ground has stopped. The air has not.";
            detail = "at the equator the ground moves east at " + speed(EQUATOR_KMH);
        } else if (ct >= JumboStoryboard.SHOT_TORN + 5 && ct < Math.min(JumboStoryboard.SHOT_SPLITS + 16, JumboStoryboard.SHOT_FLING)) {
            // once the stopped frame has let go (716 to 778). 2026-12-18 (Fable, round 5): gone by the cut to FLUNG PAST
            // (it ran to 780, across that cut)
            from = JumboStoryboard.SHOT_TORN + 5;
            to = Math.min(JumboStoryboard.SHOT_SPLITS + 16, JumboStoryboard.SHOT_FLING);
            caption = "A wind from the west";
            detail = "stop the ground and the air keeps going";
        } else if (ct >= JumboStoryboard.SHOT_FLING && ct < JumboStoryboard.SHOT_LIMIT) {
            // round the flung moon's closest pass. The previz's own words; "tick 790" is the world's number, written from
            // its constant, and may want plainer words once Adam has seen it. 2026-12-19 (Fable, round 5 fix A2): on the
            // FLUNG PAST shot itself (778 to 830; it ran 784 to 846, into the remote's close-up)
            from = JumboStoryboard.SHOT_FLING;
            to = JumboStoryboard.SHOT_LIMIT;
            caption = "One of its moons, flung past Earth";
            detail = "closest at tick " + JumboWeather.FLING_CLOSEST;
        } else {
            return null;
        }
        return new ProximaHud.Caption(caption, detail, fade * inOut(ct, from, to, 8.0F));
    }

    /**
     * The film's readouts and its one label this frame, for FilmTitle.jumbo to draw in RimuLib's lettering (an empty
     * list when there are none). They dip to nothing under the white of a cut and come back after it.
     */
    public static List<Readout> readouts(float ct, float weight) {
        List<Readout> list = new ArrayList<>();
        if (!FilmView.shows(FilmView.JUMBO) || Float.isNaN(ct)) {
            return list;
        }
        float fade = fade(weight) * (1.0F - white(ct));
        if (fade <= 0.01F) {
            return list;
        }
        // shot 3: the label over JumboCosmos's Earth-size ring, fading on the ring's own ticks. Wider than 16:9 the
        // scene solves shot 3 at 16:9, so the ring stands nearer the middle: the label follows by the same sum
        // (JumboCosmos.camera)
        float scale = Math.min(smooth((ct - (JumboStoryboard.FILM_ORBIT + 15)) / 20.0F),
            1.0F - smooth((ct - (JumboStoryboard.ORBIT_MARBLE - 10)) / 10.0F)) * fade;
        if (scale > 0.01F) {
            Window window = Minecraft.getInstance().getWindow();
            float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
            float scaleX = 0.5F + (SCALE_X - 0.5F) * Math.min(1.0F, (16.0F / 9.0F) / aspect);
            list.add(new Readout("EARTH, TO SCALE", scaleX, SCALE_Y, 0.5F, 0.0175F, false, 0xEEF2F8, 0.8F * scale));
        }
        // shots 5 and 6 (380 to 600 since round 5; was 440 to 600): Earth's spin falling and its day growing longer from the brake, then
        // STOPPED from the IMPACT to the end of shot 6
        float brake = inOut(ct, JumboPlan.BRAKE, JumboStoryboard.SHOT_WALL, 10.0F) * fade;
        if (brake > 0.01F) {
            double left = spinLeft(ct);
            boolean stopped = ct >= JumboPlan.IMPACT;
            list.add(new Readout("EARTH'S SPIN", READ_X, LABEL_Y, 1.0F, LABEL_CAP, false, INK, brake));
            list.add(new Readout(speed(EQUATOR_KMH * left), READ_X, VALUE_Y, 1.0F, VALUE_CAP, true,
                stopped ? ALARM : PALE, brake));
            list.add(new Readout("DAY LENGTH", READ_X, LABEL2_Y, 1.0F, LABEL_CAP, false, INK, brake));
            // a day is one turn: at this fraction of the spin it lasts 24 h / the fraction; capped at 1,200 h (the
            // previz's largest), so interpolated frames in the last tick do not flash huge numbers
            list.add(new Readout(stopped ? "STOPPED" : hours(Math.min(24.0 / left, 1200.0)), READ_X, VALUE2_Y, 1.0F,
                VALUE2_CAP, true, stopped ? ALARM : PALE, brake));
            if (ct < JumboStoryboard.FILM_LAND) {
                // only over the space scene, whose Earth is drawn turning far faster than once a day
                list.add(new Readout("spin shown sped up", READ_X, NOTE_Y, 1.0F, NOTE_CAP, false, PALE, brake * 0.8F));
            }
        }
        // shot 7: the pressure wall's distance from the caster, counting down. Gone by SHOT_HIT, where the hush begins
        float wall = inOut(ct, JumboStoryboard.SHOT_WALL, JumboStoryboard.SHOT_HIT, 5.0F) * fade;
        if (wall > 0.01F) {
            // JumboPlan.front: how far east of the caster's x the wall is; negative while it is still to the west
            double away = Math.max(0.0, -JumboPlan.front(ct));
            double perSecond = JumboPlan.FRONT_SPEED * 20.0;
            list.add(new Readout("PRESSURE WALL", READ_X, LABEL_Y, 1.0F, LABEL_CAP, false, INK, wall));
            list.add(new Readout(String.format(Locale.ROOT, "%,d blocks", Math.round(away)), READ_X, VALUE_Y, 1.0F,
                VALUE_CAP, true, PALE, wall));
            String note = String.format(Locale.ROOT, "%d high · %d a second · hits in %.1f s", WALL_HEIGHT,
                Math.round(perSecond), away / perSecond);
            list.add(new Readout(note, READ_X, VALUE_Y + 0.042F, 1.0F, NOTE_CAP, true, PALE, wall * 0.9F));
        }
        // shots 9 to 11: the remote's load, from the overload to the lock (its bar is drawn in film)
        float load = loadShown(ct) * fade;
        if (load > 0.01F) {
            int percent = load(ct);
            list.add(new Readout("REMOTE LOAD", READ_X, LABEL_Y, 1.0F, LABEL_CAP, false, INK, load));
            list.add(new Readout(percent + "%", READ_X, VALUE_Y, 1.0F, VALUE_CAP, true,
                percent > LOAD_ALARM ? ALARM : PALE, load));
        }
        return list;
    }

    /**
     * How much of Earth's spin is left at film tick {@code ct} (1 to 0): whole until JumboPlan.BRAKE, then falling in
     * a straight line to nothing at JumboPlan.IMPACT, where the sun stops. This is the previz's line for its readout
     * and for its drawn Earth; the world itself has no number for the spin between those two ticks (JumboPlan.lurch
     * only says how the sky slides over the last 36). Public, but only this file reads it: JumboCosmos.earthTurn draws
     * the same straight-line slowing on its own (from JumboPlan.lurch), so a change to this line must be made there
     * too.
     */
    public static double spinLeft(double ct) {
        return Mth.clamp(1.0 - (ct - JumboPlan.BRAKE) / (double) (JumboPlan.IMPACT - JumboPlan.BRAKE), 0.0, 1.0);
    }

    /**
     * The remote's load in percent at film tick {@code ct}: LOAD_FROM at JumboPlan.OVERLOAD, LOAD_TO at
     * JumboPlan.LOCK, in a straight line (JumboFx's own "load" fraction for its charge-up, as a percentage).
     */
    public static int load(double ct) {
        double k = Mth.clamp((ct - JumboPlan.OVERLOAD) / (double) (JumboPlan.LOCK - JumboPlan.OVERLOAD), 0.0, 1.0);
        return (int) Math.round(LOAD_FROM + (LOAD_TO - LOAD_FROM) * k);
    }

    /** How strongly the load's readout and bar show: from the overload to the cut to orbit at the freeze. */
    private static float loadShown(float ct) {
        return inOut(ct, JumboPlan.OVERLOAD, JumboStoryboard.FREEZE_FROM, 6.0F) * (1.0F - white(ct));
    }

    // ---- The cuts to and from the space scene. ----------------------------------------------------------------------

    /**
     * The punch at the cut to orbit (FILM_ORBIT), as Roche's: white from 8 ticks before it to 9 after. 2026-12-16
     * (Fable, J2): was 6; it now starts as the camera reaches the clouds (JumboStoryboard, shot 2).
     */
    private static float toOrbit(float ct) {
        return punch(ct, JumboStoryboard.FILM_ORBIT, 8.0F);
    }

    /** And back down to the land (FILM_LAND). */
    private static float toLand(float ct) {
        return punch(ct, JumboStoryboard.FILM_LAND, 5.0F);
    }

    /**
     * The cut to orbit as JuMBO is locked in time (FREEZE_FROM, 4 ticks after the lock): it rises from the lock
     * itself, where JumboFx's own pale flash already is, so the beam's first frames are not whited out before it.
     */
    private static float toFreeze(float ct) {
        return punch(ct, JumboStoryboard.FREEZE_FROM, JumboStoryboard.FREEZE_FROM - JumboPlan.LOCK);
    }

    private static float fromFreeze(float ct) {
        return punch(ct, JumboStoryboard.FREEZE_TO, 5.0F);
    }

    /** How white the screen is with the punches (0 to 1): the readouts dip under it. */
    private static float white(float ct) {
        float white = Math.max(toOrbit(ct), toLand(ct));
        if (JumboStoryboard.FREEZE_ORBIT) {
            white = Math.max(white, Math.max(toFreeze(ct), fromFreeze(ct)));
        }
        return white;
    }

    /**
     * A punch that hides a hard cut at tick {@code at}: up over the {@code lead} ticks before it (full one tick
     * before the cut), held across it, gone 9 ticks after (Roche's two punches, with their numbers).
     */
    static float punch(float ct, float at, float lead) {
        return smooth((ct - (at - lead)) / Math.max(1.0F, lead - 1.0F)) * (1.0F - smooth((ct - (at + 1.0F)) / 8.0F));
    }

    // ---- The split. -------------------------------------------------------------------------------------------------

    /**
     * 2026-12-12 (Fable, Adam's pick "B: at tick 722"): the film's own impact frames at THE SPLIT, the second blast.
     * Five frames over SPLIT_FRAMES ticks, black and white by turns, each with speed lines and a crack torn across
     * the frame in the other colour, then a short white flash as they let go. All of it is multiplied by the client
     * setting impact_frames (full, fainter or none), as the game's own impact frames are. 2026-12-16 (Fable, J2): not
     * drawn with the config's jumbo_split_beat on, because JumboFx then has the game's real impact frames on this beat.
     *
     * <p>These are plain fills over the picture, as the build plan asks; they do not drain the picture's colour or
     * invert it the way the previz's frames and JumboFx's real ones (MoonFx.Screen.impact) do. If they turn out
     * poor beside the game's own, the better home for them is one more impactSequence in JumboFx.screen at
     * JumboPlan.JOLTS[1], which is not this file's to add.
     */
    private static void split(GuiGraphicsExtractor g, float ct, float fade, int w, int h) {
        float strength = HalleyClientConfig.impactFrames().strength * fade;
        float since = ct - JumboStoryboard.SPLIT;
        if (strength <= 0.0F || since < 0.0F || since >= JumboStoryboard.SPLIT_FRAMES + 8.0F
            || JumboConfig.tuning().splitBeat()) {
            return;
        }
        int frame = (int) (since * 5.0F / JumboStoryboard.SPLIT_FRAMES);
        if (frame >= 5) {
            fill(g, w, h, 0xFFFFFF, 0.5F * (1.0F - (since - JumboStoryboard.SPLIT_FRAMES) / 8.0F) * strength);
            return;
        }
        boolean pale = frame % 2 == 1;
        fill(g, w, h, pale ? 0xFFFFFF : 0x000000, (pale ? 0.86F : 0.8F) * strength);
        int ink = (int) (strength * 255.0F) << 24 | (pale ? 0x000000 : 0xFFFFFF);
        // speed lines running out of the frame from round a point a little below its middle; new ones each frame
        float cx = w * 0.5F;
        float cy = h * 0.58F;
        for (int i = 0; i < 24; i++) {
            double angle = hash(i * 1.7 + frame * 9.1) * Math.PI * 2.0;
            float near = h * (0.125F + 0.3F * hash(i * 3.3 + frame));
            float dx = (float) Math.cos(angle);
            float dy = (float) Math.sin(angle);
            float thick = h * (0.004F + 0.014F * hash(i * 5.1 + frame));
            stroke(g, cx + dx * near, cy + dy * near, cx + dx * w, cy + dy * w, thick, ink);
        }
        // the crack: a jagged line from the left edge to the right at two thirds of the height, wider each frame,
        // with thin side cracks off every other corner. The same crack in all five frames, so it reads as one tear
        float wide = h * (0.007F + 0.004F * frame);
        float px = -0.02F * w;
        float py = h * 0.66F;
        for (int i = 1; i <= 18; i++) {
            float x = i * w / 17.0F;
            float y = h * (0.66F + (hash(i * 3.7) - 0.5F) * 0.125F + i * 0.004F);
            stroke(g, px, py, x, y, wide, ink);
            if (i % 2 == 0 && i < 16) {
                float sx = x + (hash(i) - 0.5F) * h * 0.33F;
                float sy = y + (hash(i * 2.0) - 0.5F) * h * 0.36F;
                stroke(g, x, y, sx, sy, h * 0.003F, ink);
            }
            px = x;
            py = y;
        }
    }

    /** A straight stroke from (x0, y0) to (x1, y1), {@code thick} across: a fill, turned about its start. */
    private static void stroke(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float thick, int argb) {
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(x0, y0);
        pose.rotate((float) Math.atan2(y1 - y0, x1 - x0));
        int half = Math.max(1, Math.round(thick * 0.5F));
        g.fill(0, -half, Math.round((float) Math.hypot(x1 - x0, y1 - y0)), half, argb);
        pose.popMatrix();
    }

    /** A number from 0 to 1 that is always the same for the same {@code n} (the previz's, so its crack is this one). */
    private static float hash(double n) {
        double s = Math.sin(n * 127.1 + 311.7) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------

    /** A speed as players read it: km/h (or mph), with thousands grouped. */
    private static String speed(double kmh) {
        boolean miles = HalleyClientConfig.imperial();
        return String.format(Locale.ROOT, "%,d %s", Math.round(miles ? kmh / MILE_KM : kmh), miles ? "mph" : "km/h");
    }

    /** A day's length: one decimal while it is under 100 hours, whole hours after. */
    private static String hours(double h) {
        return h < 100.0 ? String.format(Locale.ROOT, "%.1f h", h) : String.format(Locale.ROOT, "%,d h", Math.round(h));
    }

    /** The whole frame in one colour, {@code alpha} strong (0 to 1); nothing when it would not show. */
    static void fill(GuiGraphicsExtractor g, int w, int h, int rgb, float alpha) {
        if (alpha > 0.01F) {
            g.fill(0, 0, w, h, (int) (Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24 | rgb);
        }
    }

    /** The film overlay's own fade (as RocheHud.film). */
    static float fade(float weight) {
        return Mth.clamp(weight * 1.6F - 0.3F, 0.0F, 1.0F);
    }

    /** Up over the first {@code f} ticks after {@code from}, down over the last {@code f} before {@code to}. */
    static float inOut(float t, float from, float to, float f) {
        if (t < from || t >= to) {
            return 0.0F;
        }
        return Math.min(smooth((t - from) / f), 1.0F - smooth((t - (to - f)) / f));
    }

    private static float smooth(float x) {
        float k = Mth.clamp(x, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    /** An L-shaped corner mark, its arms {@code arm} long, opening toward (dx, dy). */
    static void corner(GuiGraphicsExtractor g, int x, int y, int arm, int dx, int dy, int argb) {
        g.fill(Math.min(x, x + dx * arm), y, Math.max(x, x + dx * arm), y + dy, argb);
        g.fill(x, Math.min(y, y + dy * arm), x + dx, Math.max(y, y + dy * arm), argb);
    }
}
