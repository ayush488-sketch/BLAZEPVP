package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class SetFfaSpawnCommand implements CommandExecutor {
    private final BlazePvpPlugin plugin;
    private final ArenaManager arenas;
    public SetFfaSpawnCommand(BlazePvpPlugin plugin, ArenaManager arenas) { this.plugin = plugin; this.arenas = arenas; }
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (!p.isOp()) { p.sendMessage(ChatColor.RED + "No permission."); return true; }
        arenas.setFfaSpawn(p.getLocation());
        p.sendMessage(ChatColor.GREEN + "FFA spawn set to your location.");
        return true;
    }
}