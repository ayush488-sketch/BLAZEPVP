package com.ayush.blazepvp.listeners;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerSessionListener implements Listener {

    private final BlazePvpPlugin plugin;

    public PlayerSessionListener(BlazePvpPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (plugin != null) {
            plugin.saveAllData();
        }
    }
}
