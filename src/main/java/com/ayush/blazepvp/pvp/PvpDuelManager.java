package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PvpDuelManager implements CommandExecutor, Listener {
    private final BlazePvpPlugin plugin;
    private final ArenaManager arenas;
    private final KitManager kits;

    private static class Invite {
        UUID challenger, target; String gamemode; int rounds; long expires;
    }
    private final Map<UUID, Invite> pending = new ConcurrentHashMap<>();
    private static class Match {
        UUID p1, p2; String gamemode; int rounds; int wins1, wins2; int currentRound = 1;
        Arena arena; KitManager.Kit kit;
        boolean active = true;
        String teamName;
    }
    private final Map<UUID, Match> matches = new ConcurrentHashMap<>();

    public PvpDuelManager(BlazePvpPlugin plugin, ArenaManager arenas, KitManager kits) {
        this.plugin = plugin; this.arenas = arenas; this.kits = kits;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        String cmd = command.getName().toLowerCase();
        if (cmd.equals("1v1")) cmd = "duel";
        if (args.length == 0) { p.sendMessage(ChatColor.YELLOW + "Usage: /duel <player> <gamemode> <rounds>"); return true; }
        if (args[0].equalsIgnoreCase("accept")) { accept(p); return true; }
        if (args[0].equalsIgnoreCase("decline") || args[0].equalsIgnoreCase("deny")) { decline(p); return true; }

        if (args.length < 3) { p.sendMessage(ChatColor.YELLOW + "Usage: /duel <player> <gamemode> <rounds>"); return true; }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null || target.equals(p)) { p.sendMessage(ChatColor.RED + "Player not found."); return true; }
        String gm = args[1];
        int rounds;
        try { rounds = Integer.parseInt(args[2]); } catch (NumberFormatException e) { p.sendMessage(ChatColor.RED + "Invalid rounds."); return true; }
        if (rounds < 1 || rounds > 20) { p.sendMessage(ChatColor.RED + "Rounds must be 1-20."); return true; }

        Invite inv = new Invite();
        inv.challenger = p.getUniqueId(); inv.target = target.getUniqueId();
        inv.gamemode = gm; inv.rounds = rounds; inv.expires = System.currentTimeMillis() + 60000;
        pending.put(target.getUniqueId(), inv);

        p.sendMessage(ChatColor.GREEN + "Duel request sent to " + target.getName() + " (" + gm + ", " + rounds + " rounds).");
        // clickable accept/decline
        Component msg = Component.text(p.getName() + " wants to duel you in " + gm + " (" + rounds + " rounds). ", NamedTextColor.YELLOW)
                .append(Component.text("[Accept]", NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/duel accept")))
                .append(Component.text(" ", NamedTextColor.WHITE))
                .append(Component.text("[Decline]", NamedTextColor.RED).clickEvent(ClickEvent.runCommand("/duel decline")));
        target.sendMessage(msg);
        return true;
    }

    private void accept(Player target) {
        Invite inv = pending.remove(target.getUniqueId());
        if (inv == null || System.currentTimeMillis() > inv.expires) { target.sendMessage(ChatColor.RED + "No valid invite."); return; }
        Player challenger = Bukkit.getPlayer(inv.challenger);
        if (challenger == null) { target.sendMessage(ChatColor.RED + "Challenger offline."); return; }

        // find kit
        KitManager.Kit kit = kits.get(inv.gamemode);
        if (kit == null) kit = kits.get("default");

        // pop animation for both (editable per kit in kits.yml)
        kits.playPopAnimation(challenger, kit);
        kits.playPopAnimation(target, kit);

        challenger.sendMessage(ChatColor.GREEN + target.getName() + " has accepted your duel request.");
        target.sendMessage(ChatColor.GREEN + "You have accepted the duel request from " + challenger.getName() + ".");
        Arena arena = arenas.getFreeArena(inv.gamemode);
        if (arena == null) arena = arenas.getArena("defaultarena");
        if (arena == null) { challenger.sendMessage(ChatColor.RED + "All arenas are currently full please wait!"); target.sendMessage(ChatColor.RED + "All arenas are currently full please wait!"); return; }

        Match m = new Match();
        m.p1 = challenger.getUniqueId(); m.p2 = target.getUniqueId();
        m.gamemode = inv.gamemode; m.rounds = inv.rounds; m.arena = arena; m.kit = kit;
        matches.put(challenger.getUniqueId(), m);
        matches.put(target.getUniqueId(), m);
        // create scoreboard team for collision isolation
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        String tname = "duel_" + m.p1.toString().substring(0, 8);
        Team team = sb.getTeam(tname);
        if (team == null) team = sb.registerNewTeam(tname);
        team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        team.addEntry(challenger.getName());
        team.addEntry(target.getName());
        m.teamName = tname;
        isolateMatches();

        // countdown 3s then teleport
        final Player c = challenger, t = target;
        new BukkitRunnable() {
            int i = 3;
            public void run() {
                if (i > 0) {
                    c.sendTitle(ChatColor.YELLOW + "" + i, "", 0, 20, 0);
                    t.sendTitle(ChatColor.YELLOW + "" + i, "", 0, 20, 0);
                    i--;
                } else {
                    cancel();
                    teleportMatch(m);
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void teleportMatch(Match m) {
        Player p1 = Bukkit.getPlayer(m.p1), p2 = Bukkit.getPlayer(m.p2);
        if (p1 != null && m.arena.spawn1 != null) { p1.setGameMode(GameMode.SURVIVAL); p1.teleport(m.arena.spawn1); kits.apply(m.kit, p1); p1.setHealth(p1.getMaxHealth()); p1.setFoodLevel(20); }
        if (p2 != null && m.arena.spawn2 != null) { p2.setGameMode(GameMode.SURVIVAL); p2.teleport(m.arena.spawn2); kits.apply(m.kit, p2); p2.setHealth(p2.getMaxHealth()); p2.setFoodLevel(20); }
    }

    private void decline(Player target) {
        Invite inv = pending.remove(target.getUniqueId());
        if (inv != null) {
            Player c = Bukkit.getPlayer(inv.challenger);
            if (c != null) c.sendMessage(ChatColor.RED + target.getName() + " declined your duel request.");
            target.sendMessage(ChatColor.YELLOW + "Duel request declined.");
        } else {
            target.sendMessage(ChatColor.RED + "No pending invite.");
        }
    }


    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player loser = e.getEntity();
        Match m = matches.get(loser.getUniqueId());
        if (m == null || !m.active) return;
        Player winner = Bukkit.getPlayer(m.p1.equals(loser.getUniqueId()) ? m.p2 : m.p1);
        if (m.p1.equals(loser.getUniqueId())) m.wins2++; else m.wins1++;
        int needed = (m.rounds / 2) + 1;
        if (m.wins1 >= needed || m.wins2 >= needed || m.currentRound >= m.rounds) {
            // match end
            m.active = false;
            matches.remove(m.p1); matches.remove(m.p2);
            if (m.teamName != null) {
                Team t = Bukkit.getScoreboardManager().getMainScoreboard().getTeam(m.teamName);
                if (t != null) t.unregister();
            }
            for (Player pl : Bukkit.getOnlinePlayers()) for (Player other : Bukkit.getOnlinePlayers()) pl.showPlayer(plugin, other);
            String wName = (m.wins1 > m.wins2) ? Bukkit.getOfflinePlayer(m.p1).getName() : Bukkit.getOfflinePlayer(m.p2).getName();
            if (m.wins1 == m.wins2) {
                // draw
                if (winner != null) winner.sendTitle(ChatColor.AQUA + "DRAW", "", 10, 40, 10);
                loser.sendTitle(ChatColor.AQUA + "DRAW", "", 10, 40, 10);
            } else {
                Player winP = Bukkit.getPlayer(m.wins1 > m.wins2 ? m.p1 : m.p2);
                Player loseP = Bukkit.getPlayer(m.wins1 > m.wins2 ? m.p2 : m.p1);
                if (winP != null) winP.sendTitle(ChatColor.GREEN + "VICTORY", "", 10, 40, 10);
                if (loseP != null) loseP.sendTitle(ChatColor.RED + "DEFEAT", "", 10, 40, 10);
            }
            // spectator for loser
            if (loser != null) {
                loser.setGameMode(GameMode.SPECTATOR);
                // give barrier leave item
                loser.getInventory().setItem(8, new ItemStack(Material.BARRIER));
            }
            // summary
            Bukkit.broadcastMessage(ChatColor.GOLD + "Duel ended: " + (m.wins1 > m.wins2 ? Bukkit.getOfflinePlayer(m.p1).getName() : Bukkit.getOfflinePlayer(m.p2).getName()) + " won (" + m.wins1 + "-" + m.wins2 + ").");
        } else {
            m.currentRound++;
            // respawn loser at spawn after 3s
            new BukkitRunnable() {
                public void run() {
                    if (loser.isOnline()) {
                        Location sp = m.p1.equals(loser.getUniqueId()) ? m.arena.spawn1 : m.arena.spawn2;
                        if (sp != null) loser.teleport(sp);
                        kits.apply(m.kit, loser);
                        loser.setHealth(loser.getMaxHealth());
                        loser.setGameMode(GameMode.SURVIVAL);
                    }
                }
            }.runTaskLater(plugin, 60L);
        }
    }

    public void isolateMatches() {
        Set<UUID> allMatch = new HashSet<>();
        for (Match m : new HashSet<>(matches.values())) { allMatch.add(m.p1); allMatch.add(m.p2); }
        Set<Match> unique = new HashSet<>(matches.values());
        for (Match m : unique) {
            Set<UUID> thisMatch = new HashSet<>(); thisMatch.add(m.p1); thisMatch.add(m.p2);
            for (UUID u1 : thisMatch) {
                Player p1 = Bukkit.getPlayer(u1);
                if (p1 == null) continue;
                for (UUID u2 : allMatch) {
                    if (thisMatch.contains(u2)) continue;
                    Player p2 = Bukkit.getPlayer(u2);
                    if (p2 != null) p1.hidePlayer(plugin, p2);
                }
            }
        }
    }

    public Match getMatch(UUID u) { return matches.get(u); }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player a) || !(e.getEntity() instanceof Player b)) return;
        Match ma = matches.get(a.getUniqueId());
        Match mb = matches.get(b.getUniqueId());
        if (ma == null || mb == null) return;
        if (ma != mb) e.setCancelled(true);
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Player a = e.getPlayer();
        if (!(e.getRightClicked() instanceof Player b)) return;
        Match ma = matches.get(a.getUniqueId());
        Match mb = matches.get(b.getUniqueId());
        if (ma == null || mb == null) return;
        if (ma != mb) e.setCancelled(true);
    }
}