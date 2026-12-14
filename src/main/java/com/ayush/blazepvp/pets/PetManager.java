package com.ayush.blazepvp.pets;

import com.ayush.blazepvp.BlazePvpPlugin;
import com.ayush.blazepvp.config.ConfigManager;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** /pet <mob> for operators. Only the owner can ride the pet. */
public final class PetManager implements CommandExecutor, Listener {

    private final BlazePvpPlugin plugin;
    private final ConfigManager configManager;
    private final NamespacedKey ownerKey;
    // Every pet that is alive right now: pet entity -> owner.
    private final Map<UUID, UUID> livePets = new ConcurrentHashMap<>();

    public PetManager(BlazePvpPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.ownerKey = new NamespacedKey(plugin, "pet_owner");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(configManager.getMessage("player-only", "&cOnly players can use this command."));
            return true;
        }
        if (!player.isOp() && !player.hasPermission("blazepvp.admin")) {
            player.sendMessage(configManager.getMessage("no-permission", "&cYou do not have permission."));
            return true;
        }
        if (args.length < 1) {
            player.sendMessage(configManager.getMessage("pet.usage", "&eUsage: /pet <mob>"));
            return true;
        }
        EntityType type;
        try {
            type = EntityType.valueOf(args[0].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            player.sendMessage(configManager.getMessage("pet.unknown", "&cUnknown mob: &f%mob%")
                    .replace("%mob%", args[0]));
            return true;
        }
        if (!type.isSpawnable() || type.getEntityClass() == null
                || !LivingEntity.class.isAssignableFrom(type.getEntityClass())
                || type == EntityType.PLAYER || type == EntityType.ENDER_DRAGON || type == EntityType.WITHER) {
            player.sendMessage(configManager.getMessage("pet.cannot-spawn", "&cYou cannot use that mob as a pet."));
            return true;
        }
        Entity spawned = player.getWorld().spawnEntity(player.getLocation(), type);
        if (!(spawned instanceof LivingEntity living)) {
            spawned.remove();
            player.sendMessage(configManager.getMessage("pet.cannot-spawn", "&cYou cannot use that mob as a pet."));
            return true;
        }
        living.setPersistent(true);
        living.setCustomName(ConfigManager.color("&e" + player.getName() + "&7's Pet"));
        living.setCustomNameVisible(true);
        living.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, player.getUniqueId().toString());
        if (living instanceof Tameable tameable) {
            tameable.setTamed(true);
            tameable.setOwner(player);
        }
        if (living instanceof AbstractHorse horse) {
            horse.setTamed(true);
            horse.getInventory().setSaddle(new ItemStack(Material.SADDLE));
        }
        living.addPassenger(player);
        livePets.put(living.getUniqueId(), player.getUniqueId());
        player.sendMessage(configManager.getMessage("pet.spawned", "&aSpawned your pet &e%mob%&a. Right-click it to ride.")
                .replace("%mob%", type.name().toLowerCase(Locale.ROOT)));
        return true;
    }

    /** A pet never attacks a player, so it cannot kill anyone by accident. */
    @EventHandler
    public void onTarget(EntityTargetEvent event) {
        if (event.getEntity() instanceof LivingEntity living && isPet(living)
                && event.getTarget() instanceof Player) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPetDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof LivingEntity living && isPet(living)
                && event.getEntity() instanceof Player) {
            event.setCancelled(true);
        }
    }

    /** Pets are not kept after the owner leaves the server. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID owner = event.getPlayer().getUniqueId();
        for (Map.Entry<UUID, UUID> entry : livePets.entrySet()) {
            if (!entry.getValue().equals(owner)) {
                continue;
            }
            Entity pet = plugin.getServer().getEntity(entry.getKey());
            if (pet != null) {
                pet.remove();
            }
            livePets.remove(entry.getKey());
        }
    }

    /** Removes old pet mobs from a loaded chunk when the owner is offline. */
    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        for (Entity entity : event.getChunk().getEntities()) {
            if (!(entity instanceof LivingEntity) || !isPet(entity)) {
                continue;
            }
            UUID owner = getOwner(entity);
            if (owner == null || plugin.getServer().getPlayer(owner) == null) {
                entity.remove();
            } else {
                livePets.put(entity.getUniqueId(), owner);
            }
        }
    }

    /** Called on plugin disable. */
    public void removeAllPets() {
        for (UUID id : livePets.keySet()) {
            Entity pet = plugin.getServer().getEntity(id);
            if (pet != null) {
                pet.remove();
            }
        }
        livePets.clear();
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        Entity entity = event.getRightClicked();
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        String owner = living.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        if (owner == null) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.getUniqueId().toString().equals(owner)) {
            event.setCancelled(true);
            player.sendMessage(configManager.getMessage("pet.not-owner", "&cThis pet belongs to someone else."));
            return;
        }
        if (!player.getPassengers().isEmpty() || !living.getPassengers().isEmpty()) {
            if (!living.getPassengers().contains(player)) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        living.addPassenger(player);
    }

    public boolean isPet(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(ownerKey, PersistentDataType.STRING);
    }

    public UUID getOwner(Entity entity) {
        String value = entity.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        return value == null ? null : UUID.fromString(value);
    }
}
