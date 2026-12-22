package dev.ss05.halley.world;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.compat.StarBridge;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/**
 * What happens when SA-03B's button is pressed, and its two rows (server side). The cooldown is handled by the remote
 * itself (see NoCooldown). Only one JuMBO is in a server at a time: it stops the day for everyone.
 */
public final class JumboCasting {
    public static final String UNPAUSE_TITLE = Codenames.JUMBO + " · UNPAUSE?";
    public static final String PASS_TITLE = Codenames.JUMBO + " · REPEL?";

    private JumboCasting() {
    }

    /** Returns false (and tells the player why) if JuMBO can't be called right now. {@code cast} is the remote's sliders. */
    public static boolean cast(ServerPlayer player, CastTuning cast) {
        if (!JumboConfig.tuning().enabled()) {
            StarBridge.deny(player, JumboInfo.title() + ": switched off on this server");
            return false;
        }
        if (JumboStrike.live() != null) {
            StarBridge.deny(player, JumboInfo.title() + ": JuMBO is already here");
            return false;
        }
        ServerLevel level = player.level();
        // it brakes the sky: none in a world with a roof (the Nether) or one whose sky never turns (the End)
        if (level.dimensionType().hasCeiling() || level.dimensionType().hasFixedTime()) {
            StarBridge.deny(player, JumboInfo.title() + ": there is no turning sky here");
            return false;
        }
        StarBridge.startJumbo(player, player.getRandom().nextLong(), cast);
        return true;
    }

    /** LET IT PASS (L on JuMBO's card, or the command): only while a JuMBO is held, from the moment the choice opens. */
    public static boolean pass(ServerPlayer player) {
        JumboStrike strike = JumboStrike.live();
        if (!open(player, strike, PASS_TITLE)) {
            return false;
        }
        strike.letPass(player);
        player.level().getServer().getPlayerList().broadcastSystemMessage(
            Component.literal("[SA Series] " + player.getGameProfile().name() + " repelled JuMBO. The day turns again."), false);
        return true;
    }

    /** UNPAUSE (U twice on JuMBO's card, or the command): the crash (operators only unless the server's config opens it). */
    public static boolean unpause(ServerPlayer player) {
        JumboStrike strike = JumboStrike.live();
        if (!open(player, strike, UNPAUSE_TITLE)) {
            return false;
        }
        if (!JumboConfig.tuning().unpauseForAll() && !player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            StarBridge.deny(player, UNPAUSE_TITLE + " only operators can (unpause_for_all in the server's config)");
            return false;
        }
        // 2.0.0 stage 3: the crash itself is built next (stage 4)
        StarBridge.deny(player, UNPAUSE_TITLE + " the crash comes in the next test build; pick REPEL? for now");
        return false;
    }

    private static boolean open(ServerPlayer player, JumboStrike strike, String title) {
        if (strike == null || !strike.held()) {
            StarBridge.deny(player, title + " no JuMBO is held in time");
            return false;
        }
        if (!strike.choosable()) {
            StarBridge.deny(player, title + " the choice opens in a moment");
            return false;
        }
        return true;
    }
}
