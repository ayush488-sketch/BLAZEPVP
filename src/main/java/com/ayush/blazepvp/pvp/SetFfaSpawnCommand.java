package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.ChatColor;
import org.bukkit.Location;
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
        if (!p.isOp() && !p.hasPermission("blazepvp.admin")) {
            p.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        if (p.getWorld() == null) {
            p.sendMessage(ChatColor.RED + "Cannot read your world.");
            return true;
        }
        // Use the centre of the block under the player, so the point is exact.
        Location loc = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
        loc.setYaw(p.getLocation().getYaw());
        loc.setPitch(p.getLocation().getPitch());
        arenas.setFfaSpawn(loc);
        p.sendMessage(ChatColor.GREEN + "FFA spawn set to "
                + loc.getWorld().getName()
                + " " + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ() + ".");
        return true;
    }
}
