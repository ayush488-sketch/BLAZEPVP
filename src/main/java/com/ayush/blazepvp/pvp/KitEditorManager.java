package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class KitEditorManager implements Listener, CommandExecutor {
    private final BlazePvpPlugin plugin;
    private final KitManager kits;
    private final Map<UUID, String> editing = new HashMap<>();
    private final Map<UUID, Inventory> editors = new HashMap<>();

    public KitEditorManager(BlazePvpPlugin plugin, KitManager kits) {
        this.plugin = plugin; this.kits = kits;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (args.length < 1) { p.sendMessage(ChatColor.YELLOW + "Usage: /editkit <kitname>"); return true; }
        String name = args[0];
        KitManager.Kit k = kits.get(name);
        if (k == null) { p.sendMessage(ChatColor.RED + "Kit not found."); return true; }
        Inventory inv = Bukkit.createInventory(p, 45, ChatColor.DARK_GREEN + "Edit Kit: " + name);
        for (int i = 0; i < 36; i++) {
            if (k.contents[i] != null) inv.setItem(i, k.contents[i].clone());
        }
        if (k.armor != null) {
            for (int i = 0; i < 4; i++) {
                if (k.armor[i] != null) inv.setItem(36 + i, k.armor[i].clone());
            }
        }
        if (k.offhand != null) inv.setItem(40, k.offhand.clone());
        editing.put(p.getUniqueId(), name);
        editors.put(p.getUniqueId(), inv);
        p.openInventory(inv);
        p.sendMessage(ChatColor.GREEN + "Edit the kit, then close the inventory to save.");
        return true;
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        String name = editing.get(p.getUniqueId());
        if (name == null) return;
        Inventory inv = editors.get(p.getUniqueId());
        if (inv == null || e.getInventory() != inv) return;
        KitManager.Kit k = kits.get(name);
        if (k == null) { editing.remove(p.getUniqueId()); editors.remove(p.getUniqueId()); return; }
        for (int i = 0; i < 36; i++) k.contents[i] = inv.getItem(i);
        for (int i = 0; i < 4; i++) k.armor[i] = inv.getItem(36 + i);
        k.offhand = inv.getItem(40);
        kits.put(k);
        p.sendMessage(ChatColor.GREEN + "Kit saved: " + name);
        editing.remove(p.getUniqueId());
        editors.remove(p.getUniqueId());
    }
}