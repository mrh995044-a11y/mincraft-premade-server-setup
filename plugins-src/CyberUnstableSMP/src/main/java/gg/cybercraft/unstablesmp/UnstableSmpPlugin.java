package gg.cybercraft.unstablesmp;

import gg.cybercraft.unstablesmp.command.UnstableCommand;
import gg.cybercraft.unstablesmp.gui.UnstableGui;
import gg.cybercraft.unstablesmp.item.UnstableItemManager;
import gg.cybercraft.unstablesmp.listener.UnstableListener;
import gg.cybercraft.unstablesmp.service.UnstableService;
import gg.cybercraft.unstablesmp.world.UnstableWorldGenerator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public final class UnstableSmpPlugin extends JavaPlugin {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private UnstableItemManager itemManager;
    private UnstableService service;
    private UnstableGui gui;
    private UnstableListener listener;
    private Economy economy;
    private Set<String> enabledWorlds = Set.of();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.enabledWorlds = new HashSet<>(getConfig().getStringList("enabled-worlds"));
        setupEconomy();

        this.itemManager = new UnstableItemManager(this);
        this.service = new UnstableService(this);
        this.gui = new UnstableGui(this);
        this.listener = new UnstableListener(this);

        UnstableCommand executor = new UnstableCommand(this);
        for (String name : new String[]{"unstable", "orbital"}) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(executor);
                cmd.setTabCompleter(executor);
            }
        }

        getServer().getPluginManager().registerEvents(listener, this);

        Bukkit.getScheduler().runTaskLater(this, this::applyWorldBorders, 40L);
        Bukkit.getScheduler().runTaskTimer(this, service::tickSecond, 20L, 20L);

        // Periodic random world anomaly every 12 minutes if players are present in Unstable SMP
        Random rng = new Random();
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            boolean anyPresent = Bukkit.getOnlinePlayers().stream().anyMatch(p -> isEnabledWorld(p.getWorld()));
            if (anyPresent && service.getCurrentAnomaly() == UnstableService.Anomaly.NONE) {
                UnstableService.Anomaly[] list = {
                        UnstableService.Anomaly.BLOOD_MOON,
                        UnstableService.Anomaly.LOW_GRAVITY,
                        UnstableService.Anomaly.METEOR_SHOWER,
                        UnstableService.Anomaly.VOID_SURGE
                };
                service.startAnomaly(list[rng.nextInt(list.length)], 90);
            }
        }, 20L * 600L, 20L * 720L);

        getLogger().info("CyberUnstableSMP (4 Custom Worlds + Orbital Strikes + Anomalies) enabled for: " + enabledWorlds);
    }

    @Override
    public void onDisable() {
        if (service != null) {
            service.saveEliminated();
            for (Player p : Bukkit.getOnlinePlayers()) service.clearHud(p);
            service.cleanupAllTempDisplays();
        }
    }

    public boolean isPlayerEliminated(java.util.UUID uuid) {
        return service != null && service.isEliminated(uuid);
    }

    @Override
    public @Nullable ChunkGenerator getDefaultWorldGenerator(@NotNull String worldName, @Nullable String id) {
        String hint = (id != null && !id.isBlank()) ? id : worldName;
        return new UnstableWorldGenerator(UnstableWorldGenerator.RealmStyle.fromId(hint));
    }

    private void applyWorldBorders() {
        for (String wName : new String[]{"unstable_smp", "unstable_great_sea", "unstable_farlands", "unstable_underworld"}) {
            World w = Bukkit.getWorld(wName);
            if (w != null) {
                w.getWorldBorder().setCenter(0.0, 0.0);
                w.getWorldBorder().setSize(8000.0);
            }
        }
    }

    private void setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) return;
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp != null) this.economy = rsp.getProvider();
    }

    public boolean isEnabledWorld(World world) {
        return enabledWorlds.isEmpty() || enabledWorlds.contains(world.getName());
    }

    public String formatMoney(double amount) {
        return economy != null ? economy.format(amount) : String.format("$%.0f", amount);
    }

    public Component color(String raw) { return AMP.deserialize(raw); }

    public void sendPrefixed(CommandSender sender, String message) {
        String prefix = getConfig().getString("prefix", "&c&lUNSTABLE &8» ");
        sender.sendMessage(color(prefix + message));
    }

    public UnstableItemManager getItemManager() { return itemManager; }
    public UnstableService getService() { return service; }
    public UnstableGui getGui() { return gui; }
    public UnstableListener getListener() { return listener; }
    public @Nullable Economy getEconomy() { return economy; }
}
