package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class FfaManager implements CommandExecutor, Listener {
    private final BlazePvpPlugin plugin;
    private final ArenaManager arenas;
    private final KitManager kits;
    private final Set<UUID> ffaPlayers = new HashSet<>();

    public FfaManager(BlazePvpPlugin plugin, ArenaManager arenas, KitManager kits) {
        this.plugin = plugin; this.arenas = arenas; this.kits = kits;
    }

    private Location getSpawn() {
        Location l = arenas.getFfaSpawn();
        if (l == null) {
            Arena a = arenas.getArena("defaultffaarena");
            if (a != null && a.spawn1 != null) l = a.spawn1;
        }
        if (l == null) {
            World w = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
            if (w != null) l = w.getSpawnLocation();
        }
        return l;
    }

    private Location spread(Location base) {
        if (base == null) return null;
        Location l = base.clone();
        Random r = new Random();
        l.add((r.nextDouble() - 0.5) * 8, 0, (r.nextDouble() - 0.5) * 8);
        // ensure on ground
        World w = l.getWorld();
        if (w != null) {
            int y = w.getHighestBlockYAt(l.getBlockX(), l.getBlockZ());
            l.setY(y + 1);
        }
        return l;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        String kitName = args.length > 0 ? args[0] : null;
        if (kitName == null) { p.sendMessage(ChatColor.YELLOW + "Usage: /ffa <kitname>"); return true; }
        KitManager.Kit kit = kits.get(kitName);
        if (kit == null) { p.sendMessage(ChatColor.RED + "Kit not found."); return true; }
        Arena a = arenas.getArena("defaultffaarena");
        if (a == null) { arenas.ensureDefaultFfaArena(); a = arenas.getArena("defaultffaarena"); }
        if (a == null) { p.sendMessage(ChatColor.RED + "No FFA arena available."); return true; }
        ffaPlayers.add(p.getUniqueId());
        p.setGameMode(GameMode.SURVIVAL);
        Location sp = spread(getSpawn());
        if (sp != null) p.teleport(sp);
        kits.apply(kit, p);
        p.setHealth(p.getMaxHealth()); p.setFoodLevel(20);
        kits.playPopAnimation(p, kit);
        p.sendMessage(ChatColor.GREEN + "Joined FFA: " + kitName);
        return true;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player loser = e.getEntity();
        if (!ffaPlayers.contains(loser.getUniqueId())) return;
        // respawn after 3s
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!loser.isOnline()) return;
            loser.setGameMode(GameMode.SURVIVAL);
            Location sp = spread(getSpawn());
            if (sp != null) loser.teleport(sp);
            // reapply last kit? default
            KitManager.Kit kit = kits.get("default");
            if (kit != null) kits.apply(kit, loser);
            loser.setHealth(loser.getMaxHealth()); loser.setFoodLevel(20);
        }, 60L);
    }
}