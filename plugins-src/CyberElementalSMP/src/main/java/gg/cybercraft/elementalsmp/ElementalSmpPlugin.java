package gg.cybercraft.elementalsmp;

import gg.cybercraft.elementalsmp.command.ElementCommand;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.data.PlayerDataManager;
import gg.cybercraft.elementalsmp.gui.ElementGui;
import gg.cybercraft.elementalsmp.listener.ElementListener;
import gg.cybercraft.elementalsmp.listener.GuiListener;
import gg.cybercraft.elementalsmp.manager.CooldownManager;
import gg.cybercraft.elementalsmp.manager.TemporaryBlockManager;
import gg.cybercraft.elementalsmp.model.Element;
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
    private AbilityService abilityService;
    private ElementGui elementGui;
    private Economy economy;
    private Set<String> enabledWorlds = Set.of();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadEnabledWorlds();

        if (!setupEconomy()) {
            getLogger().severe("Vault economy provider not found! Disabling CyberElementalSMP.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.dataManager = new PlayerDataManager(this);
        this.dataManager.load();

        this.cooldownManager = new CooldownManager();
        this.tempBlockManager = new TemporaryBlockManager(this);
        this.abilityService = new AbilityService(this, cooldownManager, tempBlockManager);
        this.elementGui = new ElementGui(this);

        PluginCommand cmd = getCommand("element");
        if (cmd != null) {
            ElementCommand executor = new ElementCommand(this);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        getServer().getPluginManager().registerEvents(new ElementListener(this), this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);

        // Lightweight passive loop (every 20 ticks = 1s), scoped strictly to enabled worlds
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (isEnabledWorld(player.getWorld())) {
                    PlayerData data = dataManager.getOrCreate(player.getUniqueId());
                    abilityService.applyPassives(player, data);
                }
            }
        }, 20L, 20L);

        getLogger().info("CyberElementalSMP enabled for worlds: " + enabledWorlds);
    }

    @Override
    public void onDisable() {
        if (tempBlockManager != null) {
            tempBlockManager.restoreAll();
        }
        if (dataManager != null) {
            dataManager.saveSync();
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

    public double getAbilityCooldown(Element element, int level) {
        String key = "elements." + element.getConfigKey() + ".cooldown-seconds.level-" + PlayerData.clampLevel(level);
        return getConfig().getDouble(key, switch (element) {
            case FIRE -> 15.0;
            case WATER -> 20.0;
            case EARTH -> 25.0;
            case AIR -> 12.0;
        });
    }

    public double getAbilityDamage(Element element, int level) {
        String key = "elements." + element.getConfigKey() + ".damage.level-" + PlayerData.clampLevel(level);
        return getConfig().getDouble(key, 0.0);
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

    public PlayerDataManager getDataManager() {
        return dataManager;
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public TemporaryBlockManager getTempBlockManager() {
        return tempBlockManager;
    }

    public AbilityService getAbilityService() {
        return abilityService;
    }

    public ElementGui getElementGui() {
        return elementGui;
    }

    public @Nullable Economy getEconomy() {
        return economy;
    }
}
