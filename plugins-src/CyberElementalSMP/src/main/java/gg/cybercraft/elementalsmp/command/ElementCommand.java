package gg.cybercraft.elementalsmp.command;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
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

public final class ElementCommand implements CommandExecutor, TabCompleter {

    private final ElementalSmpPlugin plugin;

    public ElementCommand(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Usage: /element <reroll|give|reload>");
                return true;
            }
            if (!checkEnabledWorld(player)) {
                return true;
            }
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            if (!data.hasElement()) {
                plugin.getElementGui().openSelectGui(player, false);
            } else {
                plugin.getElementGui().openMainGui(player);
            }
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "upgrade" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Players only.");
                    return true;
                }
                if (!player.hasPermission("elementalsmp.upgrade")) {
                    plugin.sendPrefixed(player, "&cYou do not have permission to upgrade elements.");
                    return true;
                }
                if (!checkEnabledWorld(player)) {
                    return true;
                }
                plugin.getElementGui().openUpgradeGui(player);
                return true;
            }
            case "shop" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Players only.");
                    return true;
                }
                if (!player.hasPermission("elementalsmp.shop")) {
                    plugin.sendPrefixed(player, "&cYou do not have permission to access the element shop.");
                    return true;
                }
                if (!checkEnabledWorld(player)) {
                    return true;
                }
                plugin.getElementGui().openShopGui(player);
                return true;
            }
            case "select" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Players only.");
                    return true;
                }
                if (!player.hasPermission("elementalsmp.select")) {
                    plugin.sendPrefixed(player, "&cYou do not have permission to select an element.");
                    return true;
                }
                if (!checkEnabledWorld(player)) {
                    return true;
                }
                PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                if (data.hasElement()) {
                    plugin.sendPrefixed(player, "&cYou already have an element! Buy a Reroll Token in &f/element shop&c.");
                    return true;
                }
                plugin.getElementGui().openSelectGui(player, false);
                return true;
            }
            case "reroll" -> {
                if (!sender.hasPermission("elementalsmp.reroll") && !sender.hasPermission("elementalsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cYou do not have permission to reset players' elements.");
                    return true;
                }
                if (args.length < 2) {
                    plugin.sendPrefixed(sender, "&cUsage: /element reroll <player>");
                    return true;
                }
                handleAdminReroll(sender, args[1]);
                return true;
            }
            case "give" -> {
                if (!sender.hasPermission("elementalsmp.givetoken") && !sender.hasPermission("elementalsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cYou do not have permission to give reroll tokens.");
                    return true;
                }
                if (args.length < 2) {
                    plugin.sendPrefixed(sender, "&cUsage: /element give <player> [amount]");
                    return true;
                }
                handleGiveToken(sender, args);
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("elementalsmp.reload") && !sender.hasPermission("elementalsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cYou do not have permission to reload Elemental SMP.");
                    return true;
                }
                plugin.reloadPluginConfig();
                plugin.sendPrefixed(sender, "&aCyberElementalSMP configuration reloaded.");
                return true;
            }
            default -> {
                plugin.sendPrefixed(sender, "&cUnknown subcommand. Use &f/element&c, &f/element upgrade&c, &f/element shop&c.");
                return true;
            }
        }
    }

    private boolean checkEnabledWorld(Player player) {
        if (plugin.isEnabledWorld(player.getWorld())) {
            return true;
        }
        plugin.sendPrefixed(player, plugin.getConfig().getString("messages.wrong-world",
                "&cElemental powers are only active inside &6Elemental SMP&c!"));
        return false;
    }

    private void handleAdminReroll(CommandSender sender, String targetName) {
        Player onlineTarget = Bukkit.getPlayerExact(targetName);
        OfflinePlayer target = onlineTarget != null ? onlineTarget : Bukkit.getOfflinePlayerIfCached(targetName);
        if (target == null) {
            plugin.sendPrefixed(sender, "&cPlayer not found: &f" + targetName);
            return;
        }

        PlayerData data = plugin.getDataManager().getOrCreate(target.getUniqueId());
        data.setElement(null);
        if (plugin.getConfig().getBoolean("reroll.reset-level-on-reroll", true)) {
            data.setLevel(1);
        }
        plugin.getCooldownManager().clear(target.getUniqueId());
        plugin.getDataManager().saveAsync();

        plugin.sendPrefixed(sender, "&aReset element for &f" + (target.getName() != null ? target.getName() : targetName) + "&a.");
        if (onlineTarget != null && onlineTarget.isOnline()) {
            plugin.getAbilityService().clearPassives(onlineTarget);
            plugin.sendPrefixed(onlineTarget, plugin.getConfig().getString("messages.admin-reroll-notify",
                    "&dAn admin reset your Element! Choose a new one."));
            if (plugin.isEnabledWorld(onlineTarget.getWorld())) {
                plugin.getElementGui().openSelectGui(onlineTarget, false);
            }
        }
    }

    private void handleGiveToken(CommandSender sender, String[] args) {
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.sendPrefixed(sender, "&cPlayer must be online to receive a token: &f" + args[1]);
            return;
        }
        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
            } catch (NumberFormatException ignored) {
                plugin.sendPrefixed(sender, "&cInvalid amount: &f" + args[2]);
                return;
            }
        }
        ItemStack token = plugin.getElementGui().createRerollToken(amount);
        var leftover = target.getInventory().addItem(token);
        if (!leftover.isEmpty()) {
            int overflow = leftover.values().stream().mapToInt(ItemStack::getAmount).sum();
            PlayerData data = plugin.getDataManager().getOrCreate(target.getUniqueId());
            data.setRerollTokens(data.getRerollTokens() + overflow);
            plugin.getDataManager().saveAsync();
        }
        plugin.sendPrefixed(sender, "&aGave &f" + amount + "x &dReroll Token &ato &f" + target.getName() + "&a.");
        plugin.sendPrefixed(target, "&dYou received &f" + amount + "x &dElement Reroll Token(s)!");
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>(List.of("upgrade", "shop", "select"));
            if (sender.hasPermission("elementalsmp.reroll") || sender.hasPermission("elementalsmp.admin")) {
                out.add("reroll");
            }
            if (sender.hasPermission("elementalsmp.givetoken") || sender.hasPermission("elementalsmp.admin")) {
                out.add("give");
            }
            if (sender.hasPermission("elementalsmp.reload") || sender.hasPermission("elementalsmp.admin")) {
                out.add("reload");
            }
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return out.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("reroll") || args[0].equalsIgnoreCase("give"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}
