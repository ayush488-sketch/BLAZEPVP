package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PvpStatsManager implements Listener {
    private final BlazePvpPlugin plugin;
    private final Map<UUID, Integer> killstreak = new HashMap<>();
    private final Map<UUID, Integer> elo = new HashMap<>();
    private final File file;

    public PvpStatsManager(BlazePvpPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "pvpstats.yml");
        load();
    }

    private void load() {
        if (!file.exists()) return;
        org.bukkit.configuration.file.YamlConfiguration c = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
        for (String k : c.getKeys(false)) {
            try {
                UUID u = UUID.fromString(k);
                killstreak.put(u, c.getInt(k + ".killstreak", 0));
                elo.put(u, c.getInt(k + ".elo", 1000));
            } catch (Exception ignored) {}
        }
    }

    public void save() {
        org.bukkit.configuration.file.YamlConfiguration c = new org.bukkit.configuration.file.YamlConfiguration();
        for (UUID u : elo.keySet()) {
            c.set(u.toString() + ".killstreak", killstreak.getOrDefault(u, 0));
            c.set(u.toString() + ".elo", elo.getOrDefault(u, 1000));
        }
        try { c.save(file); } catch (Exception e) { plugin.getLogger().warning(e.getMessage()); }
    }

    public int getKillstreak(UUID u) { return killstreak.getOrDefault(u, 0); }
    public int getElo(UUID u) { return elo.getOrDefault(u, 1000); }

    /** Gives a kill to the winner without a Bukkit death event (forfeit, quit). */
    public void awardKill(UUID killer, UUID victim) {
        if (killer == null) return;
        if (victim != null) killstreak.put(victim, 0);
        int ks = killstreak.getOrDefault(killer, 0) + 1;
        killstreak.put(killer, ks);
        int e1 = elo.getOrDefault(killer, 1000);
        int e2 = victim == null ? 1000 : elo.getOrDefault(victim, 1000);
        int gain = 10 + (e2 - e1) / 20;
        if (gain < 1) gain = 1;
        elo.put(killer, e1 + gain);
        if (victim != null) elo.put(victim, Math.max(0, e2 - gain));
        save();
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player loser = e.getEntity();
        Player killer = loser.getKiller();
        killstreak.put(loser.getUniqueId(), 0);
        if (killer != null) {
            int ks = killstreak.getOrDefault(killer.getUniqueId(), 0) + 1;
            killstreak.put(killer.getUniqueId(), ks);
            int e1 = elo.getOrDefault(killer.getUniqueId(), 1000);
            int e2 = elo.getOrDefault(loser.getUniqueId(), 1000);
            int gain = 10 + (e2 - e1) / 20;
            if (gain < 1) gain = 1;
            elo.put(killer.getUniqueId(), e1 + gain);
            elo.put(loser.getUniqueId(), Math.max(0, e2 - gain));
            save();
        }
    }
}
