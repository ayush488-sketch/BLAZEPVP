package com.ayush.blazepvp.lifesteal;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.antialt.SuspicionManager;
import com.ayush.blazepvp.config.ConfigManager;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The heart economy: hearts per player, heart items, death handling,
 * elimination bans and the anti-farm / anti-alt limits.
 */
public class LifeStealManager {

    private final BlazePvpPlugin plugin;
    private final ConfigManager configManager;
    private final File dataFile;
    private FileConfiguration data;

    private final Map<UUID, Integer> hearts = new ConcurrentHashMap<>();
    private final Set<UUID> eliminated = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> banUntil = new ConcurrentHashMap<>();
    private final Map<String, Long> pairCooldowns = new ConcurrentHashMap<>();
    private final Map<String, Integer> pairDaily = new ConcurrentHashMap<>();
    private final Map<String, Integer> globalDaily = new ConcurrentHashMap<>();
    private final Map<String, Integer> ipDaily = new ConcurrentHashMap<>();
    private final Map<UUID, Long> withdrawCooldowns = new ConcurrentHashMap<>();

    private final NamespacedKey heartItemKey;
    private SuspicionManager suspicion;
    private boolean saveQueued;

    public LifeStealManager(BlazePvpPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.heartItemKey = new NamespacedKey(plugin, "lifesteal_heart");
        this.dataFile = new File(plugin.getDataFolder(), "lifesteal-data.yml");
        load();
    }

    public void setSuspicionManager(SuspicionManager suspicion) {
        this.suspicion = suspicion;
    }

    // ------------------------------------------------------------------
    // Settings
    // ------------------------------------------------------------------
    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    private String path(String key) {
        return "lifesteal." + key;
    }

    private int i(String key, int def) {
        return cfg().getInt(path(key), def);
    }

    private boolean b(String key, boolean def) {
        return cfg().getBoolean(path(key), def);
    }

    public boolean isEnabled() {
        return b("enabled", true);
    }

    public int getStartingHearts() { return Math.max(1, i("hearts.starting", 10)); }
    public int getMaxHearts() { return Math.max(1, i("hearts.max", 30)); }
    public int getMinHearts() { return Math.max(0, i("hearts.min", 1)); }
    public int getKillGain() { return i("hearts.kill-gain", 1); }
    public int getDeathLoss() { return i("hearts.death-loss", 1); }
    public int getEnvLoss() { return i("hearts.environmental-loss", 1); }
    public String getHeartMaterialName() { return cfg().getString(path("heart-item.material"), "CLOCK"); }
    public String getBanScreen() { return cfg().getString(path("elimination.ban-screen"), ""); }

    // ------------------------------------------------------------------
    // Heart values
    // ------------------------------------------------------------------
    public int getHearts(UUID uuid) {
        return hearts.getOrDefault(uuid, getStartingHearts());
    }

    public boolean isEliminated(UUID uuid) {
        return eliminated.contains(uuid);
    }

    public long getBanUntil(UUID uuid) {
        return banUntil.getOrDefault(uuid, 0L);
    }

    public void setHearts(UUID uuid, int amount) {
        int clamped = Math.max(0, Math.min(getMaxHearts(), amount));
        hearts.put(uuid, clamped);
        scheduleSave();
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            applyHealth(online);
        }
    }

    public void addHearts(UUID uuid, int amount) {
        setHearts(uuid, getHearts(uuid) + amount);
    }

    public void removeHearts(UUID uuid, int amount) {
        setHearts(uuid, getHearts(uuid) - amount);
    }

    /** Applies the heart count to the real max health of a player. */
    public void applyHealth(Player player) {
        if (!b("hearts.apply-to-health", true)) {
            return;
        }
        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        if (attribute == null) {
            return;
        }
        double target = Math.max(2.0, getHearts(player.getUniqueId()) * 2.0);
        attribute.setBaseValue(Math.min(target, 1024.0));
        if (player.getHealth() > attribute.getValue()) {
            player.setHealth(attribute.getValue());
        }
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------
    public void load() {
        if (!dataFile.exists()) {
            File parent = dataFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            try {
                dataFile.createNewFile();
            } catch (IOException ignored) {
            }
        }
        data = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection section = data.getConfigurationSection("players");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                hearts.put(uuid, section.getInt(key + ".hearts", getStartingHearts()));
                if (section.getBoolean(key + ".eliminated", false)) {
                    eliminated.add(uuid);
                }
                long until = section.getLong(key + ".ban-until", 0L);
                if (until > 0) {
                    banUntil.put(uuid, until);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public void save() {
        if (data == null) {
            data = new YamlConfiguration();
        }
        data.set("players", null);
        for (Map.Entry<UUID, Integer> entry : hearts.entrySet()) {
            String base = "players." + entry.getKey();
            data.set(base + ".hearts", entry.getValue());
            data.set(base + ".eliminated", eliminated.contains(entry.getKey()));
            long until = banUntil.getOrDefault(entry.getKey(), 0L);
            if (until > 0) {
                data.set(base + ".ban-until", until);
            }
        }
        try {
            data.save(dataFile);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save lifesteal data: " + exception.getMessage());
        }
    }

    /** Saves shortly after a change, so many quick changes cost one write. */
    private void scheduleSave() {
        if (saveQueued) {
            return;
        }
        saveQueued = true;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            saveQueued = false;
            save();
        }, 20L);
    }

    // ------------------------------------------------------------------
    // Worlds
    // ------------------------------------------------------------------
    public List<String> noLossWorlds() {
        List<String> list = cfg().getStringList(path("worlds.no-loss"));
        return list == null ? List.of() : list;
    }

    public List<String> instantElimWorlds() {
        List<String> list = cfg().getStringList(path("worlds.instant-eliminate"));
        return list == null ? List.of() : list;
    }

    // ------------------------------------------------------------------
    // Anti farm / anti alt
    // ------------------------------------------------------------------
    private String today() {
        return LocalDate.now(ZoneId.systemDefault()).toString();
    }

    private String pairKey(UUID killer, UUID victim) {
        return killer + ":" + victim;
    }

    private String ipOf(Player player) {
        if (player.getAddress() == null || player.getAddress().getAddress() == null) {
            return "unknown";
        }
        return player.getAddress().getAddress().getHostAddress();
    }

    public boolean sameIp(Player a, Player b) {
        String ipA = ipOf(a);
        return !"unknown".equals(ipA) && ipA.equals(ipOf(b));
    }

    /** True when the killer may gain a heart from this victim. */
    public boolean canTransfer(Player killer, Player victim) {
        if (!isEnabled()) {
            return false;
        }
        String reason = null;
        if (b("anti-farm.same-ip-block", true) && sameIp(killer, victim)) {
            reason = "same-ip-kill";
        }
        int minPlay = i("anti-farm.min-victim-playtime-minutes", 10);
        long playedMinutes = victim.getStatistic(org.bukkit.Statistic.PLAY_ONE_MINUTE) / 1200L;
        if (reason == null && playedMinutes < minPlay) {
            reason = "low-playtime-victim";
        }
        String pair = pairKey(killer.getUniqueId(), victim.getUniqueId());
        int cooldown = i("anti-farm.pair-cooldown-seconds", 300);
        Long last = pairCooldowns.get(pair);
        if (reason == null && last != null && (System.currentTimeMillis() - last) / 1000L < cooldown) {
            reason = "pair-cooldown";
        }
        int pairLimit = i("anti-farm.pair-daily-limit", 3);
        if (reason == null && pairDaily.getOrDefault(pair + ":" + today(), 0) >= pairLimit) {
            reason = "pair-daily-limit";
        }
        int globalCap = i("anti-farm.global-daily-cap", 10);
        String globalKey = killer.getUniqueId() + ":" + today();
        if (reason == null && globalDaily.getOrDefault(globalKey, 0) >= globalCap) {
            reason = "daily-cap";
        }
        int ipCap = i("anti-alt.per-ip-daily-cap", 10);
        String ipKey = ipOf(killer) + ":" + today();
        if (reason == null && ipCap > 0 && ipDaily.getOrDefault(ipKey, 0) >= ipCap) {
            reason = "per-ip-daily-cap";
        }
        if (reason == null) {
            return true;
        }
        if (suspicion != null && b("anti-alt.enabled", true)) {
            suspicion.flag(killer, "blocked heart gain (" + reason + ")");
        }
        return false;
    }

    public void recordTransfer(Player killer, Player victim) {
        String pair = pairKey(killer.getUniqueId(), victim.getUniqueId());
        pairCooldowns.put(pair, System.currentTimeMillis());
        pairDaily.merge(pair + ":" + today(), 1, Integer::sum);
        globalDaily.merge(killer.getUniqueId() + ":" + today(), 1, Integer::sum);
        ipDaily.merge(ipOf(killer) + ":" + today(), 1, Integer::sum);
    }

    // ------------------------------------------------------------------
    // Death
    // ------------------------------------------------------------------
    public void handlePlayerDeath(Player victim, Player killer) {
        if (!isEnabled()) {
            return;
        }
        String world = victim.getWorld().getName();
        if (instantElimWorlds().contains(world)) {
            dropHearts(victim.getLocation());
            eliminate(victim.getUniqueId(), "You died in an elimination world.");
            return;
        }
        if (noLossWorlds().contains(world)) {
            return;
        }

        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            boolean transfer = canTransfer(killer, victim);
            if (transfer) {
                int loss = Math.min(getDeathLoss(), getHearts(victim.getUniqueId()));
                removeHearts(victim.getUniqueId(), loss);
                addHearts(killer.getUniqueId(), getKillGain());
                recordTransfer(killer, victim);
                send(victim, "lifesteal.lost-heart", "&cYou lost %amount% heart(s).", "%amount%", String.valueOf(loss));
                send(killer, "lifesteal.killed-heart", "&aYou gained %amount% heart(s).", "%amount%", String.valueOf(getKillGain()));
            } else {
                send(killer, "lifesteal.no-gain", "&7You gain no hearts from this kill (anti farm).");
            }
        } else if (getEnvLoss() > 0) {
            int loss = Math.min(getEnvLoss(), getHearts(victim.getUniqueId()));
            removeHearts(victim.getUniqueId(), loss);
            send(victim, "lifesteal.lost-heart", "&cYou lost %amount% heart(s).", "%amount%", String.valueOf(loss));
        }

        dropHearts(victim.getLocation());

        if (getHearts(victim.getUniqueId()) <= 0) {
            eliminate(victim.getUniqueId(), "No hearts left.");
        }
    }

    /** Drops heart items on the ground. */
    public void dropHearts(Location location) {
        int amount = i("hearts.drop-on-death", 1);
        if (amount <= 0 || location.getWorld() == null) {
            return;
        }
        location.getWorld().dropItemNaturally(location, createHeartItem(amount));
    }

    public void dropHearts(Player player, int amount) {
        if (amount <= 0) {
            return;
        }
        player.getWorld().dropItemNaturally(player.getLocation(), createHeartItem(amount));
    }

    // ------------------------------------------------------------------
    // Elimination and bans
    // ------------------------------------------------------------------
    public void eliminate(UUID uuid, String plainReason) {
        eliminated.add(uuid);
        hearts.put(uuid, 0);
        long minutes = i("elimination.ban-duration-minutes", 2880);
        long until = minutes > 0 ? System.currentTimeMillis() + minutes * 60_000L : 0L;
        if (until > 0) {
            banUntil.put(uuid, until);
        }
        String mode = cfg().getString(path("elimination.mode"), "ban");
        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        String name = offline.getName() == null ? uuid.toString() : offline.getName();

        if ("ban".equalsIgnoreCase(mode)) {
            String screen = buildBanScreen(name, plainReason, minutes);
            Date expiry = until > 0 ? new Date(until) : null;
            Bukkit.getBanList(BanList.Type.NAME).addBan(name, screen, expiry, "BLAZELIFESTEAL");
            Player online = offline.getPlayer();
            if (online != null) {
                online.kick(net.kyori.adventure.text.Component.text(screen));
            }
        } else if ("kick".equalsIgnoreCase(mode)) {
            Player online = offline.getPlayer();
            if (online != null) {
                online.kick(net.kyori.adventure.text.Component.text(
                        ConfigManager.color(buildBanScreen(name, plainReason, minutes))));
            }
        } else if ("spectator".equalsIgnoreCase(mode)) {
            Player online = offline.getPlayer();
            if (online != null) {
                online.setGameMode(org.bukkit.GameMode.SPECTATOR);
            }
        }

        if (suspicion != null) {
            suspicion.flag(offline, "eliminated: " + plainReason);
        }
        scheduleSave();
    }

    public String buildBanScreen(String name, String plainReason, long minutes) {
        String template = getBanScreen();
        if (template == null || template.isBlank()) {
            template = "YOU'RE BANNED FROM BLAZESMP\nUSERNAME: %player%\nREASON: %reason%\nDURATION: %duration%\nBANNED ON: %date%";
        }
        String duration;
        if (minutes <= 0) {
            duration = "PERMANENT";
        } else if (minutes % 1440 == 0) {
            duration = (minutes / 1440) + " day(s)";
        } else if (minutes % 60 == 0) {
            duration = (minutes / 60) + " hour(s)";
        } else {
            duration = minutes + " minute(s)";
        }
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        return template
                .replace("%player%", name)
                .replace("%reason%", plainReason == null ? "No hearts left" : plainReason)
                .replace("%duration%", duration)
                .replace("%date%", date)
                .replace("\\n", "\n");
    }

    /** Restores a player who served the ban: unban, starting hearts. */
    public boolean restoreAfterBan(Player player) {
        UUID uuid = player.getUniqueId();
        if (!eliminated.contains(uuid)) {
            return false;
        }
        long until = getBanUntil(uuid);
        if (until > System.currentTimeMillis()) {
            return false;
        }
        Bukkit.getBanList(BanList.Type.NAME).pardon(player.getName());
        eliminated.remove(uuid);
        banUntil.remove(uuid);
        setHearts(uuid, i("elimination.restore-hearts", getStartingHearts()));
        applyHealth(player);
        scheduleSave();
        return true;
    }

    public String statusLine(OfflinePlayer target) {
        UUID uuid = target.getUniqueId();
        StringBuilder builder = new StringBuilder();
        builder.append("&e").append(target.getName() == null ? uuid : target.getName());
        builder.append(" &7| &cHearts: &f").append(getHearts(uuid));
        builder.append(" &7| &cEliminated: &f").append(isEliminated(uuid));
        long until = getBanUntil(uuid);
        if (until > 0) {
            long left = until - System.currentTimeMillis();
            builder.append(" &7| &cBan: &f").append(left > 0 ? formatDuration(left) + " left" : "expired");
            builder.append(" &7(").append(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
                    .format(new Date(until).toInstant().atZone(ZoneId.systemDefault()))).append(")");
        } else {
            builder.append(" &7| &cBan: &fno");
        }
        return ConfigManager.color(builder.toString());
    }

    private String formatDuration(long millis) {
        long minutes = millis / 60_000L;
        if (minutes >= 1440) {
            return (minutes / 1440) + "d " + ((minutes % 1440) / 60) + "h";
        }
        if (minutes >= 60) {
            return (minutes / 60) + "h " + (minutes % 60) + "m";
        }
        return minutes + "m";
    }

    public void revive(OfflinePlayer target) {
        UUID uuid = target.getUniqueId();
        eliminated.remove(uuid);
        banUntil.remove(uuid);
        if (target.getName() != null) {
            Bukkit.getBanList(BanList.Type.NAME).pardon(target.getName());
        }
        int amount = i("revive.hearts", getStartingHearts());
        hearts.put(uuid, Math.max(1, Math.min(getMaxHearts(), amount)));
        scheduleSave();
        Player online = target.getPlayer();
        if (online != null) {
            online.setGameMode(org.bukkit.GameMode.SURVIVAL);
            offlineApplyHealth(online);
            send(online, "lifesteal.revived", "&aYou have been revived with %amount% hearts.",
                    "%amount%", String.valueOf(amount));
        }
        Bukkit.broadcastMessage(configManager.getMessage("lifesteal.revived-broadcast",
                "&a&l%player% &r&ahas been revived!").replace("%player%",
                target.getName() == null ? uuid.toString() : target.getName()));
    }

    private void offlineApplyHealth(Player player) {
        applyHealth(player);
    }

    public List<UUID> eliminatedPlayers() {
        List<UUID> list = new ArrayList<>(eliminated);
        list.sort(Comparator.comparing(uuid -> {
            String name = Bukkit.getOfflinePlayer(uuid).getName();
            return name == null ? "" : name.toLowerCase();
        }));
        return list;
    }

    // ------------------------------------------------------------------
    // Heart item
    // ------------------------------------------------------------------
    public Material resolveHeartMaterial() {
        Material material = Material.matchMaterial(getHeartMaterialName());
        return material == null ? Material.CLOCK : material;
    }

    public ItemStack createHeartItem(int amount) {
        Material material = resolveHeartMaterial();
        ItemStack item = new ItemStack(material, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ConfigManager.color(cfg().getString(path("heart-item.name"), "&c&lHeart")));
            List<String> lore = new ArrayList<>();
            for (String line : cfg().getStringList(path("heart-item.lore"))) {
                lore.add(ConfigManager.color(line));
            }
            meta.setLore(lore);
            if (cfg().getBoolean(path("heart-item.glow"), true)) {
                meta.addEnchant(org.bukkit.enchantments.Enchantment.LUCK_OF_THE_SEA, 1, true);
                meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
            }
            meta.getPersistentDataContainer().set(heartItemKey, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isHeartItem(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return false;
        }
        Byte value = stack.getItemMeta().getPersistentDataContainer().get(heartItemKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    public boolean useHeartItem(Player player, ItemStack item) {
        if (!isHeartItem(item)) {
            return false;
        }
        boolean all = cfg().getBoolean(path("heart-item.use-all-at-once"), true);
        int offered = all ? item.getAmount() : 1;
        int room = getMaxHearts() - getHearts(player.getUniqueId());
        if (room <= 0) {
            send(player, "lifesteal.at-max", "&cYou are at the max of %max% hearts.", "%max%", String.valueOf(getMaxHearts()));
            return false;
        }
        int gained = Math.min(offered, room);
        addHearts(player.getUniqueId(), gained);
        item.setAmount(item.getAmount() - gained);

        if (cfg().getBoolean(path("heart-item.totem-animation"), true)) {
            try {
                player.playEffect(org.bukkit.EntityEffect.TOTEM_RESURRECT);
            } catch (Throwable ignored) {
            }
        }
        String soundName = cfg().getString(path("heart-item.sound"), "ITEM_TOTEM_USE");
        try {
            org.bukkit.Sound sound = org.bukkit.Sound.valueOf(soundName == null ? "ITEM_TOTEM_USE" : soundName.toUpperCase());
            player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
        } catch (IllegalArgumentException ignored) {
        }
        String message = configManager.getMessage("lifesteal.heart-gain",
                "&a&lCONGRATULATIONS, %player%\\n&aYou got %amount% heart(s)!");
        for (String line : message.split("\\n")) {
            player.sendMessage(line.replace("%player%", player.getName()).replace("%amount%", String.valueOf(gained)));
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Withdraw
    // ------------------------------------------------------------------
    public boolean withdraw(Player player) {
        if (!b("withdraw.enabled", true)) {
            send(player, "lifesteal.withdraw-disabled", "&cWithdrawing hearts is disabled.");
            return false;
        }
        Long until = withdrawCooldowns.get(player.getUniqueId());
        if (until != null && System.currentTimeMillis() < until) {
            long seconds = (until - System.currentTimeMillis()) / 1000L + 1;
            send(player, "lifesteal.withdraw-cooldown", "&cWait %seconds%s before withdrawing again.",
                    "%seconds%", String.valueOf(seconds));
            return false;
        }
        int current = getHearts(player.getUniqueId());
        int floor = Math.max(getMinHearts(), i("withdraw.min-hearts", 1));
        if (current - 1 < floor) {
            send(player, "lifesteal.withdraw-min", "&cYou cannot withdraw below %min% hearts.",
                    "%min%", String.valueOf(floor));
            return false;
        }
        removeHearts(player.getUniqueId(), 1);
        int stackSize = Math.max(1, i("withdraw.items-per-withdraw", 1));
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(createHeartItem(stackSize));
        for (ItemStack extra : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), extra);
        }
        withdrawCooldowns.put(player.getUniqueId(), System.currentTimeMillis()
                + i("withdraw.cooldown-seconds", 10) * 1000L);
        send(player, "lifesteal.withdraw-success", "&aYou withdrew %amount% heart(s).",
                "%amount%", String.valueOf(stackSize));
        return true;
    }

    // ------------------------------------------------------------------
    // Admin helpers
    // ------------------------------------------------------------------
    public void setMaxHeartLimit(int amount) {
        int limit = Math.max(1, Math.min(1024, amount));
        plugin.getConfig().set(path("hearts.max"), limit);
        plugin.saveConfig();
    }

    public boolean setHeartItemMaterial(String materialName) {
        Material material = Material.matchMaterial(materialName);
        if (material == null || !material.isItem()) {
            return false;
        }
        plugin.getConfig().set(path("heart-item.material"), material.name());
        plugin.saveConfig();
        return true;
    }

    public List<Map.Entry<UUID, Integer>> leaderboard() {
        List<Map.Entry<UUID, Integer>> list = new ArrayList<>(hearts.entrySet());
        list.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        int size = i("leaderboard.size", 10);
        if (list.size() > size) {
            list = list.subList(0, size);
        }
        return list;
    }

    // ------------------------------------------------------------------
    // Messages
    // ------------------------------------------------------------------
    public void send(Player player, String key, String fallback, String... replacements) {
        String message = configManager.getMessage(key, fallback);
        for (int index = 0; index + 1 < replacements.length; index += 2) {
            message = message.replace(replacements[index], replacements[index + 1]);
        }
        for (String line : message.split("\\n")) {
            player.sendMessage(line);
        }
    }

    public void shutdown() {
        save();
    }
}
