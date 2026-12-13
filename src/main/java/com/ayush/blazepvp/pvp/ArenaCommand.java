package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class ArenaCommand implements CommandExecutor {
    private final BlazePvpPlugin plugin;
    private final ArenaManager arenas;
    private final String category; // duel/ffa/party

    public ArenaCommand(BlazePvpPlugin plugin, ArenaManager arenas, String category) {
        this.plugin = plugin; this.arenas = arenas; this.category = category;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        String sub = args.length > 0 ? args[0].toLowerCase() : "";
        if (sub.equals("wand")) {
            p.getInventory().addItem(new ItemStack(Material.GOLDEN_AXE));
            p.sendMessage(ChatColor.GREEN + "Arena wand given. Left click pos1, right click pos2.");
            return true;
        }
        if (sub.equals("create")) {
            if (args.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: /" + label + " create <name>"); return true; }
            Arena a = arenas.create(args[1], category, p);
            if (a == null) { p.sendMessage(ChatColor.RED + "Set both positions first."); return true; }
            p.sendMessage(ChatColor.GREEN + "Arena created: " + args[1]);
            return true;
        }
        if (sub.equals("setplayer1") || sub.equals("setopponent1")) {
            Arena a = findArena(p); if (a == null) { p.sendMessage(ChatColor.RED + "Not in an arena."); return true; }
            arenas.setSpawn(a, 1, p.getLocation()); p.sendMessage(ChatColor.GREEN + "Spawn 1 set.");
            return true;
        }
        if (sub.equals("setplayer2") || sub.equals("setopponent2")) {
            Arena a = findArena(p); if (a == null) { p.sendMessage(ChatColor.RED + "Not in an arena."); return true; }
            arenas.setSpawn(a, 2, p.getLocation()); p.sendMessage(ChatColor.GREEN + "Spawn 2 set.");
            return true;
        }
        if (sub.equals("link") || sub.equals("arenalink") || sub.equals("partyarenalink")) {
            if (args.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: ... link <kit>"); return true; }
            Arena a = findArena(p); if (a == null) { p.sendMessage(ChatColor.RED + "Not in an arena."); return true; }
            arenas.link(a, args[1]); p.sendMessage(ChatColor.GREEN + "Arena linked to " + args[1]);
            return true;
        }
        if (sub.equals("delete") || sub.equals("arenadelete") || sub.equals("ffaarenadelete") || sub.equals("duelarenadelete") || sub.equals("partyarenadelete")) {
            if (args.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: ... delete <name>"); return true; }
            arenas.delete(args[1]); p.sendMessage(ChatColor.GREEN + "Arena deleted.");
            return true;
        }
        if (sub.equals("add")) {
            // /partyarenaadd multiple number -> handled by create again; just ack
            p.sendMessage(ChatColor.GREEN + "Use /" + label + " create <name> for additional arenas.");
            return true;
        }
        p.sendMessage(ChatColor.YELLOW + "Usage: /" + label + " <wand|create|setplayer1 spawn|setplayer2 spawn|link kit|delete kit>");
        return true;
    }

    private Arena findArena(Player p) {
        for (Arena a : arenas.all()) {
            if (a.contains(p.getLocation())) return a;
        }
        return null;
    }
}