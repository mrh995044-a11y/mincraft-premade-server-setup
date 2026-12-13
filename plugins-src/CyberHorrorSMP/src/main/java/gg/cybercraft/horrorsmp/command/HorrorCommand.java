package gg.cybercraft.horrorsmp.command;

import gg.cybercraft.horrorsmp.HorrorSmpPlugin;
import gg.cybercraft.horrorsmp.data.HorrorPlayerData;
import gg.cybercraft.horrorsmp.item.HorrorItemManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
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
import java.util.Random;

public final class HorrorCommand implements CommandExecutor, TabCompleter {

    private final HorrorSmpPlugin plugin;
    private final Random random = new Random();

    public HorrorCommand(HorrorSmpPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("[CyberHorrorSMP] Active in worlds: horror_smp, horror_smp_nether, horror_smp_the_end");
            return true;
        }
        if (!plugin.isEnabledWorld(player.getWorld())) {
            plugin.sendPrefixed(player, "&7Enter &4Horror SMP &7first using &b/cyberwarp horror_smp&7!");
            return true;
        }

        HorrorPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (command.getName().equalsIgnoreCase("sanity")) {
            if (args.length >= 1 && player.hasPermission("horrorsmp.admin")) {
                try {
                    double target = Double.parseDouble(args[0]);
                    data.setSanity(target);
                    plugin.sendPrefixed(player, "&cSanity set to &f" + String.format("%.0f%%", data.getSanity()));
                    if (data.getSanity() <= 0.0) {
                        data.setLastZeroSanitySummonAt(0L);
                        plugin.getHorrorEngine().summonHerobrineAtZeroSanity(player);
                    }
                    return true;
                } catch (NumberFormatException ignored) { }
            }
            plugin.sendPrefixed(player, "&cSanity: &f" + String.format("%.0f%%", data.getSanity())
                    + " &8| &5Tokens: &d" + data.getCursedTokens()
                    + " &8| &7Quest: &e" + data.getQuestDescription()
                    + " &8(" + data.getQuestProgress() + "/" + data.getQuestTarget() + ")");
            return true;
        }

        if (args.length == 0) {
            plugin.getHorrorGui().openHub(player);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "shop", "market" -> plugin.getHorrorGui().openShop(player);
            case "quest", "quests" -> plugin.sendPrefixed(player, "&eActive Quest: &f" + data.getQuestDescription()
                    + " &8(&a" + data.getQuestProgress() + "/" + data.getQuestTarget() + "&8) &7Reward: &d" + data.getQuestReward() + " Tokens");
            case "guide", "altar" -> sendHorrorGuide(player);
            case "ritual", "casino" -> plugin.getHorrorGui().performBloodRitual(player, data);
            case "obelisk" -> plugin.getHorrorEngine().buildHauntedObelisk(player);
            case "rtp" -> randomTeleport(player);
            case "hunt" -> {
                if (!player.hasPermission("horrorsmp.admin")) {
                    plugin.sendPrefixed(player, "&cNo permission.");
                    return true;
                }
                Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : player;
                if (target == null || !plugin.isEnabledWorld(target.getWorld())) {
                    plugin.sendPrefixed(player, "&cTarget player must be online inside Horror SMP!");
                    return true;
                }
                plugin.getHorrorEngine().triggerHerobrineHunt(target, false);
                plugin.sendPrefixed(player, "&4&l☠ Unleashed lethal Herobrine Hunt on &f" + target.getName() + "&4!");
            }
            case "sanity" -> {
                if (args.length >= 2 && player.hasPermission("horrorsmp.admin")) {
                    try {
                        data.setSanity(Double.parseDouble(args[1]));
                        plugin.sendPrefixed(player, "&cSanity set to &f" + String.format("%.0f%%", data.getSanity()));
                        if (data.getSanity() <= 0.0) {
                            data.setLastZeroSanitySummonAt(0L);
                            plugin.getHorrorEngine().summonHerobrineAtZeroSanity(player);
                        }
                        return true;
                    } catch (NumberFormatException ignored) { }
                }
                plugin.sendPrefixed(player, "&cSanity: &f" + String.format("%.0f%%", data.getSanity()));
            }
            case "event" -> {
                if (!player.hasPermission("horrorsmp.admin")) {
                    plugin.sendPrefixed(player, "&cNo permission.");
                    return true;
                }
                String kind = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "bloodmoon";
                switch (kind) {
                    case "stalker" -> {
                        plugin.getHorrorEngine().spawnShadowStalkerMob(player.getLocation());
                        plugin.sendPrefixed(player, "&cSummoned a Shadow Stalker nearby!");
                    }
                    case "creaking", "pale" -> {
                        plugin.getHorrorEngine().spawnWildCreaking(player.getLocation());
                        plugin.sendPrefixed(player, "&4Summoned a heart-bound Pale Stalker Creaking nearby!");
                    }
                    case "skinwalker" -> {
                        plugin.getHorrorEngine().spawnSkinwalkerMob(player.getLocation());
                        plugin.sendPrefixed(player, "&cSummoned The Skinwalker nearby!");
                    }
                    case "weeping", "shade" -> {
                        plugin.getHorrorEngine().spawnWeepingShadeMob(player.getLocation());
                        plugin.sendPrefixed(player, "&5Summoned a Weeping Shade nearby!");
                    }
                    case "harvester", "flesh" -> {
                        plugin.getHorrorEngine().spawnFleshHarvesterMob(player.getLocation());
                        plugin.sendPrefixed(player, "&4Summoned a Flesh Harvester nearby!");
                    }
                    case "herobrine", "hb" -> {
                        boolean ok = plugin.getHorrorEngine().triggerHerobrineEncounter(player,
                                args.length >= 3 ? args[2] : null);
                        plugin.sendPrefixed(player, ok
                                ? "&4Herobrine stirs in the dark..."
                                : "&5Summoned a 3D Shadow Watcher apparition!");
                    }
                    case "zero", "zerosanity" -> {
                        data.setSanity(0.0);
                        data.setLastZeroSanitySummonAt(0L);
                        plugin.getHorrorEngine().summonHerobrineAtZeroSanity(player);
                    }
                    case "jumpscare" -> plugin.getHorrorEngine().triggerJumpscare(player);
                    case "megajumpscare" -> plugin.getHorrorEngine().triggerMegaJumpscare(player, true);
                    case "apparition" -> plugin.getHorrorEngine().spawn3DWatcherApparition(player);
                    case "suddennight", "sudden" -> {
                        plugin.getHorrorEngine().triggerSuddenNight();
                        plugin.sendPrefixed(player, "&5Sudden Night triggered!");
                    }
                    case "nightmare" -> {
                        plugin.getHorrorEngine().startNightmareNight(120);
                        plugin.sendPrefixed(player, "&5Nightmare Night triggered for 120s!");
                    }
                    default -> {
                        plugin.getHorrorEngine().startBloodMoon(120);
                        plugin.sendPrefixed(player, "&4Blood Moon triggered for 120s!");
                    }
                }
            }
            case "give" -> {
                if (!player.hasPermission("horrorsmp.admin")) {
                    plugin.sendPrefixed(player, "&cNo permission.");
                    return true;
                }
                if (args.length < 2) {
                    plugin.sendPrefixed(player, "&eUsage: /horror give <cursed_lantern|bloodletter_blade|phantom_totem|nightmare_crown|sanity_elixir|void_whispers_tome>");
                    return true;
                }
                HorrorItemManager.RelicType rt = HorrorItemManager.RelicType.byId(args[1]);
                if (rt == null) {
                    plugin.sendPrefixed(player, "&cUnknown relic id: " + args[1]);
                    return true;
                }
                player.getInventory().addItem(plugin.getItemManager().createRelic(rt));
                plugin.sendPrefixed(player, "&aGranted " + rt.getDisplayName() + "&a!");
            }
            default -> plugin.getHorrorGui().openHub(player);
        }
        return true;
    }

    private void randomTeleport(Player player) {
        World overworld = Bukkit.getWorld("horror_smp");
        if (overworld == null) overworld = player.getWorld();
        for (int attempt = 0; attempt < 15; attempt++) {
            int rx = (random.nextBoolean() ? 1 : -1) * (150 + random.nextInt(1600));
            int rz = (random.nextBoolean() ? 1 : -1) * (150 + random.nextInt(1600));
            Block highest = overworld.getHighestBlockAt(rx, rz);
            Material mat = highest.getType();
            if (mat.isSolid() && mat != Material.WATER && mat != Material.LAVA) {
                Location dest = new Location(overworld, rx + 0.5, highest.getY() + 1.2, rz + 0.5);
                player.setFallDistance(0f);
                player.teleport(dest);
                player.playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 0.7f);
                plugin.sendPrefixed(player, "&cDropped into the Cursed Wilds at &f" + rx + ", " + (highest.getY() + 1) + ", " + rz + "&c!");
                return;
            }
        }
        plugin.sendPrefixed(player, "&cCould not find safe ground, please try /horror rtp again.");
    }

    private void sendHorrorGuide(Player player) {
        plugin.sendPrefixed(player, "&4&l=== PALE OAK HORROR & HEROBRINE GUIDE ===");
        plugin.sendPrefixed(player, "&7World: &4Perpetual Midnight (Hard) &7— Torches & Sanity Elixirs restore Sanity.");
        plugin.sendPrefixed(player, "&4Sanity 0% Danger: &cLetting Sanity crash to 0% &4automatically summons Herobrine!");
        plugin.sendPrefixed(player, "&6Immortal Creakings: &7Creakings cannot die directly — follow the amber resin trail and destroy their &eCreaking Heart!");
        plugin.sendPrefixed(player, "&7Also watch out for &cSkinwalkers&7, &5Weeping Shades &7(freeze when watched!), &4Flesh Harvesters &7& &cShadow Stalkers!");
        plugin.sendPrefixed(player, "&4Herobrine Altar: &7Build a &e3x3 Gold Base &7with &cNetherrack &7center + &c4 Redstone Torches &7& ignite it!");
        plugin.sendPrefixed(player, "&7Hub: &c/horror &8| &7Shop: &c/horror shop &8| &7Quests: &e/horror quests &8| &7Wild: &a/horror rtp");
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("horror")) return List.of();
        if (args.length == 1) {
            List<String> base = new ArrayList<>(List.of("shop", "quests", "guide", "altar", "ritual", "obelisk", "rtp"));
            if (sender.hasPermission("horrorsmp.admin")) {
                base.add("event");
                base.add("hunt");
                base.add("give");
                base.add("sanity");
            }
            return base;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("event") && sender.hasPermission("horrorsmp.admin")) {
            return List.of("bloodmoon", "suddennight", "nightmare", "stalker", "creaking", "skinwalker", "weeping", "harvester", "herobrine", "zero", "apparition", "jumpscare", "megajumpscare");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give") && sender.hasPermission("horrorsmp.admin")) {
            List<String> ids = new ArrayList<>();
            for (HorrorItemManager.RelicType rt : HorrorItemManager.RelicType.values()) ids.add(rt.getId());
            return ids;
        }
        return List.of();
    }
}
