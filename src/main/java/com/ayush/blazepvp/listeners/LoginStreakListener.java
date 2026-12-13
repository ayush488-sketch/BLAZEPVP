package com.ayush.blazepvp.listeners;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.config.ConfigManager;
import com.ayush.blazepvp.data.PlayerDataManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Counts logins and broadcasts the login number to everyone. */
public final class LoginStreakListener implements Listener {

    private final BlazePvpPlugin plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager dataManager;

    public LoginStreakListener(BlazePvpPlugin plugin, ConfigManager configManager,
                               PlayerDataManager dataManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.dataManager = dataManager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        int logins = dataManager.incrementLoginCount(player.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            String message = configManager.getMessage("login-streak",
                            "&8[&6&lBLAZESMP&8] &aWelcome back, &e%player%&a! It is your &6%logins%&a login.")
                    .replace("%player%", player.getName())
                    .replace("%logins%", String.valueOf(logins));
            Bukkit.broadcastMessage(message);
            plugin.requestSave();
        }, 20L);
    }
}
