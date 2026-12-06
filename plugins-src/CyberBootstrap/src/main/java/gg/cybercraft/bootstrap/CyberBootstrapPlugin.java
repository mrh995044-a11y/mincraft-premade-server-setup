package gg.cybercraft.bootstrap;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.Objects;

public final class CyberBootstrapPlugin extends JavaPlugin implements Listener, CommandExecutor {

    private File stateFile;
    private YamlConfiguration stateConfig;
    private LobbyFeatureManager lobbyFeatureManager;
    private ModeMenuManager modeMenuManager;
    private FallbackAuthManager fallbackAuthManager;
    private ResourcePackManager resourcePackManager;
    private boolean bootstrapStarted;
    private boolean bootstrapRunning;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Could not create plugin data directory: " + getDataFolder());
        }
        stateFile = new File(getDataFolder(), "state.yml");
        reloadState();

        this.resourcePackManager = new ResourcePackManager(this);
        this.resourcePackManager.start();
        Bukkit.getPluginManager().registerEvents(resourcePackManager, this);
        if (getCommand("cyberpack") != null) {
            var packCmd = Objects.requireNonNull(getCommand("cyberpack"));
            packCmd.setExecutor(resourcePackManager);
            packCmd.setTabCompleter(resourcePackManager);
        }

        this.lobbyFeatureManager = new LobbyFeatureManager(this);
        this.fallbackAuthManager = new FallbackAuthManager(this, lobbyFeatureManager);
        this.lobbyFeatureManager.setFallbackAuthManager(fallbackAuthManager);

        Bukkit.getPluginManager().registerEvents(lobbyFeatureManager, this);
        for (String cmdName : new String[]{"lobby", "rate", "staff", "lobbyitems"}) {
            if (getCommand(cmdName) != null) {
                Objects.requireNonNull(getCommand(cmdName)).setExecutor(lobbyFeatureManager);
            }
        }

        this.modeMenuManager = new ModeMenuManager(this, lobbyFeatureManager);
        Bukkit.getPluginManager().registerEvents(modeMenuManager, this);
        if (getCommand("cybermenu") != null) {
            Objects.requireNonNull(getCommand("cybermenu")).setExecutor(modeMenuManager);
        }
        if (getCommand("cyberwarp") != null) {
            Objects.requireNonNull(getCommand("cyberwarp")).setExecutor(modeMenuManager);
        }
        Bukkit.getScheduler().runTaskTimer(this, modeMenuManager::tickModeSkyLobbies, 40L, 6L);

        if (getCommand("cyberbootstrap") != null) {
            Objects.requireNonNull(getCommand("cyberbootstrap")).setExecutor(this);
        }

        Bukkit.getPluginManager().registerEvents(this, this);

        if (isCompleted()) {
            getLogger().info("First-boot setup already completed (state.yml completed=true). Lobby items, AuthGuard & GUIs active.");
        } else {
            getLogger().info("First boot detected - scheduled CyberCraft automatic setup after ServerLoadEvent.");
        }
    }

    @Override
    public void onDisable() {
        if (resourcePackManager != null) {
            resourcePackManager.stop();
        }
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        // Always check AuthMe health & Brigadier/CommandMap registration after plugins & commands sync
        Bukkit.getScheduler().runTaskLater(this, fallbackAuthManager::inspectAndProtectAuth, 25L);

        if (isCompleted()) {
            // Lightweight idempotent maintenance pass on already-bootstrapped servers
            Bukkit.getScheduler().runTaskLater(this, () -> new BootstrapRunner(this).runMaintenancePass(), 45L);
            return;
        }
        if (bootstrapStarted) {
            return;
        }
        bootstrapStarted = true;
        Bukkit.getScheduler().runTaskLater(this, this::startBootstrap, 60L);
    }

    public boolean isCompleted() {
        return stateConfig != null && stateConfig.getBoolean("completed", false);
    }

    public YamlConfiguration getStateConfig() {
        return stateConfig;
    }

    public void saveStateConfig() {
        saveState();
    }

    private void reloadState() {
        if (!stateFile.exists()) {
            stateConfig = new YamlConfiguration();
            stateConfig.set("completed", false);
            saveState();
        } else {
            stateConfig = YamlConfiguration.loadConfiguration(stateFile);
        }
    }

    public void markCompleted() {
        stateConfig.set("completed", true);
        stateConfig.set("completedAt", Instant.now().toString());
        stateConfig.set("version", getPluginMeta().getVersion());
        stateConfig.set("lobbyVersion", 3);
        stateConfig.set("shrineVersion", 3);
        stateConfig.set("godSmpVersion", 2);
        stateConfig.set("unstableSmpVersion", 2);
        saveState();
        bootstrapRunning = false;
    }

    public void resetState() {
        stateConfig.set("completed", false);
        stateConfig.set("resetAt", Instant.now().toString());
        saveState();
    }

    private void saveState() {
        try {
            stateConfig.save(stateFile);
        } catch (IOException ex) {
            getLogger().warning("Failed to save state.yml: " + ex.getMessage());
        }
    }

    private void startBootstrap() {
        if (bootstrapRunning || isCompleted()) {
            return;
        }
        bootstrapRunning = true;
        new BootstrapRunner(this).start();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("cyberbootstrap.admin")) {
            sender.sendMessage("No permission.");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("rerun")) {
            if (bootstrapRunning) {
                sender.sendMessage("[CyberBootstrap] Setup is already running.");
                return true;
            }
            resetState();
            bootstrapStarted = true;
            sender.sendMessage("[CyberBootstrap] Re-running idempotent CyberCraft setup...");
            startBootstrap();
            return true;
        }

        sender.sendMessage("[CyberBootstrap] completed=" + isCompleted()
                + ", running=" + bootstrapRunning
                + ", fallbackAuth=" + fallbackAuthManager.isFallbackActive()
                + ", completedAt=" + stateConfig.getString("completedAt", "never"));
        sender.sendMessage("Usage: /cyberbootstrap [status|rerun]");
        return true;
    }
}
