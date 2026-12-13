package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class KitsGuiManager implements Listener, CommandExecutor {
    private final BlazePvpPlugin plugin;
    private final KitManager kits;
    private final Map<UUID, Inventory> open = new HashMap<>();

    public KitsGuiManager(BlazePvpPlugin plugin, KitManager kits) { this.plugin = plugin; this.kits = kits; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        Inventory inv = Bukkit.createInventory(p, 27, ChatColor.DARK_AQUA + "Kits");
        int slot = 0;
        for (KitManager.Kit k : kits.all()) {
            if (slot >= 27) break;
            ItemStack it = new ItemStack(Material.IRON_SWORD);
            ItemMeta m = it.getItemMeta();
            if (m != null) { m.setDisplayName(ChatColor.GREEN + k.name); List<String> lore = new ArrayList<>(); lore.add(ChatColor.GRAY + "Category: " + k.category); lore.add(ChatColor.YELLOW + "Click to equip"); m.setLore(lore); it.setItemMeta(m); }
            inv.setItem(slot++, it);
        }
        open.put(p.getUniqueId(), inv);
        p.openInventory(inv);
        return true;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory inv = open.get(p.getUniqueId());
        if (inv == null || e.getInventory() != inv) return;
        e.setCancelled(true);
        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        String name = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());
        KitManager.Kit k = kits.get(name);
        if (k == null) return;
        kits.apply(k, p);
        p.sendMessage(ChatColor.GREEN + "Equipped kit: " + name);
        p.closeInventory();
        open.remove(p.getUniqueId());
    }
}