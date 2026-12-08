package gg.cybercraft.godsmp.command;

import gg.cybercraft.godsmp.GodSmpPlugin;
import gg.cybercraft.godsmp.data.GodPlayerData;
import gg.cybercraft.godsmp.model.GodPower;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class GodCommand implements CommandExecutor, TabCompleter {

    private final GodSmpPlugin plugin;

    public GodCommand(GodSmpPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Usage: /hog <powers|settings|op|unlock|reload>");
                return true;
            }
            if (!checkWorld(player)) return true;
            plugin.getGodGui().openPowersMenu(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "menu", "powers" -> {
                if (sender instanceof Player p && checkWorld(p)) plugin.getGodGui().openPowersMenu(p);
                else if (!(sender instanceof Player)) sender.sendMessage("Hand of God powers: 9 active (Celestial, Time, Reality, Matter, Telekinesis, Super Speed, Heat Vision, Void, Electrokinesis).");
                return true;
            }
            case "settings", "config" -> {
                if (sender instanceof Player p && checkWorld(p)) plugin.getGodGui().openSettingsMenu(p);
                return true;
            }
            case "biome" -> {
                if (!(sender instanceof Player p) || !checkWorld(p)) return true;
                GodPlayerData data = plugin.getDataManager().getOrCreate(p.getUniqueId());
                if (args.length >= 2) {
                    data.setRealityBiome(GodPlayerData.RealityBiomeChoice.fromString(args[1]));
                } else {
                    data.setRealityBiome(data.getRealityBiome().next());
                }
                plugin.getDataManager().saveAsync();
                plugin.sendPrefixed(p, "&dReality Target Biome set to " + data.getRealityBiome().getColoredLabel() + "&d!");
                return true;
            }
            case "awaken" -> {
                if (sender instanceof Player p && checkWorld(p)) {
                    plugin.getAbilityService().activateDivineAwakening(p, plugin.getDataManager().getOrCreate(p.getUniqueId()));
                }
                return true;
            }
            case "boss" -> {
                if (!sender.hasPermission("godsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cNo permission.");
                    return true;
                }
                var loc = plugin.getAbilityService().spawnOlympusTitan(true);
                plugin.sendPrefixed(sender, loc != null
                        ? "&6Spawned &lOLYMPUS TITAN &6at &e" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ()
                        : "&cFailed to spawn Olympus Titan (god_smp unloaded?).");
                return true;
            }
            case "cast" -> {
                if (sender instanceof Player p && checkWorld(p)) {
                    plugin.getAbilityService().activate(p, plugin.getDataManager().getOrCreate(p.getUniqueId()), p.isSneaking());
                }
                return true;
            }
            case "rtp" -> {
                if (sender instanceof Player p && checkWorld(p)) plugin.getGodListener().launchWildernessRtp(p);
                return true;
            }
            case "op" -> {
                if (!sender.hasPermission("godsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cNo permission.");
                    return true;
                }
                Player target = (args.length >= 3) ? Bukkit.getPlayerExact(args[2]) : (sender instanceof Player p ? p : null);
                if (target == null) {
                    plugin.sendPrefixed(sender, "&cUsage: /hog op <true|false> [player]");
                    return true;
                }
                boolean enable = args.length < 2 || Boolean.parseBoolean(args[1]);
                GodPlayerData data = plugin.getDataManager().getOrCreate(target.getUniqueId());
                data.setOpAllUnlocked(enable);
                plugin.getDataManager().saveAsync();
                plugin.sendPrefixed(sender, (enable ? "&aUnlocked" : "&eLocked") + " all 9 Hand of God powers for &f" + target.getName() + "&a.");
                return true;
            }
            case "unlock" -> {
                if (!sender.hasPermission("godsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cNo permission.");
                    return true;
                }
                if (args.length < 2) {
                    plugin.sendPrefixed(sender, "&cUsage: /hog unlock <player> [power|all]");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    plugin.sendPrefixed(sender, "&cPlayer not found.");
                    return true;
                }
                GodPlayerData data = plugin.getDataManager().getOrCreate(target.getUniqueId());
                if (args.length < 3 || args[2].equalsIgnoreCase("all")) {
                    for (GodPower gp : GodPower.values()) data.unlock(gp);
                    plugin.sendPrefixed(sender, "&aUnlocked ALL 9 Hand of God powers for &f" + target.getName() + "&a.");
                } else {
                    GodPower gp = GodPower.fromString(args[2]);
                    if (gp == null) {
                        plugin.sendPrefixed(sender, "&cUnknown power.");
                        return true;
                    }
                    data.unlock(gp);
                    data.setActivePower(gp);
                    plugin.sendPrefixed(sender, "&aUnlocked " + gp.getColoredName() + " &afor &f" + target.getName() + "&a.");
                }
                plugin.getGodListener().syncHandRelic(target);
                plugin.getDataManager().saveAsync();
                return true;
            }
            case "guide" -> {
                plugin.sendPrefixed(sender, "&6&l=== HAND OF GOD SMP GUIDE ===");
                plugin.sendPrefixed(sender, "&7Powers: &6Celestial, Time, Reality, Matter, Telekinesis, Super Speed, Heat Vision, Void, Electrokinesis");
                plugin.sendPrefixed(sender, "&7Open Powers Menu: &e/god &7or Left-Click your &6Hand of God Relic&7.");
                plugin.sendPrefixed(sender, "&7Settings & Biomes: &d/hog settings &7or &d/hog biome <name>&7.");
                plugin.sendPrefixed(sender, "&7Cast Power: &eRight-Click &7(Shift+RMB for Moonfall / Time Anchor / Telekinesis Slam).");
                plugin.sendPrefixed(sender, "&7Unlock each power for &a30 XP Levels &7in Survival (persists through death!).");
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("godsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cNo permission.");
                    return true;
                }
                plugin.reloadPluginConfig();
                plugin.sendPrefixed(sender, "&aCyberGodSMP reloaded.");
                return true;
            }
            default -> {
                plugin.sendPrefixed(sender, "&cUsage: /god [menu|settings|biome|cast|rtp|guide|op|unlock]");
                return true;
            }
        }
    }

    private boolean checkWorld(Player p) {
        if (!plugin.isEnabledWorld(p.getWorld())) {
            plugin.sendPrefixed(p, "&cHand of God powers are only active inside &6God SMP&c!");
            return false;
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>(List.of("menu", "settings", "biome", "cast", "awaken", "rtp", "guide"));
            if (sender.hasPermission("godsmp.admin")) out.addAll(List.of("op", "unlock", "boss", "reload"));
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("biome")) {
            return List.of("CHERRY_GROVE", "DEEP_DARK", "CRIMSON_FOREST", "ICE_SPIKES", "MUSHROOM_FIELDS");
        }
        return List.of();
    }
}
