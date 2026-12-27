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
 * 2.0.2: The Shooting Star 1.7.0's griefing switch (whether strikes cut the land: follow-gamerule, which is mobGriefing of
 * that world and the default, on or off), so that our strikes obey it too. It is read from the settings file The Shooting
 * Star writes for server owners, config/tss.yml, its line "griefing: ..."; nothing inside the mod is touched. (A weapon's own
 * griefing line there is for that weapon only.) Without that file or that line the land is cut as before.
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
            case "follow-gamerule" -> level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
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

    /** The file's top-level {@code griefing} (the weapons' own ones are indented), in lower case, or "" when there is none. */
    static String mode(List<String> lines) {
        for (String line : lines) {
            if (line.startsWith("griefing:")) {
                String value = line.substring("griefing:".length());
                int comment = value.indexOf('#');
                return (comment < 0 ? value : value.substring(0, comment)).replace("\"", "").replace("'", "").strip().toLowerCase(Locale.ROOT);
            }
        }
        return "";
    }
}
