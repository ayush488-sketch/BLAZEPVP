package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.pvp.ArenaManager;
import com.ayush.blazepvp.pvp.Arena;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PartyManager implements CommandExecutor, Listener {
    private final BlazePvpPlugin plugin;
    private final ArenaManager arenas;
    private final Map<UUID, UUID> pendingChallenge = new ConcurrentHashMap<>(); // challenger owner -> target owner
    public static class PartyMatch {
        public Arena arena; public UUID party1; public UUID party2; public Set<UUID> alive1; public Set<UUID> alive2;
    }
    private final List<PartyMatch> matches = new ArrayList<>();
    public static class Party {
        public UUID owner; public Set<UUID> members = new HashSet<>(); public boolean publicParty = false;
    }
    private final Map<UUID, Party> parties = new ConcurrentHashMap<>(); // owner -> party
    private final Map<UUID, UUID> memberOf = new ConcurrentHashMap<>(); // member -> owner

    public PartyManager(BlazePvpPlugin plugin, ArenaManager arenas) { this.plugin = plugin; this.arenas = arenas; }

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
            case "challenge" -> {
                if (args.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: /party challenge <player>"); return true; }
                Party party = getParty(p);
                if (party == null || !party.owner.equals(p.getUniqueId())) { p.sendMessage(ChatColor.RED + "Not party owner."); return true; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { p.sendMessage(ChatColor.RED + "Player not found."); return true; }
                Party tp = getParty(target);
                if (tp == null || !tp.owner.equals(target.getUniqueId())) { p.sendMessage(ChatColor.RED + "Target is not a party owner."); return true; }
                if (target.equals(p)) { p.sendMessage(ChatColor.RED + "Cannot challenge yourself."); return true; }
                pendingChallenge.put(p.getUniqueId(), target.getUniqueId());
                target.sendMessage(ChatColor.YELLOW + p.getName() + " challenges your party to party vs party! /party acceptchallenge " + p.getName());
                p.sendMessage(ChatColor.GREEN + "Challenge sent to " + target.getName() + ".");
            }
            case "acceptchallenge" -> {
                if (args.length < 2) { p.sendMessage(ChatColor.YELLOW + "Usage: /party acceptchallenge <player>"); return true; }
                Player challenger = Bukkit.getPlayerExact(args[1]);
                if (challenger == null) { p.sendMessage(ChatColor.RED + "Player not found."); return true; }
                UUID targetOwner = pendingChallenge.get(challenger.getUniqueId());
                if (targetOwner == null || !targetOwner.equals(p.getUniqueId())) { p.sendMessage(ChatColor.RED + "No pending challenge."); return true; }
                Party p1 = parties.get(challenger.getUniqueId());
                Party p2 = getParty(p);
                if (p1 == null || p2 == null) { p.sendMessage(ChatColor.RED + "Party missing."); return true; }
                Arena arena = arenas.getFreeArena("default");
                // find party category arena
                Arena partyArena = null;
                for (Arena a : arenas.all()) { if ("party".equals(a.category) && !a.inUse) { partyArena = a; break; } }
                if (partyArena == null) { p.sendMessage(ChatColor.RED + "No free party arena."); return true; }
                partyArena.inUse = true;
                // teleport
                for (UUID u : p1.members) { Player pl = Bukkit.getPlayer(u); if (pl != null) { pl.setGameMode(GameMode.SURVIVAL); pl.teleport(partyArena.spawn1); pl.setHealth(pl.getMaxHealth()); pl.setFoodLevel(20); } }
                for (UUID u : p2.members) { Player pl = Bukkit.getPlayer(u); if (pl != null) { pl.setGameMode(GameMode.SURVIVAL); pl.teleport(partyArena.spawn2); pl.setHealth(pl.getMaxHealth()); pl.setFoodLevel(20); } }
                PartyMatch m = new PartyMatch();
                m.arena = partyArena; m.party1 = challenger.getUniqueId(); m.party2 = p.getUniqueId();
                m.alive1 = new HashSet<>(p1.members); m.alive2 = new HashSet<>(p2.members);
                matches.add(m);
                pendingChallenge.remove(challenger.getUniqueId());
                for (UUID u : p1.members) { Player pl = Bukkit.getPlayer(u); if (pl != null) pl.sendMessage(ChatColor.GOLD + "Party vs Party started!"); }
                for (UUID u : p2.members) { Player pl = Bukkit.getPlayer(u); if (pl != null) pl.sendMessage(ChatColor.GOLD + "Party vs Party started!"); }
                isolateMatches();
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

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        PartyMatch target = null;
        for (PartyMatch m : matches) {
            if (m.alive1.contains(p.getUniqueId()) || m.alive2.contains(p.getUniqueId())) { target = m; break; }
        }
        if (target == null) return;
        target.alive1.remove(p.getUniqueId());
        target.alive2.remove(p.getUniqueId());
        // set spectator + barrier
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            p.setGameMode(GameMode.SPECTATOR);
            p.getInventory().setItem(8, new ItemStack(Material.BARRIER));
        }, 1L);
        // check win
        if (target.alive1.isEmpty() || target.alive2.isEmpty()) {
            finishMatch(target, target.alive1.isEmpty() ? target.party2 : target.party1);
        }
    }

    /** A player who leaves a party match loses it for their party. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        PartyMatch target = null;
        for (PartyMatch m : matches) {
            if (m.alive1.contains(p.getUniqueId()) || m.alive2.contains(p.getUniqueId())) {
                target = m;
                break;
            }
        }
        if (target == null) return;
        target.alive1.remove(p.getUniqueId());
        target.alive2.remove(p.getUniqueId());
        if (target.alive1.isEmpty() || target.alive2.isEmpty()) {
            finishMatch(target, target.alive1.isEmpty() ? target.party2 : target.party1);
        }
    }

    private void finishMatch(PartyMatch target, UUID winner) {
        Player w = Bukkit.getPlayer(winner);
        String wname = (w != null) ? w.getName() : "Party";
        Party pp1 = parties.get(target.party1);
        Party pp2 = parties.get(target.party2);
        if (pp1 != null) for (UUID u : pp1.members) { Player pl = Bukkit.getPlayer(u); if (pl != null) pl.sendMessage(ChatColor.GOLD + wname + " party won the match!"); }
        if (pp2 != null) for (UUID u : pp2.members) { Player pl = Bukkit.getPlayer(u); if (pl != null) pl.sendMessage(ChatColor.GOLD + wname + " party won the match!"); }
        target.arena.inUse = false;
        matches.remove(target);
        // restore visibility
        for (Player pl : Bukkit.getOnlinePlayers()) for (Player other : Bukkit.getOnlinePlayers()) pl.showPlayer(plugin, other);
    }

    /** True while this player is in a party vs party match. */
    public boolean inMatch(UUID uuid) {
        if (uuid == null) return false;
        for (PartyMatch m : matches) {
            if (m.alive1.contains(uuid) || m.alive2.contains(uuid)) return true;
        }
        return false;
    }

    /** Every player of the party match this player is in, or just the player. */
    public Set<UUID> matchPlayers(UUID uuid) {
        Set<UUID> set = new HashSet<>();
        if (uuid == null) return set;
        set.add(uuid);
        for (PartyMatch m : matches) {
            if (m.alive1.contains(uuid) || m.alive2.contains(uuid)) {
                set.addAll(m.alive1);
                set.addAll(m.alive2);
                break;
            }
        }
        return set;
    }

    public void isolateMatches() {
        // hide players in different matches from each other
        Set<UUID> allMatchPlayers = new HashSet<>();
        for (PartyMatch m : matches) { allMatchPlayers.addAll(m.alive1); allMatchPlayers.addAll(m.alive2); }
        for (PartyMatch m : matches) {
            Set<UUID> thisMatch = new HashSet<>(m.alive1); thisMatch.addAll(m.alive2);
            for (UUID u1 : thisMatch) {
                Player p1 = Bukkit.getPlayer(u1);
                if (p1 == null) continue;
                for (UUID u2 : allMatchPlayers) {
                    if (thisMatch.contains(u2)) continue;
                    Player p2 = Bukkit.getPlayer(u2);
                    if (p2 != null) p1.hidePlayer(plugin, p2);
                }
            }
        }
    }
}