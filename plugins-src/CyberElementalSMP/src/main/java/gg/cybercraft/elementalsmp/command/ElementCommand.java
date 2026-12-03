package gg.cybercraft.elementalsmp.command;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.manager.ClanManager;
import gg.cybercraft.elementalsmp.manager.EventManager;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.model.Element;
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
import java.util.UUID;

public final class ElementCommand implements CommandExecutor, TabCompleter {

    private final ElementalSmpPlugin plugin;

    public ElementCommand(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("cast")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Players only.");
                return true;
            }
            return handleCast(player, args);
        }

        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Usage: /element <reroll|give|unlock|event|reload>");
                return true;
            }
            if (!checkEnabledWorld(player)) return true;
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
            case "cast" -> {
                if (!(sender instanceof Player player)) return true;
                String[] sliced = args.length > 1 ? new String[]{args[1]} : new String[0];
                return handleCast(player, sliced);
            }
            case "upgrade" -> {
                if (!(sender instanceof Player player)) return true;
                if (!player.hasPermission("elementalsmp.upgrade")) {
                    plugin.sendPrefixed(player, "&cNo permission.");
                    return true;
                }
                if (checkEnabledWorld(player)) plugin.getElementGui().openUpgradeGui(player);
                return true;
            }
            case "shop" -> {
                if (!(sender instanceof Player player)) return true;
                if (!player.hasPermission("elementalsmp.shop")) {
                    plugin.sendPrefixed(player, "&cNo permission.");
                    return true;
                }
                if (checkEnabledWorld(player)) plugin.getElementGui().openShopGui(player);
                return true;
            }
            case "recipes" -> {
                if (!(sender instanceof Player player)) return true;
                plugin.getElementGui().openRecipesGui(player);
                return true;
            }
            case "select" -> {
                if (!(sender instanceof Player player)) return true;
                if (!checkEnabledWorld(player)) return true;
                PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                if (data.hasElement()) {
                    plugin.sendPrefixed(player, "&cYou already have an element! Craft or buy an Elemental Reroller.");
                    return true;
                }
                plugin.getElementGui().openSelectGui(player, false);
                return true;
            }
            case "guide" -> {
                sendGuide(sender);
                return true;
            }
            case "clan" -> {
                if (!(sender instanceof Player player)) return true;
                handleClan(player, args);
                return true;
            }
            case "event" -> {
                handleEvent(sender, args);
                return true;
            }
            case "unlock" -> {
                if (!sender.hasPermission("elementalsmp.unlock") && !sender.hasPermission("elementalsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cNo permission.");
                    return true;
                }
                if (args.length < 3) {
                    plugin.sendPrefixed(sender, "&cUsage: /element unlock <player> <light|shadow>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                Element el = Element.fromString(args[2]);
                if (target == null || el == null || !el.isRare()) {
                    plugin.sendPrefixed(sender, "&cSpecify an online player and &elight&c or &5shadow&c.");
                    return true;
                }
                PlayerData data = plugin.getDataManager().getOrCreate(target.getUniqueId());
                data.unlockElement(el);
                plugin.getDataManager().saveAsync();
                plugin.sendPrefixed(sender, "&aUnlocked " + el.getColoredName() + " &afor &f" + target.getName() + "&a.");
                plugin.sendPrefixed(target, "&aYou unlocked the rare " + el.getColoredName() + " &aelement!");
                return true;
            }
            case "reroll" -> {
                if (!sender.hasPermission("elementalsmp.reroll") && !sender.hasPermission("elementalsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cNo permission.");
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
                    plugin.sendPrefixed(sender, "&cNo permission.");
                    return true;
                }
                if (args.length < 2) {
                    plugin.sendPrefixed(sender, "&cUsage: /element give <player> [reroll|mana|fragment|talisman|lightcore|shadowcore|shard|codex] [amount]");
                    return true;
                }
                handleGiveItem(sender, args);
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("elementalsmp.reload") && !sender.hasPermission("elementalsmp.admin")) {
                    plugin.sendPrefixed(sender, "&cNo permission.");
                    return true;
                }
                plugin.reloadPluginConfig();
                plugin.sendPrefixed(sender, "&aCyberElementalSMP configuration reloaded.");
                return true;
            }
            default -> {
                plugin.sendPrefixed(sender, "&cUsage: /element [upgrade|shop|recipes|guide|clan|event|cast <1-3>]");
                return true;
            }
        }
    }

    private boolean handleCast(Player player, String[] args) {
        if (!checkEnabledWorld(player)) return true;
        int slot = 1;
        if (args.length >= 1) {
            try {
                slot = Math.max(1, Math.min(3, Integer.parseInt(args[0])));
            } catch (NumberFormatException ignored) {
                plugin.sendPrefixed(player, "&cUsage: /cast <1|2|3>");
                return true;
            }
        }
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        plugin.getAbilityService().activateSkill(player, data, slot);
        return true;
    }

    private void handleClan(Player player, String[] args) {
        ClanManager cm = plugin.getClanManager();
        if (args.length < 2 || args[1].equalsIgnoreCase("info")) {
            ClanManager.Clan clan = (args.length >= 3) ? cm.getClanByName(args[2]) : cm.getClanOf(player.getUniqueId());
            if (clan == null) {
                plugin.sendPrefixed(player, "&7You are not in a clan. Create one: &f/element clan create <name> <TAG>");
                return;
            }
            plugin.sendPrefixed(player, "&b&lCLAN [" + clan.getTag() + "] " + clan.getName()
                    + " &8| &7Members: &f" + clan.getMembers().size()
                    + " &8| &aAllies: &f" + clan.getAllies().size()
                    + " &8| &cWars: &f" + clan.getWars().size());
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "create" -> {
                if (args.length < 4) {
                    plugin.sendPrefixed(player, "&cUsage: /element clan create <name> <tag>");
                    return;
                }
                String name = args[2];
                String tag = args[3];
                if (name.length() > 16 || tag.length() > 5) {
                    plugin.sendPrefixed(player, "&cMax clan name 16 chars, tag 5 chars.");
                    return;
                }
                if (cm.createClan(player.getUniqueId(), name, tag)) {
                    plugin.sendPrefixed(player, "&aFounded Elemental Nation &b[" + tag.toUpperCase(Locale.ROOT) + "] " + name + "&a!");
                } else {
                    plugin.sendPrefixed(player, "&cLeave your current clan or pick a unique name.");
                }
            }
            case "invite" -> {
                ClanManager.Clan clan = cm.getClanOf(player.getUniqueId());
                if (clan == null || !clan.getLeader().equals(player.getUniqueId())) {
                    plugin.sendPrefixed(player, "&cOnly a Clan Leader can invite players.");
                    return;
                }
                if (args.length < 3) {
                    plugin.sendPrefixed(player, "&cUsage: /element clan invite <player>");
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    plugin.sendPrefixed(player, "&cPlayer must be online.");
                    return;
                }
                cm.invite(target.getUniqueId(), clan);
                plugin.sendPrefixed(player, "&aInvited &f" + target.getName() + " &ato &b" + clan.getName() + "&a.");
                plugin.sendPrefixed(target, "&b" + player.getName() + " &7invited you to join clan &b[" + clan.getTag() + "] " + clan.getName() + "&7! Run &f/element clan accept");
            }
            case "accept" -> {
                ClanManager.Clan joined = cm.acceptInvite(player.getUniqueId());
                if (joined == null) {
                    plugin.sendPrefixed(player, "&cNo valid invite found (or clan is full / you are already in one).");
                } else {
                    plugin.sendPrefixed(player, "&aJoined Elemental Nation &b[" + joined.getTag() + "] " + joined.getName() + "&a!");
                }
            }
            case "leave" -> {
                if (cm.leaveClan(player.getUniqueId())) {
                    plugin.sendPrefixed(player, "&eYou left your Elemental Clan.");
                } else {
                    plugin.sendPrefixed(player, "&cYou are not in a clan.");
                }
            }
            case "ally", "war" -> {
                ClanManager.Clan mine = cm.getClanOf(player.getUniqueId());
                if (mine == null || !mine.getLeader().equals(player.getUniqueId()) || args.length < 3) {
                    plugin.sendPrefixed(player, "&cClan Leaders: /element clan <ally|war> <clanName>");
                    return;
                }
                ClanManager.Clan other = cm.getClanByName(args[2]);
                if (other == null || other.getKey().equals(mine.getKey())) {
                    plugin.sendPrefixed(player, "&cTarget clan not found.");
                    return;
                }
                if (args[1].equalsIgnoreCase("ally")) {
                    mine.getWars().remove(other.getKey());
                    mine.getAllies().add(other.getKey());
                    cm.saveSync();
                    plugin.sendPrefixed(player, "&aMarked &b" + other.getName() + " &aas Ally (mutual friendly-fire off when reciprocated).");
                } else {
                    mine.getAllies().remove(other.getKey());
                    mine.getWars().add(other.getKey());
                    cm.saveSync();
                    plugin.sendPrefixed(player, "&cDeclared Elemental War against &f" + other.getName() + "&c!");
                }
            }
            case "list" -> {
                if (cm.getAllClans().isEmpty()) {
                    plugin.sendPrefixed(player, "&7No clans exist yet. Start the first via &f/element clan create&7!");
                    return;
                }
                StringBuilder sb = new StringBuilder("&bClans: ");
                for (ClanManager.Clan c : cm.getAllClans()) {
                    sb.append("&f[").append(c.getTag()).append("] ").append(c.getName())
                            .append(" &7(").append(c.getMembers().size()).append(") &8| ");
                }
                plugin.sendPrefixed(player, sb.toString());
            }
            default -> plugin.sendPrefixed(player, "&cUsage: /element clan <create|invite|accept|leave|ally|war|info|list>");
        }
    }

    private void handleEvent(CommandSender sender, String[] args) {
        EventManager em = plugin.getEventManager();
        if (args.length < 2 || args[1].equalsIgnoreCase("info")) {
            plugin.sendPrefixed(sender, em.getStatusSummary());
            return;
        }
        if (!sender.hasPermission("elementalsmp.event") && !sender.hasPermission("elementalsmp.admin")) {
            plugin.sendPrefixed(sender, "&cNo permission.");
            return;
        }
        if (args[1].equalsIgnoreCase("start")) {
            EventManager.EventType type = (args.length >= 3 && args[2].equalsIgnoreCase("heist"))
                    ? EventManager.EventType.HEIST : EventManager.EventType.CONVERGENCE;
            if (!em.startEvent(type)) {
                plugin.sendPrefixed(sender, "&cAn event is already running (or elemental_smp is unloaded).");
            }
        } else if (args[1].equalsIgnoreCase("stop")) {
            em.stopEvent(true);
            plugin.sendPrefixed(sender, "&eStopped active Elemental event.");
        }
    }

    private void sendGuide(CommandSender sender) {
        plugin.sendPrefixed(sender, "&6&l=== ELEMENTAL SMP GUIDE (8 ELEMENTS) ===");
        plugin.sendPrefixed(sender, "&fElements: &cFire &8· &bWater &8· &aEarth &8· &fAir &8· &eLightning &8· &3Ice &8· &e★Light &8· &5★Shadow");
        plugin.sendPrefixed(sender, "&fCast Skills: &a[Lv.1] Right-Click Empty &8| &b[Lv.2] Sneak+Right-Click &8| &d[Lv.3] Press F / /cast 3");
        plugin.sendPrefixed(sender, "&fPassives: &7Fire Aspect II + Auto-Smelt, Haste II, Conduit/Regen, Static Shock, Frostbite, Smite II, Soul Leech");
        plugin.sendPrefixed(sender, "&fProgression: &7Mine &dElemental Shards &7(8%), kill rivals for &6Core Fragments&7, craft in &e/element recipes");
        plugin.sendPrefixed(sender, "&fClans & Events: &f/element clan &8| &f/element event &8| &c15s Combat Tag &8| &7Claiming via Golden Shovel");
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
        UUID id = target.getUniqueId();
        PlayerData data = plugin.getDataManager().getOrCreate(id);
        data.setElement(null);
        if (plugin.getConfig().getBoolean("reroll.reset-level-on-reroll", true)) {
            data.setLevel(1);
        }
        plugin.getCooldownManager().clear(id);
        plugin.getDataManager().saveAsync();

        plugin.sendPrefixed(sender, "&aReset element for &f" + (target.getName() != null ? target.getName() : targetName) + "&a.");
        if (onlineTarget != null && onlineTarget.isOnline()) {
            plugin.getAbilityService().clearPassives(onlineTarget);
            plugin.sendPrefixed(onlineTarget, "&dAn admin reset your Element! Choose a new one.");
            if (plugin.isEnabledWorld(onlineTarget.getWorld())) {
                plugin.getElementGui().openSelectGui(onlineTarget, false);
            }
        }
    }

    private void handleGiveItem(CommandSender sender, String[] args) {
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.sendPrefixed(sender, "&cPlayer must be online: &f" + args[1]);
            return;
        }
        String itemId = ItemManager.ID_REROLL;
        int amount = 1;
        if (args.length >= 3) {
            String raw = args[2].toLowerCase(Locale.ROOT);
            switch (raw) {
                case "reroll", "token" -> itemId = ItemManager.ID_REROLL;
                case "mana", "crystal" -> itemId = ItemManager.ID_MANA_CRYSTAL;
                case "fragment", "core" -> itemId = ItemManager.ID_CORE_FRAGMENT;
                case "talisman" -> itemId = ItemManager.ID_TALISMAN;
                case "lightcore", "light" -> itemId = ItemManager.ID_LIGHT_CORE;
                case "shadowcore", "shadow" -> itemId = ItemManager.ID_SHADOW_CORE;
                case "shard" -> itemId = ItemManager.ID_SHARD;
                case "codex" -> itemId = ItemManager.ID_CODEX;
                default -> {
                    try {
                        amount = Math.max(1, Math.min(64, Integer.parseInt(raw)));
                    } catch (NumberFormatException ignored) {
                        plugin.sendPrefixed(sender, "&cUnknown item: &f" + raw);
                        return;
                    }
                }
            }
        }
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
            } catch (NumberFormatException ignored) {
                plugin.sendPrefixed(sender, "&cInvalid amount: &f" + args[3]);
                return;
            }
        }
        ItemStack stack = plugin.getItemManager().createItem(itemId, amount);
        var left = target.getInventory().addItem(stack);
        for (ItemStack rem : left.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), rem);
        }
        plugin.sendPrefixed(sender, "&aGave &f" + amount + "x " + itemId + " &ato &f" + target.getName() + "&a.");
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("cast")) {
            return args.length == 1 ? List.of("1", "2", "3") : List.of();
        }
        if (args.length == 1) {
            List<String> out = new ArrayList<>(List.of("upgrade", "shop", "recipes", "guide", "select", "cast", "clan", "event"));
            if (sender.hasPermission("elementalsmp.admin")) {
                out.addAll(List.of("reroll", "give", "unlock", "reload"));
            }
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return out.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("clan")) {
            return List.of("create", "invite", "accept", "leave", "ally", "war", "info", "list");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("event")) {
            return sender.hasPermission("elementalsmp.admin") ? List.of("info", "start", "stop") : List.of("info");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("reroll") || args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("unlock"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return List.of("reroll", "mana", "fragment", "talisman", "lightcore", "shadowcore", "shard", "codex");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("unlock")) {
            return List.of("light", "shadow");
        }
        return List.of();
    }
}
