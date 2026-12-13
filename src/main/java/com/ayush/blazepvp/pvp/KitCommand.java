package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class KitCommand implements CommandExecutor {
    private final BlazePvpPlugin plugin;
    private final KitManager kits;
    private final String category;

    public KitCommand(BlazePvpPlugin plugin, KitManager kits, String category) {
        this.plugin = plugin; this.kits = kits; this.category = category;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (args.length == 0) { p.sendMessage(ChatColor.YELLOW + "Usage: /" + label + " <kitname>"); return true; }
        String sub = args[0].toLowerCase();
        if (sub.equals("edit") || sub.equals("kiteditparty") || sub.equals("editduelkit") || sub.equals("ffakit")) {
            // shift
        }
        // /createkit kitname, /deletekit kitname, /editduelkit kitname, /createffa kit kitname
        String name = args.length > 1 ? args[1] : args[0];
        if (label.toLowerCase().contains("create") || sub.equals("create") || sub.equals("kit")) {
            // create
            if (sub.equals("create") && args.length >= 2) name = args.length >= 3 ? args[2] : args[1];
            KitManager.Kit k = new KitManager.Kit();
            k.name = name; k.category = category;
            // capture current inventory
            for (int i = 0; i < 36; i++) k.contents[i] = p.getInventory().getItem(i);
            k.armor = p.getInventory().getArmorContents().clone();
            k.offhand = p.getInventory().getItemInOffHand();
            kits.put(k);
            p.sendMessage(ChatColor.GREEN + "Kit created: " + name);
            return true;
        }
        if (sub.equals("delete") || label.toLowerCase().contains("delete")) {
            kits.delete(name);
            p.sendMessage(ChatColor.GREEN + "Kit deleted: " + name);
            return true;
        }
        // edit
        KitManager.Kit k = kits.get(name);
        if (k == null) { p.sendMessage(ChatColor.RED + "Kit not found."); return true; }
        // simple: capture current inventory into kit
        for (int i = 0; i < 36; i++) k.contents[i] = p.getInventory().getItem(i);
        k.armor = p.getInventory().getArmorContents().clone();
        k.offhand = p.getInventory().getItemInOffHand();
        kits.put(k);
        p.sendMessage(ChatColor.GREEN + "Kit edited: " + name);
        return true;
    }
}
