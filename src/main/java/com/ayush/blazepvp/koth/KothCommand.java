package com.ayush.blazepvp.koth;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class KothCommand implements CommandExecutor, TabCompleter {
    private final BlazePvpPlugin plugin;
    private final ConfigManager configManager;
    private final KothManager manager;

    public KothCommand(BlazePvpPlugin plugin, ConfigManager configManager, KothManager manager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.manager = manager;
    }

    private boolean isAdmin(CommandSender s) { return s.isOp() || s.hasPermission("blazepvp.koth.admin"); }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!manager.isEnabled()) { sender.sendMessage(org.bukkit.ChatColor.RED + "KOTH disabled."); return true; }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage(org.bukkit.ChatColor.GOLD + "=== KOTH Help ===");
            sender.sendMessage(org.bukkit.ChatColor.YELLOW + "/koth start [name] " + org.bukkit.ChatColor.GRAY + "- start KOTH (admin)");
            sender.sendMessage(org.bukkit.ChatColor.YELLOW + "/koth stop " + org.bukkit.ChatColor.GRAY + "- stop KOTH (admin)");
            sender.sendMessage(org.bukkit.ChatColor.YELLOW + "/koth setpos1 / setpos2 " + org.bukkit.ChatColor.GRAY + "- set region corners (admin)");
            sender.sendMessage(org.bukkit.ChatColor.YELLOW + "/koth settime <seconds> " + org.bukkit.ChatColor.GRAY + "- set capture time (admin)");
            sender.sendMessage(org.bukkit.ChatColor.YELLOW + "/koth status " + org.bukkit.ChatColor.GRAY + "- show status");
            sender.sendMessage(org.bukkit.ChatColor.YELLOW + "/koth top " + org.bukkit.ChatColor.GRAY + "- leaderboard");
            sender.sendMessage(org.bukkit.ChatColor.YELLOW + "/koth reload " + org.bukkit.ChatColor.GRAY + "- reload (admin)");
            return true;
        }
        String sub = args[0].toLowerCase();
        switch (sub) {
            case "start" -> {
                if (!isAdmin(sender)) { sender.sendMessage(org.bukkit.ChatColor.RED + "No permission."); return true; }
                String name = args.length >= 2 ? args[1] : "KOTH";
                manager.start(name);
                sender.sendMessage(org.bukkit.ChatColor.GREEN + "Started KOTH: " + name);
            }
            case "stop" -> {
                if (!isAdmin(sender)) { sender.sendMessage(org.bukkit.ChatColor.RED + "No permission."); return true; }
                manager.stop(true);
                sender.sendMessage(org.bukkit.ChatColor.GREEN + "Stopped KOTH.");
            }
            case "setpos1" -> {
                if (!isAdmin(sender) || !(sender instanceof Player p)) { sender.sendMessage(org.bukkit.ChatColor.RED + "Players/admins only."); return true; }
                manager.setPos1(p.getLocation());
                manager.saveRegion();
                sender.sendMessage(org.bukkit.ChatColor.GREEN + "Pos1 set.");
            }
            case "setpos2" -> {
                if (!isAdmin(sender) || !(sender instanceof Player p)) { sender.sendMessage(org.bukkit.ChatColor.RED + "Players/admins only."); return true; }
                manager.setPos2(p.getLocation());
                manager.saveRegion();
                sender.sendMessage(org.bukkit.ChatColor.GREEN + "Pos2 set.");
            }
            case "settime" -> {
                if (!isAdmin(sender)) { sender.sendMessage(org.bukkit.ChatColor.RED + "No permission."); return true; }
                if (args.length < 2) { sender.sendMessage(org.bukkit.ChatColor.RED + "Usage: /koth settime <seconds>"); return true; }
                try {
                    int t = Integer.parseInt(args[1]);
                    configManager.getConfig("koth.yml").set("default-capture-time-seconds", t);
                    configManager.saveConfig("koth.yml");
                    sender.sendMessage(org.bukkit.ChatColor.GREEN + "Capture time set to " + t + "s.");
                } catch (NumberFormatException e) { sender.sendMessage(org.bukkit.ChatColor.RED + "Invalid number."); }
            }
            case "status" -> {
                sender.sendMessage(org.bukkit.ChatColor.GOLD + "Active: " + manager.isActive());
                sender.sendMessage(org.bukkit.ChatColor.GOLD + "KOTH: " + manager.getCurrentKothName());
                sender.sendMessage(org.bukkit.ChatColor.GOLD + "Progress: " + (int)(manager.getProgress()*100) + "%");
            }
            case "top", "leaderboard" -> {
                sender.sendMessage(org.bukkit.ChatColor.GOLD + "=== KOTH Top ===");
                for (var e : manager.leaderboard()) {
                    org.bukkit.OfflinePlayer op = Bukkit.getOfflinePlayer(e.getKey());
                    sender.sendMessage(org.bukkit.ChatColor.YELLOW + (op.getName() != null ? op.getName() : e.getKey().toString()) + ": " + org.bukkit.ChatColor.RED + e.getValue());
                }
            }
            case "reload" -> {
                if (!isAdmin(sender)) { sender.sendMessage(org.bukkit.ChatColor.RED + "No permission."); return true; }
                configManager.loadAll();
                sender.sendMessage(org.bukkit.ChatColor.GREEN + "KOTH reloaded.");
            }
            default -> sender.sendMessage(org.bukkit.ChatColor.RED + "Unknown. Use /koth help.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("help","start","stop","setpos1","setpos2","settime","status","top","reload")) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        }
        return out;
    }
}