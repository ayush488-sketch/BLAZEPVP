package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.File;
import java.util.*;

public class KitManager {
    public static class Kit {
        public String name;
        public String category; // duel, ffa, party
        // Pop animation played when a match with this kit starts.
        // Presets: totem, crystal, firework, ender, explosion, smoke, none.
        // Optional overrides: popParticle / popSound (Bukkit enum names).
        public String popAnimation = "totem";
        public String popParticle;
        public String popSound;
        public ItemStack[] contents = new ItemStack[36];
        public ItemStack[] armor = new ItemStack[4];
        public ItemStack offhand;
    }

    private final BlazePvpPlugin plugin;
    private final Map<String, Kit> kits = new HashMap<>();
    // Kit currently given to each player, so it can be removed when they reach spawn.
    private final Map<UUID, Kit> applied = new java.util.concurrent.ConcurrentHashMap<>();
    private final File file;

    public KitManager(BlazePvpPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "kits.yml");
        load();
        // default kit
        if (!kits.containsKey("default")) {
            Kit k = new Kit(); k.name = "default"; k.category = "duel"; k.popAnimation = "totem";
            k.contents[0] = new ItemStack(Material.NETHERITE_SWORD);
            k.contents[1] = new ItemStack(Material.TOTEM_OF_UNDYING);
            k.contents[3] = new ItemStack(Material.FIREWORK_ROCKET);
            // elytra slot 5 (index 5), rockets slot 6, crystal slot 8
            k.contents[5] = new ItemStack(Material.ELYTRA);
            k.contents[6] = new ItemStack(Material.FIREWORK_ROCKET, 64);
            k.contents[8] = new ItemStack(Material.END_CRYSTAL);
            kits.put("default", k);
            save();
        }
    }

    public Kit get(String name) { return kits.get(name); }
    public Collection<Kit> all() { return kits.values(); }
    public Collection<Kit> byCategory(String cat) {
        List<Kit> r = new ArrayList<>();
        for (Kit k : kits.values()) if (cat.equals(k.category)) r.add(k);
        return r;
    }
    public void put(Kit k) { kits.put(k.name, k); save(); }
    public void delete(String name) { kits.remove(name); save(); }

    /**
     * Plays this kit's pop animation for the given player.
     * Edit the kit's `pop-animation` (and optional `pop-particle` / `pop-sound`)
     * in kits.yml to change it. Presets: totem, crystal, firework, ender,
     * explosion, smoke, none.
     */
    public void playPopAnimation(org.bukkit.entity.Player p, Kit k) {
        String anim = (k == null || k.popAnimation == null || k.popAnimation.isEmpty())
                ? "totem" : k.popAnimation.toLowerCase();
        if (k != null && (k.popAnimation == null || k.popAnimation.isEmpty())) {
            anim = (k.name != null && k.name.toLowerCase().contains("crystal")) ? "crystal" : "totem";
        }
        Location loc = p.getLocation().add(0, 1, 0);
        Particle particle = null;
        Sound sound = null;
        if (k != null && k.popParticle != null && !k.popParticle.isEmpty()) {
            try { particle = Particle.valueOf(k.popParticle.toUpperCase()); } catch (IllegalArgumentException ignored) { }
        }
        if (k != null && k.popSound != null && !k.popSound.isEmpty()) {
            try { sound = Sound.valueOf(k.popSound.toUpperCase()); } catch (IllegalArgumentException ignored) { }
        }
        if (particle == null || sound == null) {
            switch (anim) {
                case "crystal" -> { particle = (particle == null) ? Particle.END_ROD : particle; sound = (sound == null) ? Sound.ENTITY_ENDER_DRAGON_GROWL : sound; }
                case "firework" -> { particle = (particle == null) ? Particle.FIREWORK : particle; sound = (sound == null) ? Sound.ENTITY_FIREWORK_ROCKET_BLAST : sound; }
                case "ender" -> { particle = (particle == null) ? Particle.PORTAL : particle; sound = (sound == null) ? Sound.ENTITY_ENDERMAN_TELEPORT : sound; }
                case "explosion" -> { particle = (particle == null) ? Particle.EXPLOSION : particle; sound = (sound == null) ? Sound.ENTITY_GENERIC_EXPLODE : sound; }
                case "smoke" -> { particle = (particle == null) ? Particle.LARGE_SMOKE : particle; sound = (sound == null) ? Sound.BLOCK_FIRE_EXTINGUISH : sound; }
                case "none" -> { particle = null; sound = null; }
                default -> { particle = (particle == null) ? Particle.TOTEM_OF_UNDYING : particle; sound = (sound == null) ? Sound.ITEM_TOTEM_USE : sound; }
            }
        }
        if (particle != null) p.getWorld().spawnParticle(particle, loc, 30, 0.5, 0.5, 0.5, 0.1);
        if (sound != null) p.playSound(p.getLocation(), sound, 1f, 1f);
    }

    public void apply(Kit k, org.bukkit.entity.Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setContents(k.contents.clone());
        inv.setArmorContents(k.armor.clone());
        inv.setItemInOffHand(k.offhand);
        applied.put(p.getUniqueId(), k);
    }

    /** The kit this player last received, or null. */
    public Kit currentKit(UUID uuid) {
        return uuid == null ? null : applied.get(uuid);
    }

    /** Removes the last kit this player received and forgets it. */
    public void removeCurrentKit(org.bukkit.entity.Player p) {
        if (p == null) {
            return;
        }
        Kit k = applied.remove(p.getUniqueId());
        if (k != null) {
            remove(k, p);
        }
    }

    /** Removes only the items of one kit from the player. */
    public void remove(Kit k, org.bukkit.entity.Player p) {
        if (k == null || p == null) {
            return;
        }
        PlayerInventory inv = p.getInventory();
        for (ItemStack it : k.contents) if (it != null) inv.removeItem(it.clone());
        ItemStack[] armor = inv.getArmorContents();
        for (int i = 0; i < 4 && i < k.armor.length; i++) {
            if (k.armor[i] != null && armor[i] != null && armor[i].isSimilar(k.armor[i])) armor[i] = null;
        }
        inv.setArmorContents(armor);
        if (k.offhand != null && inv.getItemInOffHand() != null && inv.getItemInOffHand().isSimilar(k.offhand)) inv.setItemInOffHand(null);
        if (k.offhand != null) inv.removeItem(k.offhand.clone());
        if (k == applied.get(p.getUniqueId())) applied.remove(p.getUniqueId());
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        for (String key : c.getKeys(false)) {
            Kit k = new Kit();
            k.name = key;
            k.category = c.getString(key + ".category", "duel");
            k.popAnimation = c.getString(key + ".pop-animation", null);
            k.popParticle = c.getString(key + ".pop-particle", null);
            k.popSound = c.getString(key + ".pop-sound", null);
            if (k.popAnimation == null || k.popAnimation.isEmpty()) {
                k.popAnimation = key.toLowerCase().contains("crystal") ? "crystal" : "totem";
            }
            List<?> cont = c.getList(key + ".contents");
            if (cont != null) {
                for (int i = 0; i < cont.size() && i < 36; i++) {
                    Object o = cont.get(i);
                    if (o instanceof ItemStack) k.contents[i] = (ItemStack) o;
                }
            }
            List<?> arm = c.getList(key + ".armor");
            if (arm != null) {
                for (int i = 0; i < arm.size() && i < 4; i++) {
                    Object o = arm.get(i);
                    if (o instanceof ItemStack) k.armor[i] = (ItemStack) o;
                }
            }
            ItemStack oh = c.getItemStack(key + ".offhand");
            if (oh != null) k.offhand = oh;
            kits.put(k.name, k);
        }
    }

    public void save() {
        YamlConfiguration c = new YamlConfiguration();
        for (Kit k : kits.values()) {
            c.set(k.name + ".category", k.category);
            c.set(k.name + ".pop-animation", k.popAnimation);
            if (k.popParticle != null) c.set(k.name + ".pop-particle", k.popParticle);
            if (k.popSound != null) c.set(k.name + ".pop-sound", k.popSound);
            c.set(k.name + ".contents", Arrays.asList(k.contents));
            c.set(k.name + ".armor", Arrays.asList(k.armor));
            c.set(k.name + ".offhand", k.offhand);
        }
        try { c.save(file); } catch (Exception e) { plugin.getLogger().warning(e.getMessage()); }
    }
}