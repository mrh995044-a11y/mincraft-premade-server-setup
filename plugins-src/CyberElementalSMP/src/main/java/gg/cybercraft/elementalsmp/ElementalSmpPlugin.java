package gg.cybercraft.elementalsmp;

import gg.cybercraft.elementalsmp.command.ElementCommand;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.data.PlayerDataManager;
import gg.cybercraft.elementalsmp.gui.ElementGui;
import gg.cybercraft.elementalsmp.listener.ElementListener;
import gg.cybercraft.elementalsmp.listener.GuiListener;
import gg.cybercraft.elementalsmp.manager.ClanManager;
import gg.cybercraft.elementalsmp.manager.CooldownManager;
import gg.cybercraft.elementalsmp.manager.ElementalBossManager;
import gg.cybercraft.elementalsmp.manager.EventManager;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.manager.TemporaryBlockManager;
import gg.cybercraft.elementalsmp.service.AbilityService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

public final class ElementalSmpPlugin extends JavaPlugin {

    private static final LegacyComponentSerializer AMPERSAND = LegacyComponentSerializer.legacyAmpersand();

    private PlayerDataManager dataManager;
    private CooldownManager cooldownManager;
    private TemporaryBlockManager tempBlockManager;
    private ItemManager itemManager;
    private ClanManager clanManager;
    private EventManager eventManager;
    private ElementalBossManager bossManager;
    private AbilityService abilityService;
    private ElementGui elementGui;
    private ElementListener elementListener;
    private Economy economy;
    private Set<String> enabledWorlds = Set.of();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadEnabledWorlds();

        if (!setupEconomy()) {
            getLogger().warning("Vault economy provider not found yet - coin shop/upgrades inactive until Vault is present.");
        }

        this.dataManager = new PlayerDataManager(this);
        this.dataManager.load();

        this.cooldownManager = new CooldownManager();
        this.tempBlockManager = new TemporaryBlockManager(this);
        this.itemManager = new ItemManager(this);
        this.itemManager.registerRecipes();

        this.clanManager = new ClanManager(this);
        this.clanManager.load();

        this.eventManager = new EventManager(this);
        this.eventManager.startScheduler();

        this.bossManager = new ElementalBossManager(this);
        this.bossManager.startScheduler();

        this.abilityService = new AbilityService(this, cooldownManager, tempBlockManager);
        this.elementGui = new ElementGui(this);
        this.elementListener = new ElementListener(this);

        ElementCommand executor = new ElementCommand(this);
        for (String cmdName : new String[]{"element", "ecast"}) {
            PluginCommand cmd = getCommand(cmdName);
            if (cmd != null) {
                cmd.setExecutor(executor);
                cmd.setTabCompleter(executor);
            }
        }

        getServer().getPluginManager().registerEvents(elementListener, this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);

        // Enforce 10,000 x 10,000 world border on elemental_smp shortly after worlds load
        Bukkit.getScheduler().runTaskLater(this, this::applyWorldBorder, 40L);

        // Wilderness drop landing ticker every 4 ticks (0.2s)
        Bukkit.getScheduler().runTaskTimer(this, elementListener::tickSkyTempleAndDrops, 10L, 4L);

        // Passive loop every 20 ticks (1s)
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (isEnabledWorld(player.getWorld())) {
                    PlayerData data = dataManager.getOrCreate(player.getUniqueId());
                    abilityService.applyPassives(player, data);
                }
            }
        }, 20L, 20L);

        // Mana regen & ActionBar HUD every 10 ticks (0.5s)
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (isEnabledWorld(player.getWorld())) {
                    PlayerData data = dataManager.getOrCreate(player.getUniqueId());
                    abilityService.tickHudAndMana(player, data);
                }
            }
        }, 10L, 10L);

        getLogger().info("CyberElementalSMP (8 Elements + Mythic Forge + Elemental Titans) enabled for: " + enabledWorlds);
    }

    @Override
    public void onDisable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (abilityService != null) {
                abilityService.clearPassives(player);
            }
        }
        if (abilityService != null) {
            abilityService.cleanupAllTempDisplays();
        }
        if (bossManager != null) {
            bossManager.clearBar();
        }
        if (eventManager != null) {
            eventManager.stopScheduler();
            eventManager.stopEvent(false);
        }
        if (tempBlockManager != null) {
            tempBlockManager.restoreAll();
        }
        if (clanManager != null) {
            clanManager.saveSync();
        }
        if (dataManager != null) {
            dataManager.saveSync();
        }
    }

    private void applyWorldBorder() {
        double size = getConfig().getDouble("rules.world-border-size", 10000.0);
        World smp = Bukkit.getWorld("elemental_smp");
        if (smp != null && size > 0) {
            smp.getWorldBorder().setCenter(0.0, 0.0);
            smp.getWorldBorder().setSize(size);
        }
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        this.economy = rsp.getProvider();
        return this.economy != null;
    }

    public void reloadPluginConfig() {
        reloadConfig();
        reloadEnabledWorlds();
        applyWorldBorder();
        if (itemManager != null) {
            itemManager.registerRecipes();
        }
    }

    private void reloadEnabledWorlds() {
        this.enabledWorlds = new HashSet<>(getConfig().getStringList("enabled-worlds"));
    }

    public boolean isEnabledWorld(World world) {
        if (enabledWorlds.isEmpty()) {
            return true;
        }
        return enabledWorlds.contains(world.getName());
    }

    public double getUpgradeCost(int targetLevel) {
        return getConfig().getDouble("economy.upgrade-costs.level-" + targetLevel, targetLevel == 2 ? 25000.0 : 75000.0);
    }

    public String formatMoney(double amount) {
        return economy != null ? economy.format(amount) : String.format("$%.0f", amount);
    }

    public Component color(String raw) {
        return AMPERSAND.deserialize(raw);
    }

    public void sendPrefixed(CommandSender sender, String message) {
        String prefix = getConfig().getString("messages.prefix", "&b&lCYBER&d&lCRAFT &8» ");
        sender.sendMessage(color(prefix + message));
    }

    public PlayerDataManager getDataManager() { return dataManager; }
    public CooldownManager getCooldownManager() { return cooldownManager; }
    public TemporaryBlockManager getTempBlockManager() { return tempBlockManager; }
    public ItemManager getItemManager() { return itemManager; }
    public ClanManager getClanManager() { return clanManager; }
    public EventManager getEventManager() { return eventManager; }
    public ElementalBossManager getBossManager() { return bossManager; }
    public AbilityService getAbilityService() { return abilityService; }
    public ElementGui getElementGui() { return elementGui; }
    public ElementListener getElementListener() { return elementListener; }
    public @Nullable Economy getEconomy() { return economy; }
}
