package gg.berrymc.core;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Particle;
import org.bukkit.Statistic;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PerkManager implements Listener, CommandExecutor {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private final BerryCorePlugin plugin;
    private final Set<UUID> dancers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> joinMsgDisabled = ConcurrentHashMap.newKeySet();
    private final Map<UUID, ChatColor> chatColors = new ConcurrentHashMap<>();
    private final BukkitTask danceTask;

    public PerkManager(BerryCorePlugin plugin) {
        this.plugin = plugin;
        this.danceTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (UUID id : dancers) {
                Player p = Bukkit.getPlayer(id);
                if (p != null && p.isOnline()) {
                    p.getWorld().spawnParticle(Particle.NOTE, p.getLocation().add(0, 2.2, 0), 3, 0.4, 0.2, 0.4, 1.0);
                }
            }
        }, 10L, 10L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (p.hasPermission("berrycore.perk.jm") && !joinMsgDisabled.contains(p.getUniqueId())) {
            String prefix = getRankPrefix(p);
            event.joinMessage(AMP.deserialize(prefix + p.getName() + " &ejoined the lobby!"));
        } else {
            event.joinMessage(null);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        dancers.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player p = event.getPlayer();
        ChatColor col = chatColors.get(p.getUniqueId());
        if (col != null) {
            event.setMessage(col + event.getMessage());
        }
    }

    public String getRankPrefix(Player player) {
        if (plugin.getVaultChat() != null) {
            String prefix = plugin.getVaultChat().getPlayerPrefix(player);
            if (prefix != null && !prefix.isBlank()) {
                return prefix;
            }
        }
        return "&7";
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Players only.");
            return true;
        }
        String name = command.getName().toLowerCase(Locale.ROOT);
        switch (name) {
            case "dance" -> {
                if (dancers.remove(p.getUniqueId())) {
                    p.sendMessage(AMP.deserialize("&eDance mode &cdisabled&e."));
                } else {
                    dancers.add(p.getUniqueId());
                    p.sendMessage(AMP.deserialize("&d&l♪ &aDance mode enabled! Musical notes surround you."));
                }
            }
            case "chatcolor" -> {
                if (args.length < 1 || args[0].equalsIgnoreCase("reset")) {
                    chatColors.remove(p.getUniqueId());
                    p.sendMessage(AMP.deserialize("&eChat color reset to default."));
                    return true;
                }
                try {
                    ChatColor cc = ChatColor.valueOf(args[0].toUpperCase(Locale.ROOT));
                    if (!cc.isColor()) {
                        p.sendMessage(AMP.deserialize("&cPick a valid color (AQUA, GOLD, GREEN, LIGHT_PURPLE, RED, YELLOW)."));
                        return true;
                    }
                    chatColors.put(p.getUniqueId(), cc);
                    p.sendMessage(AMP.deserialize("&aChat color set to " + cc + cc.name() + "&a!"));
                } catch (IllegalArgumentException ex) {
                    p.sendMessage(AMP.deserialize("&cUnknown color. Example: &b/chatcolor AQUA"));
                }
            }
            case "jm" -> {
                if (joinMsgDisabled.remove(p.getUniqueId())) {
                    p.sendMessage(AMP.deserialize("&aVIP Join Message &lenabled&a!"));
                } else {
                    joinMsgDisabled.add(p.getUniqueId());
                    p.sendMessage(AMP.deserialize("&eVIP Join Message &cdisabled&e."));
                }
            }
            case "resetstats" -> {
                p.setStatistic(Statistic.PLAYER_KILLS, 0);
                p.setStatistic(Statistic.DEATHS, 0);
                p.sendMessage(AMP.deserialize("&aYour seasonal K/D combat stats have been reset!"));
            }
            case "editbwshop" -> {
                p.sendMessage(AMP.deserialize("&b&lBEDWARS QUICK-BUY EDITOR &8» &aOpening personalized shop layout menu..."));
                Bukkit.dispatchCommand(p, "bw quickbuy");
            }
            default -> { }
        }
        return true;
    }
}
