package dev.ss05.halley.client;

import org.jspecify.annotations.Nullable;

/**
 * What a frame shows while Stellar Convergence's split screen runs (1.9.0; Adam, after its first test: "make everything
 * else invisible in that screen", "cuts sfx"): each part's frame shows only its own weapon, so our renderers skip the
 * other strikes' effects ({@link #shows}; The Shooting Star's own are taken out of its effect list by the film), and
 * while the camera visits a part that isn't the live one the sound listener stays where it was ({@link #holdListener};
 * SoundListenerMixin), so the sounds don't jump about with the camera.
 */
public final class FilmView {
    public static final int HALLEY = 1;
    public static final int LUNA = 2;
    public static final int PROXIMA = 4;
    /** 2.0.0: Roche's sky and its pieces. */
    public static final int ROCHE = 16;
    /** 2.0.0: JuMBO in the sky. */
    public static final int JUMBO = 32;
    /** 2026-12-17 (Fable, C3): the Proxima CME's star, gate, pillar and wave. */
    public static final int PROXIMA_CME = 64;
    /** Stellar Convergence's own effect (its sigil and shock ring): never in a part. */
    public static final int CONVERGENCE = 8;

    /** -1: everything shows (no split screen); else which of our effects this frame shows. */
    public static volatile int only = -1;
    /** True while this frame's camera is on a part that isn't the live one. */
    public static volatile boolean holdListener;
    /**
     * True while Stellar Convergence's film plays: other mods' full-screen overlays drawn from the HUD (SS-21 Quasar's
     * space scene) are kept out of it (QuasarHudMixin). Set every frame by the film, so a skipped film can't leave it on.
     */
    public static volatile boolean filmPlaying;
    /** Run at the start of every frame while the split screen plays (set by the film). */
    @Nullable
    public static volatile Runnable frameStart;
    /**
     * 26.3: run once the world is drawn, before the GUI (from GameRendererMixin; set by the film). 26.3 gathers the HUD
     * before it draws the world, so what main undoes just before the HUD is undone here instead.
     */
    @Nullable
    public static volatile Runnable beforeGui;

    private FilmView() {
    }

    /** From GameRendererMixin (26.3), once the world is drawn and before the GUI is. */
    public static void runBeforeGui() {
        Runnable hook = beforeGui;
        if (hook != null) {
            hook.run();
        }
    }

    public static boolean shows(int what) {
        int o = only;
        return o < 0 || (o & what) != 0;
    }

    /** From the start of every frame (HalleyClient), before anything is drawn or painted. */
    public static void runFrameStart() {
        Runnable hook = frameStart;
        if (hook != null) {
            hook.run();
        }
    }

    /** Back to showing everything (the film is over, or something failed). */
    public static void reset() {
        only = -1;
        holdListener = false;
    }
}
