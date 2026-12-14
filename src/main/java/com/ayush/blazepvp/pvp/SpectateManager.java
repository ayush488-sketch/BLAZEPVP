package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * /spectate &lt;player&gt; watches a player who is in a fight.
 * The spectator is put in spectator mode at the fighter and told when the fight ends.
 * The fighters are told who is watching them.
 */
public class SpectateManager implements CommandExecutor, Listener {

    private final BlazePvpPlugin plugin;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    private static final class Session {
        final UUID target;
        final Location back;
        final GameMode mode;

        Session(UUID target, Location back, GameMode mode) {
            this.target = target;
            this.back = back;
            this.mode = mode;
        }
    }

    public SpectateManager(BlazePvpPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (args.length == 0) {
            player.sendMessage(ChatColor.YELLOW + "Usage: /spectate <player> | /spectate stop");
            return true;
        }
        if (args[0].equalsIgnoreCase("stop") || args[0].equalsIgnoreCase("leave")) {
            stop(player, message("spectate.stopped", "&aYou stopped spectating."));
            return true;
        }
        if (sessions.containsKey(player.getUniqueId())) {
            stop(player, message("spectate.stopped", "&aYou stopped spectating."));
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            player.sendMessage(message("player-not-found", "&cPlayer '&f%player%&c' was not found or is offline.")
                    .replace("%player%", args[0]));
            return true;
        }
        if (target.equals(player)) {
            player.sendMessage(message("spectate.self", "&cYou cannot spectate yourself."));
            return true;
        }
        if (!inFight(target.getUniqueId())) {
            player.sendMessage(message("spectate.not-in-fight", "&c%player% is not in a fight right now!")
                    .replace("%player%", target.getName()));
            return true;
        }

        sessions.put(player.getUniqueId(), new Session(target.getUniqueId(),
                player.getLocation().clone(), player.getGameMode()));
        player.setGameMode(GameMode.SPECTATOR);
        player.teleport(target);
        player.sendMessage(message("spectate.watching",
                "&aYou are now spectating &e%player%&a. Use &e/spectate stop&a to leave.")
                .replace("%player%", target.getName()));

        String notice = message("spectate.notified", "&e%player% &7is spectating your match")
                .replace("%player%", player.getName());
        for (UUID uuid : fighters(target.getUniqueId())) {
            Player fighter = Bukkit.getPlayer(uuid);
            if (fighter != null && !fighter.equals(player)) {
                fighter.sendMessage(notice);
            }
        }
        return true;
    }

    /** True while the player is in a duel, a party match or FFA. */
    public boolean inFight(UUID uuid) {
        if (uuid == null) return false;
        PvpDuelManager duels = plugin.getPvpDuelManager();
        if (duels != null && duels.inMatch(uuid)) return true;
        PartyManager party = plugin.getPartyManager();
        if (party != null && party.inMatch(uuid)) return true;
        FfaManager ffa = plugin.getFfaManager();
        return ffa != null && ffa.inFfa(uuid);
    }

    private Set<UUID> fighters(UUID uuid) {
        Set<UUID> all = new HashSet<>();
        PvpDuelManager duels = plugin.getPvpDuelManager();
        if (duels != null) all.addAll(duels.matchPlayers(uuid));
        PartyManager party = plugin.getPartyManager();
        if (party != null) all.addAll(party.matchPlayers(uuid));
        all.add(uuid);
        return all;
    }

    public void stop(Player player, String message) {
        Session session = sessions.remove(player.getUniqueId());
        if (session != null) {
            if (player.isOnline()) {
                player.setGameMode(session.mode == GameMode.SPECTATOR ? GameMode.SURVIVAL : session.mode);
                if (session.back != null) player.teleport(session.back);
            }
        }
        if (message != null && !message.isEmpty()) player.sendMessage(message);
    }

    private void tick() {
        for (Map.Entry<UUID, Session> entry : sessions.entrySet()) {
            Player spectator = Bukkit.getPlayer(entry.getKey());
            if (spectator == null) {
                sessions.remove(entry.getKey());
                continue;
            }
            Player target = Bukkit.getPlayer(entry.getValue().target);
            if (target == null || !inFight(entry.getValue().target)) {
                stop(spectator, message("spectate.ended", "&7The fight ended. You are no longer spectating."));
                continue;
            }
            // Follow the fighter while the fight goes on.
            if (spectator.getWorld() != target.getWorld() || spectator.getLocation().distance(target.getLocation()) > 8) {
                spectator.teleport(target);
            }
        }
    }

    @EventHandler
    public void onGameMode(PlayerGameModeChangeEvent event) {
        if (event.getNewGameMode() != GameMode.SPECTATOR) {
            sessions.remove(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    private String message(String path, String fallback) {
        return plugin.getConfigManager() != null
                ? plugin.getConfigManager().getMessage(path, fallback)
                : ChatColor.translateAlternateColorCodes('&', fallback);
    }
}
