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
import org.bukkit.event.player.PlayerDropItemEvent;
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
    // Teleports started by this manager (join, respawn) must not count as leaving.
    // They expire, so a stale entry can never block a real teleport later.
    private final Map<UUID, Long> internalTeleports = new HashMap<>();
    private static final long INTERNAL_TELEPORT_MS = 3000L;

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
        if (sp != null) {
            markInternal(p.getUniqueId());
            p.teleport(sp);
        }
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
            if (sp != null) {
                markInternal(loser.getUniqueId());
                loser.teleport(sp);
            }
            KitManager.Kit kit = ffaKits.get(loser.getUniqueId());
            if (kit == null) kit = kits.get("default");
            if (kit != null) kits.apply(kit, loser);
            loser.setHealth(loser.getMaxHealth()); loser.setFoodLevel(20);
        }, 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        ffaPlayers.remove(id);
        // Remove kit items before the server saves the player data, so a player
        // cannot keep them by quitting inside FFA or during the leaving window.
        KitManager.Kit kit = ffaKits.remove(id);
        if (kit == null) kit = leavingKits.get(id);
        leavingKits.remove(id);
        internalTeleports.remove(id);
        if (kit != null) removeKitItems(p, kit);
        kits.removeCurrentKit(p);
    }

    private void removeKitItems(Player p, KitManager.Kit k) {
        kits.remove(k, p);
    }

    private void markInternal(UUID id) {
        internalTeleports.put(id, System.currentTimeMillis() + INTERNAL_TELEPORT_MS);
    }

    /** Takes this player out of FFA and removes the kit, with no teleport. */
    public void leave(Player p) {
        if (p == null) return;
        UUID id = p.getUniqueId();
        if (!ffaPlayers.contains(id) && !ffaKits.containsKey(id)) return;
        ffaPlayers.remove(id);
        internalTeleports.remove(id);
        KitManager.Kit kit = ffaKits.remove(id);
        leavingKits.remove(id);
        if (kit != null) removeKitItems(p, kit);
        kits.removeCurrentKit(p);
    }

    /** True while this player is in FFA. */
    public boolean inFfa(UUID uuid) {
        return uuid != null && ffaPlayers.contains(uuid);
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        if (!ffaPlayers.contains(p.getUniqueId())) return;
        // Skip the teleport that put this player into FFA, and the respawn one.
        Long internal = internalTeleports.remove(p.getUniqueId());
        if (internal != null && internal >= System.currentTimeMillis()) return;
        Location to = e.getTo();
        if (to == null) return;
        World w = to.getWorld();
        if (w == null) return;
        // Leaving FFA: teleported to another world, or to the spawn of this world.
        // This also works when the FFA spawn is the world spawn, because our own
        // teleports are skipped above.
        Location spawn = w.getSpawnLocation();
        boolean left = to.distance(spawn) <= 5;
        if (left) {
            KitManager.Kit kit = ffaKits.get(p.getUniqueId());
            ffaPlayers.remove(p.getUniqueId());
            ffaKits.remove(p.getUniqueId());
            if (kit != null) leavingKits.put(p.getUniqueId(), kit);
            final KitManager.Kit leavingKit = kit;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline()) return;
                // The player re-joined FFA in the meantime, keep the new kit.
                if (ffaPlayers.contains(p.getUniqueId())) return;
                KitManager.Kit k = leavingKits.get(p.getUniqueId());
                if (k == null) k = leavingKit;
                removeKitItems(p, k);
                leavingKits.remove(p.getUniqueId());
            }, 5L);
        }
    }

    @EventHandler
    public void onWorldChange(org.bukkit.event.player.PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        if (!ffaPlayers.contains(p.getUniqueId())) return;
        KitManager.Kit kit = ffaKits.remove(p.getUniqueId());
        ffaPlayers.remove(p.getUniqueId());
        internalTeleports.remove(p.getUniqueId());
        if (kit != null) removeKitItems(p, kit);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        // The spawn inventory lock also blocks dropping items at spawn.
        if (isAtSpawn(p)) { e.setCancelled(true); return; }
        // While kit items are being removed, block them anywhere, so a player
        // cannot leave spawn first and then drop the kit items.
        KitManager.Kit kit = leavingKits.get(p.getUniqueId());
        if (kit != null && isKitItem(kit, e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    private boolean isAtSpawn(Player p) {
        Location loc = p.getLocation();
        if (loc.getWorld() == null) return false;
        if (loc.distance(loc.getWorld().getSpawnLocation()) <= 8) return true;
        // The FFA spawn set with /setffaspawn is a spawn area too.
        Location ffa = getSpawn();
        return ffa != null && ffa.getWorld() == loc.getWorld() && loc.distance(ffa) <= 8;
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
        boolean atSpawn = isAtSpawn(p);
        KitManager.Kit kit = leavingKits.get(p.getUniqueId());
        // Block moving kit items in any inventory until they are removed.
        if (kit != null && (isKitItem(kit, e.getCurrentItem()) || isKitItem(kit, e.getCursor()))) {
            e.setCancelled(true);
            return;
        }
        // existing spawn inventory lock for player's own inventory
        if (e.getInventory() == p.getInventory() && atSpawn) e.setCancelled(true);
    }

    @EventHandler
    public void onInvDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        boolean atSpawn = isAtSpawn(p);
        KitManager.Kit kit = leavingKits.get(p.getUniqueId());
        if (kit != null) {
            for (ItemStack it : e.getNewItems().values()) if (isKitItem(kit, it)) { e.setCancelled(true); return; }
        }
        if (e.getInventory() == p.getInventory() && atSpawn) e.setCancelled(true);
    }
}