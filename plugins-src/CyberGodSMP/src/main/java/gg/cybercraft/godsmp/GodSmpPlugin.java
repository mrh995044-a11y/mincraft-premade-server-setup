package gg.cybercraft.godsmp;

import gg.cybercraft.godsmp.command.GodCommand;
import gg.cybercraft.godsmp.data.GodDataManager;
import gg.cybercraft.godsmp.data.GodPlayerData;
import gg.cybercraft.godsmp.gui.GodGui;
import gg.cybercraft.godsmp.listener.GodListener;
import gg.cybercraft.godsmp.service.GodAbilityService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;

public final class GodSmpPlugin extends JavaPlugin {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private GodDataManager dataManager;
    private GodAbilityService abilityService;
    private GodGui godGui;
    private GodListener godListener;
    private Set<String> enabledWorlds = Set.of();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadEnabledWorlds();

        this.dataManager = new GodDataManager(this);
        this.dataManager.load();
        this.abilityService = new GodAbilityService(this);
        this.godGui = new GodGui(this);
        this.godListener = new GodListener(this);

        GodCommand executor = new GodCommand(this);
        for (String cmdName : new String[]{"god", "hog"}) {
            PluginCommand cmd = getCommand(cmdName);
            if (cmd != null) {
                cmd.setExecutor(executor);
                cmd.setTabCompleter(executor);
            }
        }

        getServer().getPluginManager().registerEvents(godListener, this);

        Bukkit.getScheduler().runTaskLater(this, this::applyWorldBorder, 40L);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (isEnabledWorld(p.getWorld())) {
                    GodPlayerData data = dataManager.getOrCreate(p.getUniqueId());
                    abilityService.tickHud(p, data);
                }
            }
            abilityService.tickGodBoss();
        }, 10L, 10L);

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            World godWorld = Bukkit.getWorld("god_smp");
            if (godWorld != null && !godWorld.getPlayers().isEmpty()) {
                abilityService.spawnOlympusTitan(false);
            }
        }, 20L * 600L, 20L * 1200L);

        getLogger().info("CyberGodSMP (Hand of God 9-Power 3D Display Edition) enabled for: " + enabledWorlds);
    }

    @Override
    public void onDisable() {
        if (abilityService != null) {
            for (Player p : Bukkit.getOnlinePlayers()) abilityService.clearPlayer(p);
            abilityService.restoreAllTempBlocks();
            abilityService.cleanupAllTempDisplays();
        }
        if (dataManager != null) dataManager.saveSync();
    }

    private void applyWorldBorder() {
        double size = getConfig().getDouble("world-border-size", 10000.0);
        World w = Bukkit.getWorld("god_smp");
        if (w != null && size > 0) {
            w.getWorldBorder().setCenter(0.0, 0.0);
            w.getWorldBorder().setSize(size);
        }
    }

    public void reloadPluginConfig() {
        reloadConfig();
        reloadEnabledWorlds();
        applyWorldBorder();
    }

    private void reloadEnabledWorlds() {
        this.enabledWorlds = new HashSet<>(getConfig().getStringList("enabled-worlds"));
    }

    public boolean isEnabledWorld(World world) {
        return enabledWorlds.isEmpty() || enabledWorlds.contains(world.getName());
    }

    public Component color(String raw) { return AMP.deserialize(raw); }

    public void sendPrefixed(CommandSender sender, String message) {
        String prefix = getConfig().getString("prefix", "&6&lGOD&e&lSMP &8» ");
        sender.sendMessage(color(prefix + message));
    }

    public GodDataManager getDataManager() { return dataManager; }
    public GodAbilityService getAbilityService() { return abilityService; }
    public GodGui getGodGui() { return godGui; }
    public GodListener getGodListener() { return godListener; }
}
