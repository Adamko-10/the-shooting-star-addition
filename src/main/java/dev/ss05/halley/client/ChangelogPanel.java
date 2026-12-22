package dev.ss05.halley.client;

import dev.ss05.halley.HalleyAddon;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FormattedCharSequence;

/**
 * 2.0.0 (Adam: "a changelog in a future update would be very nice", then his pick: "an ingame changelog u open in the h
 * menu"): what changed in each version, newest first, in the Stellar Remote's menu (H). Tab on the general plate opens
 * it in the plates' place (same corner, same width, so it never covers RimuLib's skill list); Tab, Esc or Backspace
 * closes it, Page Up / Page Down scroll it (RimuLib's menu pages its list with them only while it is closed). The plate's
 * What's new bar breathes until the newest version has been opened ({@code changelog_seen} in the client config).
 *
 * <p>The text is {@code assets/shooting_star_addition/changelog.txt} (read through the resource manager, so a resource
 * pack can replace it), updated each release: {@code ## <version>}, {@code > note}, {@code ### group}, {@code - line}.
 */
public final class ChangelogPanel {
    /** GLFW key codes: Tab opens and closes it (every letter is taken in the menu, see AdditionPanel); Esc closes it. */
    public static final int KEY = 258;
    private static final int KEY_ESCAPE = 256;
    private static final int KEY_PAGE_UP = 266;
    private static final int KEY_PAGE_DOWN = 267;
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath(HalleyAddon.MOD_ID, "changelog.txt");
    /** The header (title, close key, rule) and the footer (scroll keys) round the text, in the plate's units. */
    private static final int HEAD = 25;
    private static final int FOOT = 21;
    private static final int TEXT_H = 10;
    private static final int GROUP_H = 13;
    private static final int VERSION_H = 14;
    /** The space above a version that isn't the first one shown. */
    private static final int GAP = 6;

    private enum Kind { VERSION, NOTE, GROUP, LINE }

    /** A line of the file. */
    private record Entry(Kind kind, String text) {
    }

    /** A line as drawn: a version (with its note), a group, or one wrapped piece of a line ({@code first}: the bullet's). */
    private record Line(Kind kind, String text, String note, FormattedCharSequence piece, boolean first) {
    }

    private static List<Entry> entries;
    private static List<Line> lines = List.of();
    private static int linesWidth = -1;
    private static boolean open;
    /** Whether the newest version was new when the panel opened (its heading gets a NEW tag while it shows). */
    private static boolean newOnOpen;
    private static long lastDrawn;
    /** The first line shown, and how far it can go (the body's height as last drawn). */
    private static int scroll;
    private static int bodyHeight = 1;

    private ChangelogPanel() {
    }

    // ---- State. ---------------------------------------------------------------------------------------------------

    /** Whether it is shown (it closes with the menu: two seconds without being drawn). */
    public static boolean isOpen() {
        if (open && Util.getMillis() - lastDrawn > 2000L) {
            open = false;
        }
        return open;
    }

    static void open() {
        // read again each time (a resource pack may have changed it)
        entries = read();
        linesWidth = -1;
        newOnOpen = unseen();
        String newest = newest();
        if (!newest.isEmpty()) {
            HalleyClientConfig.setChangelogSeen(newest);
        }
        scroll = 0;
        open = true;
        lastDrawn = Util.getMillis();
    }

    private static void close() {
        open = false;
    }

    /** The newest version in the file ("" if it can't be read). */
    static String newest() {
        if (entries == null) {
            entries = read();
        }
        for (Entry entry : entries) {
            if (entry.kind() == Kind.VERSION) {
                return entry.text();
            }
        }
        return "";
    }

    /** Whether the newest version's changes haven't been opened on this computer yet. */
    static boolean unseen() {
        String newest = newest();
        return !newest.isEmpty() && !newest.equals(HalleyClientConfig.changelogSeen());
    }

    private static List<Entry> read() {
        List<Entry> read = new ArrayList<>();
        try {
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(FILE);
            if (resource.isEmpty()) {
                return read;
            }
            try (BufferedReader reader = resource.get().openAsReader()) {
                String text;
                while ((text = reader.readLine()) != null) {
                    text = text.strip();
                    if (text.isEmpty() || text.equals("#") || text.startsWith("# ")) {
                        continue;
                    }
                    if (text.startsWith("### ")) {
                        read.add(new Entry(Kind.GROUP, text.substring(4).strip()));
                    } else if (text.startsWith("## ")) {
                        read.add(new Entry(Kind.VERSION, text.substring(3).strip()));
                    } else if (text.startsWith("> ")) {
                        read.add(new Entry(Kind.NOTE, text.substring(2).strip()));
                    } else if (text.startsWith("- ")) {
                        read.add(new Entry(Kind.LINE, text.substring(2).strip()));
                    } else if (!read.isEmpty() && read.get(read.size() - 1).kind() == Kind.LINE) {
                        // a line carried on in the file
                        Entry last = read.remove(read.size() - 1);
                        read.add(new Entry(Kind.LINE, last.text() + " " + text));
                    } else {
                        read.add(new Entry(Kind.LINE, text));
                    }
                }
            }
        } catch (IOException | RuntimeException failed) {
            HalleyAddon.LOG.warn("The addon's changelog ({}) couldn't be read", FILE, failed);
        }
        return read;
    }

    /** The file's lines wrapped to {@code width} (the text's width in the plate's units). */
    private static List<Line> layout(Font font, int width) {
        List<Line> laid = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            switch (entry.kind()) {
                case VERSION -> {
                    String note = i + 1 < entries.size() && entries.get(i + 1).kind() == Kind.NOTE ? entries.get(i + 1).text() : null;
                    laid.add(new Line(Kind.VERSION, entry.text(), note, null, true));
                }
                case GROUP -> laid.add(new Line(Kind.GROUP, entry.text(), null, null, true));
                case LINE -> {
                    List<FormattedCharSequence> pieces = font.split(Component.literal(entry.text()), width);
                    for (int p = 0; p < pieces.size(); p++) {
                        laid.add(new Line(Kind.LINE, null, null, pieces.get(p), p == 0));
                    }
                }
                default -> {
                    // a note is drawn with its version
                }
            }
        }
        return laid;
    }

    /** A line's height; a version not at the top has a little space above it. */
    private static int height(int index, boolean top) {
        Line line = lines.get(index);
        return switch (line.kind()) {
            case VERSION -> top ? VERSION_H : GAP + VERSION_H;
            case GROUP -> GROUP_H;
            default -> TEXT_H;
        };
    }

    /** The first line that doesn't fit when {@code from} is at the top. */
    private static int pageEnd(int from) {
        int y = 0;
        int i = from;
        while (i < lines.size() && y + height(i, i == from) <= bodyHeight) {
            y += height(i, i == from);
            i++;
        }
        return Math.max(i, from + 1);
    }

    /** The furthest the text scrolls: the last page full. */
    private static int maxScroll() {
        int top = 0;
        while (top < lines.size() - 1 && pageEnd(top) < lines.size()) {
            top++;
        }
        return top;
    }

    // ---- Input. ---------------------------------------------------------------------------------------------------

    /** A key while it is open: true if it was one of its own (the plates' other keys rest while it covers them). */
    static boolean key(int key) {
        if (key == KEY || key == KEY_ESCAPE || key == AdditionPanel.KEY_FOLD) {
            close();
            AdditionPanel.click(true);
            return true;
        }
        if (key == KEY_PAGE_DOWN) {
            int to = Math.min(pageEnd(scroll), maxScroll());
            AdditionPanel.click(to != scroll);
            scroll = Math.max(scroll, to);
            return true;
        }
        if (key == KEY_PAGE_UP) {
            int to = scroll;
            while (to > 0 && pageEnd(to - 1) >= scroll) {
                to--;
            }
            if (to == scroll && scroll > 0) {
                to = scroll - 1;
            }
            AdditionPanel.click(to != scroll);
            scroll = to;
            return true;
        }
        return false;
    }

    // ---- Drawing. -------------------------------------------------------------------------------------------------

    /** The panel at the plates' place, {@code w} wide and at most {@code maxHeight} tall (both in the plate's units). */
    static void draw(GuiGraphics g, Font font, int w, int maxHeight) {
        lastDrawn = Util.getMillis();
        if (entries == null) {
            entries = read();
        }
        int textWidth = w - 17 - 10;
        if (linesWidth != textWidth) {
            lines = layout(font, textWidth);
            linesWidth = textWidth;
        }
        int all = 0;
        for (int i = 0; i < lines.size(); i++) {
            all += height(i, i == 0);
        }
        int h = Math.max(90, Math.min(maxHeight, HEAD + Math.max(all, TEXT_H) + FOOT + 2));
        bodyHeight = h - HEAD - FOOT;
        scroll = Math.max(0, Math.min(scroll, maxScroll()));

        AdditionPanel.plate(g, 2, 3, w + 2, h + 3, 0x26000000);
        AdditionPanel.plate(g, 0, 0, w, h, 0xF4000000 | AdditionPanel.PLATE);
        g.fill(0, 2, 3, h - 2, 0xFF000000 | AdditionPanel.GOLD);
        g.drawString(font, Component.translatable("gui.shooting_star_addition.changelog.title").withStyle(ChatFormatting.BOLD), 11, 7,
            0xFF000000 | AdditionPanel.INK, false);
        String cap = AdditionPanel.keyName(KEY);
        Component close = Component.translatable("gui.shooting_star_addition.changelog.close");
        int capX = w - 10 - AdditionPanel.capWidth(font, cap);
        AdditionPanel.keyCap(g, font, capX, 6, cap, true);
        g.drawString(font, close, capX - 4 - font.width(close), 7, 0xFF000000 | AdditionPanel.GREY, false);
        g.fill(11, 19, w - 10, 20, 0xFF000000 | AdditionPanel.RULE);

        int y = HEAD;
        if (lines.isEmpty()) {
            g.drawString(font, Component.translatable("gui.shooting_star_addition.changelog.empty"), 11, y + 1, 0xFF000000 | AdditionPanel.GREY, false);
        }
        int bottom = HEAD + bodyHeight;
        for (int i = scroll; i < lines.size(); i++) {
            int lh = height(i, i == scroll);
            if (y + lh > bottom) {
                break;
            }
            line(g, font, lines.get(i), y + lh, w, i == 0);
            y += lh;
        }

        // the footer: how to scroll, and whether there is more above or below
        int fy = h - FOOT + 4;
        g.fill(11, fy - 3, w - 10, fy - 2, 0xFF000000 | AdditionPanel.RULE);
        int x = 11;
        AdditionPanel.keyCap(g, font, x, fy + 2, "PgUp", true);
        x += AdditionPanel.capWidth(font, "PgUp") + 3;
        AdditionPanel.keyCap(g, font, x, fy + 2, "PgDn", true);
        x += AdditionPanel.capWidth(font, "PgDn") + 4;
        g.drawString(font, Component.translatable("gui.shooting_star_addition.changelog.scroll"), x, fy + 3, 0xFF000000 | AdditionPanel.GREY, false);
        boolean up = scroll > 0;
        boolean down = scroll < maxScroll();
        int ax = w - 10 - font.width("▼");
        g.drawString(font, "▼", ax, fy + 3, 0xFF000000 | (down ? AdditionPanel.INK : AdditionPanel.RULE), false);
        g.drawString(font, "▲", ax - 3 - font.width("▲"), fy + 3, 0xFF000000 | (up ? AdditionPanel.INK : AdditionPanel.RULE), false);
    }

    /** One line, its bottom at {@code bottom}; {@code newest}: the file's first line (the newest version's heading). */
    private static void line(GuiGraphics g, Font font, Line line, int bottom, int w, boolean newest) {
        switch (line.kind()) {
            case VERSION -> {
                int top = bottom - VERSION_H;
                Component version = Component.literal(line.text()).withStyle(ChatFormatting.BOLD);
                g.drawString(font, version, 11, top + 2, 0xFF000000 | AdditionPanel.INK, false);
                int x = 11 + font.width(version) + 5;
                if (newest && newOnOpen) {
                    Component tag = Component.translatable("gui.shooting_star_addition.changelog.new_tag").withStyle(ChatFormatting.BOLD);
                    AdditionPanel.plate(g, x, top + 1, x + font.width(tag) + 6, top + 11, 0xFF000000 | AdditionPanel.GOLD);
                    g.drawString(font, tag, x + 3, top + 2, 0xFFFFFFFF, false);
                    x += font.width(tag) + 11;
                }
                if (line.note() != null) {
                    String note = font.plainSubstrByWidth(line.note(), Math.max(0, w - 10 - x));
                    g.drawString(font, note, x, top + 2, 0xFF000000 | AdditionPanel.GREY, false);
                }
                g.fill(11, top + 12, w - 10, top + 13, 0xFF000000 | AdditionPanel.RULE);
            }
            case GROUP -> g.drawString(font, Component.literal(line.text()).withStyle(ChatFormatting.BOLD), 11, bottom - GROUP_H + 3,
                0xFF000000 | AdditionPanel.GREY, false);
            default -> {
                int top = bottom - TEXT_H;
                if (line.first()) {
                    g.fill(12, top + 4, 14, top + 6, 0xFF000000 | AdditionPanel.GOLD);
                }
                g.drawString(font, line.piece(), 17, top + 1, 0xFF000000 | AdditionPanel.INK, false);
            }
        }
    }
}
