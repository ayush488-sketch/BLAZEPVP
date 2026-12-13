package com.ayush.blazepvp.lifesteal;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class LifeStealCommand implements CommandExecutor, TabCompleter {

    private final BlazePvpPlugin plugin;
    private final ConfigManager configManager;
    private final LifeStealManager manager;
    private final ReviveBeaconManager beaconManager;

    private static final List<String> ADMIN_SUBCOMMANDS = List.of(
            "setheart", "giveheart", "takeheart", "setmaxhearts", "maxheartlimit",
            "reload", "setheartitem", "status", "revive", "eliminate", "antixray", "givebeacon");
    private static final List<String> PLAYER_SUBCOMMANDS = List.of(
            "hearts", "withdraw", "top", "checkcraft", "help", "version");

    public LifeStealCommand(BlazePvpPlugin plugin, ConfigManager configManager,
                            LifeStealManager manager, ReviveBeaconManager beaconManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.manager = manager;
        this.beaconManager = beaconManager;
    }

    private boolean isAdmin(CommandSender sender) {
        return sender.hasPermission("blazepvp.lifesteal.admin") || sender.isOp()
                || !(sender instanceof Player);
    }

    private void noPermission(CommandSender sender) {
        sender.sendMessage(configManager.getMessage("no-permission", "&cYou do not have permission."));
    }

    private int parseInt(String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException exception) {
            return Integer.MIN_VALUE;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!manager.isEnabled()) {
            sender.sendMessage(ChatColor.RED + "LifeSteal is disabled.");
            return true;
        }
        if (args.length == 0) {
            showHelp(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> showHelp(sender);

            case "hearts", "heart" -> {
                Player target;
                if (args.length >= 2) {
                    target = Bukkit.getPlayerExact(args[1]);
                    if (target == null) {
                        sender.sendMessage(ChatColor.RED + "Player not found online.");
                        return true;
                    }
                } else if (sender instanceof Player player) {
                    target = player;
                } else {
                    sender.sendMessage(ChatColor.RED + "Usage: /ls hearts <player>");
                    return true;
                }
                sender.sendMessage(ChatColor.GOLD + target.getName() + "'s hearts: "
                        + ChatColor.RED + manager.getHearts(target.getUniqueId())
                        + ChatColor.GRAY + " / " + manager.getMaxHearts());
            }

            case "withdraw" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(ChatColor.RED + "Players only.");
                    return true;
                }
                manager.withdraw(player);
            }

            case "top", "leaderboard" -> {
                sender.sendMessage(ChatColor.GOLD + "=== LifeSteal Top ===");
                for (var entry : manager.leaderboard()) {
                    OfflinePlayer offline = Bukkit.getOfflinePlayer(entry.getKey());
                    sender.sendMessage(ChatColor.YELLOW + (offline.getName() == null ? entry.getKey().toString() : offline.getName())
                            + ": " + ChatColor.RED + entry.getValue());
                }
            }

            case "checkcraft" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(ChatColor.RED + "Players only.");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /ls checkcraft REVIVE_BEACON");
                    return true;
                }
                beaconManager.openRecipePreview(player, args[1]);
            }

            case "givebeacon" -> {
                if (!isAdmin(sender)) {
                    noPermission(sender);
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /ls givebeacon <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(ChatColor.RED + "Player not found online.");
                    return true;
                }
                target.getInventory().addItem(beaconManager.createBeaconItem());
                sender.sendMessage(ConfigManager.color("&aGave a Revive Beacon to &e" + target.getName() + "&a."));
            }

            case "version", "ver" -> sender.sendMessage(ConfigManager.color("&6BLAZELIFESTEAL &ev"
                    + plugin.getPluginMeta().getVersion() + " &7(Paper 1.21.11)"));

            case "setheart", "set" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                if (args.length < 3) { sender.sendMessage(ChatColor.RED + "Usage: /ls setheart <player> <amount>"); return true; }
                OfflinePlayer target = resolve(sender, args[1]);
                if (target == null) { return true; }
                int amount = parseInt(args[2]);
                if (amount == Integer.MIN_VALUE) { sender.sendMessage(ChatColor.RED + "Invalid number."); return true; }
                if (amount <= 0) {
                    manager.eliminate(target.getUniqueId(), "Set to 0 hearts by an admin.");
                    sender.sendMessage(ChatColor.GREEN + "Eliminated " + target.getName() + " (0 hearts).");
                    return true;
                }
                manager.setHearts(target.getUniqueId(), amount);
                sender.sendMessage(ChatColor.GREEN + "Set " + target.getName() + " to "
                        + manager.getHearts(target.getUniqueId()) + " hearts.");
            }

            case "giveheart", "add" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                if (args.length < 3) { sender.sendMessage(ChatColor.RED + "Usage: /ls giveheart <player> <amount>"); return true; }
                OfflinePlayer target = resolve(sender, args[1]);
                if (target == null) { return true; }
                int amount = parseInt(args[2]);
                if (amount == Integer.MIN_VALUE) { sender.sendMessage(ChatColor.RED + "Invalid number."); return true; }
                manager.addHearts(target.getUniqueId(), amount);
                sender.sendMessage(ChatColor.GREEN + "Gave " + amount + " hearts to " + target.getName()
                        + ". Now: " + manager.getHearts(target.getUniqueId()) + ".");
            }

            case "takeheart", "remove" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                if (args.length < 3) { sender.sendMessage(ChatColor.RED + "Usage: /ls takeheart <player> <amount>"); return true; }
                OfflinePlayer target = resolve(sender, args[1]);
                if (target == null) { return true; }
                int amount = parseInt(args[2]);
                if (amount == Integer.MIN_VALUE) { sender.sendMessage(ChatColor.RED + "Invalid number."); return true; }
                manager.removeHearts(target.getUniqueId(), amount);
                sender.sendMessage(ChatColor.GREEN + "Removed " + amount + " hearts from " + target.getName()
                        + ". Now: " + manager.getHearts(target.getUniqueId()) + ".");
            }

            case "setmaxhearts" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Usage: /ls setmaxhearts <player>"); return true; }
                OfflinePlayer target = resolve(sender, args[1]);
                if (target == null) { return true; }
                manager.setHearts(target.getUniqueId(), manager.getMaxHearts());
                sender.sendMessage(ChatColor.GREEN + target.getName() + " is now at max hearts ("
                        + manager.getMaxHearts() + ").");
            }

            case "maxheartlimit" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Usage: /ls maxheartlimit <amount>"); return true; }
                int amount = parseInt(args[1]);
                if (amount == Integer.MIN_VALUE || amount < 1) { sender.sendMessage(ChatColor.RED + "Invalid number."); return true; }
                manager.setMaxHeartLimit(amount);
                sender.sendMessage(ChatColor.GREEN + "Max heart limit is now " + manager.getMaxHearts() + ".");
            }

            case "setheartitem" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Usage: /ls setheartitem <MATERIAL>"); return true; }
                if (manager.setHeartItemMaterial(args[1])) {
                    beaconManager.registerRecipe();
                    sender.sendMessage(ChatColor.GREEN + "Heart item is now " + manager.resolveHeartMaterial().name() + ".");
                } else {
                    sender.sendMessage(ChatColor.RED + "Unknown item: " + args[1]);
                }
            }

            case "status" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Usage: /ls status <player>"); return true; }
                OfflinePlayer target = resolve(sender, args[1]);
                if (target == null) { return true; }
                sender.sendMessage(manager.statusLine(target));
            }

            case "revive" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Usage: /ls revive <player>"); return true; }
                OfflinePlayer target = resolve(sender, args[1]);
                if (target == null) { return true; }
                manager.revive(target);
                sender.sendMessage(ChatColor.GREEN + "Revived " + target.getName() + ".");
            }

            case "eliminate" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Usage: /ls eliminate <player>"); return true; }
                OfflinePlayer target = resolve(sender, args[1]);
                if (target == null) { return true; }
                manager.eliminate(target.getUniqueId(), "Eliminated by an admin.");
                sender.sendMessage(ChatColor.GREEN + "Eliminated " + target.getName() + ".");
            }

            case "reload" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                plugin.reloadAll();
                beaconManager.registerRecipe();
                sender.sendMessage(configManager.getMessage("reload-success", "&aReloaded!"));
            }

            case "antixray" -> {
                if (!isAdmin(sender)) { noPermission(sender); return true; }
                boolean on = plugin.getConfig().getBoolean("lifesteal.anti-xray.enabled", true);
                sender.sendMessage(ConfigManager.color("&6Anti-Xray: " + (on ? "&aON" : "&cOFF")
                        + " &7(edit config.yml, then restart the server)"));
            }

            default -> sender.sendMessage(ChatColor.RED + "Unknown subcommand. Use /ls help");
        }
        return true;
    }

    private OfflinePlayer resolve(CommandSender sender, String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null) {
            return cached;
        }
        sender.sendMessage(ChatColor.RED + "Player not found: " + name);
        return null;
    }

    private void showHelp(CommandSender sender) {
        sender.sendMessage(ConfigManager.color("&6&lBLAZELIFESTEAL &7v" + plugin.getPluginMeta().getVersion()));
        sender.sendMessage(ConfigManager.color("&e/ls hearts [player] &7- show hearts"));
        sender.sendMessage(ConfigManager.color("&e/ls withdraw &7- turn 1 heart into an item"));
        sender.sendMessage(ConfigManager.color("&e/ls top &7- heart leaderboard"));
        sender.sendMessage(ConfigManager.color("&e/ls checkcraft REVIVE_BEACON &7- show a crafting recipe"));
        sender.sendMessage(ConfigManager.color("&e/ls help &7- this menu"));
        sender.sendMessage(ConfigManager.color("&e/ls version &7- plugin version"));
        if (isAdmin(sender)) {
            sender.sendMessage(ConfigManager.color("&c&lADMIN"));
            sender.sendMessage(ConfigManager.color("&c/ls setheart <player> <amount>"));
            sender.sendMessage(ConfigManager.color("&c/ls giveheart <player> <amount>"));
            sender.sendMessage(ConfigManager.color("&c/ls takeheart <player> <amount>"));
            sender.sendMessage(ConfigManager.color("&c/ls setmaxhearts <player>"));
            sender.sendMessage(ConfigManager.color("&c/ls maxheartlimit <amount>"));
            sender.sendMessage(ConfigManager.color("&c/ls setheartitem <MATERIAL>"));
            sender.sendMessage(ConfigManager.color("&c/ls status <player>"));
            sender.sendMessage(ConfigManager.color("&c/ls revive <player>"));
            sender.sendMessage(ConfigManager.color("&c/ls eliminate <player>"));
            sender.sendMessage(ConfigManager.color("&c/ls reload"));
            sender.sendMessage(ConfigManager.color("&c/ls antixray"));
            sender.sendMessage(ConfigManager.color("&c/ls givebeacon <player>"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            List<String> base = new ArrayList<>(PLAYER_SUBCOMMANDS);
            base.add("ver");
            if (isAdmin(sender)) {
                base.addAll(ADMIN_SUBCOMMANDS);
                base.addAll(List.of("set", "add", "remove"));
            }
            for (String option : base) {
                if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(option);
                }
            }
            return out;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("checkcraft")) {
                if ("REVIVE_BEACON".startsWith(args[1].toUpperCase(Locale.ROOT))) {
                    out.add("REVIVE_BEACON");
                }
                return out;
            }
            if (sub.equals("setheartitem")) {
                for (org.bukkit.Material material : org.bukkit.Material.values()) {
                    if (material.isItem() && material.name().startsWith(args[1].toUpperCase(Locale.ROOT))) {
                        out.add(material.name());
                        if (out.size() >= 40) {
                            break;
                        }
                    }
                }
                return out;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add(player.getName());
                }
            }
        }
        return out;
    }

    /** Used by placeholders and other modules. */
    public LifeStealManager getManager() {
        return manager;
    }

    /** Kept for older callers. */
    public UUID uuidOf(OfflinePlayer player) {
        return player.getUniqueId();
    }
}
