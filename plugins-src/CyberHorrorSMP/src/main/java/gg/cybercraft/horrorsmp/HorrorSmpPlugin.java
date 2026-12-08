package gg.cybercraft.horrorsmp;

import gg.cybercraft.horrorsmp.command.HorrorCommand;
import gg.cybercraft.horrorsmp.data.HorrorDataManager;
import gg.cybercraft.horrorsmp.gui.HorrorGui;
import gg.cybercraft.horrorsmp.item.HorrorItemManager;
import gg.cybercraft.horrorsmp.listener.HorrorListener;
import gg.cybercraft.horrorsmp.service.HorrorEngine;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;

public final class HorrorSmpPlugin extends JavaPlugin {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private HorrorDataManager dataManager;
    private HorrorItemManager itemManager;
    private HorrorEngine horrorEngine;
    private HorrorGui horrorGui;
    private Set<String> enabledWorlds = Set.of();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.enabledWorlds = new HashSet<>(getConfig().getStringList("enabled-worlds"));

        this.dataManager = new HorrorDataManager(this);
        this.dataManager.load();
        this.itemManager = new HorrorItemManager(this);
        this.horrorEngine = new HorrorEngine(this);
        this.horrorGui = new HorrorGui(this);

        HorrorCommand cmdExec = new HorrorCommand(this);
        for (String name : new String[]{"horror", "sanity"}) {
            PluginCommand pc = getCommand(name);
            if (pc != null) {
                pc.setExecutor(cmdExec);
                pc.setTabCompleter(cmdExec);
            }
        }

        getServer().getPluginManager().registerEvents(new HorrorListener(this), this);

        Bukkit.getScheduler().runTaskLater(this, this::applyWorldBorder, 40L);
        Bukkit.getScheduler().runTaskTimer(this, horrorEngine::tickSecond, 20L, 20L);

        getLogger().info("CyberHorrorSMP enabled for worlds: " + enabledWorlds);
    }

    @Override
    public void onDisable() {
        if (horrorEngine != null) {
            for (Player p : Bukkit.getOnlinePlayers()) horrorEngine.hideHud(p);
            horrorEngine.cleanupAllTempDisplays();
        }
        if (dataManager != null) dataManager.saveSync();
    }

    private void applyWorldBorder() {
        double size = getConfig().getDouble("world-border-size", 10000.0);
        World w = Bukkit.getWorld("horror_smp");
        if (w != null && size > 0) {
            w.getWorldBorder().setCenter(0.0, 0.0);
            w.getWorldBorder().setSize(size);
            w.setDifficulty(org.bukkit.Difficulty.HARD);
            w.setTime(18000L);
            w.setGameRule(org.bukkit.GameRules.ADVANCE_TIME, false);
        }
    }

    public boolean isEnabledWorld(World world) {
        return world != null && (enabledWorlds.isEmpty() || enabledWorlds.contains(world.getName()));
    }

    public boolean isProtectedSpawn(Location loc) {
        if (loc == null || loc.getWorld() == null) return true;
        return loc.getWorld().getName().equals("horror_smp")
                && Math.abs(loc.getX()) <= 42.0
                && Math.abs(loc.getZ()) <= 42.0
                && loc.getY() >= 175.0;
    }

    public Component color(String raw) {
        return AMP.deserialize(raw);
    }

    public void sendPrefixed(CommandSender sender, String msg) {
        String prefix = getConfig().getString("prefix", "&4&lHORROR&c&lSMP &8» ");
        sender.sendMessage(color(prefix + msg));
    }

    public HorrorDataManager getDataManager() { return dataManager; }
    public HorrorItemManager getItemManager() { return itemManager; }
    public HorrorEngine getHorrorEngine() { return horrorEngine; }
    public HorrorGui getHorrorGui() { return horrorGui; }
}
