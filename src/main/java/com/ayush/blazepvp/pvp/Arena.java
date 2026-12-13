package com.ayush.blazepvp.pvp;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;

public class Arena {
    public String name;
    public String category; // duel, ffa, party
    public String kit; // linked kit
    public String world;
    public double x1, y1, z1, x2, y2, z2;
    public Location spawn1;
    public Location spawn2;
    public List<Location> opponent1Spawns = new ArrayList<>();
    public List<Location> opponent2Spawns = new ArrayList<>();
    public boolean inUse = false;

    public boolean contains(Location loc) {
        if (loc.getWorld() == null || !loc.getWorld().getName().equals(world)) return false;
        double minX = Math.min(x1, x2), maxX = Math.max(x1, x2);
        double minY = Math.min(y1, y2), maxY = Math.max(y1, y2);
        double minZ = Math.min(z1, z2), maxZ = Math.max(z1, z2);
        return loc.getX() >= minX && loc.getX() <= maxX
                && loc.getY() >= minY && loc.getY() <= maxY
                && loc.getZ() >= minZ && loc.getZ() <= maxZ;
    }
}