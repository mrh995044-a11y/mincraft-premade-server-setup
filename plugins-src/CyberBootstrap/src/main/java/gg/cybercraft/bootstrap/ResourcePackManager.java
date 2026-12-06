package gg.cybercraft.bootstrap;

import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class ResourcePackManager implements Listener, CommandExecutor, TabCompleter {

    private static final LegacyComponentSerializer AMPERSAND = LegacyComponentSerializer.legacyAmpersand();

    private final CyberBootstrapPlugin plugin;
    private HttpServer httpServer;
    private String activeUrl = "";
    private String activeSha1Hex = "";
    private byte[] activeSha1Bytes = null;
    private boolean httpRunning = false;
    private int httpPort = 31605;

    public ResourcePackManager(CyberBootstrapPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        plugin.saveDefaultConfig();
        reloadSettings();
    }

    public void stop() {
        if (httpServer != null) {
            try {
                httpServer.stop(0);
            } catch (Exception ignored) {
            }
            httpServer = null;
        }
        httpRunning = false;
    }

    public void reloadSettings() {
        stop();
        plugin.reloadConfig();

        File packFile = getPackFile();
        File shaFile = getShaFile();

        String cfgSha = plugin.getConfig().getString("resource-pack.sha1", "auto").trim();
        if (cfgSha.isEmpty() || cfgSha.equalsIgnoreCase("auto")) {
            activeSha1Hex = resolveLocalSha1(packFile, shaFile);
        } else {
            activeSha1Hex = cfgSha.toLowerCase(Locale.ROOT);
        }
        activeSha1Bytes = parseHexSha1(activeSha1Hex);

        String configuredUrl = plugin.getConfig().getString("resource-pack.url", "").trim();
        boolean httpEnabled = plugin.getConfig().getBoolean("resource-pack.built-in-http.enabled", false);
        httpPort = plugin.getConfig().getInt("resource-pack.built-in-http.port", 31605);
        String publicHost = plugin.getConfig().getString("resource-pack.built-in-http.public-host", "").trim();

        if (httpEnabled && packFile.isFile()) {
            startEmbeddedHttp(packFile);
        }

        if (!configuredUrl.isEmpty()) {
            activeUrl = configuredUrl;
        } else if (httpRunning && !publicHost.isEmpty()) {
            activeUrl = "http://" + publicHost + ":" + httpPort + "/cybercraft-pack.zip";
        } else {
            activeUrl = "";
        }

        if (!activeUrl.isEmpty()) {
            plugin.getLogger().info("[ResourcePack] Active URL=" + activeUrl
                    + (activeSha1Hex.isEmpty() ? "" : " (sha1=" + activeSha1Hex + ")"));
        } else {
            plugin.getLogger().info("[ResourcePack] Local pack "
                    + (packFile.isFile() ? "ready at " + packFile.getPath() : "not present")
                    + " (sha1=" + (activeSha1Hex.isEmpty() ? "none" : activeSha1Hex)
                    + "). Set resource-pack.url in config.yml or /cyberpack seturl <url> to enable auto-push.");
        }
    }

    private void startEmbeddedHttp(File packFile) {
        try {
            httpServer = HttpServer.create(new InetSocketAddress("0.0.0.0", httpPort), 0);
            httpServer.createContext("/cybercraft-pack.zip", exchange -> {
                if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())
                        && !"HEAD".equalsIgnoreCase(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(405, -1);
                    exchange.close();
                    return;
                }
                if (!packFile.isFile()) {
                    exchange.sendResponseHeaders(404, -1);
                    exchange.close();
                    return;
                }
                byte[] data = Files.readAllBytes(packFile.toPath());
                exchange.getResponseHeaders().set("Content-Type", "application/zip");
                exchange.getResponseHeaders().set("Cache-Control", "public, max-age=3600");
                if ("HEAD".equalsIgnoreCase(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(200, -1);
                } else {
                    exchange.sendResponseHeaders(200, data.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(data);
                    }
                }
                exchange.close();
            });
            httpServer.setExecutor(null);
            httpServer.start();
            httpRunning = true;
            plugin.getLogger().info("[ResourcePack] Embedded HTTP server listening on 0.0.0.0:" + httpPort + "/cybercraft-pack.zip");
        } catch (IOException ex) {
            plugin.getLogger().warning("[ResourcePack] Could not bind HTTP port " + httpPort + ": " + ex.getMessage());
            httpRunning = false;
        }
    }

    public File getPackFile() {
        return new File(plugin.getServer().getWorldContainer(), "resource-pack/cybercraft-pack.zip");
    }

    public File getShaFile() {
        return new File(plugin.getServer().getWorldContainer(), "resource-pack/cybercraft-pack.sha1");
    }

    private String resolveLocalSha1(File packFile, File shaFile) {
        if (shaFile.isFile()) {
            try {
                String content = Files.readString(shaFile.toPath(), StandardCharsets.UTF_8).trim().split("\\s+")[0];
                if (content.matches("^[0-9a-fA-F]{40}$")) {
                    return content.toLowerCase(Locale.ROOT);
                }
            } catch (IOException ignored) {
            }
        }
        if (packFile.isFile()) {
            try (FileInputStream fis = new FileInputStream(packFile)) {
                MessageDigest md = MessageDigest.getInstance("SHA-1");
                byte[] buf = new byte[8192];
                int n;
                while ((n = fis.read(buf)) > 0) {
                    md.update(buf, 0, n);
                }
                byte[] digest = md.digest();
                StringBuilder sb = new StringBuilder(40);
                for (byte b : digest) {
                    sb.append(String.format("%02x", b));
                }
                return sb.toString();
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    private byte[] parseHexSha1(String hex) {
        if (hex == null || !hex.matches("^[0-9a-fA-F]{40}$")) return null;
        byte[] out = new byte[20];
        for (int i = 0; i < 20; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    public boolean pushToPlayer(Player player) {
        if (activeUrl == null || activeUrl.isEmpty()) return false;
        UUID packId = UUID.nameUUIDFromBytes(activeUrl.getBytes(StandardCharsets.UTF_8));
        boolean required = plugin.getConfig().getBoolean("resource-pack.required", false);
        String rawPrompt = plugin.getConfig().getString("resource-pack.prompt",
                "&b&lCYBERCRAFT &fCustom HD Items Pack");
        Component prompt = AMPERSAND.deserialize(rawPrompt);
        player.setResourcePack(packId, activeUrl, activeSha1Bytes, prompt, required);
        return true;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getConfig().getBoolean("resource-pack.auto-push-on-join", true)) return;
        if (activeUrl == null || activeUrl.isEmpty()) return;
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) pushToPlayer(player);
        }, 25L);
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        Player p = event.getPlayer();
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> p.sendMessage(AMPERSAND.deserialize(
                    "&b&lCYBER&d&lCRAFT &8» &aHD Custom Resource Pack loaded! (Hand of God, Elemental Weapons & Orbital Rods)"));
            case FAILED_DOWNLOAD -> p.sendMessage(AMPERSAND.deserialize(
                    "&b&lCYBER&d&lCRAFT &8» &eCould not download custom pack — falling back cleanly to vanilla visuals."));
            default -> { }
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length > 0) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            switch (sub) {
                case "status" -> {
                    sender.sendMessage(AMPERSAND.deserialize("&b&l=== CyberCraft Resource Pack ==="));
                    sender.sendMessage(AMPERSAND.deserialize("&7Local Zip: " + (getPackFile().isFile() ? "&aFOUND" : "&cMISSING")));
                    sender.sendMessage(AMPERSAND.deserialize("&7SHA-1: &f" + (activeSha1Hex.isEmpty() ? "(none)" : activeSha1Hex)));
                    sender.sendMessage(AMPERSAND.deserialize("&7Active URL: &f" + (activeUrl.isEmpty() ? "(not configured)" : activeUrl)));
                    sender.sendMessage(AMPERSAND.deserialize("&7Embedded HTTP: " + (httpRunning ? "&aLISTENING :" + httpPort : "&7OFF")));
                    return true;
                }
                case "reload" -> {
                    if (!sender.hasPermission("cyberbootstrap.admin")) {
                        sender.sendMessage(AMPERSAND.deserialize("&cNo permission."));
                        return true;
                    }
                    reloadSettings();
                    sender.sendMessage(AMPERSAND.deserialize("&aReloaded Resource Pack settings! URL=" + (activeUrl.isEmpty() ? "(none)" : activeUrl)));
                    return true;
                }
                case "pushall" -> {
                    if (!sender.hasPermission("cyberbootstrap.admin")) {
                        sender.sendMessage(AMPERSAND.deserialize("&cNo permission."));
                        return true;
                    }
                    if (activeUrl.isEmpty()) {
                        sender.sendMessage(AMPERSAND.deserialize("&cNo URL configured yet! Run &e/cyberpack seturl <direct-zip-url>&c."));
                        return true;
                    }
                    int count = 0;
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        if (pushToPlayer(online)) count++;
                    }
                    sender.sendMessage(AMPERSAND.deserialize("&aPushed CyberCraft Resource Pack to &f" + count + " &aonline players!"));
                    return true;
                }
                case "seturl" -> {
                    if (!sender.hasPermission("cyberbootstrap.admin")) {
                        sender.sendMessage(AMPERSAND.deserialize("&cNo permission."));
                        return true;
                    }
                    if (args.length < 2) {
                        sender.sendMessage(AMPERSAND.deserialize("&cUsage: /cyberpack seturl <direct-zip-url> [sha1|auto]"));
                        return true;
                    }
                    plugin.getConfig().set("resource-pack.url", args[1]);
                    if (args.length >= 3) {
                        plugin.getConfig().set("resource-pack.sha1", args[2]);
                    }
                    plugin.saveConfig();
                    reloadSettings();
                    sender.sendMessage(AMPERSAND.deserialize("&aUpdated Resource Pack URL! Players can run &e/pack &aor rejoin to apply."));
                    return true;
                }
                default -> { }
            }
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Usage: /cyberpack <status|seturl <url>|pushall|reload>");
            return true;
        }
        if (activeUrl.isEmpty()) {
            player.sendMessage(AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &eServer auto-push URL is not configured yet!"));
            player.sendMessage(AMPERSAND.deserialize("&7Upload &fresource-pack/cybercraft-pack.zip &7(e.g. MCPacks or GitHub Releases) & set &e/cyberpack seturl <url>&7."));
            player.sendMessage(AMPERSAND.deserialize("&7SHA-1: &f" + (activeSha1Hex.isEmpty() ? "(check resource-pack/cybercraft-pack.sha1)" : activeSha1Hex)));
            return true;
        }
        pushToPlayer(player);
        player.sendMessage(AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &aSending HD Resource Pack prompt..."));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            if (sender.hasPermission("cyberbootstrap.admin")) {
                return List.of("status", "seturl", "pushall", "reload");
            }
            return List.of("status");
        }
        return List.of();
    }
}
