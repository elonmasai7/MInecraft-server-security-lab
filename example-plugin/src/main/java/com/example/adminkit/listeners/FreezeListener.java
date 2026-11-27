package com.example.adminkit.listeners;

import com.example.adminkit.state.FrozenPlayers;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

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
        if (isPureLookEvent(event)) {
            return;
        }
        event.setTo(event.getFrom());
        event.getPlayer().sendMessage(ChatColor.RED + "You are frozen and cannot move.");
    }

    private boolean isPureLookEvent(PlayerMoveEvent event) {
        return event.getFrom().getX() == event.getTo().getX()
                && event.getFrom().getZ() == event.getTo().getZ();
    }
}
