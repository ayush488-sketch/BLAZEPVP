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
import java.util.concurrent.ConcurrentHashMap;

public class FfaManager implements CommandExecutor, Listener {
    private final BlazePvpPlugin plugin;
    private final ArenaManager arenas;
    private final KitManager kits;
    private static class FfaMatch {
        Arena arena; KitManager.Kit kit; Set<UUID> players = new HashSet<>(); Set<UUID> alive = new HashSet<>();
        boolean active = true;
    }
    private final Map<String, FfaMatch> matches = new ConcurrentHashMap<>();

    public FfaManager(BlazePvpPlugin plugin, ArenaManager arenas, KitManager kits) {
        this.plugin = plugin; this.arenas = arenas; this.kits = kits;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        String kitName = args.length > 0 ? args[0] : null;
        if (kitName == null) {
            // open gui? just list
            p.sendMessage(ChatColor.YELLOW + "Usage: /ffa <kitname>");
            return true;
        }
        KitManager.Kit kit = kits.get(kitName);
        if (kit == null) { p.sendMessage(ChatColor.RED + "Kit not found."); return true; }
        FfaMatch m = matches.get(kitName);
        if (m == null) {
            Arena arena = arenas.getFreeArena(kitName);
            if (arena == null) { p.sendMessage(ChatColor.RED + "All arenas are currently full please wait!"); return true; }
            arena.inUse = true;
            m = new FfaMatch(); m.arena = arena; m.kit = kit;
            matches.put(kitName, m);
        }
        m.players.add(p.getUniqueId()); m.alive.add(p.getUniqueId());
        p.setGameMode(GameMode.SURVIVAL);
        if (m.arena.spawn1 != null) { p.teleport(m.arena.spawn1); }
        kits.apply(kit, p);
        p.setHealth(p.getMaxHealth()); p.setFoodLevel(20);
        kits.playPopAnimation(p, kit);
        p.sendMessage(ChatColor.GREEN + "Joined FFA: " + kitName);
        isolateMatches();
        return true;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player loser = e.getEntity();
        for (FfaMatch m : matches.values()) {
            if (!m.alive.contains(loser.getUniqueId())) continue;
            m.alive.remove(loser.getUniqueId());
            loser.setGameMode(GameMode.SPECTATOR);
            loser.getInventory().setItem(8, new ItemStack(Material.BARRIER));
            if (m.alive.size() <= 1) {
                // end
                m.active = false;
                arenas.reset(m.arena);
                UUID winnerId = m.alive.isEmpty() ? null : m.alive.iterator().next();
                if (winnerId != null) {
                    Player w = Bukkit.getPlayer(winnerId);
                    if (w != null) w.sendTitle(ChatColor.GREEN + "VICTORY", "", 10, 40, 10);
                }
                for (UUID u : m.players) {
                    Player pl = Bukkit.getPlayer(u);
                    if (pl != null && !pl.getUniqueId().equals(winnerId)) pl.sendTitle(ChatColor.RED + "DEFEAT", "", 10, 40, 10);
                }
                matches.remove(m.kit.name);
                for (Player pl : Bukkit.getOnlinePlayers()) for (Player other : Bukkit.getOnlinePlayers()) pl.showPlayer(plugin, other);
            }
            break;
        }
    }

    public void isolateMatches() {
        Set<UUID> allMatch = new HashSet<>();
        for (FfaMatch m : matches.values()) allMatch.addAll(m.alive);
        for (FfaMatch m : matches.values()) {
            Set<UUID> thisMatch = new HashSet<>(m.alive);
            for (UUID u1 : thisMatch) {
                Player p1 = Bukkit.getPlayer(u1);
                if (p1 == null) continue;
                for (UUID u2 : allMatch) {
                    if (thisMatch.contains(u2)) continue;
                    Player p2 = Bukkit.getPlayer(u2);
                    if (p2 != null) p1.hidePlayer(plugin, p2);
                }
            }
        }
    }
}