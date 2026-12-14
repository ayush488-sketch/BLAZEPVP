package com.ayush.blazepvp;

import com.ayush.blazepvp.antialt.SusCommand;
import com.ayush.blazepvp.antialt.SuspicionManager;
import com.ayush.blazepvp.antixray.AntiXrayManager;
import com.ayush.blazepvp.chat.ChatCommand;
import com.ayush.blazepvp.chat.ChatGamesManager;
import com.ayush.blazepvp.chat.ChatListener;
import com.ayush.blazepvp.chat.ChatProfileGui;
import com.ayush.blazepvp.chat.ChatProfileManager;
import com.ayush.blazepvp.chat.PrivateMessageCommand;
import com.ayush.blazepvp.maintenance.MaintenanceManager;
import com.ayush.blazepvp.social.NicknameManager;
import com.ayush.blazepvp.config.ConfigManager;
import com.ayush.blazepvp.data.PlayerDataManager;
import com.ayush.blazepvp.pvp.ArenaManager;
import com.ayush.blazepvp.pvp.KitManager;
import com.ayush.blazepvp.pvp.KitEditorManager;
import com.ayush.blazepvp.pvp.KitsGuiManager;
import com.ayush.blazepvp.pvp.SetFfaSpawnCommand;
import com.ayush.blazepvp.pvp.PvpDuelManager;
import com.ayush.blazepvp.pvp.FfaManager;
import com.ayush.blazepvp.pvp.PartyManager;
import com.ayush.blazepvp.pvp.PvpStatsManager;
import com.ayush.blazepvp.pvp.PvpPlaceholders;
import com.ayush.blazepvp.pvp.SpectateManager;
import com.ayush.blazepvp.pvp.ArenaCommand;
import com.ayush.blazepvp.pvp.KitCommand;
import com.ayush.blazepvp.enderchest.EnderChestManager;
import com.ayush.blazepvp.listeners.PlayerSessionListener;
import com.ayush.blazepvp.mail.MailManager;
import com.ayush.blazepvp.pets.PetManager;
import com.ayush.blazepvp.stats.StatsModule;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.EventHandler;

public final class BlazePvpPlugin extends JavaPlugin {

    private ConfigManager configManager;
    private PlayerDataManager playerDataManager;
    private EnderChestManager enderChestManager;
    private Economy economy;
    private ChatProfileManager chatProfileManager;
    private MaintenanceManager maintenanceManager;
    private NicknameManager nicknameManager;
    private SuspicionManager suspicionManager;
    private AntiXrayManager antiXrayManager;
    private ArenaManager arenaManager;
    private KitManager kitManager;
    private KitEditorManager kitEditorManager;
    private KitsGuiManager kitsGuiManager;
    private PvpDuelManager pvpDuelManager;
    private FfaManager ffaManager;
    private PartyManager partyManager;
    private PvpStatsManager pvpStatsManager;
    private SpectateManager spectateManager;
    private com.ayush.blazepvp.pets.PetManager petManager;
    private boolean saveQueued = false;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        setupEconomy();

        this.configManager = new ConfigManager(this);
        this.playerDataManager = new PlayerDataManager(this);

        // Retry the economy hook once the other plugins have enabled.
        for (long delay : new long[]{20L, 100L, 300L}) {
            getServer().getScheduler().runTaskLater(this, this::setupEconomy, delay);
        }

        registerAdminCommand();
        registerAntiAltModule();
        registerAntiXrayModule();
        registerSocialModule();
        registerChatModule();
        registerStatsModule();
        registerEnderChestModule();
        registerMailModule();
        registerPvpModule();
        registerSessionModule();
        registerMaintenanceModule();
        registerPlaceholders();
        startAutoSaveTask();
    }

    private void registerAdminCommand() {
        registerCommand("blazepvp", (sender, command, label, args) -> {
            sender.sendMessage("BLAZEPVP practice server.");
            return true;
        }, null);
    }

    private void registerMailModule() {
        MailManager mailManager = new MailManager(this, configManager);
        getServer().getPluginManager().registerEvents(mailManager, this);
        registerCommand("mail", mailManager, mailManager);
        registerCommand("mails", mailManager, null);
    }

    private void registerEnderChestModule() {
        if (!getConfig().getBoolean("enderchest.enabled", true)) {
            return;
        }
        this.enderChestManager = new EnderChestManager(this);
        getServer().getPluginManager().registerEvents(enderChestManager, this);
    }

    private void registerStatsModule() {
        StatsModule statsModule = new StatsModule(this, configManager, playerDataManager);
        getServer().getPluginManager().registerEvents(statsModule, this);
        registerCommand("killstreak", statsModule.killstreakCommand(), null);
        registerCommand("settings", statsModule.settingsCommand(), null);
        registerCommand("store", statsModule.infoCommand("store"), null);
        registerCommand("youtube", statsModule.infoCommand("youtube"), null);
        registerCommand("media", statsModule.infoCommand("media"), null);
        registerCommand("announcement", statsModule.announcementCommand(), null);
    }

    private void registerSessionModule() {
        getServer().getPluginManager().registerEvents(new PlayerSessionListener(this), this);
    }

    private void registerMaintenanceModule() {
        this.maintenanceManager = new MaintenanceManager(this, configManager);
        getServer().getPluginManager().registerEvents(maintenanceManager, this);
        registerCommand("maintenance", maintenanceManager, null);
    }

    private void registerAntiAltModule() {
        this.suspicionManager = new SuspicionManager(this);
        getServer().getPluginManager().registerEvents(suspicionManager, this);
        SusCommand susCommand = new SusCommand(this, suspicionManager);
        getServer().getPluginManager().registerEvents(susCommand, this);
        registerCommand("sus", susCommand, null);
    }

    private void registerAntiXrayModule() {
        this.antiXrayManager = new AntiXrayManager(this);
        this.antiXrayManager.apply();
    }

    private void registerSocialModule() {
        this.nicknameManager = new NicknameManager(this);
        getServer().getPluginManager().registerEvents(nicknameManager, this);
    }

    private void registerChatModule() {
        this.chatProfileManager = new ChatProfileManager(this, configManager);
        ChatListener chatListener = new ChatListener(this, configManager, chatProfileManager,
                nicknameManager);
        ChatProfileGui chatProfileGui = new ChatProfileGui(this, configManager, chatProfileManager, chatListener);
        ChatCommand chatCommand = new ChatCommand(this, configManager, chatProfileManager, chatProfileGui);
        PrivateMessageCommand privateMessage = new PrivateMessageCommand(this, configManager, chatProfileManager);

        getServer().getPluginManager().registerEvents(chatListener, this);
        getServer().getPluginManager().registerEvents(chatProfileGui, this);
        registerCommand("tag", chatCommand, chatCommand);
        registerCommand("tags", chatCommand, chatCommand);
        registerCommand("chatcolour", chatCommand, chatCommand);
        registerCommand("namecolour", chatCommand, chatCommand);
        registerCommand("namecolours", chatCommand, chatCommand);
        registerCommand("msg", privateMessage, null);
        registerCommand("reply", privateMessage, null);

        this.petManager = new PetManager(this, configManager);
        getServer().getPluginManager().registerEvents(petManager, this);
        registerCommand("pet", petManager, null);
    }

    private void registerPvpModule() {
        this.arenaManager = new ArenaManager(this);
        getServer().getScheduler().runTaskLater(this, () -> {
            this.arenaManager.ensureDefaultArena();
            this.arenaManager.ensureDefaultPartyArena();
            this.arenaManager.ensureDefaultFfaArena();
            getLogger().info("Default arenas ensured. Count: " + this.arenaManager.all().size());
        }, 1L);
        this.kitManager = new KitManager(this);
        this.pvpStatsManager = new PvpStatsManager(this);
        getServer().getPluginManager().registerEvents(pvpStatsManager, this);
        this.pvpDuelManager = new PvpDuelManager(this, arenaManager, kitManager, pvpStatsManager);
        this.ffaManager = new FfaManager(this, arenaManager, kitManager);
        this.partyManager = new PartyManager(this, arenaManager, pvpStatsManager);
        this.kitEditorManager = new KitEditorManager(this, kitManager);
        getServer().getPluginManager().registerEvents(kitEditorManager, this);
        this.kitsGuiManager = new KitsGuiManager(this, kitManager);
        getServer().getPluginManager().registerEvents(kitsGuiManager, this);
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try { new PvpPlaceholders(this, pvpStatsManager).register(); } catch (Throwable t) { getLogger().warning(t.getMessage()); }
        }

        getServer().getPluginManager().registerEvents(pvpDuelManager, this);
        getServer().getPluginManager().registerEvents(ffaManager, this);
        getServer().getPluginManager().registerEvents(partyManager, this);
        this.spectateManager = new SpectateManager(this);
        getServer().getPluginManager().registerEvents(spectateManager, this);
        registerCommand("spectate", spectateManager, null);
        registerCommand("spawn", pvpDuelManager, null);

        // Leave-spectator barrier: right-click the barrier to return to survival.
        getServer().getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler
            public void onInteract(org.bukkit.event.player.PlayerInteractEvent e) {
                org.bukkit.entity.Player p = e.getPlayer();
                if (p.getGameMode() != org.bukkit.GameMode.SPECTATOR) return;
                if (e.getItem() == null || e.getItem().getType() != org.bukkit.Material.BARRIER) return;
                p.setGameMode(org.bukkit.GameMode.SURVIVAL);
                p.sendMessage(org.bukkit.ChatColor.GREEN + "You left spectator mode.");
                e.setCancelled(true);
            }
        }, this);

        // 30-minute auto arena reset.
        getServer().getScheduler().runTaskTimer(this, () -> {
            if (arenaManager != null) arenaManager.resetAll();
        }, 30L * 60L * 20L, 30L * 60L * 20L);
        // wand listener for arenas
        getServer().getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @EventHandler
            public void onInteract(org.bukkit.event.player.PlayerInteractEvent e) {
                if (e.getItem() == null || e.getItem().getType() != org.bukkit.Material.GOLDEN_AXE) return;
                if (e.getClickedBlock() == null) return;
                org.bukkit.entity.Player p = e.getPlayer();
                if (e.getAction() == org.bukkit.event.block.Action.LEFT_CLICK_BLOCK) {
                    arenaManager.setWandPos1(p, e.getClickedBlock().getLocation());
                    p.sendMessage(org.bukkit.ChatColor.GREEN + "Pos1 set.");
                    e.setCancelled(true);
                } else if (e.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
                    arenaManager.setWandPos2(p, e.getClickedBlock().getLocation());
                    p.sendMessage(org.bukkit.ChatColor.GREEN + "Pos2 set.");
                    e.setCancelled(true);
                }
            }
        }, this);

        // commands
        registerCommand("duel", pvpDuelManager, null);
        registerCommand("1v1", pvpDuelManager, null);
        registerCommand("arena", new ArenaCommand(this, arenaManager, "duel"), null);
        registerCommand("ffaarena", new ArenaCommand(this, arenaManager, "ffa"), null);
        registerCommand("partyarena", new ArenaCommand(this, arenaManager, "party"), null);
        registerCommand("duelarena", new ArenaCommand(this, arenaManager, "duel"), null);
        registerCommand("ffa", ffaManager, null);
        registerCommand("party", partyManager, null);
        registerCommand("hostpublicparty", partyManager, null);
        // kit commands
        registerCommand("createkit", new KitCommand(this, kitManager, "duel"), null);
        registerCommand("deletekit", new KitCommand(this, kitManager, "duel"), null);
        registerCommand("editduelkit", new KitCommand(this, kitManager, "duel"), null);
        registerCommand("editkit", kitEditorManager, null);
        registerCommand("kits", kitsGuiManager, null);
        registerCommand("setffaspawn", new SetFfaSpawnCommand(this, arenaManager), null);
        registerCommand("createffa", new KitCommand(this, kitManager, "ffa"), null);
        registerCommand("ffakit", new KitCommand(this, kitManager, "ffa"), null);
        registerCommand("createkitparty", new KitCommand(this, kitManager, "party"), null);
        registerCommand("kiteditparty", new KitCommand(this, kitManager, "party"), null);
        registerCommand("duelarenaset", new ArenaCommand(this, arenaManager, "duel"), null);
        registerCommand("arenareset", new ArenaCommand(this, arenaManager, "duel"), null);
    }

    private void registerPlaceholders() {
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return;
        }
        try {
            new PvpPlaceholders(this, pvpStatsManager).register();
        } catch (Throwable throwable) {
            getLogger().warning("Could not register PlaceholderAPI placeholders: " + throwable.getMessage());
        }
    }

    /**
     * Saves player data shortly after a change. Many small changes are grouped into
     * one write so the server tick and disk are not hit on every single event.
     */
    public void requestSave() {
        if (saveQueued || !isEnabled()) {
            return;
        }
        saveQueued = true;
        long delay = Math.max(20L, getConfig().getLong("general.save-delay-ticks", 40L));
        getServer().getScheduler().runTaskLater(this, () -> {
            saveQueued = false;
            if (playerDataManager != null) {
                try {
                    playerDataManager.saveAll();
                } catch (Exception ignored) {
                }
            }
        }, delay);
    }

    private void startAutoSaveTask() {
        long seconds = Math.max(60L, getConfig().getLong("general.auto-save-interval-seconds", 300L));
        long ticks = seconds * 20L;
        getServer().getScheduler().runTaskTimer(this, this::saveAllData, ticks, ticks);
    }

    public void reloadAll() {
        configManager.loadAll();
        reloadConfig();
        if (chatProfileManager != null) {
            chatProfileManager.reloadDefinitions();
        }
        if (maintenanceManager != null) {
            maintenanceManager.reload();
        }
        if (nicknameManager != null) {
            for (org.bukkit.entity.Player online : getServer().getOnlinePlayers()) {
                nicknameManager.apply(online);
            }
        }
    }

    /** Commands that only a server operator may run. */
    private static final java.util.Set<String> OPERATOR_COMMANDS = java.util.Set.of(
            "blazepvp", "customenchantment", "afkzone", "announcement",
            "specialweapons", "sellwand", "chatgames", "pet", "maintenance");

    private void registerCommand(String name, org.bukkit.command.CommandExecutor executor,
                                 org.bukkit.command.TabCompleter tabCompleter) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().severe("Command '" + name + "' is missing from plugin.yml.");
            return;
        }
        if (OPERATOR_COMMANDS.contains(name)) {
            org.bukkit.command.CommandExecutor inner = executor;
            executor = (sender, cmd, label, args) -> {
                if (sender instanceof Player player && !player.isOp()
                        && !player.hasPermission("blazepvp.admin")) {
                    sender.sendMessage(configManager.getMessage("operator-only",
                            "&c&lYOU MUST BE A SERVER OPERATOR TO USE THAT COMMAND!"));
                    return true;
                }
                return inner.onCommand(sender, cmd, label, args);
            };
        }
        command.setExecutor(executor);
        if (tabCompleter != null) {
            command.setTabCompleter(tabCompleter);
        }
    }

    @Override
    public void onDisable() {
        if (petManager != null) {
            petManager.removeAllPets();
        }
        saveAllData();
    }

    public void saveAllData() {
        if (playerDataManager != null) {
            try {
                playerDataManager.saveAll();
            } catch (Exception ignored) {
            }
        }
        if (enderChestManager != null) {
            enderChestManager.saveAll();
        }
        if (suspicionManager != null) {
            suspicionManager.save();
        }
    }

    private void setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp != null) {
            this.economy = rsp.getProvider();
        }
    }

    public Economy getEconomy() {
        // Essentials or another economy plugin may enable after this plugin,
        // so look the service up again until it is found.
        if (economy == null) {
            setupEconomy();
        }
        return economy;
    }

    public NicknameManager getNicknameManager() {
        return nicknameManager;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public PlayerDataManager getPlayerDataManager() {
        return playerDataManager;
    }

    public PvpDuelManager getPvpDuelManager() {
        return pvpDuelManager;
    }

    public PartyManager getPartyManager() {
        return partyManager;
    }

    public FfaManager getFfaManager() {
        return ffaManager;
    }

}
