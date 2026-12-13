package com.ayush.blazepvp.lifesteal;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Revive Beacon: crafting recipe, ritual bossbar, the revive menu and
 * the recipe preview used by /ls checkcraft.
 */
public class ReviveBeaconManager implements Listener {

    private final BlazePvpPlugin plugin;
    private final ConfigManager configManager;
    private final LifeStealManager lifeSteal;
    private final NamespacedKey beaconKey;
    private final NamespacedKey recipeKey;
    private final Map<Location, Ritual> rituals = new ConcurrentHashMap<>();

    private static final String CRAFT_TITLE = "&8Revive Beacon Recipe";

    public ReviveBeaconManager(BlazePvpPlugin plugin, ConfigManager configManager, LifeStealManager lifeSteal) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.lifeSteal = lifeSteal;
        this.beaconKey = new NamespacedKey(plugin, "revive_beacon");
        this.recipeKey = new NamespacedKey(plugin, "revive_beacon_recipe");
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("lifesteal.revive-beacon.enabled", true);
    }

    private int ritualSeconds() {
        return Math.max(10, plugin.getConfig().getInt("lifesteal.revive-beacon.ritual-seconds", 300));
    }

    // ------------------------------------------------------------------
    // Item and recipe
    // ------------------------------------------------------------------
    public ItemStack createBeaconItem() {
        ItemStack item = new ItemStack(Material.BEACON);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ConfigManager.color("&6&lREVIVE BEACON"));
            List<String> lore = new ArrayList<>();
            lore.add(ConfigManager.color("&7Place on the ground to start a ritual."));
            lore.add(ConfigManager.color("&7After &e" + (ritualSeconds() / 60) + " minutes &7right-click it"));
            lore.add(ConfigManager.color("&7to revive a banned player."));
            lore.add(ConfigManager.color("&8Use /ls checkcraft REVIVE_BEACON for the recipe."));
            meta.setLore(lore);
            meta.getPersistentDataContainer().set(beaconKey, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isBeaconItem(ItemStack stack) {
        if (stack == null || stack.getType() != Material.BEACON || !stack.hasItemMeta()) {
            return false;
        }
        Byte value = stack.getItemMeta().getPersistentDataContainer().get(beaconKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    public void registerRecipe() {
        if (!enabled()) {
            return;
        }
        Bukkit.removeRecipe(recipeKey);
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, createBeaconItem());
        recipe.shape("ABC", "DEF", "GHI");
        recipe.setIngredient('A', new RecipeChoice.ExactChoice(lifeSteal.createHeartItem(1)));
        recipe.setIngredient('B', Material.DIAMOND_BLOCK);
        recipe.setIngredient('C', Material.GOLD_BLOCK);
        recipe.setIngredient('D', Material.OBSIDIAN);
        recipe.setIngredient('E', Material.BEACON);
        recipe.setIngredient('F', Material.OBSIDIAN);
        recipe.setIngredient('G', Material.DIAMOND_BLOCK);
        recipe.setIngredient('H', Material.ENCHANTING_TABLE);
        recipe.setIngredient('I', Material.DIAMOND_BLOCK);
        Bukkit.addRecipe(recipe);
    }

    public void unregisterRecipe() {
        Bukkit.removeRecipe(recipeKey);
    }

    // ------------------------------------------------------------------
    // Recipe preview
    // ------------------------------------------------------------------
    public void openRecipePreview(Player player, String itemName) {
        if (itemName == null || !itemName.equalsIgnoreCase("REVIVE_BEACON")) {
            player.sendMessage(ConfigManager.color("&cUnknown craftable item. Use &e/ls checkcraft REVIVE_BEACON"));
            return;
        }
        RecipeHolder holder = new RecipeHolder();
        Inventory inventory = Bukkit.createInventory(holder, 45, ConfigManager.color(CRAFT_TITLE));
        holder.inventory = inventory;

        ItemStack filler = named(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int slot = 0; slot < 45; slot++) {
            inventory.setItem(slot, filler);
        }

        inventory.setItem(10, lifeSteal.createHeartItem(1));
        inventory.setItem(11, named(Material.DIAMOND_BLOCK, "&bDiamond Block", List.of()));
        inventory.setItem(12, named(Material.GOLD_BLOCK, "&6Gold Block", List.of()));
        inventory.setItem(19, named(Material.OBSIDIAN, "&5Obsidian", List.of()));
        inventory.setItem(20, named(Material.BEACON, "&eBeacon", List.of()));
        inventory.setItem(21, named(Material.OBSIDIAN, "&5Obsidian", List.of()));
        inventory.setItem(28, named(Material.DIAMOND_BLOCK, "&bDiamond Block", List.of()));
        inventory.setItem(29, named(Material.ENCHANTING_TABLE, "&5Enchanting Table", List.of()));
        inventory.setItem(30, named(Material.DIAMOND_BLOCK, "&bDiamond Block", List.of()));

        List<String> info = List.of(
                ConfigManager.color("&6&lREVIVE BEACON"),
                ConfigManager.color("&7Place it on the ground to start a ritual."),
                ConfigManager.color("&7The ritual takes &e" + (ritualSeconds() / 60) + " minutes&7."),
                ConfigManager.color("&7Then right-click the beacon and pick"),
                ConfigManager.color("&7a banned player to revive."),
                "",
                ConfigManager.color("&7Recipe is craftable in a crafting table.")
        );
        ItemStack display = named(Material.BEACON, "&6&lREVIVE BEACON", info);
        inventory.setItem(24, display);
        inventory.setItem(40, named(Material.BARRIER, "&cClose", List.of()));
        player.openInventory(inventory);
    }

    private ItemStack named(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ConfigManager.color(name));
            List<String> colored = new ArrayList<>();
            for (String line : lore) {
                colored.add(ConfigManager.color(line));
            }
            meta.setLore(colored);
            item.setItemMeta(meta);
        }
        return item;
    }

    // ------------------------------------------------------------------
    // Ritual
    // ------------------------------------------------------------------
    private static final class Ritual {
        BossBar bar;
        long readyAt;
        UUID owner;
        int taskId = -1;
        boolean ready;
    }

    private static final class RecipeHolder implements InventoryHolder {
        Inventory inventory;
        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static final class RitualHolder implements InventoryHolder {
        Inventory inventory;
        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        if (!enabled() || !isBeaconItem(event.getItemInHand())) {
            return;
        }
        startRitual(event.getPlayer(), event.getBlockPlaced());
    }

    private void startRitual(Player owner, Block block) {
        Location location = block.getLocation();
        if (rituals.containsKey(location)) {
            owner.sendMessage(ConfigManager.color("&cA ritual already runs here."));
            return;
        }
        Ritual ritual = new Ritual();
        ritual.owner = owner.getUniqueId();
        ritual.readyAt = System.currentTimeMillis() + ritualSeconds() * 1000L;
        ritual.bar = Bukkit.createBossBar(ConfigManager.color("&6&lREVIVE RITUAL &7- &e" + format(ritualSeconds())),
                BarColor.YELLOW, BarStyle.SOLID);
        for (Player online : Bukkit.getOnlinePlayers()) {
            ritual.bar.addPlayer(online);
        }
        rituals.put(location, ritual);

        Bukkit.broadcastMessage(configManager.getMessage("lifesteal.revive-ritual-start",
                "&6&lA REVIVE BEACON RITUAL HAS BEEN STARTED!")
                .replace("%player%", owner.getName())
                .replace("%radius%", "20"));

        long total = ritualSeconds() * 20L;
        ritual.taskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long left = ritual.readyAt - System.currentTimeMillis();
            if (left <= 0) {
                ritual.ready = true;
                ritual.bar.setColor(BarColor.GREEN);
                ritual.bar.setTitle(ConfigManager.color("&a&lREVIVE RITUAL READY"));
                ritual.bar.setProgress(1.0);
                Bukkit.getScheduler().cancelTask(ritual.taskId);
                Bukkit.broadcastMessage(configManager.getMessage("lifesteal.revive-ritual-ready",
                        "&aThe revive beacon is ready! Right-click it to revive a player."));
                return;
            }
            ritual.bar.setProgress(Math.max(0.0, Math.min(1.0, (double) left / (total * 50L))));
            ritual.bar.setTitle(ConfigManager.color("&6&lREVIVE RITUAL &7- &e" + format(left / 1000L)));
        }, 20L, 20L).getTaskId();
    }

    private String format(long seconds) {
        long minutes = seconds / 60;
        long rest = seconds % 60;
        return String.format("%02d:%02d", minutes, rest);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Ritual ritual = rituals.get(event.getBlock().getLocation());
        if (ritual != null) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(ConfigManager.color("&cYou cannot break a running revive beacon."));
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block.getType() != Material.BEACON) {
            return;
        }
        Ritual ritual = rituals.get(block.getLocation());
        if (ritual == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!ritual.ready) {
            long left = Math.max(0, ritual.readyAt - System.currentTimeMillis()) / 1000L;
            player.sendMessage(ConfigManager.color("&eRitual not ready. &7" + format(left) + " left."));
            return;
        }
        openReviveMenu(player, block.getLocation());
    }

    private void openReviveMenu(Player player, Location location) {
        List<UUID> banned = lifeSteal.eliminatedPlayers();
        if (banned.isEmpty()) {
            player.sendMessage(configManager.getMessage("lifesteal.revive-none",
                    "&cNo eliminated players to revive."));
            return;
        }
        RitualHolder holder = new RitualHolder();
        int rows = Math.min(6, Math.max(1, (banned.size() + 8) / 9));
        Inventory inventory = Bukkit.createInventory(holder, rows * 9,
                ConfigManager.color("&8&lREVIVE A PLAYER"));
        holder.inventory = inventory;

        for (int index = 0; index < banned.size() && index < rows * 9; index++) {
            UUID uuid = banned.get(index);
            OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            ItemMeta meta = head.getItemMeta();
            if (meta instanceof SkullMeta skullMeta) {
                skullMeta.setOwningPlayer(offline);
                skullMeta.setDisplayName(ConfigManager.color("&e" + (offline.getName() == null ? uuid : offline.getName())));
                List<String> lore = new ArrayList<>();
                lore.add(ConfigManager.color("&7Hearts: &c" + lifeSteal.getHearts(uuid)));
                lore.add(ConfigManager.color("&7Banned for no hearts"));
                lore.add("");
                lore.add(ConfigManager.color("&aClick to revive this player."));
                skullMeta.setLore(lore);
                head.setItemMeta(skullMeta);
            }
            inventory.setItem(index, head);
        }

        player.openInventory(inventory);
        player.setMetadata("revive_beacon_location", new org.bukkit.metadata.FixedMetadataValue(plugin, location));
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RitualHolder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() != Material.PLAYER_HEAD) {
            return;
        }
        if (!(clicked.getItemMeta() instanceof SkullMeta skullMeta)) {
            return;
        }
        OfflinePlayer target = skullMeta.getOwningPlayer();
        if (target == null) {
            return;
        }
        player.closeInventory();

        Location location = null;
        if (player.hasMetadata("revive_beacon_location")) {
            Object value = player.getMetadata("revive_beacon_location").get(0).value();
            if (value instanceof Location loc) {
                location = loc;
            }
            player.removeMetadata("revive_beacon_location", plugin);
        }

        if (location != null) {
            Ritual ritual = rituals.remove(location);
            if (ritual != null) {
                if (ritual.taskId != -1) {
                    Bukkit.getScheduler().cancelTask(ritual.taskId);
                }
                ritual.bar.removeAll();
                location.getBlock().setType(Material.AIR);
            }
        }
        lifeSteal.revive(target);
    }

    public void shutdown() {
        for (Ritual ritual : rituals.values()) {
            if (ritual.taskId != -1) {
                Bukkit.getScheduler().cancelTask(ritual.taskId);
            }
            ritual.bar.removeAll();
        }
        rituals.clear();
    }
}
