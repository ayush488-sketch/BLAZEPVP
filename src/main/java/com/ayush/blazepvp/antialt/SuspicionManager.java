package com.ayush.blazepvp.antialt;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Watches alt-account behaviour: same IP families, brand new accounts
 * earning or losing hearts, and repeated kills on one victim.
 * Staff see the result in /sus.
 */
public class SuspicionManager implements Listener {

    private final BlazePvpPlugin plugin;
    private final File file;
    private final Map<UUID, Suspect> suspects = new ConcurrentHashMap<>();
    private final Map<String, Set<UUID>> ipAccounts = new ConcurrentHashMap<>();

    public SuspicionManager(BlazePvpPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "suspicion.yml");
        load();
    }

    public static final class Suspect {
        public final UUID uuid;
        public String name;
        public int score;
        public long lastSeen;
        public final List<String> reasons = new ArrayList<>();

        Suspect(UUID uuid, String name) {
            this.uuid = uuid;
            this.name = name;
        }
    }

    private boolean enabled() {
        if (plugin.getConfig().isSet("anti-alt.enabled")) {
            return plugin.getConfig().getBoolean("anti-alt.enabled", true);
        }
        return plugin.getConfig().getBoolean("lifesteal.anti-alt.enabled", true);
    }

    private int intOption(String key, int fallback) {
        if (plugin.getConfig().isSet("anti-alt." + key)) {
            return plugin.getConfig().getInt("anti-alt." + key, fallback);
        }
        return plugin.getConfig().getInt("lifesteal.anti-alt." + key, fallback);
    }

    public void flag(Player player, String reason) {
        flag((OfflinePlayer) player, reason);
    }

    public void flag(OfflinePlayer player, String reason) {
        if (!enabled() || player == null) {
            return;
        }
        flag(player.getUniqueId(), player.getName(), reason);
    }

    public void flag(UUID uuid, String name, String reason) {
        if (!enabled() || uuid == null) {
            return;
        }
        Suspect suspect = suspects.computeIfAbsent(uuid, key -> new Suspect(key, name == null ? key.toString() : name));
        if (name != null) {
            suspect.name = name;
        }
        // One flag per reason, so a player cannot build a score by re-joining.
        if (suspect.reasons.contains(reason)) {
            suspect.lastSeen = System.currentTimeMillis();
            saveSoon();
            return;
        }
        suspect.score += 10;
        suspect.lastSeen = System.currentTimeMillis();
        String line = reason;
        if (suspect.reasons.size() < 8) {
            suspect.reasons.add(line);
        }
        saveSoon();

        String alert = plugin.getConfigManager().getMessage("antialt.sus-alert",
                "&c&l[SUS] &e%player% &7flagged: &f%reason% &7(score %score%)")
                .replace("%player%", suspect.name)
                .replace("%reason%", line)
                .replace("%score%", String.valueOf(suspect.score));
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.hasPermission("blazepvp.sus") || online.isOp()) {
                online.sendMessage(alert);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        watchJoin(event.getPlayer());
    }

    /**
     * Called on join. The account is linked to its IP address and to its UUID.
     * A new account is only flagged when the same IP already has an established
     * account (old enough or played enough). The username does not matter: the
     * link is the IP plus the UUID, the same way an IP ban catches every alt.
     */
    public void watchJoin(Player player) {
        if (!enabled()) {
            return;
        }
        String ip = player.getAddress() == null || player.getAddress().getAddress() == null
                ? null : player.getAddress().getAddress().getHostAddress();
        if (ip == null) {
            return;
        }
        UUID id = player.getUniqueId();
        Set<UUID> accounts = ipAccounts.computeIfAbsent(ipKey(ip), key -> ConcurrentHashMap.newKeySet());
        boolean known = accounts.contains(id);
        accounts.add(id);
        saveSoon();
        if (known) {
            // A normal player joining again. Never a suspect.
            return;
        }
        int limit = Math.max(1, intOption("max-accounts-per-ip", 2));
        if (accounts.size() <= limit) {
            return;
        }
        UUID main = establishedAccount(accounts, id);
        if (main == null) {
            // Only new accounts on this IP (for example two friends or siblings).
            // They are not flagged.
            return;
        }
        String mainName = Bukkit.getOfflinePlayer(main).getName();
        flag(player, "new account " + player.getName() + " on the IP of "
                + (mainName == null ? main.toString() : mainName)
                + " (" + accounts.size() + " accounts on this IP)");
    }

    /** Finds one old account on the IP, which makes the new account likely an alt. */
    private UUID establishedAccount(Set<UUID> accounts, UUID joiner) {
        int minDays = intOption("min-account-age-days", 3);
        int minMinutes = intOption("min-main-playtime-minutes", 60);
        long now = System.currentTimeMillis();
        for (UUID uuid : accounts) {
            if (uuid.equals(joiner)) {
                continue;
            }
            OfflinePlayer other = Bukkit.getOfflinePlayer(uuid);
            long firstPlayed = other.getFirstPlayed();
            if (firstPlayed <= 0L) {
                continue;
            }
            long ageDays = (now - firstPlayed) / 86_400_000L;
            long minutes = 0L;
            try {
                minutes = other.getStatistic(org.bukkit.Statistic.PLAY_ONE_MINUTE) / 1200L;
            } catch (Throwable ignored) {
            }
            if (ageDays >= minDays || minutes >= minMinutes) {
                return uuid;
            }
        }
        return null;
    }

    public List<Suspect> topSuspects() {
        List<Suspect> list = new ArrayList<>(suspects.values());
        list.sort(Comparator.comparingInt((Suspect s) -> s.score).reversed());
        return list;
    }

    public Suspect get(UUID uuid) {
        return suspects.get(uuid);
    }

    public void clear(UUID uuid) {
        suspects.remove(uuid);
        saveSoon();
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------
    private void load() {
        if (!file.exists()) {
            try {
                if (file.getParentFile() != null) {
                    file.getParentFile().mkdirs();
                }
                file.createNewFile();
            } catch (IOException ignored) {
            }
        }
        FileConfiguration data = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = data.getConfigurationSection("suspects");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    Suspect suspect = new Suspect(uuid, section.getString(key + ".name", key));
                    suspect.score = section.getInt(key + ".score", 0);
                    suspect.lastSeen = section.getLong(key + ".last-seen", 0L);
                    suspect.reasons.addAll(section.getStringList(key + ".reasons"));
                    suspects.put(uuid, suspect);
                } catch (Exception ignored) {
                }
            }
        }
        ConfigurationSection ips = data.getConfigurationSection("ips");
        if (ips != null) {
            for (String ip : ips.getKeys(false)) {
                Set<UUID> set = ConcurrentHashMap.newKeySet();
                for (String raw : ips.getStringList(ip)) {
                    try {
                        set.add(UUID.fromString(raw));
                    } catch (Exception ignored) {
                    }
                }
                ipAccounts.put(ip, set);
            }
        }
    }

    /** A safe YAML key for an IP address (dots would split the path). */
    private static String ipKey(String ip) {
        return ip == null ? "" : ip.replace('.', '_').replace(':', '_');
    }

    private boolean saveQueued;

    private void saveSoon() {
        if (saveQueued) {
            return;
        }
        saveQueued = true;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            saveQueued = false;
            save();
        }, 40L);
    }

    public void save() {
        FileConfiguration data = new YamlConfiguration();
        for (Suspect suspect : suspects.values()) {
            String base = "suspects." + suspect.uuid;
            data.set(base + ".name", suspect.name);
            data.set(base + ".score", suspect.score);
            data.set(base + ".last-seen", suspect.lastSeen);
            data.set(base + ".reasons", suspect.reasons);
        }
        for (Map.Entry<String, Set<UUID>> entry : ipAccounts.entrySet()) {
            List<String> ids = new ArrayList<>();
            for (UUID uuid : entry.getValue()) {
                ids.add(uuid.toString());
            }
            // Dots in a YAML path would split the IP into nested keys.
            data.set("ips." + entry.getKey(), ids);
        }
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save suspicion data: " + exception.getMessage());
        }
    }

    /** Simple snapshot for the GUI. */
    public Map<UUID, String> names() {
        Map<UUID, String> map = new LinkedHashMap<>();
        for (Suspect suspect : topSuspects()) {
            map.put(suspect.uuid, suspect.name);
        }
        return map;
    }

    public Map<String, Set<UUID>> ipSnapshot() {
        Map<String, Set<UUID>> copy = new HashMap<>();
        ipAccounts.forEach((ip, set) -> copy.put(ip, new HashSet<>(set)));
        return copy;
    }
}
