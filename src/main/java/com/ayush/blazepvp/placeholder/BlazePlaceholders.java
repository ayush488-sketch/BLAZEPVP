package com.ayush.blazepvp.placeholder;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.data.PlayerDataManager;
import com.ayush.blazepvp.koth.KothManager;
import com.ayush.blazepvp.lands.LandsManager;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public final class BlazePlaceholders extends PlaceholderExpansion {

    private final BlazePvpPlugin plugin;
    private final PlayerDataManager dataManager;
    private final KothManager kothManager;
    private final com.ayush.blazepvp.lifesteal.LifeStealManager lifeStealManager;

    public BlazePlaceholders(BlazePvpPlugin plugin, PlayerDataManager dataManager, KothManager kothManager,
                             com.ayush.blazepvp.lifesteal.LifeStealManager lifeStealManager) {
        this.plugin = plugin;
        this.dataManager = dataManager;
        this.kothManager = kothManager;
        this.lifeStealManager = lifeStealManager;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "blazepvp";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Ayush";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null || dataManager == null) {
            return "";
        }
        String lower = params.toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "shards" -> String.valueOf(dataManager.getShards(player.getUniqueId()));
            case "level" -> String.valueOf(dataManager.getLevel(player.getUniqueId()));
            case "kills" -> String.valueOf(dataManager.getKills(player.getUniqueId()));
            case "deaths" -> String.valueOf(dataManager.getDeaths(player.getUniqueId()));
            case "killstreak" -> String.valueOf(dataManager.getKillstreak(player.getUniqueId()));
            case "best_killstreak" -> String.valueOf(dataManager.getBestKillstreak(player.getUniqueId()));
            case "playtime_hours" -> String.format(Locale.US, "%.1f", dataManager.getPlaytimeSeconds(player.getUniqueId()) / 3600.0);
            case "completed_quests" -> String.valueOf(dataManager.getCompletedQuests(player.getUniqueId()).size());
            case "hearts", "life", "lifesteal", "lifesteal_hearts", "hearts_current" ->
                    lifeStealManager == null ? "0" : String.valueOf(lifeStealManager.getHearts(player.getUniqueId()));
            case "hearts_max", "max_hearts", "heart_limit" ->
                    lifeStealManager == null ? "0" : String.valueOf(lifeStealManager.getMaxHearts());
            case "hearts_min", "min_hearts" ->
                    lifeStealManager == null ? "0" : String.valueOf(lifeStealManager.getMinHearts());
            case "hearts_starting", "starting_hearts" ->
                    lifeStealManager == null ? "0" : String.valueOf(lifeStealManager.getStartingHearts());
            case "hearts_bar", "hearts_symbols" -> heartBar(player);
            case "eliminated", "heart_banned" ->
                    lifeStealManager == null ? "false" : String.valueOf(lifeStealManager.isEliminated(player.getUniqueId()));
            case "ban_time", "heart_ban_time" -> banTimeLeft(player);
            case "land_name", "land" -> landValue(player, "name");
            case "claims", "claims_used", "land_claims", "land_claims_used" -> landValue(player, "used");
            case "claims_limit", "land_claims_limit" -> landValue(player, "limit");
            case "claims_left", "land_claims_left" -> landValue(player, "left");
            case "land_role" -> landValue(player, "role");
            case "land_nation" -> landValue(player, "nation");
            case "land_members" -> landValue(player, "members");
            case "land_here", "land_at" -> landValue(player, "here");
            case "in_land" -> landValue(player, "in");
            case "land_bank", "land_bank_balance", "land_balance", "bank" -> landValue(player, "bank");
            case "land_bank_formatted", "bank_formatted" -> landValue(player, "bank_formatted");
            case "land_tax", "land_tax_rate" -> landValue(player, "tax");
            case "land_rent", "land_rent_price" -> landValue(player, "rent");
            case "land_owner" -> landValue(player, "owner");
            case "land_chunks", "land_chunks_max" -> landValue(player, "limit");
            case "land_description", "land_desc" -> landValue(player, "description");
            case "land_claim_cost" -> landValue(player, "cost");
            case "land_here_owner" -> landValue(player, "here_owner");
            case "koth_wins" -> kothManager == null ? "0" : String.valueOf(kothManager.getWins(player.getUniqueId()));
            case "koth_active" -> kothManager == null ? "false" : String.valueOf(kothManager.isActive());
            case "koth_name" -> kothManager == null ? "" : kothManager.getCurrentKothName();
            case "koth_progress" -> kothManager == null ? "0" : String.valueOf((int)(kothManager.getProgress()*100));
            default -> "";
        };
    }

    private String heartBar(Player player) {
        if (lifeStealManager == null) {
            return "";
        }
        int hearts = lifeStealManager.getHearts(player.getUniqueId());
        return "\u2764".repeat(Math.max(0, Math.min(hearts, 40)));
    }

    private String banTimeLeft(Player player) {
        if (lifeStealManager == null) {
            return "0";
        }
        long until = lifeStealManager.getBanUntil(player.getUniqueId());
        long left = until - System.currentTimeMillis();
        if (left <= 0) {
            return "0";
        }
        long minutes = left / 60_000L;
        if (minutes >= 60) {
            return (minutes / 60) + "h " + (minutes % 60) + "m";
        }
        return minutes + "m";
    }

    private String landValue(Player player, String type) {
        LandsManager landsManager = plugin.getLandsManager();
        if (landsManager == null) {
            return "0";
        }
        LandsManager.LandData land = landsManager.getPrimaryLandOf(player.getUniqueId());
        LandsManager.LandData here = landsManager.getLandAt(player.getLocation());
        if ("here".equals(type)) {
            return here != null ? here.getName() : "Wilderness";
        }
        if ("in".equals(type)) {
            return here != null ? "true" : "false";
        }
        int limit = landsManager.getClaimLimit(player);
        if ("here_owner".equals(type)) {
            if (here == null || here.getOwnerId() == null) {
                return "None";
            }
            org.bukkit.OfflinePlayer owner = org.bukkit.Bukkit.getOfflinePlayer(here.getOwnerId());
            return owner.getName() != null ? owner.getName() : "None";
        }
        if ("cost".equals(type)) {
            return String.format(Locale.US, "%.2f",
                    plugin.getConfig().getDouble("lands.claim-cost-per-chunk", 0.0));
        }
        if (land == null) {
            return switch (type) {
                case "name" -> "None";
                case "role" -> "NONE";
                case "nation" -> "None";
                case "description" -> "None";
                case "owner" -> "None";
                case "limit" -> String.valueOf(limit);
                case "name_here" -> here != null ? here.getName() : "Wilderness";
                default -> "0";
            };
        }
        int used = land.getChunks().size();
        boolean unlimited = limit <= 0;
        return switch (type) {
            case "name" -> land.getName();
            case "used" -> String.valueOf(used);
            case "limit" -> String.valueOf(limit);
            case "left" -> unlimited ? "unlimited" : String.valueOf(Math.max(0, limit - used));
            case "role" -> land.getRoleOf(player.getUniqueId());
            case "nation" -> land.getNationName() == null ? "None" : land.getNationName();
            case "members" -> String.valueOf(land.getMemberRoles().size());
            case "description" -> land.getDescription();
            case "owner" -> {
                org.bukkit.OfflinePlayer owner = land.getOwnerId() == null
                        ? null : org.bukkit.Bukkit.getOfflinePlayer(land.getOwnerId());
                yield owner == null || owner.getName() == null ? "None" : owner.getName();
            }
            case "bank" -> String.format(Locale.US, "%.2f", land.getBankBalance());
            case "bank_formatted" -> String.format(Locale.US, "%,.2f", land.getBankBalance());
            case "tax" -> String.format(Locale.US, "%.1f", land.getTaxRate());
            case "rent" -> land.getRentPrice() == null
                    ? "0.00" : String.format(Locale.US, "%.2f", land.getRentPrice());
            case "koth_wins" -> kothManager == null ? "0" : String.valueOf(kothManager.getWins(player.getUniqueId()));
            case "koth_active" -> kothManager == null ? "false" : String.valueOf(kothManager.isActive());
            case "koth_name" -> kothManager == null ? "" : kothManager.getCurrentKothName();
            case "koth_progress" -> kothManager == null ? "0" : String.valueOf((int)(kothManager.getProgress()*100));
            default -> "";
        };
    }
}
