package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Material;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PartyManager implements CommandExecutor {
    private final BlazePvpPlugin plugin;
    public static class Party {
        public UUID owner; public Set<UUID> members = new HashSet<>(); public boolean publicParty = false;
    }
    private final Map<UUID, Party> parties = new ConcurrentHashMap<>(); // owner -> party
    private final Map<UUID, UUID> memberOf = new ConcurrentHashMap<>(); // member -> owner

    public PartyManager(BlazePvpPlugin plugin) { this.plugin = plugin; }

    private Party getParty(Player p) {
        UUID owner = memberOf.getOrDefault(p.getUniqueId(), p.getUniqueId());
        return parties.get(owner);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (args.length == 0) { p.sendMessage(ChatColor.YELLOW + "Usage: /party <create|invite|kick|leave|disband|info|accept>"); return true; }
        String sub = args[0].toLowerCase();
        switch (sub) {
            case "create" -> {
                if (memberOf.containsKey(p.getUniqueId())) { p.sendMessage(ChatColor.RED + "Already in a party."); return true; }
                Party party = new Party(); party.owner = p.getUniqueId(); party.members.add(p.getUniqueId());
                parties.put(p.getUniqueId(), party); memberOf.put(p.getUniqueId(), p.getUniqueId());
                // give hotbar items
                p.getInventory().setItem(0, new ItemStack(Material.DIAMOND_SWORD)); // party fight
                p.getInventory().setItem(2, new ItemStack(Material.TOTEM_OF_UNDYING)); // party ffa
                p.getInventory().setItem(4, new ItemStack(Material.BELL)); // info
                p.getInventory().setItem(6, new ItemStack(Material.NETHERITE_SWORD)); // party vs party
                p.getInventory().setItem(8, new ItemStack(Material.BARRIER)); // delete/leave
                p.sendMessage(ChatColor.GREEN + "Party created.");
            }
            case "invite" -> {
                if (args.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: /party invite <player>"); return true; }
                Party party = getParty(p);
                if (party == null || !party.owner.equals(p.getUniqueId())) { p.sendMessage(ChatColor.RED + "Not party owner."); return true; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { p.sendMessage(ChatColor.RED + "Player not found."); return true; }
                target.sendMessage(ChatColor.YELLOW + p.getName() + " has invited you to their party.");
                Component c = Component.text("Accept", NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/party accept " + p.getName()));
                target.sendMessage(c);
                p.sendMessage(ChatColor.GREEN + "You have successfully invited " + target.getName() + " to the party.");
            }
            case "accept" -> {
                if (args.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: /party accept <player>"); return true; }
                Player owner = Bukkit.getPlayerExact(args[1]);
                if (owner == null) { p.sendMessage(ChatColor.RED + "Player not found."); return true; }
                Party party = parties.get(owner.getUniqueId());
                if (party == null) { p.sendMessage(ChatColor.RED + "No party."); return true; }
                party.members.add(p.getUniqueId()); memberOf.put(p.getUniqueId(), owner.getUniqueId());
                p.sendMessage(ChatColor.GREEN + "Joined party.");
                owner.sendMessage(ChatColor.GREEN + p.getName() + " joined your party.");
            }
            case "kick" -> {
                if (args.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: /party kick <player>"); return true; }
                Party party = getParty(p);
                if (party == null || !party.owner.equals(p.getUniqueId())) { p.sendMessage(ChatColor.RED + "Not party owner."); return true; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target != null) { party.members.remove(target.getUniqueId()); memberOf.remove(target.getUniqueId()); target.sendMessage(ChatColor.RED + "You were kicked from the party."); }
                p.sendMessage(ChatColor.GREEN + "Kicked " + args[1] + ".");
            }
            case "leave" -> {
                Party party = getParty(p);
                if (party == null) { p.sendMessage(ChatColor.RED + "Not in a party."); return true; }
                if (party.owner.equals(p.getUniqueId())) { p.sendMessage(ChatColor.YELLOW + "Use /party disband."); return true; }
                party.members.remove(p.getUniqueId()); memberOf.remove(p.getUniqueId());
                p.sendMessage(ChatColor.GREEN + "You have successfully left the party.");
            }
            case "disband" -> {
                Party party = getParty(p);
                if (party == null || !party.owner.equals(p.getUniqueId())) { p.sendMessage(ChatColor.RED + "Not party owner."); return true; }
                for (UUID u : party.members) {
                    if (!u.equals(p.getUniqueId())) {
                        Player pl = Bukkit.getPlayer(u);
                        if (pl != null) pl.sendMessage(ChatColor.RED + "The party was disbanded by " + p.getName() + ".");
                        memberOf.remove(u);
                    }
                }
                parties.remove(p.getUniqueId());
                p.sendMessage(ChatColor.GREEN + "You have successfully disbanded this party!");
            }
            case "chat" -> {
                if (args.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: /party chat <message>"); return true; }
                Party party = getParty(p);
                if (party == null) { p.sendMessage(ChatColor.RED + "Not in a party."); return true; }
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i < args.length; i++) { if (i > 1) sb.append(' '); sb.append(args[i]); }
                String msg = sb.toString();
                for (UUID u : party.members) {
                    Player pl = Bukkit.getPlayer(u);
                    if (pl != null) pl.sendMessage(ChatColor.AQUA + "[Party] " + p.getName() + ": " + ChatColor.WHITE + msg);
                }
                return true;
            }
            case "info" -> {
                Party party = getParty(p);
                if (party == null) { p.sendMessage(ChatColor.RED + "Not in a party."); return true; }
                p.sendMessage(ChatColor.GOLD + "Party owner: " + Bukkit.getOfflinePlayer(party.owner).getName());
                p.sendMessage(ChatColor.YELLOW + "Members: " + party.members.size());
                for (UUID u : party.members) p.sendMessage(" - " + Bukkit.getOfflinePlayer(u).getName());
            }
            case "hostpublicparty" -> {
                Party party = getParty(p);
                if (party == null || !party.owner.equals(p.getUniqueId())) { p.sendMessage(ChatColor.RED + "Not party owner."); return true; }
                party.publicParty = true;
                for (Player pl : Bukkit.getOnlinePlayers()) {
                    if (!pl.equals(p)) pl.sendMessage(ChatColor.AQUA + p.getName() + " is hosting a public party. Click to join.");
                }
                p.sendMessage(ChatColor.GREEN + "Public party hosted.");
            }
            default -> p.sendMessage(ChatColor.YELLOW + "Unknown subcommand.");
        }
        return true;
    }
}