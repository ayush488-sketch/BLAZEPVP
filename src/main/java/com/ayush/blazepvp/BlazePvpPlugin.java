package com.ayush.blazepvp;

import com.ayush.blazepvp.afk.AfkZoneCommand;
import com.ayush.blazepvp.antialt.SusCommand;
import com.ayush.blazepvp.antialt.SuspicionManager;
import com.ayush.blazepvp.antixray.AntiXrayManager;
import com.ayush.blazepvp.afk.AfkZoneManager;
import com.ayush.blazepvp.bounty.BountyCommand;
import com.ayush.blazepvp.bounty.BountyManager;
import com.ayush.blazepvp.chat.ChatCommand;
import com.ayush.blazepvp.chat.ChatGamesManager;
import com.ayush.blazepvp.chat.ChatListener;
import com.ayush.blazepvp.chat.ChatProfileGui;
import com.ayush.blazepvp.chat.ChatProfileManager;
import com.ayush.blazepvp.chat.PrivateMessageCommand;
import com.ayush.blazepvp.guide.GuideCommand;
import com.ayush.blazepvp.maintenance.MaintenanceManager;
import com.ayush.blazepvp.reports.ReportManager;
import com.ayush.blazepvp.social.NicknameManager;
import com.ayush.blazepvp.warps.WarpsManager;
import com.ayush.blazepvp.listeners.LoginStreakListener;
import com.ayush.blazepvp.coinflip.CoinflipCommand;
import com.ayush.blazepvp.coinflip.CoinflipGui;
import com.ayush.blazepvp.coinflip.CoinflipManager;
import com.ayush.blazepvp.commands.BlazeLifeStealCommand;
import com.ayush.blazepvp.commands.KillCommand;
import com.ayush.blazepvp.commands.ShardPayCommand;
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
import com.ayush.blazepvp.pvp.ArenaCommand;
import com.ayush.blazepvp.pvp.KitCommand;
import com.ayush.blazepvp.enchantments.CustomEnchantmentManager;
import com.ayush.blazepvp.enderchest.EnderChestManager;
import com.ayush.blazepvp.items.ItemStackMergeListener;
import com.ayush.blazepvp.items.SellwandCommandCompleter;
import com.ayush.blazepvp.items.SpecialWeaponsAndSellwand;
import com.ayush.blazepvp.lands.LandsCommand;
import com.ayush.blazepvp.lands.LandsGui;
import com.ayush.blazepvp.lands.LandsListener;
import com.ayush.blazepvp.lands.LandsManager;
import com.ayush.blazepvp.lands.LandsUpkeepTask;
import com.ayush.blazepvp.lifesteal.LifeStealCommand;
import com.ayush.blazepvp.lifesteal.LifeStealListener;
import com.ayush.blazepvp.lifesteal.LifeStealManager;
import com.ayush.blazepvp.lifesteal.ReviveBeaconManager;
import com.ayush.blazepvp.koth.KothCommand;
import com.ayush.blazepvp.koth.KothManager;
import com.ayush.blazepvp.listeners.CombatShardToolListener;
import com.ayush.blazepvp.listeners.PlayerSessionListener;
import com.ayush.blazepvp.mail.MailManager;
import com.ayush.blazepvp.ores.CustomOreManager;
import com.ayush.blazepvp.pets.PetManager;
import com.ayush.blazepvp.placeholder.BlazePlaceholders;
import com.ayush.blazepvp.quests.QuestCommand;
import com.ayush.blazepvp.quests.QuestGui;
import com.ayush.blazepvp.quests.QuestListener;
import com.ayush.blazepvp.quests.QuestManager;
import com.ayush.blazepvp.rewards.RewardsManager;
import com.ayush.blazepvp.shop.ExpiringToolListener;
import com.ayush.blazepvp.shop.ShardShopGui;
import com.ayush.blazepvp.spawners.VirtualSpawnerGui;
import com.ayush.blazepvp.spawners.VirtualSpawnerManager;
import com.ayush.blazepvp.stats.LeaderboardCommand;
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
    private LandsManager landsManager;
    private LandsGui landsGui;
    private LandsCommand landsCommand;
    private LandsUpkeepTask landsUpkeepTask;
    private VirtualSpawnerManager virtualSpawnerManager;
    private CustomOreManager customOreManager;
    private EnderChestManager enderChestManager;
    private Economy economy;
    private ChatProfileManager chatProfileManager;
    private ChatGamesManager chatGamesManager;
    private WarpsManager warpsManager;
    private MaintenanceManager maintenanceManager;
    private NicknameManager nicknameManager;
    private LifeStealManager lifeStealManager;
    private SuspicionManager suspicionManager;
    private ReviveBeaconManager reviveBeaconManager;
    private AntiXrayManager antiXrayManager;
    private KothManager kothManager;
    private ArenaManager arenaManager;
    private KitManager kitManager;
    private KitEditorManager kitEditorManager;
    private KitsGuiManager kitsGuiManager;
    private PvpDuelManager pvpDuelManager;
    private FfaManager ffaManager;
    private PartyManager partyManager;
    private PvpStatsManager pvpStatsManager;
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
        registerBountyModule();
        registerLeaderboardModule();
        registerOreModule();
        registerCoinflipModule();
        registerKillModule();
        registerEnchantmentModule();
        registerMailModule();
        registerEnderChestModule();
        registerShopAndSpawnerModule();
        registerAfkModule();
        registerQuestModule();
        registerRewardsModule();
        registerStatsModule();
        registerPvpModule();
        registerSpecialToolsModule();
        registerSessionModule();
        registerWarpsModule();
        registerMaintenanceModule();
        registerSocialModule();
        registerAntiAltModule();
        registerLifeStealModule();
        registerAntiXrayModule();
        registerKothModule();
        registerChatModule();
        registerLandsModule();
        registerPlaceholders();
        startAutoSaveTask();
    }

    private void registerAdminCommand() {
        BlazeLifeStealCommand adminCommand = new BlazeLifeStealCommand(this, configManager, this::reloadAll);
        registerCommand("blazepvp", adminCommand, adminCommand);
    }

    private void registerBountyModule() {
        BountyManager bountyManager = new BountyManager(this, configManager, playerDataManager);
        BountyCommand bountyCommand = new BountyCommand(this, configManager, bountyManager);
        getServer().getPluginManager().registerEvents(bountyCommand, this);
        registerCommand("bounty", bountyCommand, bountyCommand);
    }

    private void registerLeaderboardModule() {
        LeaderboardCommand leaderboardCommand = new LeaderboardCommand(this, configManager, playerDataManager);
        getServer().getPluginManager().registerEvents(leaderboardCommand, this);
        registerCommand("bal", leaderboardCommand, null);
        registerCommand("baltop", leaderboardCommand, null);
        registerCommand("shardstop", leaderboardCommand, null);
        registerCommand("bounties", leaderboardCommand, leaderboardCommand);
    }

    private void registerOreModule() {
        this.customOreManager = new CustomOreManager(this, configManager);
        getServer().getPluginManager().registerEvents(customOreManager, this);
    }

    private void registerCoinflipModule() {
        CoinflipManager coinflipManager = new CoinflipManager(this, configManager);
        CoinflipGui coinflipGui = new CoinflipGui(this, coinflipManager);
        CoinflipCommand coinflipCommand = new CoinflipCommand(this, configManager, coinflipManager, coinflipGui);
        getServer().getPluginManager().registerEvents(coinflipGui, this);
        registerCommand("coinflip", coinflipCommand, coinflipCommand);
    }

    private void registerKillModule() {
        KillCommand killCommand = new KillCommand(this, configManager);
        getServer().getPluginManager().registerEvents(killCommand, this);
        registerCommand("kill", killCommand, null);
    }

    private void registerEnchantmentModule() {
        CustomEnchantmentManager customEnchantmentManager = new CustomEnchantmentManager(this, configManager);
        getServer().getPluginManager().registerEvents(customEnchantmentManager, this);
        registerCommand("customenchantment", customEnchantmentManager, customEnchantmentManager);
        getServer().getPluginManager().registerEvents(new ItemStackMergeListener(this), this);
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

    private void registerShopAndSpawnerModule() {
        this.virtualSpawnerManager = new VirtualSpawnerManager(this, configManager);
        ShardShopGui shardShopGui = new ShardShopGui(this, configManager, playerDataManager, virtualSpawnerManager);
        VirtualSpawnerGui spawnerGui = new VirtualSpawnerGui(this, playerDataManager, virtualSpawnerManager);
        getServer().getPluginManager().registerEvents(shardShopGui, this);
        getServer().getPluginManager().registerEvents(spawnerGui, this);
        getServer().getPluginManager().registerEvents(new ExpiringToolListener(this), this);
        getServer().getPluginManager().registerEvents(new CombatShardToolListener(this), this);
        registerCommand("shardshop", (sender, command, label, args) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(configManager.getMessage("player-only", "%prefix%&cOnly players can execute this command."));
                return true;
            }
            shardShopGui.openShop(player);
            return true;
        }, null);
    }

    private void registerAfkModule() {
        if (!getConfig().getBoolean("afk-zones.enabled", true)) {
            return;
        }
        AfkZoneManager afkZoneManager = new AfkZoneManager(this, configManager, playerDataManager);
        AfkZoneCommand afkZoneCommand = new AfkZoneCommand(this, configManager, afkZoneManager);
        getServer().getPluginManager().registerEvents(afkZoneManager, this);
        registerCommand("afkzone", afkZoneCommand, afkZoneCommand);
    }

    private void registerQuestModule() {
        if (!getConfig().getBoolean("quests.enabled", true)) {
            return;
        }
        QuestManager questManager = new QuestManager(this, configManager, playerDataManager);
        QuestGui questGui = new QuestGui(this, questManager, playerDataManager);
        QuestCommand questCommand = new QuestCommand(this, configManager, questGui);
        getServer().getPluginManager().registerEvents(questGui, this);
        getServer().getPluginManager().registerEvents(new QuestListener(questManager), this);
        registerCommand("quests", questCommand, questCommand);
    }

    private void registerRewardsModule() {
        RewardsManager rewardsManager = new RewardsManager(this, configManager, playerDataManager);
        getServer().getPluginManager().registerEvents(rewardsManager, this);
        registerCommand("daily", rewardsManager.dailyCommand(), null);
        registerCommand("dailyrewards", rewardsManager.dailyRewardsCommand(), null);
        registerCommand("playtimerewards", rewardsManager.playtimeRewardsCommand(), null);
    }

    private void registerStatsModule() {
        StatsModule statsModule = new StatsModule(this, configManager, playerDataManager, virtualSpawnerManager);
        getServer().getPluginManager().registerEvents(statsModule, this);
        registerCommand("stats", statsModule.statsCommand(), null);
        registerCommand("level", statsModule.levelCommand(), null);
        registerCommand("playtime", statsModule.playtimeCommand(), null);
        registerCommand("killstreak", statsModule.killstreakCommand(), null);
        registerCommand("settings", statsModule.settingsCommand(), null);
        registerCommand("store", statsModule.infoCommand("store"), null);
        registerCommand("youtube", statsModule.infoCommand("youtube"), null);
        registerCommand("media", statsModule.infoCommand("media"), null);
        registerCommand("medel", statsModule.medelCommand(), null);
        registerCommand("announcement", statsModule.announcementCommand(), null);
    }

    private void registerSpecialToolsModule() {
        SpecialWeaponsAndSellwand specialTools = new SpecialWeaponsAndSellwand(this, configManager);
        getServer().getPluginManager().registerEvents(specialTools, this);
        getServer().getPluginManager().registerEvents(new com.ayush.blazepvp.items.PrimalSpear(this), this);
        registerCommand("specialweapons", specialTools.specialWeaponsCommand(), new SellwandCommandCompleter(false));
        registerCommand("sellwand", specialTools.sellwandCommand(), new SellwandCommandCompleter(true));
    }

    private void registerSessionModule() {
        getServer().getPluginManager().registerEvents(new PlayerSessionListener(this), this);
    }

    private void registerLandsModule() {
        if (!getConfig().getBoolean("lands.enabled", true)) {
            return;
        }
        this.landsManager = new LandsManager(this, configManager);
        this.landsGui = new LandsGui(this, configManager, landsManager, playerDataManager);
        com.ayush.blazepvp.lands.LandsRentSellSubareaExtension landsExtension =
                new com.ayush.blazepvp.lands.LandsRentSellSubareaExtension(this, configManager, landsManager);
        com.ayush.blazepvp.lands.LandsBankRentSellGui landsBankGui =
                new com.ayush.blazepvp.lands.LandsBankRentSellGui(this, configManager, landsManager, landsExtension);
        com.ayush.blazepvp.lands.LandsSubareaGui landsSubareaGui =
                new com.ayush.blazepvp.lands.LandsSubareaGui(configManager, landsManager);
        landsGui.setExtraGuis(landsSubareaGui, landsBankGui);
        this.landsCommand = new LandsCommand(this, configManager, landsManager, landsGui,
                landsSubareaGui, landsBankGui, landsExtension);
        this.landsUpkeepTask = new LandsUpkeepTask(this, configManager, landsManager);

        getServer().getPluginManager().registerEvents(landsGui, this);
        getServer().getPluginManager().registerEvents(landsBankGui, this);
        getServer().getPluginManager().registerEvents(landsSubareaGui, this);
        getServer().getPluginManager().registerEvents(new LandsListener(this, configManager, landsManager), this);

        registerCommand("lands", landsCommand, landsCommand);
        registerCommand("claim", (sender, command, label, args) -> {
            String[] forwarded = new String[args.length + 1];
            forwarded[0] = "claim";
            System.arraycopy(args, 0, forwarded, 1, args.length);
            return landsCommand.onCommand(sender, command, label, forwarded);
        }, null);
        registerCommand("bank", (sender, command, label, args) -> {
            String[] forwarded = new String[args.length + 1];
            forwarded[0] = "bank";
            if (args.length > 0) {
                forwarded[1] = args[0].equalsIgnoreCase("take") ? "withdraw" : args[0];
                System.arraycopy(args, 1, forwarded, 2, args.length - 1);
            }
            return landsCommand.onCommand(sender, command, label, forwarded);
        }, null);

        if (getConfig().getBoolean("lands.particle-border-enabled", true)) {
            getServer().getScheduler().runTaskTimer(this, landsManager::showLandBorders, 40L, 20L);
        }
    }

    private void registerWarpsModule() {
        this.warpsManager = new WarpsManager(this, configManager);
        getServer().getPluginManager().registerEvents(warpsManager, this);
        registerCommand("warps", warpsManager, null);
        registerCommand("warp", warpsManager, null);
    }

    private void registerMaintenanceModule() {
        this.maintenanceManager = new MaintenanceManager(this, configManager);
        getServer().getPluginManager().registerEvents(maintenanceManager, this);
        registerCommand("maintenance", maintenanceManager, null);
    }

    private void registerKothModule() {
        this.kothManager = new KothManager(this, configManager);
        KothCommand cmd = new KothCommand(this, configManager, kothManager);
        registerCommand("koth", cmd, cmd);
    }

    private void registerAntiAltModule() {
        this.suspicionManager = new SuspicionManager(this);
        SusCommand susCommand = new SusCommand(this, suspicionManager);
        getServer().getPluginManager().registerEvents(susCommand, this);
        registerCommand("sus", susCommand, null);
    }

    private void registerLifeStealModule() {
        this.lifeStealManager = new LifeStealManager(this, configManager);
        if (suspicionManager != null) {
            lifeStealManager.setSuspicionManager(suspicionManager);
        }
        this.reviveBeaconManager = new ReviveBeaconManager(this, configManager, lifeStealManager);
        this.reviveBeaconManager.registerRecipe();
        LifeStealCommand cmd = new LifeStealCommand(this, configManager, lifeStealManager, reviveBeaconManager);
        registerCommand("lifesteal", cmd, cmd);
        getServer().getPluginManager().registerEvents(new LifeStealListener(this, lifeStealManager, suspicionManager), this);
        getServer().getPluginManager().registerEvents(reviveBeaconManager, this);
    }

    private void registerAntiXrayModule() {
        this.antiXrayManager = new AntiXrayManager(this);
        this.antiXrayManager.apply();
    }

    private void registerSocialModule() {
        this.nicknameManager = new NicknameManager(this);
        getServer().getPluginManager().registerEvents(nicknameManager, this);
        registerCommand("nickname", nicknameManager, null);

        ReportManager reportManager = new ReportManager(this);
        getServer().getPluginManager().registerEvents(reportManager, this);
        registerCommand("report", reportManager, null);

        registerCommand("guide", new GuideCommand(this, configManager), null);
        getServer().getPluginManager().registerEvents(
                new LoginStreakListener(this, configManager, playerDataManager), this);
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
        registerCommand("ignore", chatCommand, chatCommand);
        registerCommand("msg", privateMessage, null);
        registerCommand("reply", privateMessage, null);

        this.chatGamesManager = new ChatGamesManager(this, configManager);
        getServer().getPluginManager().registerEvents(chatGamesManager, this);
        registerCommand("chatgames", chatGamesManager, null);
        chatGamesManager.reload();

        PetManager petManager = new PetManager(this, configManager);
        getServer().getPluginManager().registerEvents(petManager, this);
        registerCommand("pet", petManager, null);

        ShardPayCommand shardPayCommand = new ShardPayCommand(this, configManager, playerDataManager);
        registerCommand("shardpay", shardPayCommand, shardPayCommand);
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
        this.pvpDuelManager = new PvpDuelManager(this, arenaManager, kitManager);
        this.ffaManager = new FfaManager(this, arenaManager, kitManager);
        this.partyManager = new PartyManager(this, arenaManager);
        this.kitEditorManager = new KitEditorManager(this, kitManager);
        getServer().getPluginManager().registerEvents(kitEditorManager, this);
        this.kitsGuiManager = new KitsGuiManager(this, kitManager);
        getServer().getPluginManager().registerEvents(kitsGuiManager, this);
        this.pvpStatsManager = new PvpStatsManager(this);
        getServer().getPluginManager().registerEvents(pvpStatsManager, this);
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try { new PvpPlaceholders(this, pvpStatsManager).register(); } catch (Throwable t) { getLogger().warning(t.getMessage()); }
        }

        getServer().getPluginManager().registerEvents(pvpDuelManager, this);
        getServer().getPluginManager().registerEvents(ffaManager, this);
        getServer().getPluginManager().registerEvents(partyManager, this);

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
            new BlazePlaceholders(this, playerDataManager, kothManager, lifeStealManager).register();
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
        if (virtualSpawnerManager != null) {
            virtualSpawnerManager.reloadTypes();
        }
        if (chatProfileManager != null) {
            chatProfileManager.reloadDefinitions();
        }
        if (chatGamesManager != null) {
            chatGamesManager.reload();
        }
        if (warpsManager != null) {
            warpsManager.reload();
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
        saveAllData();
    }

    public void saveAllData() {
        if (landsManager != null) {
            landsManager.saveAll();
        }
        if (playerDataManager != null) {
            try {
                playerDataManager.saveAll();
            } catch (Exception ignored) {
            }
        }
        if (virtualSpawnerManager != null) {
            virtualSpawnerManager.savePlayerSpawners();
        }
        if (customOreManager != null) {
            customOreManager.saveGenerationData();
        }
        if (enderChestManager != null) {
            enderChestManager.saveAll();
        }
        if (lifeStealManager != null) {
            lifeStealManager.save();
        }
        if (suspicionManager != null) {
            suspicionManager.save();
        }
        if (reviveBeaconManager != null) {
            reviveBeaconManager.shutdown();
        }
        if (kothManager != null) {
            kothManager.shutdown();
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

    public LandsManager getLandsManager() {
        return landsManager;
    }
}
