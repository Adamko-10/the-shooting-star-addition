package dev.ss05.halley.client;

import dev.ss05.halley.net.ChoicePayload;
import dev.ss05.halley.net.ServerSettings;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * The addon's settings in the Stellar Remote's menu (H), "look B" of 1.9.0 (the user's pick of 2026-11-12, built after
 * his OK of the mock-up on 2026-11-19): in the menu's top left, a plate with the general settings (music, stacking,
 * units, title cards, Extended cutscenes, Educational, close on pick, no cooldown), and under it a card with only the selected skill's own settings,
 * grouped, the less used ones folded into a group of their own (0 opens it). Stellar Convergence's card is drawn by
 * {@code compat/tss/client/ConvergencePlate} in the same place. Backspace folds everything to a small tag (the
 * in-game switch players asked for on CurseForge; {@code menu_plates = false} still hides it all). Since 2.0.0 a gold
 * What's new bar at the bottom of the general plate: Tab opens the changelog in the plates' place ({@link ChangelogPanel}).
 *
 * <p>The menu holds the mouse (you pick things in it by looking at them), and RimuLib's own menu uses the arrow keys
 * (its sliders, its list), Enter (its pages) and Escape, so every setting is flipped by its key, shown on its key cap:
 * the old letters, and digits for the rows that never had a key. A line at the bottom of the card says what the last
 * flipped setting does.
 *
 * <p>No-cooldown is the server's to allow ({@code no_cooldown}, and {@code no_cooldown_survival} for survival players);
 * the server tells this game its settings as it joins ({@link ServerSettings}), and this game tells it the player's own
 * switches back ({@link ChoicePayload}).
 */
public final class AdditionPanel {
    /** The menu's own plate white, ink, grey text and gold. */
    public static final int PLATE = 0xFBFAFC;
    public static final int INK = 0x3B4048;
    public static final int GREY = 0x8A8F99;
    public static final int RULE = 0xE4E6EB;
    public static final int GOLD = 0xF4B73F;
    public static final int WARN = 0xC0392B;
    /** Its size: smaller on a small screen, where the menu itself takes up more of it (0.75 on a screen 645 or more wide, in GUI pixels). */
    public static final float MIN_SCALE = 0.5F;
    public static final float MAX_SCALE = 0.75F;
    private static final int WIDTH = 236;
    /** A little smaller than the remote's other plates (the user, 2026-11-07). */
    private static final float SIZE = 0.82F;
    private static final int ROW = 14;
    /** 1.9.0 (Adam: "add a little explanation under each config"): each row's explanation under it, and the step to the next. */
    private static final int DESC = 9;
    private static final int LINE = ROW + DESC;
    /** The less-used settings' bar (taller than a group's heading, so it isn't missed). */
    private static final int BAR = 17;
    /** How long the card's bottom line explains the last flipped setting. */
    private static final long HINT_MILLIS = 6000L;
    private static final float SLIDE_MILLIS = 160.0F;

    /** GLFW key codes (StarClientBridge converts RimuLib's SDL scancodes to these on 26.3). */
    public static final int KEY_MUSIC = 77;
    public static final int KEY_COOLDOWN = 67;
    public static final int KEY_EVAC = 69;
    public static final int KEY_KEEP_MOON = 76;
    public static final int KEY_FRAMES = 70;
    /** 2.0.0: megalophobia mode, on Roche's and JuMBO's cards. */
    public static final int KEY_MEGALO = 57;
    /** 2.0.0: U on JuMBO's card while it is held: unpause (twice, to confirm). L repels it. */
    public static final int KEY_UNPAUSE = 85;
    /** Set by the bridge: Z on SA-03's card switches Roche/JuMBO; a key answering a JuMBO held in time (true: unpause). */
    public static Runnable onVariant = () -> {
    };
    /** 2026-12-17 (Fable, C3): Z on SA-04's card switches the solar flare and the CME. */
    public static Runnable onVariantSa04 = () -> {
    };
    public static java.util.function.Consumer<Boolean> onJumboChoice = unpause -> {
    };
    private static long unpauseArmed;
    /** Z, not G as on the other versions: G is Halley's own key on 26.3 (vanilla 26.3 binds O to Friends). */
    public static final int KEY_EPIC = 90;
    /** - and =: every free letter is taken in the menu (WASD move, Q drops, P is Stellar Quartet's, the rest skills). */
    public static final int KEY_UNITS = 45;
    public static final int KEY_STACK = 61;
    /** [ : close the menu when a skill is picked. */
    public static final int KEY_CLOSE = 91;
    /** \ : hold right-click to cast (2.0.0; ] is Proxima's own skill key on 26.3). */
    public static final int KEY_HOLD = 92;
    /** . : the films' title cards. */
    public static final int KEY_TITLES = 46;
    /**
     * 2026-12-17 (Fable, C3): ; for Extended cutscenes and ' for Educational, the two keys right of L: free in the menu (the
     * letters are the skills', the digits the cards' and Stellar Convergence's 1-9, the arrows, Enter and Escape RimuLib's, and
     * comma was TON 618 Addition's TA-02 in Adam's game).
     */
    public static final int KEY_EXTENDED = 59;
    public static final int KEY_EDUCATIONAL = 39;
    /** Backspace folds the plates (RimuLib uses it only while a key is being rebound, when ours stand aside). */
    public static final int KEY_FOLD = 259;
    /** 0 opens and closes the selected skill's "Less used" group; 1-6 the rows that had no key (Halley's card). */
    public static final int KEY_0 = 48;

    /** Which of our skills is selected in the menu (the caller knows: compat/tss reads RimuLib's selection). */
    public enum Card { NONE, HALLEY, LUNA, ROCHE, JUMBO, PROXIMA, PROXIMA_CME, CONVERGENCE, LOCKED }

    /** Draws Stellar Convergence's card (or a locked skill's: what to install) at {@code top} in the plate's space, {@code width} wide; returns its height. */
    public interface CardBody {
        int draw(GuiGraphicsExtractor g, Font font, int top, int width);
    }

    private static final Map<String, Long> FLIPPED = new HashMap<>();
    /** How high the plates were when last drawn, in their own units (0: not yet), to fit them on the screen. */
    private static int drawnHeight;
    private static String lastHint;
    private static long lastHintAt;

    private AdditionPanel() {
    }

    // ---- Input. ---------------------------------------------------------------------------------------------------

    /** A key pressed while the menu is open: true if it was one of ours. */
    public static boolean key(int key, Card card) {
        // 2.0.0: the changelog covers the plates while it is open; only its own keys work then
        if (ChangelogPanel.isOpen()) {
            return ChangelogPanel.key(key);
        }
        if (key == KEY_FOLD) {
            HalleyClientConfig.setPlatesFolded(!HalleyClientConfig.platesFolded());
            click(true);
            return true;
        }
        if (HalleyClientConfig.platesFolded()) {
            return false;
        }
        // the general plate: always
        if (key == ChangelogPanel.KEY) {
            ChangelogPanel.open();
            click(true);
            return true;
        }
        if (key == KEY_MUSIC) {
            return flip("music", () -> HalleyClientConfig.setLunaMusic(!HalleyClientConfig.lunaMusic()), false);
        }
        if (key == KEY_STACK) {
            return flip("stack_music", () -> HalleyClientConfig.setStackMusic(!HalleyClientConfig.stackMusic()), false);
        }
        if (key == KEY_UNITS) {
            return flip("units", () -> HalleyClientConfig.setImperial(!HalleyClientConfig.imperial()), false);
        }
        if (key == KEY_TITLES) {
            return flip("title_cards", () -> HalleyClientConfig.setTitleCards(!HalleyClientConfig.titleCards()), false);
        }
        if (key == KEY_CLOSE) {
            return flip("close_on_pick", () -> HalleyClientConfig.setCloseMenuOnPick(!HalleyClientConfig.closeMenuOnPick()), false);
        }
        if (key == KEY_HOLD) {
            return flip("hold_to_cast", () -> HalleyClientConfig.setHoldToCast(!HalleyClientConfig.holdToCast()), false);
        }
        // 2026-12-17 (Fable, C3): the films' two modes, apart so any mix works (Adam: "make sure u can mix and match the 2 modes").
        // Extended changes the clock of the strikes this player casts, so the server hears it; Educational is this screen's only
        if (key == KEY_EXTENDED) {
            return flip("extended_films", () -> HalleyClientConfig.setExtendedFilms(!HalleyClientConfig.extendedFilms()), true);
        }
        if (key == KEY_EDUCATIONAL) {
            return flip("educational", () -> HalleyClientConfig.setEducational(!HalleyClientConfig.educational()), false);
        }
        if (key == KEY_COOLDOWN) {
            if (!allowedHere()) {
                hint("no_cooldown");
                click(false);
                return true;
            }
            return flip("no_cooldown", () -> HalleyClientConfig.setNoCooldown(!HalleyClientConfig.noCooldown()), true);
        }
        // 1.9.0 (Adam: G on Luna's card picked SS-21 Quasar, whose key it is): a card's keys win over the skills' own
        // keys, so each acts only while its row is shown (on 26.3 Epic mode is Z)
        if (key == KEY_EPIC && card == Card.LUNA) {
            return flip("epic", () -> HalleyClientConfig.setEpicMode(!HalleyClientConfig.epicMode()), true);
        }
        if (key == KEY_EPIC && (card == Card.ROCHE || card == Card.JUMBO)) {
            return flip("variant", onVariant, true);
        }
        // 2026-12-17 (Fable, C3): SA-04's card the same, the solar flare or the CME
        if (key == KEY_EPIC && (card == Card.PROXIMA || card == Card.PROXIMA_CME)) {
            return flip("variant_sa04", onVariantSa04, true);
        }
        if (card == Card.JUMBO && dev.ss05.halley.JumboState.choosable() && (key == KEY_KEEP_MOON || key == KEY_UNPAUSE)) {
            if (key == KEY_KEEP_MOON) {
                onJumboChoice.accept(false);
                return true;
            }
            long now = Util.getMillis();
            if (now - unpauseArmed < 3000L) {
                unpauseArmed = 0L;
                onJumboChoice.accept(true);
            } else {
                unpauseArmed = now;
            }
            return true;
        }
        if (key == KEY_MEGALO && (card == Card.ROCHE || card == Card.JUMBO)) {
            return flip("megalophobia", () -> HalleyClientConfig.setMegalophobia(!HalleyClientConfig.megalophobia()), false);
        }
        if (key == KEY_KEEP_MOON && card == Card.LUNA) {
            return flip("keep_moon", () -> HalleyClientConfig.setKeepMoon(!HalleyClientConfig.keepMoon()), false);
        }
        if (key == KEY_FRAMES && (card == Card.HALLEY || card == Card.LUNA || card == Card.ROCHE || card == Card.PROXIMA_CME)) {
            HalleyClientConfig.ImpactFrames was = HalleyClientConfig.impactFrames();
            HalleyClientConfig.setImpactFrames(was.next());
            // the switch only slides between on and off (FULL -> SOFT stays on)
            if (was == HalleyClientConfig.ImpactFrames.SOFT || was == HalleyClientConfig.ImpactFrames.OFF) {
                FLIPPED.put("frames", Util.getMillis());
            }
            hint("frames");
            click(true);
            return true;
        }
        if (key == KEY_EVAC && (card == Card.HALLEY || card == Card.LUNA) && HalleyClientConfig.lessUsedOpen()) {
            return flip("evac", () -> HalleyClientConfig.setEvacLift(!HalleyClientConfig.evacLift()), true);
        }
        // the card's own
        if (card == Card.NONE || card == Card.LOCKED) {
            return false;
        }
        if (key == KEY_0 && hasLessUsed(card)) {
            HalleyClientConfig.setLessUsedOpen(!HalleyClientConfig.lessUsedOpen());
            click(true);
            return true;
        }
        if (card == Card.HALLEY) {
            switch (key - KEY_0) {
                case 1:
                    return flip("sky", () -> HalleyClientConfig.setSky(!HalleyClientConfig.sky()), false);
                case 2:
                    return flip("darken_land", () -> HalleyClientConfig.setDarkenLand(!HalleyClientConfig.darkenLand()), false);
                case 3:
                    return flip("extra_effects", () -> HalleyClientConfig.setExtraEffects(!HalleyClientConfig.extraEffects()), false);
                case 4:
                    return flip("world_flashes", () -> HalleyClientConfig.setWorldFlashes(!HalleyClientConfig.worldFlashes()), false);
                case 5:
                    return flip("comet_marker", () -> HalleyClientConfig.setCometMarker(!HalleyClientConfig.cometMarker()), false);
                default:
                    break;
            }
        }
        if (key == KEY_0 + 6 && hasLessUsed(card) && HalleyClientConfig.lessUsedOpen()) {
            HalleyClientConfig.PackMode[] modes = HalleyClientConfig.PackMode.values();
            HalleyClientConfig.setShaderPacks(modes[(HalleyClientConfig.shaderPacks().ordinal() + 1) % modes.length]);
            hint("shader_packs");
            click(true);
            return true;
        }
        return false;
    }

    private static boolean flip(String id, Runnable change, boolean tellServer) {
        change.run();
        FLIPPED.put(id, Util.getMillis());
        hint(id);
        if (tellServer) {
            sendChoice();
        }
        click(true);
        return true;
    }

    private static void hint(String id) {
        lastHint = id;
        lastHintAt = Util.getMillis();
    }

    private static boolean hasLessUsed(Card card) {
        return card == Card.HALLEY || card == Card.LUNA || card == Card.ROCHE || card == Card.JUMBO || card == Card.PROXIMA
            || card == Card.PROXIMA_CME;
    }

    /** Tells the server this player's own switches (as they join, and whenever they flip one). */
    public static void sendChoice() {
        if (ClientPlayNetworking.canSend(ChoicePayload.TYPE)) {
            ClientPlayNetworking.send(new ChoicePayload(HalleyClientConfig.noCooldown(), HalleyClientConfig.evacLift(),
                HalleyClientConfig.epicMode(), dev.ss05.halley.StellarQuartet.installedHere(), HalleyClientConfig.sa03Jumbo(),
                HalleyClientConfig.sa04Cme(), HalleyClientConfig.extendedFilms()));
        }
    }

    /**
     * The plate's symbol keys, as printed on them. (Main shows each by the keyboard layout's own name; 26.3's input
     * API differs, so they keep their US labels here.)
     */
    static String keyName(int key) {
        return switch (key) {
            case KEY_STACK -> "=";
            case KEY_UNITS -> "-";
            case KEY_TITLES -> ".";
            case KEY_CLOSE -> "[";
            case KEY_HOLD -> "\\";
            case KEY_EXTENDED -> ";";
            case KEY_EDUCATIONAL -> "'";
            case KEY_FOLD -> "Backspace";
            case ChangelogPanel.KEY -> "Tab";
            default -> "?";
        };
    }

    public static void click(boolean ok) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), ok ? 1.0F : 0.6F, 0.5F));
    }

    /** Whether the server lets this player switch the cooldowns off right now (their game mode included). */
    private static boolean allowedHere() {
        LocalPlayer player = Minecraft.getInstance().player;
        return ServerSettings.known() && ServerSettings.noCooldown()
            && (ServerSettings.survival() || player != null && (player.isCreative() || player.isSpectator()));
    }

    // ---- Drawing. -------------------------------------------------------------------------------------------------

    /** The plates: the general one and, under it, the selected skill's card ({@code body} draws SA-00's or a locked one's). */
    public static void draw(GuiGraphicsExtractor g, Card card, CardBody body) {
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        g.nextStratum();
        g.pose().pushMatrix();
        // over the menu, in its top left corner
        g.pose().translate(8.0F, 8.0F);
        // never below one screen pixel per font pixel (smaller text turns to mush)
        float scale = Mth.clamp(g.guiWidth() / 860.0F, MIN_SCALE, MAX_SCALE) * SIZE;
        if (drawnHeight > 0) {
            // (nor lower than RimuLib's hint bar along the bottom: a wide, low screen, or a long card with its less used rows open)
            scale = Math.min(scale, (g.guiHeight() * 0.86F - 8.0F) / drawnHeight);
        }
        scale = Math.max(scale, 1.0F / (float) minecraft.getWindow().getGuiScale());
        g.pose().scale(scale, scale);
        if (HalleyClientConfig.platesFolded()) {
            folded(g, font);
        } else if (ChangelogPanel.isOpen()) {
            // 2.0.0: the changelog in the plates' place, as wide, and no lower than they may reach (RimuLib's hint bar
            // runs along the bottom of the screen)
            ChangelogPanel.draw(g, font, width(font), Math.max(120, (int) ((g.guiHeight() * 0.86F - 8.0F) / scale)));
        } else {
            int w = width(font);
            int h = general(g, font, w);
            int top = h + 6;
            int under = switch (card) {
                case HALLEY -> halley(g, font, top, w);
                case LUNA -> luna(g, font, top, w);
                case ROCHE -> roche(g, font, top, w);
                case JUMBO -> jumbo(g, font, top, w);
                case PROXIMA -> proxima(g, font, top, w);
                case PROXIMA_CME -> proximaCme(g, font, top, w);
                case CONVERGENCE, LOCKED -> body.draw(g, font, top, w);
                default -> -6;
            };
            drawnHeight = top + under;
        }
        g.pose().popMatrix();
    }

    private static int width(Font font) {
        int w = WIDTH;
        for (String key : new String[] {"no_cooldown.disabled", "no_cooldown.not_survival", "card.help"}) {
            w = Math.max(w, font.width(Component.translatable("gui.shooting_star_addition." + key)) + 22);
        }
        // the title row: the name, then "collapse" and its key cap on the right (they ran into each other once
        // "fold" became "collapse")
        Component title = Component.translatable("gui.shooting_star_addition.panel").withStyle(ChatFormatting.BOLD);
        String cap = keyName(KEY_FOLD);
        int header = 11 + font.width(title) + 10 + font.width(Component.translatable("gui.shooting_star_addition.fold"))
            + 4 + capWidth(font, cap) + 10;
        return Math.max(w, header);
    }

    private static void folded(GuiGraphicsExtractor g, Font font) {
        Component title = Component.translatable("gui.shooting_star_addition.panel.short").withStyle(ChatFormatting.BOLD);
        Component show = Component.translatable("gui.shooting_star_addition.fold.show");
        String cap = keyName(KEY_FOLD);
        int w = 11 + font.width(title) + 8 + font.width(show) + 8 + capWidth(font, cap) + 10;
        plate(g, 2, 3, w + 2, 23, 0x26000000);
        plate(g, 0, 0, w, 20, 0xF4000000 | PLATE);
        g.fill(0, 2, 3, 18, 0xFF000000 | GOLD);
        g.text(font, title, 11, 6, 0xFF000000 | INK, false);
        int x = 11 + font.width(title) + 8;
        g.text(font, show, x, 6, 0xFF000000 | GREY, false);
        keyCap(g, font, x + font.width(show) + 8, 5, cap, true);
    }

    /** The general plate; returns its height. */
    private static int general(GuiGraphicsExtractor g, Font font, int w) {
        boolean allowed = allowedHere();
        boolean cooldownOff = allowed && HalleyClientConfig.noCooldown();
        Component status;
        int statusColor = GREY;
        if (!ServerSettings.known()) {
            status = Component.translatable("gui.shooting_star_addition.no_cooldown.unknown");
        } else if (!ServerSettings.noCooldown()) {
            status = Component.translatable("gui.shooting_star_addition.no_cooldown.disabled");
        } else if (!allowed) {
            status = Component.translatable("gui.shooting_star_addition.no_cooldown.not_survival");
            statusColor = WARN;
        } else {
            status = Component.translatable("gui.shooting_star_addition.no_cooldown.yours", Component.translatable(ServerSettings.survival()
                ? "gui.shooting_star_addition.no_cooldown.everyone" : "gui.shooting_star_addition.no_cooldown.creative"));
            statusColor = INK;
        }
        // 2026-12-17 (Fable, C3): two rows more, whose explanations may wrap (Extended's is long), so the plate grows with them;
        // 2.0.1: and the What's new bar under the status line (BAR - 1 more)
        int h = 26 + 9 * LINE + DESC * (descLines(font, "extended_films", w) - 1 + descLines(font, "educational", w) - 1) + 14 + 13 + 12 + BAR - 1;
        plate(g, 2, 3, w + 2, h + 3, 0x26000000);
        plate(g, 0, 0, w, h, 0xF4000000 | PLATE);
        g.fill(0, 2, 3, h - 2, 0xFF000000 | GOLD);
        g.text(font, Component.translatable("gui.shooting_star_addition.panel").withStyle(ChatFormatting.BOLD), 11, 7, 0xFF000000 | INK, false);
        String cap = keyName(KEY_FOLD);
        Component fold = Component.translatable("gui.shooting_star_addition.fold");
        int capX = w - 10 - capWidth(font, cap);
        keyCap(g, font, capX, 6, cap, true);
        g.text(font, fold, capX - 4 - font.width(fold), 7, 0xFF000000 | GREY, false);
        g.fill(11, 19, w - 10, 20, 0xFF000000 | RULE);

        int y = 26;
        row(g, font, y, "music", "M", HalleyClientConfig.lunaMusic(), true, w);
        y += LINE;
        row(g, font, y, "stack_music", keyName(KEY_STACK), HalleyClientConfig.stackMusic(), true, w);
        y += LINE;
        row(g, font, y, "units", keyName(KEY_UNITS), HalleyClientConfig.imperial(), true, w, "units.miles", "units.km");
        y += LINE;
        row(g, font, y, "title_cards", keyName(KEY_TITLES), HalleyClientConfig.titleCards(), true, w);
        y += LINE;
        y += wrappedRow(g, font, y, "extended_films", keyName(KEY_EXTENDED), HalleyClientConfig.extendedFilms(), w);
        y += wrappedRow(g, font, y, "educational", keyName(KEY_EDUCATIONAL), HalleyClientConfig.educational(), w);
        row(g, font, y, "close_on_pick", keyName(KEY_CLOSE), HalleyClientConfig.closeMenuOnPick(), true, w);
        y += LINE;
        row(g, font, y, "hold_to_cast", keyName(KEY_HOLD), HalleyClientConfig.holdToCast(), true, w);
        y += LINE;
        row(g, font, y, "no_cooldown", "C", cooldownOff, allowed, w);
        y += LINE;
        g.text(font, status, 11, y, 0xFF000000 | statusColor, false);
        // 1.9.0 (Adam: "make it say somewhere in a good spot that u can right click to see a description of the skill"):
        // RimuLib's menu shows a skill's description on a right click, which its own hint bar only mentions in passing
        g.fill(11, y + 11, w - 10, y + 12, 0xFF000000 | RULE);
        g.text(font, Component.translatable("gui.shooting_star_addition.right_click"), 11, y + 15, 0xFF000000 | GOLD, false);
        // 2.0.0 (Adam: "a text somewhere on the ui saying that all of the shooting star additions are shader compatible")
        g.text(font, Component.translatable("gui.shooting_star_addition.shaders_ok"), 11, y + 27, 0xFF000000 | GREY, false);
        // 2.0.0 (Adam: "an ingame changelog u open in the h menu"): what's new, behind a gold bar that breathes until
        // the newest version's changes have been opened here
        String newest = ChangelogPanel.newest();
        boolean unseen = ChangelogPanel.unseen();
        Component name = Component.literal("▶ ").append(Component.translatable("gui.shooting_star_addition.changelog").withStyle(ChatFormatting.BOLD));
        Component state = newest.isEmpty() ? Component.empty()
            : Component.translatable(unseen ? "gui.shooting_star_addition.changelog.new" : "gui.shooting_star_addition.changelog.version", newest);
        goldBar(g, font, y + 40, w, name, state, keyName(ChangelogPanel.KEY), unseen);
        return h;
    }

    /** A card's frame and title (in the skill's colour); returns the y its rows start at. */
    private static int cardTop(GuiGraphicsExtractor g, Font font, int top, int w, int h, String titleKey, int color) {
        plate(g, 2, top + 3, w + 2, top + h + 3, 0x26000000);
        plate(g, 0, top, w, top + h, 0xF4000000 | PLATE);
        g.fill(0, top + 2, 3, top + h - 2, 0xFF000000 | color);
        g.text(font, Component.translatable(titleKey).withStyle(ChatFormatting.BOLD), 11, top + 7, 0xFF000000 | INK, false);
        g.text(font, Component.translatable("gui.shooting_star_addition.card.only"), 11, top + 18, 0xFF000000 | GREY, false);
        g.fill(11, top + 30, w - 10, top + 31, 0xFF000000 | RULE);
        return top + 36;
    }

    /** A group's heading; {@code fold} is its key when it folds (0), else null. Returns the y under it. */
    private static int group(GuiGraphicsExtractor g, Font font, int y, int w, String nameKey, String fold, int count) {
        Component name = Component.translatable(nameKey).withStyle(ChatFormatting.BOLD);
        g.text(font, name, 11, y, 0xFF000000 | GREY, false);
        if (fold != null) {
            boolean open = HalleyClientConfig.lessUsedOpen();
            Component state = Component.translatable(open ? "gui.shooting_star_addition.group.open" : "gui.shooting_star_addition.group.closed", count);
            int capX = w - 10 - capWidth(font, fold);
            keyCap(g, font, capX, y - 1, fold, true);
            g.text(font, state, capX - 4 - font.width(state), y, 0xFF000000 | GREY, false);
        }
        return y + 12;
    }

    /** The card's last line: what the last flipped setting does, else how the card works. */
    private static void footer(GuiGraphicsExtractor g, Font font, int y, int w) {
        g.fill(11, y - 3, w - 10, y - 2, 0xFF000000 | RULE);
        boolean recent = lastHint != null && Util.getMillis() - lastHintAt < HINT_MILLIS;
        Component line = Component.translatable(recent ? "gui.shooting_star_addition." + lastHint + ".hint" : "gui.shooting_star_addition.card.help");
        int color = 0xFF000000 | (recent ? INK : GREY);
        if (font.width(line) <= w - 22) {
            g.text(font, line, 11, y + 1, color, false);
            return;
        }
        // 2026-12-17 (Fable, C3): a line too long for the card (Extended cutscenes' is) goes smaller, on two lines
        List<FormattedCharSequence> lines = font.split(line, (int) ((w - 22) / 0.8F));
        g.pose().pushMatrix();
        g.pose().translate(11.0F, y - 1.0F);
        g.pose().scale(0.8F, 0.8F);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            g.text(font, lines.get(i), 0, i * 10, color, false);
        }
        g.pose().popMatrix();
    }

    private static int lessUsedRows(Card card) {
        return card == Card.PROXIMA || card == Card.PROXIMA_CME || card == Card.ROCHE || card == Card.JUMBO ? 1 : 2;
    }

    private static int halley(GuiGraphicsExtractor g, Font font, int top, int w) {
        boolean less = HalleyClientConfig.lessUsedOpen();
        int h = 36 + 12 + 5 * LINE + 4 + 12 + LINE + 4 + BAR + (less ? 2 * LINE : 0) + 18;
        int y = cardTop(g, font, top, w, h, "gui.shooting_star_addition.card.halley", 0x8FD8FF);
        y = group(g, font, y, w, "gui.shooting_star_addition.group.look", null, 0);
        row(g, font, y, "sky", "1", HalleyClientConfig.sky(), true, w);
        y += LINE;
        row(g, font, y, "darken_land", "2", HalleyClientConfig.darkenLand(), true, w);
        y += LINE;
        row(g, font, y, "extra_effects", "3", HalleyClientConfig.extraEffects(), true, w);
        y += LINE;
        row(g, font, y, "world_flashes", "4", HalleyClientConfig.worldFlashes(), true, w);
        y += LINE;
        row(g, font, y, "comet_marker", "5", HalleyClientConfig.cometMarker(), true, w);
        y += LINE + 4;
        y = group(g, font, y, w, "gui.shooting_star_addition.group.impact", null, 0);
        frames(g, font, y, w);
        y += LINE + 4;
        y = lessUsed(g, font, y, w, Card.HALLEY);
        footer(g, font, top + h - 14, w);
        return h;
    }

    private static int luna(GuiGraphicsExtractor g, Font font, int top, int w) {
        boolean less = HalleyClientConfig.lessUsedOpen();
        int h = 36 + 12 + 2 * LINE + 4 + 12 + LINE + 4 + BAR + (less ? 2 * LINE : 0) + 18;
        int y = cardTop(g, font, top, w, h, "gui.shooting_star_addition.card.luna", 0xFF8A3D);
        y = group(g, font, y, w, "gui.shooting_star_addition.group.fall", null, 0);
        row(g, font, y, "epic", "Z", HalleyClientConfig.epicMode(), true, w);
        y += LINE;
        row(g, font, y, "keep_moon", "L", HalleyClientConfig.keepMoon(), true, w);
        y += LINE + 4;
        y = group(g, font, y, w, "gui.shooting_star_addition.group.impact", null, 0);
        frames(g, font, y, w);
        y += LINE + 4;
        y = lessUsed(g, font, y, w, Card.LUNA);
        footer(g, font, top + h - 14, w);
        return h;
    }

    /** 2.0.0: SA-03A Roche's card: what it shares with the plate above, its impact frames. */
    private static int roche(GuiGraphicsExtractor g, Font font, int top, int w) {
        boolean less = HalleyClientConfig.lessUsedOpen();
        int h = 36 + 2 * 11 + 6 + 12 + 3 * LINE + 4 + BAR + (less ? LINE : 0) + 18;
        int y = cardTop(g, font, top, w, h, "gui.shooting_star_addition.card.roche", 0xA9D8F2);
        g.text(font, Component.translatable("gui.shooting_star_addition.card.roche.general"), 11, y, 0xFF000000 | GREY, false);
        g.text(font, Component.translatable("gui.shooting_star_addition.card.roche.general2"), 11, y + 11, 0xFF000000 | GREY, false);
        y += 2 * 11 + 6;
        row(g, font, y, "variant", "Z", false, true, w, "variant.jumbo", "variant.roche");
        y += LINE;
        y = group(g, font, y, w, "gui.shooting_star_addition.group.impact", null, 0);
        frames(g, font, y, w);
        y += LINE;
        row(g, font, y, "megalophobia", "9", HalleyClientConfig.megalophobia(), true, w);
        y += LINE + 4;
        y = lessUsed(g, font, y, w, Card.ROCHE);
        footer(g, font, top + h - 14, w);
        return h;
    }

    /** 2.0.0: SA-03B JuMBO's card (its rows too): the plate above, and what the two rows do while it is held. */
    private static int jumbo(GuiGraphicsExtractor g, Font font, int top, int w) {
        boolean less = HalleyClientConfig.lessUsedOpen();
        int h = 36 + 5 * 11 + 6 + 2 * LINE + 4 + BAR + (less ? LINE : 0) + 18;
        int y = cardTop(g, font, top, w, h, "gui.shooting_star_addition.card.jumbo", 0xE0A060);
        String[] lines = {"general", "general2", "rows", "rows2", "rows3"};
        for (int i = 0; i < lines.length; i++) {
            int ink = i < 2 ? GREY : dev.ss05.halley.JumboState.choosable() ? 0xFF3B3B : GREY;
            g.text(font, Component.translatable("gui.shooting_star_addition.card.jumbo." + (i == 4 && Util.getMillis() - unpauseArmed < 3000L ? "confirm" : lines[i])), 11, y + i * 11, 0xFF000000 | ink, false);
        }
        y += 5 * 11 + 6;
        row(g, font, y, "variant", "Z", true, true, w, "variant.jumbo", "variant.roche");
        y += LINE;
        row(g, font, y, "megalophobia", "9", HalleyClientConfig.megalophobia(), true, w);
        y += LINE + 4;
        y = lessUsed(g, font, y, w, Card.JUMBO);
        footer(g, font, top + h - 14, w);
        return h;
    }

    private static int proxima(GuiGraphicsExtractor g, Font font, int top, int w) {
        boolean less = HalleyClientConfig.lessUsedOpen();
        int h = 36 + 2 * 11 + 6 + LINE + 4 + BAR + (less ? LINE : 0) + 18;
        int y = cardTop(g, font, top, w, h, "gui.shooting_star_addition.card.proxima", 0xFF2E63);
        g.text(font, Component.translatable("gui.shooting_star_addition.card.proxima.general"), 11, y, 0xFF000000 | GREY, false);
        g.text(font, Component.translatable("gui.shooting_star_addition.card.proxima.general2"), 11, y + 11, 0xFF000000 | GREY, false);
        y += 2 * 11 + 6;
        row(g, font, y, "variant_sa04", "Z", false, true, w, "variant.cme", "variant.flare");
        y += LINE + 4;
        y = lessUsed(g, font, y, w, Card.PROXIMA);
        footer(g, font, top + h - 14, w);
        return h;
    }

    /** 2026-12-17 (Fable, C3): SA-04B's card: which of SA-04's two it is set to, and its impact frames. */
    private static int proximaCme(GuiGraphicsExtractor g, Font font, int top, int w) {
        boolean less = HalleyClientConfig.lessUsedOpen();
        int h = 36 + 3 * 11 + 6 + LINE + 12 + LINE + 4 + BAR + (less ? LINE : 0) + 18;
        int y = cardTop(g, font, top, w, h, "gui.shooting_star_addition.card.proxima_cme", 0xFF5A2E);
        g.text(font, Component.translatable("gui.shooting_star_addition.card.proxima_cme.general"), 11, y, 0xFF000000 | GREY, false);
        g.text(font, Component.translatable("gui.shooting_star_addition.card.proxima_cme.general2"), 11, y + 11, 0xFF000000 | GREY, false);
        // 2026-12-17 (Fable, C3): which of its two films is on (the plate's Extended cutscenes), from the clocks themselves
        boolean extended = HalleyClientConfig.extendedFilms();
        Component length = Component.translatable("gui.shooting_star_addition.card.proxima_cme." + (extended ? "length.long" : "length.short"),
            seconds(dev.ss05.halley.ProximaCmeClock.of(extended)), seconds(dev.ss05.halley.ProximaCmeClock.of(!extended)), keyName(KEY_EXTENDED));
        fitted(g, font, length, y + 22, w, INK);
        y += 3 * 11 + 6;
        row(g, font, y, "variant_sa04", "Z", true, true, w, "variant.cme", "variant.flare");
        y += LINE;
        y = group(g, font, y, w, "gui.shooting_star_addition.group.impact", null, 0);
        frames(g, font, y, w);
        y += LINE + 4;
        y = lessUsed(g, font, y, w, Card.PROXIMA_CME);
        footer(g, font, top + h - 14, w);
        return h;
    }

    private static int lessUsed(GuiGraphicsExtractor g, Font font, int y, int w, Card card) {
        y = lessUsedBar(g, font, y, w, lessUsedRows(card));
        if (!HalleyClientConfig.lessUsedOpen()) {
            return y;
        }
        valueRow(g, font, y, "shader_packs", "6", "gui.shooting_star_addition.shader_packs."
            + HalleyClientConfig.shaderPacks().name().toLowerCase(java.util.Locale.ROOT), w);
        y += LINE;
        if (card != Card.PROXIMA && card != Card.PROXIMA_CME && card != Card.ROCHE && card != Card.JUMBO) {
            row(g, font, y, "evac", "E", HalleyClientConfig.evacLift(), true, w, "evac.up", "evac.edge");
            y += LINE;
        }
        return y;
    }

    private static void frames(GuiGraphicsExtractor g, Font font, int y, int w) {
        HalleyClientConfig.ImpactFrames frames = HalleyClientConfig.impactFrames();
        row(g, font, y, "frames", "F", frames != HalleyClientConfig.ImpactFrames.OFF, true, w,
            frames == HalleyClientConfig.ImpactFrames.SOFT ? "frames.soft" : "frames.full", "off");
    }

    private static void row(GuiGraphicsExtractor g, Font font, int y, String id, String key, boolean on, boolean enabled, int w) {
        row(g, font, y, id, key, on, enabled, w, "on", "off");
    }

    /** A label, its state, a key cap and a switch, on one line; {@code onText}/{@code offText} name its two states. */
    private static void row(GuiGraphicsExtractor g, Font font, int y, String id, String key, boolean on, boolean enabled, int w, String onText,
                            String offText) {
        switchLine(g, font, y, id, key, on, enabled, w, onText, offText);
        describe(g, font, y, id);
    }

    /** 2026-12-17 (Fable, C3): a row whose explanation wraps onto more lines if it must; returns the step to the next row. */
    private static int wrappedRow(GuiGraphicsExtractor g, Font font, int y, String id, String key, boolean on, int w) {
        switchLine(g, font, y, id, key, on, true, w, "on", "off");
        List<FormattedCharSequence> lines = descSplit(font, id, w);
        g.pose().pushMatrix();
        g.pose().translate(11.0F, y + 12.0F);
        g.pose().scale(0.8F, 0.8F);
        for (int i = 0; i < lines.size(); i++) {
            g.text(font, lines.get(i), 0, Math.round(i * DESC / 0.8F), 0xFF000000 | GREY, false);
        }
        g.pose().popMatrix();
        return LINE + DESC * (Math.max(1, lines.size()) - 1);
    }

    /** A row's explanation cut to the card's width at its small size. */
    private static List<FormattedCharSequence> descSplit(Font font, String id, int w) {
        return font.split(Component.translatable("gui.shooting_star_addition." + id + ".hint"), (int) ((w - 22) / 0.8F));
    }

    private static int descLines(Font font, String id, int w) {
        return Math.max(1, descSplit(font, id, w).size());
    }

    /** One line of text across the card, made smaller if it would not fit. */
    private static void fitted(GuiGraphicsExtractor g, Font font, Component text, int y, int w, int color) {
        float k = Math.min(1.0F, (w - 22) / (float) Math.max(1, font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(11.0F, y);
        g.pose().scale(k, k);
        g.text(font, text, 0, 0, 0xFF000000 | color, false);
        g.pose().popMatrix();
    }

    /** A film's length in whole seconds (to its last frame, at speed 1). */
    private static int seconds(dev.ss05.halley.ProximaCmeClock clock) {
        return Math.round(clock.FILM_END / 20.0F);
    }

    private static void switchLine(GuiGraphicsExtractor g, Font font, int y, String id, String key, boolean on, boolean enabled, int w, String onText,
                                   String offText) {
        g.text(font, Component.translatable("gui.shooting_star_addition." + id), 11, y + 1, 0xFF000000 | (enabled ? INK : GREY), false);
        int sw = 26;
        int sx = w - 12 - sw;
        int capX = sx - 6 - capWidth(font, key);
        keyCap(g, font, capX, y, key, enabled);
        // the switch: its knob slides across as it is flipped
        float k = Mth.clamp((Util.getMillis() - FLIPPED.getOrDefault(id, 0L)) / SLIDE_MILLIS, 0.0F, 1.0F);
        k = k * k * (3.0F - 2.0F * k);
        float at = on ? k : 1.0F - k;
        int track = !enabled ? RULE : lerp(0xC9CDD4, GOLD, at);
        plate(g, sx, y, sx + sw, y + 10, 0xFF000000 | track);
        int knob = sx + 1 + Math.round((sw - 10) * at);
        plate(g, knob, y + 1, knob + 8, y + 9, 0xFF000000 | (enabled ? 0xFFFFFF : 0xF0F1F3));
        Component state = Component.translatable("gui.shooting_star_addition." + (on ? onText : offText));
        g.text(font, state, capX - 4 - font.width(state), y + 1, 0xFF000000 | (on ? GOLD : GREY), false);
    }

    /** 1.9.0: what a row's setting does, small and grey under it (its hint). */
    public static void describe(GuiGraphicsExtractor g, Font font, int y, String id) {
        g.pose().pushMatrix();
        g.pose().translate(11.0F, y + 12.0F);
        g.pose().scale(0.8F, 0.8F);
        g.text(font, Component.translatable("gui.shooting_star_addition." + id + ".hint"), 0, 0, 0xFF000000 | GREY, false);
        g.pose().popMatrix();
    }

    /**
     * 1.9.0 (Adam: "make it more obvious ... so people dont miss it"): the less-used settings behind a gold bar with an
     * arrow, how many there are and the key that opens it; it breathes gently while closed.
     */
    private static int lessUsedBar(GuiGraphicsExtractor g, Font font, int y, int w, int count) {
        boolean open = HalleyClientConfig.lessUsedOpen();
        Component name = Component.literal(open ? "▼ " : "▶ ")
            .append(Component.translatable("gui.shooting_star_addition.group.less").withStyle(ChatFormatting.BOLD));
        Component state = Component.translatable(open ? "gui.shooting_star_addition.group.open" : "gui.shooting_star_addition.group.closed", count);
        return goldBar(g, font, y, w, name, state, "0", !open);
    }

    /**
     * A gold bar across the card with a name on the left and, on the right, what its key does and the key (the Less used
     * bar; Stellar Convergence's pages, 1.9.0); it breathes gently while it asks to be pressed. Returns the y under it.
     */
    public static int goldBar(GuiGraphicsExtractor g, Font font, int y, int w, Component name, Component state, String key, boolean breathe) {
        float breath = breathe ? 0.5F + 0.5F * (float) Math.sin(Util.getMillis() / 320.0) : 0.0F;
        plate(g, 8, y - 3, w - 7, y + BAR - 4, 0xFF000000 | lerp(0xFFF4DA, 0xFFE2A0, breath));
        g.fill(8, y - 2, 10, y + BAR - 5, 0xFF000000 | GOLD);
        g.text(font, name, 14, y + 1, 0xFF000000 | INK, false);
        int capX = w - 12 - capWidth(font, key);
        keyCap(g, font, capX, y, key, true);
        g.text(font, state, capX - 4 - font.width(state), y + 1, 0xFF000000 | (breathe ? INK : GREY), false);
        return y + BAR;
    }

    /** The height of a {@link #goldBar}. */
    public static int goldBarHeight() {
        return BAR;
    }

    /** A label, a key cap and a value (no switch: more than two values). */
    private static void valueRow(GuiGraphicsExtractor g, Font font, int y, String id, String key, String valueKey, int w) {
        g.text(font, Component.translatable("gui.shooting_star_addition." + id), 11, y + 1, 0xFF000000 | INK, false);
        int capX = w - 10 - capWidth(font, key);
        keyCap(g, font, capX, y, key, true);
        Component value = Component.translatable(valueKey);
        g.text(font, value, capX - 4 - font.width(value), y + 1, 0xFF000000 | GOLD, false);
        describe(g, font, y, id);
    }

    static int capWidth(Font font, String key) {
        return Math.max(12, font.width(key) + 6);
    }

    /** A key's cap, at least 12 wide (wider for a name like Backspace), its top at {@code y - 1}. */
    public static void keyCap(GuiGraphicsExtractor g, Font font, int x, int y, String key, boolean enabled) {
        int w = capWidth(font, key);
        plate(g, x, y - 1, x + w, y + 11, 0xFF000000 | (enabled ? INK : GREY));
        plate(g, x + 1, y, x + w - 1, y + 10, 0xFF000000 | PLATE);
        g.text(font, key, x + w / 2 - font.width(key) / 2, y + 2, 0xFF000000 | (enabled ? INK : GREY), false);
    }

    /** A rectangle with its corners cut by a pixel (the menu's own plates are rounded). */
    public static void plate(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int argb) {
        g.fill(x0 + 1, y0, x1 - 1, y1, argb);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, argb);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, argb);
    }

    private static int lerp(int a, int b, float k) {
        int r = Math.round(Mth.lerp(k, a >> 16 & 0xFF, b >> 16 & 0xFF));
        int gr = Math.round(Mth.lerp(k, a >> 8 & 0xFF, b >> 8 & 0xFF));
        int bl = Math.round(Mth.lerp(k, a & 0xFF, b & 0xFF));
        return r << 16 | gr << 8 | bl;
    }
}
