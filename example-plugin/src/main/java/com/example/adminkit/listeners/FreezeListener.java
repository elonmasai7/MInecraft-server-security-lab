package com.example.adminkit.listeners;

import com.example.adminkit.state.FrozenPlayers;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * FreezeListener
 * ----------------------------------------------------------------------
 * Enforces the freeze state set by FreezeCommand. Kept as a separate
 * class from the command on purpose: the command is about *authorizing
 * and recording* a state change, the listener is about *enforcing* it on
 * every relevant game event. Mixing the two tends to produce commands
 * that are hard to test and listeners that silently bypass audit
 * logging — keeping them apart means each piece has exactly one job.
 *
 * Only blocks actual positional movement (X/Z change), not head
 * rotation, so a frozen player can still look around without being
 * spammed by cancelled-event messages on every tick.
 */
public final class FreezeListener implements Listener {

    private final FrozenPlayers frozenPlayers;

    public FreezeListener(FrozenPlayers frozenPlayers) {
        this.frozenPlayers = frozenPlayers;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!frozenPlayers.isFrozen(event.getPlayer().getUniqueId())) {
            return;
        }
        if (event.getFrom().getX() == event.getTo().getX()
                && event.getFrom().getZ() == event.getTo().getZ()) {
            // Pure head-turn / look event, not a position change — allow it.
            return;
        }
        event.setTo(event.getFrom());
        event.getPlayer().sendMessage(ChatColor.RED + "You are frozen and cannot move.");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // Deliberately NOT clearing the frozen flag on quit: a player who
        // disconnects while frozen (e.g. to evade staff) should still be
        // frozen if they reconnect. The flag is cleared only by an
        // explicit /akfreeze toggle from staff, never implicitly by a
        // client-controlled event like disconnecting.
    }
}
