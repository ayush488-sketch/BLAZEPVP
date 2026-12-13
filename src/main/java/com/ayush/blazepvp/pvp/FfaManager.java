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
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.*;

public class FfaManager implements CommandExecutor, Listener {
    private final BlazePvpPlugin plugin;
    private final ArenaManager arenas;
    private final KitManager kits;
    private final Set<UUID> ffaPlayers = new HashSet<>();
    private final Map<UUID, KitManager.Kit> ffaKits = new HashMap<>();
    private final Map<UUID, KitManager.Kit> leavingKits = new HashMap<>();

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
        ffaKits.put(p.getUniqueId(), kit);
        p.setGameMode(GameMode.SURVIVAL);
        Location sp = getSpawn();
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
            Location sp = getSpawn();
            if (sp != null) loser.teleport(sp);
            KitManager.Kit kit = ffaKits.get(loser.getUniqueId());
            if (kit == null) kit = kits.get("default");
            if (kit != null) kits.apply(kit, loser);
            loser.setHealth(loser.getMaxHealth()); loser.setFoodLevel(20);
        }, 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        ffaPlayers.remove(e.getPlayer().getUniqueId());
        ffaKits.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        if (!ffaPlayers.contains(p.getUniqueId())) return;
        Location to = e.getTo();
        if (to == null) return;
        World w = to.getWorld();
        if (w == null) return;
        Location ffa = getSpawn();
        if (ffa != null && ffa.getWorld() == w && to.distance(ffa) <= 5) return;
        Location spawn = w.getSpawnLocation();
        double dist = to.distance(spawn);
        if (dist > 5) return;
        // leaving FFA via spawn
        KitManager.Kit kit = ffaKits.get(p.getUniqueId());
        ffaPlayers.remove(p.getUniqueId());
        ffaKits.remove(p.getUniqueId());
        if (kit != null) leavingKits.put(p.getUniqueId(), kit);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            KitManager.Kit k = leavingKits.remove(p.getUniqueId());
            if (k == null) k = kit;
            if (k != null) {
                PlayerInventory inv = p.getInventory();
                for (ItemStack it : k.contents) if (it != null) inv.removeItem(it.clone());
                ItemStack[] armor = inv.getArmorContents();
                for (int i = 0; i < 4 && i < k.armor.length; i++) {
                    if (k.armor[i] != null && armor[i] != null && armor[i].isSimilar(k.armor[i])) armor[i] = null;
                }
                inv.setArmorContents(armor);
                if (k.offhand != null && inv.getItemInOffHand() != null && inv.getItemInOffHand().isSimilar(k.offhand)) inv.setItemInOffHand(null);
                if (k.offhand != null) inv.removeItem(k.offhand.clone());
            }
        }, 5L);
    }

    private boolean isKitItem(KitManager.Kit kit, ItemStack item) {
        if (kit == null || item == null) return false;
        if (kit.contents != null) for (ItemStack it : kit.contents) if (it != null && it.isSimilar(item)) return true;
        if (kit.armor != null) for (ItemStack it : kit.armor) if (it != null && it.isSimilar(item)) return true;
        if (kit.offhand != null && kit.offhand.isSimilar(item)) return true;
        return false;
    }
    @EventHandler
    public void onInvClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Location loc = p.getLocation();
        if (loc.getWorld() == null) return;
        boolean atSpawn = loc.distance(loc.getWorld().getSpawnLocation()) <= 8;
        KitManager.Kit kit = leavingKits.get(p.getUniqueId());
        // block moving kit items at spawn in any inventory
        if (atSpawn && kit != null) {
            if (isKitItem(kit, e.getCurrentItem()) || isKitItem(kit, e.getCursor())) e.setCancelled(true);
        }
        // existing spawn inventory lock for player's own inventory
        if (e.getInventory() == p.getInventory() && atSpawn) e.setCancelled(true);
    }

    @EventHandler
    public void onInvDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Location loc = p.getLocation();
        if (loc.getWorld() == null) return;
        boolean atSpawn = loc.distance(loc.getWorld().getSpawnLocation()) <= 8;
        KitManager.Kit kit = leavingKits.get(p.getUniqueId());
        if (atSpawn && kit != null) {
            for (ItemStack it : e.getNewItems().values()) if (isKitItem(kit, it)) { e.setCancelled(true); return; }
        }
        if (e.getInventory() == p.getInventory() && atSpawn) e.setCancelled(true);
    }
}