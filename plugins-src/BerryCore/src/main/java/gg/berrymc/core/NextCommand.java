package gg.berrymc.core;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class NextCommand implements CommandExecutor {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();
    private final BerryCorePlugin plugin;

    public NextCommand(BerryCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!plugin.getAuthManager().isAuthenticated(player)) {
            player.sendMessage(AMP.deserialize("&cPlease /login or /register before switching servers!"));
            return true;
        }

        List<String> pool = plugin.getConfig().getStringList("next-server-pool");
        String target = args.length > 0 ? args[0].toLowerCase()
                : plugin.getConfig().getString("next-default-target", "bedwars");

        if (args.length == 0 && !pool.isEmpty()) {
            String cur = plugin.getConfig().getString("server-display-name", "").toLowerCase();
            for (String candidate : pool) {
                if (!cur.contains(candidate.toLowerCase())) {
                    target = candidate;
                    break;
                }
            }
        }

        player.sendMessage(AMP.deserialize("&6&lBERRY&e&lMC &8» &aSending you to next server: &e" + target + "&a..."));
        plugin.sendToProxyServer(player, target);
        return true;
    }
}
