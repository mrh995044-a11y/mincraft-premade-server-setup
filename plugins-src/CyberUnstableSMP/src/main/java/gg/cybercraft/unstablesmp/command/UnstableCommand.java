package gg.cybercraft.unstablesmp.command;

import gg.cybercraft.unstablesmp.UnstableSmpPlugin;
import gg.cybercraft.unstablesmp.item.UnstableItemManager;
import gg.cybercraft.unstablesmp.service.UnstableService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class UnstableCommand implements CommandExecutor, TabCompleter {

    private final UnstableSmpPlugin plugin;

    public UnstableCommand(UnstableSmpPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("orbital")) {
            if (!(sender instanceof Player p)) return true;
            if (!plugin.isEnabledWorld(p.getWorld())) {
                plugin.sendPrefixed(p, "&cOrbitals are only active inside Unstable SMP worlds!");
                return true;
            }
            String type = args.length >= 1 ? args[0].toLowerCase(Locale.ROOT) : "tnt";
            plugin.getService().fireQuickOrbital(p, type);
            return true;
        }

        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Usage: /unstable <rtp|orbital|anomaly|hardcore|revive|give|nick>");
                return true;
            }
            plugin.getGui().openMainMenu(p);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "rtp" -> {
                if (!(sender instanceof Player p)) return true;
                String realm = args.length >= 2 ? switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "sea", "greatsea", "great_sea" -> "unstable_great_sea";
                    case "far", "farlands" -> "unstable_farlands";
                    case "under", "underworld" -> "unstable_underworld";
                    default -> "unstable_smp";
                } : "unstable_smp";
                plugin.getListener().rtpToRealm(p, realm);
                return true;
            }
            case "orbital" -> {
                if (!(sender instanceof Player p)) return true;
                if (!plugin.isEnabledWorld(p.getWorld())) {
                    plugin.sendPrefixed(p, "&cOrbitals are only active inside Unstable SMP!");
                    return true;
                }
                plugin.getService().fireQuickOrbital(p, args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "tnt");
                return true;
            }
            case "anomaly" -> {
                if (!sender.hasPermission("unstablesmp.admin")) { plugin.sendPrefixed(sender, "&cNo permission."); return true; }
                UnstableService.Anomaly a = args.length >= 2 ? switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "blood", "bloodmoon" -> UnstableService.Anomaly.BLOOD_MOON;
                    case "gravity", "lowg" -> UnstableService.Anomaly.LOW_GRAVITY;
                    case "meteor" -> UnstableService.Anomaly.METEOR_SHOWER;
                    case "void" -> UnstableService.Anomaly.VOID_SURGE;
                    default -> UnstableService.Anomaly.BLOOD_MOON;
                } : UnstableService.Anomaly.BLOOD_MOON;
                plugin.getService().startAnomaly(a, 120);
                return true;
            }
            case "hardcore" -> {
                if (!sender.hasPermission("unstablesmp.admin")) { plugin.sendPrefixed(sender, "&cNo permission."); return true; }
                boolean on = args.length < 2 || args[1].equalsIgnoreCase("on") || Boolean.parseBoolean(args[1]);
                plugin.getService().setHardcorePermanent(on);
                plugin.getService().broadcastUnstable(on
                        ? "&4&l☠ TRUE HARDCORE ENABLED (Death = Permanent Elimination)!"
                        : "&aPermanent Hardcore elimination toggled off.");
                return true;
            }
            case "status" -> {
                Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
                if (target != null) {
                    boolean elim = plugin.getService().isEliminated(target.getUniqueId());
                    plugin.sendPrefixed(sender, "&7Player &f" + target.getName() + " &8» "
                            + (elim ? "&4ELIMINATED (" + plugin.getService().getEliminationDetails(target.getUniqueId()) + ")" : "&aALIVE (1 Life Remaining)")
                            + " &8| &7Total Eliminated: &c" + plugin.getService().getEliminatedCount());
                } else {
                    plugin.sendPrefixed(sender, "&7Total Permanently Eliminated Players: &c" + plugin.getService().getEliminatedCount());
                }
                return true;
            }
            case "revive" -> {
                if (!sender.hasPermission("unstablesmp.admin")) { plugin.sendPrefixed(sender, "&cNo permission."); return true; }
                if (args.length < 2) {
                    plugin.sendPrefixed(sender, "&eUsage: /unstable revive <player|all>");
                    return true;
                }
                if (args[1].equalsIgnoreCase("all")) {
                    plugin.getService().pardonAll();
                    plugin.sendPrefixed(sender, "&aRevived ALL eliminated Unstable SMP players!");
                } else {
                    var target = Bukkit.getOfflinePlayer(args[1]);
                    plugin.getService().pardon(target.getUniqueId());
                    plugin.sendPrefixed(sender, "&aRevived &f" + args[1] + " &afor Unstable SMP!");
                }
                return true;
            }
            case "resetseason" -> {
                if (!sender.hasPermission("unstablesmp.admin")) { plugin.sendPrefixed(sender, "&cNo permission."); return true; }
                plugin.getService().pardonAll();
                Bukkit.broadcast(plugin.color("&c&l⚠ UNSTABLE SMP &8» &aNew Hardcore Season Started! All eliminated players have been revived!"));
                return true;
            }
            case "nick" -> {
                if (!sender.hasPermission("unstablesmp.admin")) { plugin.sendPrefixed(sender, "&cNo permission."); return true; }
                if (args.length >= 2) {
                    Player t = Bukkit.getPlayerExact(args[1]);
                    if (t != null) {
                        if (args.length >= 3 && args[2].equalsIgnoreCase("clear")) plugin.getService().clearNick(t);
                        else plugin.getService().assignRandomNick(t);
                        plugin.sendPrefixed(sender, "&aUpdated Unstable nick for &f" + t.getName());
                    }
                }
                return true;
            }
            case "give" -> {
                if (!sender.hasPermission("unstablesmp.admin") || args.length < 3) return true;
                Player t = Bukkit.getPlayerExact(args[1]);
                if (t == null) return true;
                String id = switch (args[2].toLowerCase(Locale.ROOT)) {
                    case "nuke" -> UnstableItemManager.ROD_NUKE;
                    case "stab" -> UnstableItemManager.ROD_STAB;
                    case "dogs" -> UnstableItemManager.ROD_DOGS;
                    case "chunk", "chunkeater" -> UnstableItemManager.ROD_CHUNK;
                    case "stasis" -> UnstableItemManager.ROD_STASIS;
                    case "cannon", "stick", "orbitalcannon" -> UnstableItemManager.ORBITAL_CANNON;
                    default -> UnstableItemManager.TOKEN_PROTAGONIST;
                };
                ItemStack stack = plugin.getItemManager().createItem(id);
                var left = t.getInventory().addItem(stack);
                for (ItemStack r : left.values()) t.getWorld().dropItemNaturally(t.getLocation(), r);
                plugin.sendPrefixed(sender, "&aGave &f" + id + " &ato &f" + t.getName());
                return true;
            }
            default -> {
                if (sender instanceof Player p) plugin.getGui().openMainMenu(p);
                return true;
            }
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("orbital")) {
            return args.length == 1 ? List.of("tnt", "wolf", "wither", "cannon") : List.of();
        }
        if (args.length == 1) {
            List<String> out = new ArrayList<>(List.of("rtp", "orbital", "status"));
            if (sender.hasPermission("unstablesmp.admin")) {
                out.addAll(List.of("anomaly", "hardcore", "revive", "resetseason", "give", "nick"));
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("rtp")) {
            return List.of("overworld", "sea", "farlands", "underworld");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give") && sender.hasPermission("unstablesmp.admin")) {
            return List.of("nuke", "stab", "dogs", "chunk", "stasis", "cannon", "protagonist");
        }
        return List.of();
    }
}
