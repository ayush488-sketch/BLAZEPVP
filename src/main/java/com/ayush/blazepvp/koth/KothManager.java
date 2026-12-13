package com.ayush.blazepvp.koth;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class KothManager {

    private final BlazePvpPlugin plugin;
    private final ConfigManager configManager;
    private final File dataFile;
    private FileConfiguration data;

    private boolean active = false;
    private String kothName = "KOTH";
    private Location pos1, pos2;
    private World world;
    private int captureTime;
    private UUID currentCapturer;
    private String currentCapturerName;
    private double progress = 0;
    private BossBar bossBar;
    private org.bukkit.scheduler.BukkitTask task;

    private final Map<UUID, Integer> wins = new ConcurrentHashMap<>();

    public KothManager(BlazePvpPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.dataFile = new File(plugin.getDataFolder(), "koth-data.yml");
        load();
        loadRegion();
    }

    public boolean isEnabled() {
        return configManager.getConfig("koth.yml").getBoolean("enabled", true);
    }

    private FileConfiguration cfg() {
        return configManager.getConfig("koth.yml");
    }

    public void load() {
        if (!dataFile.exists()) {
            try { dataFile.getParentFile().mkdirs(); dataFile.createNewFile(); } catch (IOException ignored) {}
        }
        data = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection sec = data.getConfigurationSection("wins");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                try { wins.put(UUID.fromString(key), sec.getInt(key)); } catch (Exception ignored) {}
            }
        }
    }

    public void save() {
        if (data == null) data = new YamlConfiguration();
        data.set("wins", null);
        for (Map.Entry<UUID, Integer> e : wins.entrySet()) {
            data.set("wins." + e.getKey(), e.getValue());
        }
        try { data.save(dataFile); } catch (IOException e) { plugin.getLogger().warning("Could not save koth data: " + e.getMessage()); }
    }

    private void loadRegion() {
        FileConfiguration c = cfg();
        String wname = c.getString("region.world", "world");
        world = Bukkit.getWorld(wname);
        if (world == null && !Bukkit.getWorlds().isEmpty()) world = Bukkit.getWorlds().get(0);
        double x1 = c.getDouble("region.pos1.x", 0);
        double y1 = c.getDouble("region.pos1.y", 64);
        double z1 = c.getDouble("region.pos1.z", 0);
        double x2 = c.getDouble("region.pos2.x", 0);
        double y2 = c.getDouble("region.pos2.y", 64);
        double z2 = c.getDouble("region.pos2.z", 0);
        pos1 = new Location(world, x1, y1, z1);
        pos2 = new Location(world, x2, y2, z2);
        captureTime = c.getInt("default-capture-time-seconds", 300);
    }

    public void saveRegion() {
        FileConfiguration c = cfg();
        c.set("region.world", world.getName());
        c.set("region.pos1.x", pos1.getX());
        c.set("region.pos1.y", pos1.getY());
        c.set("region.pos1.z", pos1.getZ());
        c.set("region.pos2.x", pos2.getX());
        c.set("region.pos2.y", pos2.getY());
        c.set("region.pos2.z", pos2.getZ());
        configManager.saveConfig("koth.yml");
    }

    public void setPos1(Location loc) { this.pos1 = loc.clone(); this.world = loc.getWorld(); }
    public void setPos2(Location loc) { this.pos2 = loc.clone(); this.world = loc.getWorld(); }

    public boolean inRegion(Location loc) {
        if (world == null || pos1 == null || pos2 == null) return false;
        if (!loc.getWorld().equals(world)) return false;
        double minX = Math.min(pos1.getX(), pos2.getX());
        double maxX = Math.max(pos1.getX(), pos2.getX());
        double minY = Math.min(pos1.getY(), pos2.getY());
        double maxY = Math.max(pos1.getY(), pos2.getY());
        double minZ = Math.min(pos1.getZ(), pos2.getZ());
        double maxZ = Math.max(pos1.getZ(), pos2.getZ());
        return loc.getX() >= minX && loc.getX() <= maxX
                && loc.getY() >= minY && loc.getY() <= maxY
                && loc.getZ() >= minZ && loc.getZ() <= maxZ;
    }

    public boolean isActive() { return active; }

    public void start(String name) {
        if (active) { stop(false); }
        this.kothName = (name == null || name.isBlank()) ? "KOTH" : name;
        this.captureTime = cfg().getInt("default-capture-time-seconds", 300);
        this.progress = 0;
        this.currentCapturer = null;
        this.currentCapturerName = null;
        this.active = true;
        // bossbar
        if (cfg().getBoolean("bossbar.enabled", true) && bossBar == null) {
            BarColor color;
            try { color = BarColor.valueOf(cfg().getString("bossbar.color", "YELLOW")); } catch (Exception e) { color = BarColor.YELLOW; }
            BarStyle style;
            try { style = BarStyle.valueOf(cfg().getString("bossbar.style", "SOLID")); } catch (Exception e) { style = BarStyle.SOLID; }
            bossBar = Bukkit.createBossBar(colorTitle(cfg().getString("bossbar.title", "&6KOTH")), color, style);
            for (Player p : Bukkit.getOnlinePlayers()) bossBar.addPlayer(p);
        }
        if (bossBar != null) { bossBar.setProgress(0); bossBar.setVisible(true); }
        announce(cfg().getString("announcements.start", "&6KOTH started!").replace("{name}", kothName));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop(boolean announceStop) {
        active = false;
        if (task != null) { task.cancel(); task = null; }
        if (bossBar != null) { bossBar.setVisible(false); bossBar.removeAll(); bossBar = null; }
        if (announceStop) {
            announce(cfg().getString("announcements.stop", "&6KOTH stopped.").replace("{name}", kothName));
        }
        currentCapturer = null;
        currentCapturerName = null;
        progress = 0;
    }

    private void tick() {
        if (!active) return;
        // find players in region
        List<Player> inRegion = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (inRegion(p.getLocation())) inRegion.add(p);
        }
        // contested?
        boolean contested = inRegion.size() > 1 && cfg().getBoolean("contested-pause", true);
        int minPlayers = cfg().getInt("min-players-in-region", 1);

        if (inRegion.size() < minPlayers) {
            // no capture, slow decay? just pause
            return;
        }

        // determine capturer
        if (inRegion.size() == 1) {
            Player p = inRegion.get(0);
            if (currentCapturer == null || !currentCapturer.equals(p.getUniqueId())) {
                currentCapturer = p.getUniqueId();
                currentCapturerName = p.getName();
                progress = 0;
            }
        } else {
            // contested: if multiple different players, pause progress
            if (contested) {
                // keep current capturer? pause
                return;
            }
        }

        if (currentCapturer == null) return;

        // verify capturer still in region
        Player capturer = Bukkit.getPlayer(currentCapturer);
        if (capturer == null || !inRegion(capturer.getLocation())) {
            currentCapturer = null;
            currentCapturerName = null;
            progress = 0;
            if (bossBar != null) bossBar.setTitle(colorTitle(cfg().getString("bossbar.title", "&6KOTH").replace("{player}", "None").replace("{name}", kothName)));
            return;
        }

        progress += 1;
        double pct = Math.min(1.0, progress / (double) captureTime);
        if (bossBar != null) {
            bossBar.setProgress(pct);
            bossBar.setTitle(colorTitle(cfg().getString("bossbar.title", "&6KOTH")
                    .replace("{player}", currentCapturerName == null ? "" : currentCapturerName)
                    .replace("{name}", kothName)));
            if (!bossBar.getPlayers().contains(capturer)) bossBar.addPlayer(capturer);
            for (Player p : Bukkit.getOnlinePlayers()) if (!bossBar.getPlayers().contains(p)) bossBar.addPlayer(p);
        }

        if (progress >= captureTime) {
            // win
            win(capturer);
        }
    }

    private void win(Player winner) {
        active = false;
        if (task != null) { task.cancel(); task = null; }
        wins.merge(winner.getUniqueId(), 1, Integer::sum);
        save();
        String msg = cfg().getString("announcements.win", "&6{player} won {name}!")
                .replace("{player}", winner.getName()).replace("{name}", kothName);
        announce(msg);
        // rewards
        for (String cmd : cfg().getStringList("rewards")) {
            String c = cmd.replace("{player}", winner.getName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), c);
        }
        if (bossBar != null) { bossBar.setVisible(false); bossBar.removeAll(); bossBar = null; }
        currentCapturer = null;
        currentCapturerName = null;
        progress = 0;
    }

    private void announce(String msg) {
        Bukkit.broadcastMessage(com.ayush.blazepvp.config.ConfigManager.color(msg));
    }

    // fix color via config manager
    private String colorTitle(String s) {
        return ConfigManager.color(s.replace("{player}", currentCapturerName == null ? "" : currentCapturerName).replace("{name}", kothName));
    }

    public List<Map.Entry<UUID, Integer>> leaderboard() {
        List<Map.Entry<UUID, Integer>> list = new ArrayList<>(wins.entrySet());
        list.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        int size = cfg().getInt("leaderboard-size", 10);
        if (list.size() > size) list = list.subList(0, size);
        return list;
    }

    public int getWins(UUID uuid) { return wins.getOrDefault(uuid, 0); }

    public String getCurrentKothName() { return kothName; }
    public double getProgress() { return captureTime > 0 ? progress / (double) captureTime : 0; }

    public void shutdown() { stop(false); save(); }
}
