package gg.cybercraft.elementalsmp.command;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.manager.ClanManager;
import gg.cybercraft.elementalsmp.manager.EventManager;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.model.Element;
import gg.cybercraft.elementalsmp.service.AbilityService;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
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
import java.util.Random;
import java.util.UUID;

public final class ElementCommand implements CommandExecutor, TabCompleter {

    private final ElementalSmpPlugin plugin;
    private final Random random = new Random();
    private static final Element[] STARTER_ELEMENTS = {
            Element.FIRE, Element.WATER, Element.EARTH, Element.AIR, Element.LIGHTNING, Element.ICE
    };

    public ElementCommand(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("ecast") || command.getName().equalsIgnoreCase("cast")) {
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
            plugin.getElementGui().openMainGui(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "cast" -> {
                if (!(sender instanceof Player player)) return true;
                String[] sliced = args.length > 1 ? new String[]{args[1]} : new String[0];
                return handleCast(player, sliced);
            }
            case "fusion", "ascension" -> {
                if (!(sender instanceof Player player)) return true;
                if (!checkEnabledWorld(player)) return true;
                PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                plugin.getAbilityService().activateFusionUltimate(player, data);
                return true;
            }
            case "rtp" -> {
                if (!(sender instanceof Player player)) return true;
                if (!checkEnabledWorld(player)) return true;
                plugin.getElementListener().launchWildernessRtp(player);
                return true;
            }
            case "grace" -> {
                if (!(sender instanceof Player player)) return true;
                PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                if (args.length >= 2 && args[1].equalsIgnoreCase("off")) {
                    data.setGraceUntilMillis(0L);
                    plugin.getDataManager().saveAsync();
                    plugin.sendPrefixed(player, "&cYour PvP Grace Period has been disabled early. PvP is now ACTIVE!");
                    return true;
                }
                long rem = data.getRemainingGraceMillis();
                if (rem <= 0L) {
                    plugin.sendPrefixed(player, "&7You do not have an active PvP Grace Period.");
                } else {
                    plugin.sendPrefixed(player, "&aPvP Grace remaining: &f" + AbilityService.formatDuration(rem)
                            + " &7(Disable anytime with &e/element grace off&7)");
                }
                return true;
            }
            case "quests" -> {
                if (!(sender instanceof Player player)) return true;
                handleQuests(player);
                return true;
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
            case "forge" -> {
                if (!(sender instanceof Player player)) return true;
                if (checkEnabledWorld(player)) plugin.getElementGui().openForgeGui(player);
                return true;
            }
            case "boss" -> {
                if (!sender.hasPermission("elementalsmp.admin")) {
                    var active = plugin.getBossManager().getActiveBoss();
                    if (active == null) plugin.sendPrefixed(sender, "&7No Elemental World Boss is active right now.");
                    else {
                        var loc = active.getLocation();
                        plugin.sendPrefixed(sender, plugin.getBossManager().getActiveBossTitle() + " &7is active at &e"
                                + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + "&7!");
                    }
                    return true;
                }
                var bm = plugin.getBossManager();
                var loc = (args.length >= 2 && args[1].equalsIgnoreCase("leviathan"))
                        ? bm.spawnBossType(gg.cybercraft.elementalsmp.manager.ElementalBossManager.BossType.LEVIATHAN)
                        : (args.length >= 2 && args[1].equalsIgnoreCase("titan")
                            ? bm.spawnBossType(gg.cybercraft.elementalsmp.manager.ElementalBossManager.BossType.TITAN)
                            : bm.spawnWildernessBoss());
                plugin.sendPrefixed(sender, loc != null
                        ? "&aSpawned World Boss at &e" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ()
                        : "&cFailed to spawn World Boss (world unloaded?).");
                return true;
            }
            case "select" -> {
                if (!(sender instanceof Player player)) return true;
                if (!checkEnabledWorld(player)) return true;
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
                if (args.length < 2) {
                    plugin.sendPrefixed(sender, "&cUsage: /element unlock <player> [shadow]");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    plugin.sendPrefixed(sender, "&cPlayer not found.");
                    return true;
                }
                PlayerData data = plugin.getDataManager().getOrCreate(target.getUniqueId());
                data.unlockElement(Element.SHADOW);
                data.setElement(Element.SHADOW);
                plugin.getItemManager().syncRelicInInventory(target, Element.SHADOW, data.getLevel());
                plugin.getAbilityService().applyPassives(target, data);
                plugin.getDataManager().saveAsync();
                plugin.sendPrefixed(sender, "&aGranted &5Shadow / Void &ato &f" + target.getName() + "&a.");
                plugin.sendPrefixed(target, "&5&l★ You received the Mythic Shadow / Void element! ★");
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
                    plugin.sendPrefixed(sender, "&cUsage: /element give <player> [reroll|core|mana|talisman|shadow] [amount]");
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
                plugin.sendPrefixed(sender, "&cUsage: /element [rtp|upgrade|shop|recipes|quests|grace|guide|clan|event|cast <1-3>]");
                return true;
            }
        }
    }

    private void handleQuests(Player player) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        int claimed = 0;
        if (!data.isQuestMobClaimed() && data.getQuestMobKills() >= 20) {
            data.setQuestMobClaimed(true);
            claimed++;
        }
        if (!data.isQuestOreClaimed() && data.getQuestOresMined() >= 32) {
            data.setQuestOreClaimed(true);
            claimed++;
        }
        if (!data.isQuestCastClaimed() && data.getQuestSkillCasts() >= 25) {
            data.setQuestCastClaimed(true);
            claimed++;
        }
        if (claimed > 0) {
            ItemStack core = plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, claimed);
            var rem = player.getInventory().addItem(core);
            for (ItemStack r : rem.values()) player.getWorld().dropItemNaturally(player.getLocation(), r);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.2f);
            plugin.getDataManager().saveAsync();
            plugin.sendPrefixed(player, "&6&lQUEST COMPLETE! &aClaimed &f" + claimed + "x Elemental Core&a!");
        }
        plugin.sendPrefixed(player, "&6&l=== ELEMENTAL QUESTS (Each awards 1x Elemental Core) ===");
        plugin.sendPrefixed(player, (data.isQuestMobClaimed() ? "&a[✓] " : "&e[ ] ")
                + "&fMonster Hunter: &e" + Math.min(20, data.getQuestMobKills()) + "&7/20 Hostile Mobs");
        plugin.sendPrefixed(player, (data.isQuestOreClaimed() ? "&a[✓] " : "&e[ ] ")
                + "&fDeep Prospector: &e" + Math.min(32, data.getQuestOresMined()) + "&7/32 Ores Mined");
        plugin.sendPrefixed(player, (data.isQuestCastClaimed() ? "&a[✓] " : "&e[ ] ")
                + "&fMaster Caster: &e" + Math.min(25, data.getQuestSkillCasts()) + "&7/25 Skills Cast");
    }

    private boolean handleCast(Player player, String[] args) {
        if (!checkEnabledWorld(player)) return true;
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (args.length >= 1 && (args[0].equalsIgnoreCase("fusion") || args[0].equalsIgnoreCase("4") || args[0].equalsIgnoreCase("f"))) {
            plugin.getAbilityService().activateFusionUltimate(player, data);
            return true;
        }
        int slot = 2;
        if (args.length >= 1) {
            try {
                slot = Math.max(1, Math.min(3, Integer.parseInt(args[0])));
            } catch (NumberFormatException ignored) {
                plugin.sendPrefixed(player, "&cUsage: /ecast <1|2|3|fusion>");
                return true;
            }
        }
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
                    plugin.sendPrefixed(player, "&aFounded Elemental Clan &b[" + tag.toUpperCase(Locale.ROOT) + "] " + name + "&a!");
                } else {
                    plugin.sendPrefixed(player, "&cAlready in a clan or name taken.");
                }
            }
            case "invite" -> {
                if (args.length < 3) return;
                ClanManager.Clan clan = cm.getClanOf(player.getUniqueId());
                if (clan == null || !clan.getLeader().equals(player.getUniqueId())) {
                    plugin.sendPrefixed(player, "&cOnly a clan leader can invite players.");
                    return;
                }
                Player t = Bukkit.getPlayerExact(args[2]);
                if (t == null) {
                    plugin.sendPrefixed(player, "&cPlayer not found or offline.");
                    return;
                }
                cm.invite(t.getUniqueId(), clan);
                plugin.sendPrefixed(player, "&aInvited &f" + t.getName() + "&a to &b[" + clan.getTag() + "] " + clan.getName() + "&a.");
                plugin.sendPrefixed(t, "&b" + player.getName() + " &7invited you to Elemental Clan &b" + clan.getName()
                        + "&7! Run &a/element clan accept&7.");
            }
            case "accept" -> {
                ClanManager.Clan joined = cm.acceptInvite(player.getUniqueId());
                if (joined != null) {
                    plugin.sendPrefixed(player, "&aJoined clan &b[" + joined.getTag() + "] " + joined.getName() + "&a!");
                } else {
                    plugin.sendPrefixed(player, "&cNo valid invite or clan is full.");
                }
            }
            case "leave" -> plugin.sendPrefixed(player, cm.leaveClan(player.getUniqueId()) ? "&eLeft clan." : "&cYou are not in a clan.");
            case "ally" -> {
                if (args.length < 3) return;
                ClanManager.Clan own = cm.getClanOf(player.getUniqueId());
                ClanManager.Clan other = cm.getClanByName(args[2]);
                if (own == null || !own.getLeader().equals(player.getUniqueId()) || other == null || own.equals(other)) {
                    plugin.sendPrefixed(player, "&cFailed: must be clan leader and specify a valid target clan.");
                    return;
                }
                own.getWars().remove(other.getKey());
                own.getAllies().add(other.getKey());
                cm.saveSync();
                plugin.sendPrefixed(player, "&aMarked &b" + other.getName() + " &aas an ally!");
            }
            case "war" -> {
                if (args.length < 3) return;
                ClanManager.Clan own = cm.getClanOf(player.getUniqueId());
                ClanManager.Clan other = cm.getClanByName(args[2]);
                if (own == null || !own.getLeader().equals(player.getUniqueId()) || other == null || own.equals(other)) {
                    plugin.sendPrefixed(player, "&cFailed: must be clan leader and specify a valid target clan.");
                    return;
                }
                own.getAllies().remove(other.getKey());
                own.getWars().add(other.getKey());
                cm.saveSync();
                plugin.sendPrefixed(player, "&cDeclared war on &b" + other.getName() + "&c!");
            }
            default -> plugin.sendPrefixed(player, "&cUsage: /element clan <create|invite|accept|leave|ally|war|info>");
        }
    }

    private void handleEvent(CommandSender sender, String[] args) {
        if (args.length < 2 || args[1].equalsIgnoreCase("status")) {
            plugin.sendPrefixed(sender, plugin.getEventManager().getStatusSummary());
            return;
        }
        if (!sender.hasPermission("elementalsmp.event") && !sender.hasPermission("elementalsmp.admin")) {
            plugin.sendPrefixed(sender, "&cNo permission.");
            return;
        }
        if (args[1].equalsIgnoreCase("start")) {
            EventManager.EventType type = (args.length >= 3 && args[2].equalsIgnoreCase("heist"))
                    ? EventManager.EventType.HEIST : EventManager.EventType.CONVERGENCE;
            plugin.sendPrefixed(sender, plugin.getEventManager().startEvent(type)
                    ? "&aStarted event &f" + type : "&cAn event is already running.");
        } else if (args[1].equalsIgnoreCase("stop")) {
            plugin.getEventManager().stopEvent(true);
            plugin.sendPrefixed(sender, "&eStopped active event.");
        }
    }

    private void handleAdminReroll(CommandSender sender, String targetName) {
        OfflinePlayer offline = Bukkit.getOfflinePlayer(targetName);
        UUID uuid = offline.getUniqueId();
        PlayerData data = plugin.getDataManager().getOrCreate(uuid);
        Element rolled = STARTER_ELEMENTS[random.nextInt(STARTER_ELEMENTS.length)];
        data.setElement(rolled);
        data.setLevel(1);
        plugin.getCooldownManager().clear(uuid);
        plugin.getDataManager().saveAsync();

        Player online = offline.getPlayer();
        if (online != null) {
            plugin.getAbilityService().clearPassives(online);
            plugin.getItemManager().syncRelicInInventory(online, rolled, 1);
            plugin.getAbilityService().applyPassives(online, data);
            plugin.sendPrefixed(online, "&eAdmin rerolled your Element to " + rolled.getColoredName() + "&e!");
        }
        plugin.sendPrefixed(sender, "&aRerolled &f" + targetName + " &ato " + rolled.getColoredName() + "&a.");
    }

    private void handleGiveItem(CommandSender sender, String[] args) {
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.sendPrefixed(sender, "&cPlayer not found or offline.");
            return;
        }
        String rawType = args.length >= 3 ? args[2].toLowerCase(Locale.ROOT) : "reroll";
        String id = switch (rawType) {
            case "core", "essence", "fragment" -> ItemManager.ID_CORE_FRAGMENT;
            case "mana", "crystal" -> ItemManager.ID_MANA_CRYSTAL;
            case "talisman" -> ItemManager.ID_TALISMAN;
            case "nature", "naturecore" -> ItemManager.ID_NATURE_CORE;
            case "stormcore", "lightningcore" -> ItemManager.ID_STORM_CORE;
            case "frostcore", "icecore" -> ItemManager.ID_FROST_CORE;
            case "inferno" -> ItemManager.ID_WEAPON_INFERNO;
            case "tidal" -> ItemManager.ID_WEAPON_TIDAL;
            case "tectonic" -> ItemManager.ID_WEAPON_TECTONIC;
            case "storm" -> ItemManager.ID_WEAPON_STORM;
            case "scythe" -> ItemManager.ID_WEAPON_VOID;
            case "shadow", "shadowcore", "void" -> ItemManager.ID_SHADOW_CORE;
            default -> ItemManager.ID_REROLL;
        };
        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
            } catch (NumberFormatException ignored) { }
        }
        ItemStack stack = plugin.getItemManager().createItem(id, amount);
        var leftover = target.getInventory().addItem(stack);
        for (ItemStack rem : leftover.values()) target.getWorld().dropItemNaturally(target.getLocation(), rem);
        plugin.sendPrefixed(sender, "&aGave &f" + amount + "x " + id + " &ato &f" + target.getName() + "&a.");
        plugin.sendPrefixed(target, "&aYou received &f" + amount + "x " + id + "&a!");
    }

    private void sendGuide(CommandSender sender) {
        plugin.sendPrefixed(sender, "&6&l=== ELEMENTAL SMP GUIDE (ELEMENTAL MOD EDITION) ===");
        plugin.sendPrefixed(sender, "&cFire &8| &bWater &8| &aEarth &8| &fAir &8| &eLightning &8| &3Frost &8+ &2Awakened Nature &8+ &51-of-1 Shadow/Void");
        plugin.sendPrefixed(sender, "&7Hold your bound &bElement Relic&7: &fLeft-Click (T1/Hub), Right-Click (T2), Shift+RMB (T3)");
        plugin.sendPrefixed(sender, "&7Defeat players & &6Elemental Titans (/element boss) &7for &6Elemental Cores &7& &6Mythic Weapons (/element forge)!");
        plugin.sendPrefixed(sender, "&7Rules: &f10k×10k Border · 15s Combat Tag · 10s Pearl CD · No Offhand Totems/Anchors · 48h Grace");
    }

    private boolean checkEnabledWorld(Player player) {
        if (!plugin.isEnabledWorld(player.getWorld())) {
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.wrong-world",
                    "&cElemental powers are only active inside &6Elemental SMP&c!"));
            return false;
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("ecast") || command.getName().equalsIgnoreCase("cast")) {
            return args.length == 1 ? filterPrefix(List.of("1", "2", "3", "fusion"), args[0]) : List.of();
        }
        if (args.length == 1) {
            List<String> list = new ArrayList<>(List.of(
                    "rtp", "upgrade", "shop", "forge", "recipes", "quests", "grace", "guide", "boss", "clan", "fusion", "event", "cast"));
            if (sender.hasPermission("elementalsmp.admin")) {
                list.addAll(List.of("reroll", "give", "unlock", "reload"));
            }
            return filterPrefix(list, args[0]);
        }
        if (args.length == 2 && ("reroll".equalsIgnoreCase(args[0])
                || "give".equalsIgnoreCase(args[0]) || "unlock".equalsIgnoreCase(args[0]))) {
            return null;
        }
        if (args.length == 2 && "boss".equalsIgnoreCase(args[0]) && sender.hasPermission("elementalsmp.admin")) {
            return filterPrefix(List.of("titan", "leviathan"), args[1]);
        }
        if (args.length == 3 && "give".equalsIgnoreCase(args[0])) {
            return filterPrefix(List.of("reroll", "core", "mana", "talisman", "nature", "stormcore", "frostcore",
                    "inferno", "tidal", "tectonic", "storm", "scythe", "shadow"), args[2]);
        }
        return List.of();
    }

    private List<String> filterPrefix(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) {
            if (o.startsWith(p)) out.add(o);
        }
        return out;
    }
}
