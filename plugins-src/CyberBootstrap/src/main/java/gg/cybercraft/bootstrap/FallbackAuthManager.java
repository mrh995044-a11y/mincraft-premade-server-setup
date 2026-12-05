package gg.cybercraft.bootstrap;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Auth Guardian & Automatic Fallback Auth:
 * 1. Quarantines legacy AuthMe-*-Paper*.jar if AuthMe-*-Spigot*.jar is also present.
 * 2. Ensures all AuthMe 6.x player permissions default to TRUE even before LuckPerms updates.
 * 3. Refreshes Brigadier/Bukkit CommandMap (`syncCommands()` + `player.updateCommands()` on join).
 * 4. If AuthMe is absent/disabled OR /register + /login are missing or broken in CommandMap,
 *    dynamically registers and handles /register (/reg), /login (/lauth), /changepassword, and /unregister
 *    with salted SHA-256 hashes in plugins/CyberBootstrap/accounts.yml.
 */
public final class FallbackAuthManager implements Listener {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();
    private static final SecureRandom RNG = new SecureRandom();

    private final CyberBootstrapPlugin plugin;
    private final LobbyFeatureManager lobbyFeatureManager;
    private final File accountsFile;
    private final Map<String, AccountRecord> accounts = new ConcurrentHashMap<>();
    private final Set<UUID> authenticatedPlayers = ConcurrentHashMap.newKeySet();
    private volatile boolean fallbackActive = false;
    private volatile boolean safetyListenerRegistered = false;

    private record AccountRecord(String salt, String hash, String uuid, String registeredAt) {}

    public FallbackAuthManager(CyberBootstrapPlugin plugin, LobbyFeatureManager lobbyFeatureManager) {
        this.plugin = plugin;
        this.lobbyFeatureManager = lobbyFeatureManager;
        this.accountsFile = new File(plugin.getDataFolder(), "accounts.yml");
    }

    public void inspectAndProtectAuth() {
        quarantineBrokenPaperAuthMeJar();
        ensureAuthPermissionDefaults();

        if (!safetyListenerRegistered) {
            safetyListenerRegistered = true;
            Bukkit.getPluginManager().registerEvents(new AuthSyncAndPreprocessGuard(), plugin);
        }

        PluginManager pm = Bukkit.getPluginManager();
        boolean authMePaperLoaded = isPaperAuthMeJarLoaded(pm);
        boolean authMeEnabled = pm.isPluginEnabled("AuthMe") && !authMePaperLoaded;
        Command registerCmd = Bukkit.getCommandMap().getCommand("register");
        Command loginCmd = Bukkit.getCommandMap().getCommand("login");

        boolean registerFunctional = !authMePaperLoaded && isAuthCommandFunctional(registerCmd);
        boolean loginFunctional = !authMePaperLoaded && isAuthCommandFunctional(loginCmd);

        if (authMeEnabled && registerFunctional && loginFunctional) {
            syncServerCommands();
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.updateCommands();
            }
            plugin.getLogger().info("[AuthCheck] AuthMe is enabled and /register + /login are registered in CommandMap.");
            return;
        }

        plugin.getLogger().warning("[AuthCheck] AuthMe unavailable or /register+/login missing "
                + "(authMeEnabled=" + authMeEnabled + ", paperBuild=" + authMePaperLoaded
                + ", register=" + registerFunctional + ", login=" + loginFunctional + "). "
                + "Activating CyberBootstrap built-in FallbackAuthManager (/register, /reg, /login, /l, /changepassword)!");
        activateFallbackAuth();
    }

    private boolean isPaperAuthMeJarLoaded(PluginManager pm) {
        var authMe = pm.getPlugin("AuthMe");
        if (authMe == null) return false;
        try {
            var loc = authMe.getClass().getProtectionDomain().getCodeSource().getLocation();
            if (loc == null) return false;
            String fileName = new File(loc.getPath()).getName().toLowerCase(Locale.ROOT);
            return fileName.contains("-paper") || fileName.contains("paper-");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean isAuthCommandFunctional(Command cmd) {
        if (cmd == null) return false;
        if (cmd instanceof PluginCommand pc) {
            return pc.getPlugin() != null && pc.getPlugin().isEnabled();
        }
        return true;
    }

    private void quarantineBrokenPaperAuthMeJar() {
        File pluginsDir = plugin.getDataFolder().getParentFile();
        if (pluginsDir == null || !pluginsDir.isDirectory()) return;
        File[] files = pluginsDir.listFiles();
        if (files == null) return;

        boolean hasSpigot = false;
        File paperJar = null;
        for (File f : files) {
            String n = f.getName();
            if (n.startsWith("AuthMe-") && n.contains("Spigot") && n.endsWith(".jar")) {
                hasSpigot = true;
            } else if (n.startsWith("AuthMe-") && n.contains("-Paper") && n.endsWith(".jar")) {
                paperJar = f;
            }
        }
        if (paperJar != null && hasSpigot) {
            File disabled = new File(pluginsDir, paperJar.getName() + ".disabled");
            if (paperJar.renameTo(disabled)) {
                plugin.getLogger().warning("[AuthCheck] Disabled duplicate legacy " + paperJar.getName()
                        + " in favor of AuthMe-Spigot-1.21.jar.");
            }
        }
    }

    private void ensureAuthPermissionDefaults() {
        PluginManager pm = Bukkit.getPluginManager();
        for (String permName : List.of(
                "authme.player.register",
                "authme.player.login",
                "authme.player.logout",
                "authme.player.changepassword",
                "authme.player.unregister",
                "authme.player.canbeforced",
                "authme.player.seeownaccounts",
                "authme.player.email.add",
                "authme.player.email.change",
                "authme.player.email.recover",
                "authme.player.premium",
                "authme.player.freemium",
                "authme.register",
                "authme.login",
                "authme.logout",
                "authme.changepassword",
                "authme.unregister"
        )) {
            Permission existing = pm.getPermission(permName);
            if (existing == null) {
                pm.addPermission(new Permission(permName, "Default player auth access", PermissionDefault.TRUE));
            } else if (existing.getDefault() != PermissionDefault.TRUE) {
                existing.setDefault(PermissionDefault.TRUE);
            }
        }
    }

    private final class AuthSyncAndPreprocessGuard implements Listener {
        @EventHandler
        public void onPlayerJoinRefreshCommands(PlayerJoinEvent event) {
            Player player = event.getPlayer();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    player.updateCommands();
                }
            }, 2L);
        }

        @EventHandler(priority = EventPriority.LOW)
        public void onPreprocessAuthFallback(PlayerCommandPreprocessEvent event) {
            if (fallbackActive) {
                return; // Handled directly by FallbackAuthManager listener
            }
            String raw = event.getMessage().trim();
            if (!raw.startsWith("/")) return;
            String[] tokens = raw.substring(1).split("\\s+");
            if (tokens.length == 0) return;

            String label = tokens[0].toLowerCase(Locale.ROOT);
            int colon = label.indexOf(':');
            if (colon >= 0) label = label.substring(colon + 1);

            boolean isRegister = label.equals("register") || label.equals("reg");
            boolean isLogin = label.equals("login") || label.equals("l") || label.equals("log");
            if (!isRegister && !isLogin) return;

            PluginManager pm = Bukkit.getPluginManager();
            boolean paperJar = isPaperAuthMeJarLoaded(pm);
            Command regCmd = Bukkit.getCommandMap().getCommand("register");
            Command logCmd = Bukkit.getCommandMap().getCommand("login");
            if (!paperJar && isAuthCommandFunctional(regCmd) && isAuthCommandFunctional(logCmd)) {
                return; // AuthMe command pipeline is active and healthy
            }

            // Safety net: if AuthMe failed to expose /register or /login, never leave the player with "Unknown command"
            activateFallbackAuth();
            event.setCancelled(true);
            String[] args = tokens.length > 1 ? Arrays.copyOfRange(tokens, 1, tokens.length) : new String[0];
            if (isRegister) {
                handleRegister(event.getPlayer(), args);
            } else {
                handleLogin(event.getPlayer(), args);
            }
        }
    }

    private synchronized void activateFallbackAuth() {
        if (fallbackActive) {
            return;
        }
        fallbackActive = true;
        loadAccounts();

        var cmdMap = Bukkit.getCommandMap();
        cmdMap.register("cyberauth", new AuthBukkitCommand("register", List.of("reg"),
                "Register your cracked account", "/register <password> [confirmPassword]") {
            @Override
            public boolean execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
                handleRegister(sender, args);
                return true;
            }
        });

        cmdMap.register("cyberauth", new AuthBukkitCommand("login", List.of("l", "lauth", "log"),
                "Log in to your account", "/login <password>") {
            @Override
            public boolean execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
                handleLogin(sender, args);
                return true;
            }
        });

        cmdMap.register("cyberauth", new AuthBukkitCommand("changepassword", List.of("changepw", "cp"),
                "Change your password", "/changepassword <oldPassword> <newPassword>") {
            @Override
            public boolean execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
                handleChangePassword(sender, args);
                return true;
            }
        });

        cmdMap.register("cyberauth", new AuthBukkitCommand("unregister", List.of("unreg"),
                "Unregister an account", "/unregister <password>") {
            @Override
            public boolean execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
                handleUnregister(sender, args);
                return true;
            }
        });

        syncServerCommands();
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.updateCommands();
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public boolean isFallbackActive() {
        return fallbackActive;
    }

    public boolean isAuthenticated(Player player) {
        if (!fallbackActive) {
            return true;
        }
        return authenticatedPlayers.contains(player.getUniqueId());
    }

    private void syncServerCommands() {
        try {
            Method m = Bukkit.getServer().getClass().getMethod("syncCommands");
            m.invoke(Bukkit.getServer());
        } catch (Throwable ex) {
            plugin.getLogger().warning("Could not invoke syncCommands(): " + ex.getMessage());
        }
    }

    private void handleRegister(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return;
        }
        String key = player.getName().toLowerCase(Locale.ROOT);
        if (accounts.containsKey(key)) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &eYou are already registered! Use &a/login <password>&e."));
            return;
        }
        if (args.length < 1) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cUsage: &e/register <password>"));
            return;
        }
        String pass = args[0];
        if (args.length >= 2 && !pass.equals(args[1])) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cPasswords do not match! Use &e/register <password> <password>&c."));
            return;
        }
        if (pass.length() < 4 || pass.length() > 32) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cPassword must be between 4 and 32 characters."));
            return;
        }
        String salt = randomSalt();
        String hash = sha256(salt + ":" + pass);
        accounts.put(key, new AccountRecord(salt, hash, player.getUniqueId().toString(), Instant.now().toString()));
        saveAccounts();
        authenticatedPlayers.add(player.getUniqueId());
        player.setNoDamageTicks(0);
        player.sendMessage(AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &aSuccessfully registered and logged in!"));
        lobbyFeatureManager.equipLobbyHotbar(player);
    }

    private void handleLogin(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return;
        }
        String key = player.getName().toLowerCase(Locale.ROOT);
        AccountRecord rec = accounts.get(key);
        if (rec == null) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &eYou are not registered yet! Use &a/register <password>&e."));
            return;
        }
        if (authenticatedPlayers.contains(player.getUniqueId())) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &aYou are already logged in!"));
            return;
        }
        if (args.length < 1) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cUsage: &e/login <password>"));
            return;
        }
        String attempt = sha256(rec.salt() + ":" + args[0]);
        if (!attempt.equals(rec.hash())) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cIncorrect password! Please try again."));
            return;
        }
        authenticatedPlayers.add(player.getUniqueId());
        player.setNoDamageTicks(0);
        player.sendMessage(AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &aWelcome back! Logged in."));
        lobbyFeatureManager.equipLobbyHotbar(player);
    }

    private void handleChangePassword(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return;
        }
        if (!isAuthenticated(player)) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cPlease log in first."));
            return;
        }
        if (args.length < 2) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cUsage: &e/changepassword <old> <new>"));
            return;
        }
        String key = player.getName().toLowerCase(Locale.ROOT);
        AccountRecord rec = accounts.get(key);
        if (rec == null || !sha256(rec.salt() + ":" + args[0]).equals(rec.hash())) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cOld password is incorrect."));
            return;
        }
        if (args[1].length() < 4 || args[1].length() > 32) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cNew password must be 4-32 characters."));
            return;
        }
        String salt = randomSalt();
        accounts.put(key, new AccountRecord(salt, sha256(salt + ":" + args[1]), rec.uuid(), rec.registeredAt()));
        saveAccounts();
        player.sendMessage(AMP.deserialize("&b&lAUTH &8» &aPassword updated!"));
    }

    private void handleUnregister(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return;
        }
        if (!isAuthenticated(player)) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cPlease log in first."));
            return;
        }
        if (args.length < 1) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cUsage: &e/unregister <password>"));
            return;
        }
        String key = player.getName().toLowerCase(Locale.ROOT);
        AccountRecord rec = accounts.get(key);
        if (rec == null || !sha256(rec.salt() + ":" + args[0]).equals(rec.hash())) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cIncorrect password."));
            return;
        }
        accounts.remove(key);
        authenticatedPlayers.remove(player.getUniqueId());
        saveAccounts();
        player.sendMessage(AMP.deserialize("&b&lAUTH &8» &eAccount unregistered. Use &a/register <password> &eto re-register."));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        authenticatedPlayers.remove(player.getUniqueId());
        String key = player.getName().toLowerCase(Locale.ROOT);
        boolean registered = accounts.containsKey(key);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || authenticatedPlayers.contains(player.getUniqueId())) return;
            if (registered) {
                player.sendMessage(AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &ePlease login with: &b/login <password>"));
            } else {
                player.sendMessage(AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &ePlease register with: &b/register <password>"));
            }
        }, 10L);

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!player.isOnline() || authenticatedPlayers.contains(player.getUniqueId())) {
                task.cancel();
                return;
            }
            if (accounts.containsKey(key)) {
                player.sendMessage(AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &ePlease login with: &b/login <password>"));
            } else {
                player.sendMessage(AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &ePlease register with: &b/register <password>"));
            }
        }, 100L, 100L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        authenticatedPlayers.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (isAuthenticated(event.getPlayer())) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;
        if (from.getBlockX() != to.getBlockX() || from.getBlockZ() != to.getBlockZ() || to.getY() > from.getY()) {
            event.setTo(from);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(AMP.deserialize("&cPlease authenticate first: /register <password> or /login <password>"));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        if (isAuthenticated(event.getPlayer())) return;
        String lower = event.getMessage().toLowerCase(Locale.ROOT);
        if (lower.startsWith("/login") || lower.startsWith("/lauth") || lower.startsWith("/log ")
                || lower.startsWith("/register") || lower.startsWith("/reg")) {
            return;
        }
        event.setCancelled(true);
        event.getPlayer().sendMessage(AMP.deserialize("&cPlease authenticate first: /register <password> or /login <password>"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p && !isAuthenticated(p)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player p && !isAuthenticated(p)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventory(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player p && !isAuthenticated(p)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    private void loadAccounts() {
        accounts.clear();
        if (!accountsFile.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(accountsFile);
        ConfigurationSection sec = yaml.getConfigurationSection("accounts");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            ConfigurationSection c = sec.getConfigurationSection(key);
            if (c == null) continue;
            accounts.put(key.toLowerCase(Locale.ROOT), new AccountRecord(
                    c.getString("salt", ""),
                    c.getString("hash", ""),
                    c.getString("uuid", ""),
                    c.getString("registered-at", "")
            ));
        }
    }

    private void saveAccounts() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, AccountRecord> e : accounts.entrySet()) {
            String base = "accounts." + e.getKey();
            yaml.set(base + ".salt", e.getValue().salt());
            yaml.set(base + ".hash", e.getValue().hash());
            yaml.set(base + ".uuid", e.getValue().uuid());
            yaml.set(base + ".registered-at", e.getValue().registeredAt());
        }
        try {
            File parent = accountsFile.getParentFile();
            if (parent != null) parent.mkdirs();
            yaml.save(accountsFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save accounts.yml: " + ex.getMessage());
        }
    }

    private static String randomSalt() {
        byte[] bytes = new byte[16];
        RNG.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(dig.length * 2);
            for (byte b : dig) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private abstract static class AuthBukkitCommand extends Command {
        protected AuthBukkitCommand(String name, List<String> aliases, String desc, String usage) {
            super(name, desc, usage, aliases);
            setPermission(null);
        }

        @Override
        public boolean testPermissionSilent(@NotNull CommandSender target) {
            return true;
        }
    }
}
