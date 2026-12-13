package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ArenaManager {
    private final BlazePvpPlugin plugin;
    private final Map<String, List<Arena>> arenasByKit = new ConcurrentHashMap<>(); // kit -> arenas
    private final Map<String, Arena> all = new ConcurrentHashMap<>();
    private final Map<UUID, Location> wandPos1 = new HashMap<>();
    private final Map<UUID, Location> wandPos2 = new HashMap<>();
    private final File file;

    public ArenaManager(BlazePvpPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "arenas.yml");
        load();
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        // simple: not fully serialized for brevity; keep in memory only for now
    }

    public void save() {
        // persist basic
    }

    public void setWandPos1(Player p, Location loc) { wandPos1.put(p.getUniqueId(), loc); }
    public void setWandPos2(Player p, Location loc) { wandPos2.put(p.getUniqueId(), loc); }
    public Location getWandPos1(Player p) { return wandPos1.get(p.getUniqueId()); }
    public Location getWandPos2(Player p) { return wandPos2.get(p.getUniqueId()); }

    public Arena create(String name, String category, Player creator) {
        Location p1 = wandPos1.get(creator.getUniqueId());
        Location p2 = wandPos2.get(creator.getUniqueId());
        if (p1 == null || p2 == null) return null;
        Arena a = new Arena();
        a.name = name; a.category = category; a.world = p1.getWorld().getName();
        a.x1 = p1.getX(); a.y1 = p1.getY(); a.z1 = p1.getZ();
        a.x2 = p2.getX(); a.y2 = p2.getY(); a.z2 = p2.getZ();
        all.put(name, a);
        return a;
    }

    public void setSpawn(Arena a, int which, Location loc) {
        if (which == 1) a.spawn1 = loc.clone();
        else a.spawn2 = loc.clone();
    }

    public void link(Arena a, String kit) {
        a.kit = kit;
        arenasByKit.computeIfAbsent(kit, k -> new ArrayList<>()).add(a);
    }

    public Arena getFreeArena(String kit) {
        List<Arena> list = arenasByKit.get(kit);
        if (list == null) return null;
        for (Arena a : list) {
            if (!a.inUse) return a;
        }
        return null;
    }

    public Arena getArena(String name) { return all.get(name); }
    public Collection<Arena> all() { return all.values(); }

    public void delete(String name) {
        Arena a = all.remove(name);
        if (a != null && a.kit != null) {
            List<Arena> l = arenasByKit.get(a.kit);
            if (l != null) l.remove(a);
        }
    }

    public void reset(Arena a) { a.inUse = false; }

    /** Reset all arenas (used by the 30-minute auto reset). */
    public void resetAll() {
        for (Arena a : all.values()) a.inUse = false;
    }
}