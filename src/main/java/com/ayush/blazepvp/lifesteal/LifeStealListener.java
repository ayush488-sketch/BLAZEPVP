package com.ayush.blazepvp.lifesteal;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.antialt.SuspicionManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class LifeStealListener implements Listener {

    private final BlazePvpPlugin plugin;
    private final LifeStealManager manager;
    private final SuspicionManager suspicion;

    public LifeStealListener(BlazePvpPlugin plugin, LifeStealManager manager, SuspicionManager suspicion) {
        this.plugin = plugin;
        this.manager = manager;
        this.suspicion = suspicion;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        if (!manager.isEnabled()) {
            return;
        }
        Player victim = event.getEntity();
        manager.handlePlayerDeath(victim, victim.getKiller());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> manager.applyHealth(player), 1L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (manager.isEnabled()) {
            manager.restoreAfterBan(player);
            Bukkit.getScheduler().runTaskLater(plugin, () -> manager.applyHealth(player), 5L);
        }
        if (suspicion != null) {
            suspicion.watchJoin(player);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (!manager.isEnabled() || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (!event.getAction().name().startsWith("RIGHT_CLICK")) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (manager.isHeartItem(item)) {
            event.setCancelled(true);
            manager.useHeartItem(player, item);
        }
    }
}
