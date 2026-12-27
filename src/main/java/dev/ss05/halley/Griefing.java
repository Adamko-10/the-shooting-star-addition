package dev.ss05.halley;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * 2.0.2: The Shooting Star 1.7.0's griefing switch ("If strikes cut the land": on, off, or as the gamerule mobGriefing
 * says), so that our strikes obey it too. It is read from the settings file The Shooting Star writes, config/tss.yml
 * (section griefing, mode); nothing inside the mod is touched. Without that file or that line the land is cut as before.
 *
 * <p>Asked once per strike, when it starts: a strike that began with the land allowed also finishes it.
 */
public final class Griefing {
    private static final String FILE = "tss.yml";
    private static boolean warned;

    private Griefing() {
    }

    /** Whether a strike may change the blocks of this world. */
    public static boolean allowed(ServerLevel level) {
        String mode = mode();
        boolean allowed = switch (mode) {
            case "off", "false", "no" -> false;
            case "follow", "gamerule", "follow_gamerule" -> level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            default -> true;
        };
        if (!allowed) {
            HalleyAddon.LOG.info("Griefing is off here (The Shooting Star: {}): this strike leaves the land as it is", mode);
        }
        return allowed;
    }

    private static String mode() {
        Path file = FMLPaths.CONFIGDIR.get().resolve(FILE);
        try {
            return Files.isRegularFile(file) ? mode(Files.readAllLines(file)) : "";
        } catch (IOException | RuntimeException failed) {
            if (!warned) {
                warned = true;
                HalleyAddon.LOG.warn("Couldn't read the griefing setting in {}: strikes cut the land ({})", FILE, failed.toString());
            }
            return "";
        }
    }

    /** The {@code mode} of the top-level section {@code griefing}, in lower case, or "" when there is none. */
    static String mode(List<String> lines) {
        boolean inside = false;
        for (String line : lines) {
            String text = line.strip();
            if (text.isEmpty() || text.startsWith("#")) {
                continue;
            }
            if (!Character.isWhitespace(line.charAt(0))) {
                inside = text.startsWith("griefing:");
            } else if (inside && text.startsWith("mode:")) {
                String value = text.substring("mode:".length());
                int comment = value.indexOf(" #");
                return (comment < 0 ? value : value.substring(0, comment)).replace("\"", "").replace("'", "").strip().toLowerCase(Locale.ROOT);
            }
        }
        return "";
    }
}
