package com.ayush.blazepvp.stats;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.config.ConfigManager;
import com.ayush.blazepvp.data.PlayerDataManager;
import org.bukkit.*;
import org.bukkit.command.CommandExecutor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public final class StatsModule implements Listener {

    private final BlazePvpPlugin plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager dataManager;

    public StatsModule(BlazePvpPlugin plugin, ConfigManager configManager, PlayerDataManager dataManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.dataManager = dataManager;
        startPlaytimeTracker();
    }

    private void startPlaytimeTracker() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p != null && p.isOnline()) {
                        dataManager.addPlaytimeSeconds(p.getUniqueId(), 1L);
                    }
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        UUID killerId = killer != null ? killer.getUniqueId() : null;
        dataManager.recordKill(killerId, victim.getUniqueId());

        if (killer != null) {
            int streak = dataManager.getKillstreak(killer.getUniqueId());
            int step = Math.max(1, plugin.getConfig().getInt("killstreak.broadcast-every", 5));
            if (streak > 0 && streak % step == 0) {
                String msg = configManager.getMessage("stats.killstreak-broadcast", "&c&lKILLSTREAK &8» &e%player% &fis on a &c&l%streak% &fkillstreak!")
                        .replace("%player%", killer.getName())
                        .replace("%streak%", String.valueOf(streak));
                Bukkit.broadcastMessage(msg);
            }
        }
    }

    public void openStatsGui(Player viewer, UUID targetUuid) {
        if (viewer == null || targetUuid == null) {
            return;
        }
        String targetName = dataManager.getPlayerName(targetUuid);
        Inventory inv = Bukkit.createInventory(null, 27, ConfigManager.color("&8&lSTATS &8» &6" + targetName));

        inv.setItem(10, infoCard(Material.EXPERIENCE_BOTTLE, "&e&lLevel & Playtime", List.of(
                "&7Level: &a" + dataManager.getLevel(targetUuid),
                "&7Playtime: &b" + String.format(Locale.US, "%.2f", dataManager.getPlaytimeSeconds(targetUuid) / 3600.0) + "h",
                "&7Shards: &d" + dataManager.getShards(targetUuid)
        )));

        inv.setItem(12, infoCard(Material.DIAMOND_SWORD, "&c&lCombat Stats", List.of(
                "&7Kills: &a" + dataManager.getKills(targetUuid),
                "&7Deaths: &c" + dataManager.getDeaths(targetUuid),
                "&7Killstreak: &e" + dataManager.getKillstreak(targetUuid),
                "&7Best Killstreak: &6" + dataManager.getBestKillstreak(targetUuid)
        )));

        inv.setItem(14, infoCard(Material.BOOK, "&a&lQuests Completed", List.of(
                "&7Completed: &e" + dataManager.getCompletedQuests(targetUuid).size()
        )));


        viewer.openInventory(inv);
    }

    public void openSettingsGui(Player player) {
        if (player == null) {
            return;
        }
        String title = ConfigManager.color(plugin.getConfig().getString("settings.gui-title", "&8&lPLAYER SETTINGS"));
        Inventory inv = Bukkit.createInventory(null, 27, title);
        UUID uuid = player.getUniqueId();

        boolean sb = dataManager.getSetting(uuid, "scoreboard", plugin.getConfig().getBoolean("settings.default-scoreboard", true));
        boolean tr = dataManager.getSetting(uuid, "trade-requests", plugin.getConfig().getBoolean("settings.default-trade-requests", true));
        boolean dr = dataManager.getSetting(uuid, "duel-requests", plugin.getConfig().getBoolean("settings.default-duel-requests", true));

        inv.setItem(10, toggleCard(Material.PAINTING, "Scoreboard", sb));
        inv.setItem(12, toggleCard(Material.EMERALD, "Trade Requests", tr));
        inv.setItem(14, toggleCard(Material.IRON_SWORD, "Duel Requests", dr));

        player.openInventory(inv);
    }

    private ItemStack toggleCard(Material mat, String label, boolean enabled) {
        return infoCard(mat, (enabled ? "&a" : "&c") + label, List.of("&7Status: " + (enabled ? "&aENABLED" : "&cDISABLED"), "&eClick to toggle!"));
    }

    private ItemStack infoCard(Material mat, String name, List<String> lines) {
        ItemStack stack = new ItemStack(mat, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ConfigManager.color(name));
            List<String> colored = new ArrayList<>();
            for (String s : lines) {
                colored.add(ConfigManager.color(s));
            }
            meta.setLore(colored);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @EventHandler
    public void onStatsOrSettingsClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        String title = event.getView().getTitle();
        String settingsTitle = ConfigManager.color(plugin.getConfig().getString("settings.gui-title", "&8&lPLAYER SETTINGS"));
        if (title.startsWith(ConfigManager.color("&8&lSTATS"))) {
            event.setCancelled(true);
            return;
        }
        if (title.equals(settingsTitle)) {
            event.setCancelled(true);
            UUID uuid = player.getUniqueId();
            int slot = event.getRawSlot();
            if (slot == 10) {
                dataManager.setSetting(uuid, "scoreboard", !dataManager.getSetting(uuid, "scoreboard", true));
                openSettingsGui(player);
            } else if (slot == 12) {
                dataManager.setSetting(uuid, "trade-requests", !dataManager.getSetting(uuid, "trade-requests", true));
                openSettingsGui(player);
            } else if (slot == 14) {
                dataManager.setSetting(uuid, "duel-requests", !dataManager.getSetting(uuid, "duel-requests", true));
                openSettingsGui(player);
            }
        }
    }

    public CommandExecutor statsCommand() {
        return (sender, cmd, label, args) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(configManager.getMessage("player-only", "&cOnly players can use this command."));
                return true;
            }
            UUID target = player.getUniqueId();
            if (args.length >= 1) {
                Player online = Bukkit.getPlayerExact(args[0]);
                if (online != null) {
                    target = online.getUniqueId();
                } else {
                    target = Bukkit.getOfflinePlayer(args[0]).getUniqueId();
                }
            }
            openStatsGui(player, target);
            return true;
        };
    }

    public CommandExecutor levelCommand() {
        return (sender, cmd, label, args) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(configManager.getMessage("player-only", "&cOnly players can use this command."));
                return true;
            }
            player.sendMessage(ConfigManager.color("&6Your Level: &e" + dataManager.getLevel(player.getUniqueId())));
            return true;
        };
    }

    public CommandExecutor playtimeCommand() {
        return (sender, cmd, label, args) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(configManager.getMessage("player-only", "&cOnly players can use this command."));
                return true;
            }
            double hours = dataManager.getPlaytimeSeconds(player.getUniqueId()) / 3600.0;
            player.sendMessage(ConfigManager.color("&6Your Playtime: &b" + String.format(Locale.US, "%.2f", hours) + " hours"));
            return true;
        };
    }

    public CommandExecutor killstreakCommand() {
        return (sender, cmd, label, args) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(configManager.getMessage("player-only", "&cOnly players can use this command."));
                return true;
            }
            UUID uuid = player.getUniqueId();
            player.sendMessage(ConfigManager.color("&6Killstreak: &e" + dataManager.getKillstreak(uuid) + " &7(Best: &6" + dataManager.getBestKillstreak(uuid) + "&7)"));
            return true;
        };
    }

    public CommandExecutor settingsCommand() {
        return (sender, cmd, label, args) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(configManager.getMessage("player-only", "&cOnly players can use this command."));
                return true;
            }
            openSettingsGui(player);
            return true;
        };
    }

    public CommandExecutor infoCommand(String section) {
        return (sender, cmd, label, args) -> {
            FileConfiguration infoCfg = configManager.getConfig("information.yml");
            List<String> lines = infoCfg != null ? infoCfg.getStringList(section + ".message") : List.of();
            for (String line : lines) {
                sender.sendMessage(ConfigManager.color(line));
            }
            return true;
        };
    }

    public CommandExecutor announcementCommand() {
        return (sender, cmd, label, args) -> {
            if (!sender.hasPermission("blazepvp.announcement") && !sender.hasPermission("blazepvp.admin")) {
                sender.sendMessage(configManager.getMessage("no-permission", "&cNo permission."));
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage(ConfigManager.color("&eUsage: /" + label + " <message>"));
                return true;
            }
            String message = ConfigManager.color(String.join(" ", args));
            String prefix = configManager.getMessage("stats.announcement-prefix", "&4&lANNOUNCEMENT");
            String chat = configManager.getMessage("stats.announcement-chat", "&4&lANNOUNCEMENT &8» &f%message%")
                    .replace("%message%", message);
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online != null && online.isOnline()) {
                    online.sendMessage(chat);
                    online.sendTitle(prefix, message, 10, 70, 20);
                    online.playSound(online.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.0f);
                }
            }
            sender.sendMessage(configManager.getMessage("stats.announcement-sent", "%prefix%&aAnnouncement sent to %count% players.")
                    .replace("%count%", String.valueOf(Bukkit.getOnlinePlayers().size())));
            return true;
        };
    }
          }
                                 
