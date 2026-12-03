package gg.berrymc.core;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AuthManager implements Listener, CommandExecutor {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private final BerryCorePlugin plugin;
    private final File accountsFile;
    private final YamlConfiguration accountsYaml;
    private final Set<UUID> authenticated = ConcurrentHashMap.newKeySet();

    public AuthManager(BerryCorePlugin plugin) {
        this.plugin = plugin;
        this.accountsFile = new File(plugin.getDataFolder(), "accounts.yml");
        this.accountsYaml = accountsFile.exists()
                ? YamlConfiguration.loadConfiguration(accountsFile)
                : new YamlConfiguration();
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("auth.builtin-auth-enabled", true);
    }

    public boolean isAuthenticated(Player player) {
        return !isEnabled() || authenticated.contains(player.getUniqueId());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!isEnabled()) {
            return;
        }
        Player p = event.getPlayer();
        authenticated.remove(p.getUniqueId());
        String key = p.getName().toLowerCase(Locale.ROOT);
        if (accountsYaml.contains("users." + key)) {
            p.sendMessage(AMP.deserialize("&6&lBERRY&e&lMC &8» &ePlease login: &b/login <password>"));
        } else {
            p.sendMessage(AMP.deserialize("&6&lBERRY&e&lMC &8» &eWelcome! Register with: &a/register <password>"));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        authenticated.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!isAuthenticated(event.getPlayer()) && event.hasChangedBlock()) {
            event.setTo(event.getFrom());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(ChatColor.RED + "Please authenticate first (/register or /login).");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (isAuthenticated(event.getPlayer())) {
            return;
        }
        String msg = event.getMessage().toLowerCase(Locale.ROOT);
        if (!msg.startsWith("/login") && !msg.startsWith("/l ")
                && !msg.startsWith("/register") && !msg.startsWith("/reg")) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(AMP.deserialize("&cPlease /login or /register first!"));
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!isEnabled()) {
            p.sendMessage(AMP.deserialize("&eAuthentication handled externally."));
            return true;
        }
        String key = p.getName().toLowerCase(Locale.ROOT);
        int minLen = plugin.getConfig().getInt("auth.min-password-length", 4);

        if (command.getName().equalsIgnoreCase("register")) {
            if (accountsYaml.contains("users." + key)) {
                p.sendMessage(AMP.deserialize("&cAlready registered! Use &e/login <password>&c."));
                return true;
            }
            if (args.length < 1 || args[0].length() < minLen) {
                p.sendMessage(AMP.deserialize("&cUsage: /register <password> (min " + minLen + " chars)"));
                return true;
            }
            accountsYaml.set("users." + key + ".hash", sha256(p.getUniqueId() + ":" + args[0]));
            accountsYaml.set("users." + key + ".ip", p.getAddress() != null ? p.getAddress().getAddress().getHostAddress() : "");
            saveAccounts();
            authenticated.add(p.getUniqueId());
            p.sendMessage(AMP.deserialize("&aSuccessfully registered & logged in! Welcome to &6BerryMC&a!"));
            return true;
        }

        if (command.getName().equalsIgnoreCase("login")) {
            if (!accountsYaml.contains("users." + key)) {
                p.sendMessage(AMP.deserialize("&cNot registered yet! Use &a/register <password>&c."));
                return true;
            }
            if (args.length < 1) {
                p.sendMessage(AMP.deserialize("&cUsage: /login <password>"));
                return true;
            }
            String stored = accountsYaml.getString("users." + key + ".hash", "");
            if (!stored.equals(sha256(p.getUniqueId() + ":" + args[0]))) {
                p.sendMessage(AMP.deserialize("&cIncorrect password! Please try again."));
                return true;
            }
            authenticated.add(p.getUniqueId());
            p.sendMessage(AMP.deserialize("&aSuccessfully logged in!"));
            return true;
        }
        return true;
    }

    private void saveAccounts() {
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            accountsYaml.save(accountsFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed saving accounts.yml: " + ex.getMessage());
        }
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
