package gg.cybercraft.bootstrap;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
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
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Auth Guardian & Automatic Fallback Auth:
 * 1. Ensures AuthMe player permissions default cleanly even if LuckPerms setup has not run yet.
 * 2. If AuthMe is absent/disabled OR failed to register /register + /login into the CommandMap,
 *    dynamically registers /register (/reg), /login, /changepassword (/changepw), and /unregister
 *    with per-user salted SHA-256 hashes in plugins/CyberBootstrap/accounts.yml and syncs Brigadier.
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

    private record AccountRecord(String salt, String hash, String uuid, String registeredAt) {}

    public FallbackAuthManager(CyberBootstrapPlugin plugin, LobbyFeatureManager lobbyFeatureManager) {
        this.plugin = plugin;
        this.lobbyFeatureManager = lobbyFeatureManager;
        this.accountsFile = new File(plugin.getDataFolder(), "accounts.yml");
    }

    public void inspectAndProtectAuth() {
        ensureAuthPermissionDefaults();

        PluginManager pm = Bukkit.getPluginManager();
        boolean authMeEnabled = pm.isPluginEnabled("AuthMe");
        Command registerCmd = Bukkit.getCommandMap().getCommand("register");
        Command loginCmd = Bukkit.getCommandMap().getCommand("login");

        if (authMeEnabled && registerCmd != null && loginCmd != null) {
            plugin.getLogger().info("[AuthCheck] AuthMe is enabled and /register + /login are registered in CommandMap.");
            return;
        }

        plugin.getLogger().warning("[AuthCheck] AuthMe unavailable or /register+/login missing "
                + "(authMeEnabled=" + authMeEnabled + ", register=" + (registerCmd != null) + ", login=" + (loginCmd != null) + "). "
                + "Activating CyberBootstrap built-in FallbackAuthManager (/register, /reg, /login, /changepassword)!");
        activateFallbackAuth();
    }

    private void ensureAuthPermissionDefaults() {
        PluginManager pm = Bukkit.getPluginManager();
        for (String permName : List.of(
                "authme.register",
                "authme.login",
                "authme.logout",
                "authme.changepassword",
                "authme.unregister"
        )) {
            Permission existing = pm.getPermission(permName);
            if (existing == null) {
                pm.addPermission(new Permission(permName, "Default player auth access", PermissionDefault.TRUE));
            } else if (existing.getDefault() == PermissionDefault.OP || existing.getDefault() == PermissionDefault.FALSE) {
                existing.setDefault(PermissionDefault.TRUE);
            }
        }
    }

    private void activateFallbackAuth() {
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

        cmdMap.register("cyberauth", new AuthBukkitCommand("login", List.of("lauth"),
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
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cCurrent password is incorrect."));
            return;
        }
        if (args[1].length() < 4 || args[1].length() > 32) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cNew password must be 4-32 characters."));
            return;
        }
        String newSalt = randomSalt();
        accounts.put(key, new AccountRecord(newSalt, sha256(newSalt + ":" + args[1]),
                rec.uuid(), rec.registeredAt()));
        saveAccounts();
        player.sendMessage(AMP.deserialize("&b&lAUTH &8» &aPassword updated!"));
    }

    private void handleUnregister(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return;
        }
        if (!isAuthenticated(player) || args.length < 1) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cUsage: &e/unregister <password>"));
            return;
        }
        String key = player.getName().toLowerCase(Locale.ROOT);
        AccountRecord rec = accounts.get(key);
        if (rec == null || !sha256(rec.salt() + ":" + args[0]).equals(rec.hash())) {
            player.sendMessage(AMP.deserialize("&b&lAUTH &8» &cPassword incorrect."));
            return;
        }
        accounts.remove(key);
        authenticatedPlayers.remove(player.getUniqueId());
        saveAccounts();
        player.sendMessage(AMP.deserialize("&b&lAUTH &8» &eAccount unregistered. Please run &a/register <password>&e."));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        authenticatedPlayers.remove(player.getUniqueId());
        player.getInventory().clear();

        Location spawn = lobbyFeatureManager.getLobbySpawn();
        if (spawn != null) {
            player.teleport(spawn);
        }

        String key = player.getName().toLowerCase(Locale.ROOT);
        if (accounts.containsKey(key)) {
            player.sendMessage(AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &ePlease log in with &a/login <password>"));
        } else {
            player.sendMessage(AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &ePlease register with &a/register <password>"));
        }

        UUID uuid = player.getUniqueId();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline() && !authenticatedPlayers.contains(uuid)) {
                p.kick(AMP.deserialize("&b&lCYBER&d&lCRAFT\n&cLogin timeout (120s). Please reconnect and register/login."));
            }
        }, 2400L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        authenticatedPlayers.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (isAuthenticated(event.getPlayer())) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
            Location freeze = from.clone();
            freeze.setYaw(to.getYaw());
            freeze.setPitch(to.getPitch());
            event.setTo(freeze);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (isAuthenticated(player)) {
            return;
        }
        String raw = event.getMessage().trim().toLowerCase(Locale.ROOT);
        String base = raw.startsWith("/") ? raw.substring(1) : raw;
        int space = base.indexOf(' ');
        String label = space >= 0 ? base.substring(0, space) : base;
        if (!label.equals("register") && !label.equals("reg")
                && !label.equals("login") && !label.equals("lauth")) {
            event.setCancelled(true);
            String key = player.getName().toLowerCase(Locale.ROOT);
            player.sendMessage(AMP.deserialize(accounts.containsKey(key)
                    ? "&b&lAUTH &8» &cPlease run &a/login <password> &cfirst!"
                    : "&b&lAUTH &8» &cPlease run &a/register <password> &cfirst!"));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onInvClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player p && !isAuthenticated(p)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p && !isAuthenticated(p)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player p && !isAuthenticated(p)) {
            event.setCancelled(true);
        }
    }

    private void loadAccounts() {
        accounts.clear();
        if (!accountsFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(accountsFile);
        ConfigurationSection sec = yaml.getConfigurationSection("accounts");
        if (sec == null) {
            return;
        }
        for (String name : sec.getKeys(false)) {
            ConfigurationSection node = sec.getConfigurationSection(name);
            if (node == null) continue;
            String salt = node.getString("salt", "");
            String hash = node.getString("hash", "");
            if (!salt.isEmpty() && !hash.isEmpty()) {
                accounts.put(name.toLowerCase(Locale.ROOT), new AccountRecord(
                        salt,
                        hash,
                        node.getString("uuid", ""),
                        node.getString("registeredAt", "")
                ));
            }
        }
    }

    private void saveAccounts() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, AccountRecord> e : accounts.entrySet()) {
            String base = "accounts." + e.getKey();
            yaml.set(base + ".salt", e.getValue().salt());
            yaml.set(base + ".hash", e.getValue().hash());
            yaml.set(base + ".uuid", e.getValue().uuid());
            yaml.set(base + ".registeredAt", e.getValue().registeredAt());
        }
        try {
            yaml.save(accountsFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed saving fallback accounts.yml: " + ex.getMessage());
        }
    }

    private static String randomSalt() {
        byte[] bytes = new byte[12];
        RNG.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(dig.length * 2);
            for (byte b : dig) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private abstract static class AuthBukkitCommand extends Command {
        protected AuthBukkitCommand(@NotNull String name, @NotNull List<String> aliases,
                                    @NotNull String description, @NotNull String usage) {
            super(name, description, usage, aliases);
        }
    }
}
