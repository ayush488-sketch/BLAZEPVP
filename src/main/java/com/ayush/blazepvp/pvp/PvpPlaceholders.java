package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

public class PvpPlaceholders extends PlaceholderExpansion {
    private final BlazePvpPlugin plugin;
    private final PvpStatsManager stats;

    public PvpPlaceholders(BlazePvpPlugin plugin, PvpStatsManager stats) {
        this.plugin = plugin; this.stats = stats;
    }

    @Override
    public @NotNull String getIdentifier() { return "blazepvp"; }

    @Override
    public @NotNull String getAuthor() { return "Ayush"; }

    @Override
    public @NotNull String getVersion() { return "1.0.0"; }

    @Override
    public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return "";
        if (params.equalsIgnoreCase("elo")) return String.valueOf(stats.getElo(player.getUniqueId()));
        if (params.equalsIgnoreCase("killstreak")) return String.valueOf(stats.getKillstreak(player.getUniqueId()));
        return null;
    }
}
