package com.ayush.blazepvp.pvp;

import com.ayush.blazepvp.BlazePvpPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.File;
import java.util.*;

public class KitManager {
    public static class Kit {
        public String name;
        public String category; // duel, ffa, party
        public ItemStack[] contents = new ItemStack[36];
        public ItemStack[] armor = new ItemStack[4];
        public ItemStack offhand;
    }

    private final BlazePvpPlugin plugin;
    private final Map<String, Kit> kits = new HashMap<>();
    private final File file;

    public KitManager(BlazePvpPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "kits.yml");
        load();
        // default kit
        if (!kits.containsKey("default")) {
            Kit k = new Kit(); k.name = "default"; k.category = "duel";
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

    public void apply(Kit k, org.bukkit.entity.Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setContents(k.contents.clone());
        inv.setArmorContents(k.armor.clone());
        inv.setItemInOffHand(k.offhand);
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        for (String key : c.getKeys(false)) {
            Kit k = new Kit();
            k.name = key;
            k.category = c.getString(key + ".category", "duel");
            List<?> cont = c.getList(key + ".contents");
            if (cont != null) {
                for (int i = 0; i < cont.size() && i < 36; i++) {
                    Object o = cont.get(i);
                    if (o instanceof ItemStack) k.contents[i] = (ItemStack) o;
                }
            }
            kits.put(k.name, k);
        }
    }

    public void save() {
        YamlConfiguration c = new YamlConfiguration();
        for (Kit k : kits.values()) {
            c.set(k.name + ".category", k.category);
            c.set(k.name + ".contents", Arrays.asList(k.contents));
            c.set(k.name + ".armor", Arrays.asList(k.armor));
            c.set(k.name + ".offhand", k.offhand);
        }
        try { c.save(file); } catch (Exception e) { plugin.getLogger().warning(e.getMessage()); }
    }
}