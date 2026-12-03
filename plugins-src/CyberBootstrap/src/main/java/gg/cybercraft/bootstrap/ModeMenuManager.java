package gg.cybercraft.bootstrap;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ModeMenuManager implements Listener, CommandExecutor {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private enum MenuType { BEDWARS, SKYWARS, DUELS, MACE, SPEAR, ELYTRA }

    private static final class ModeHolder implements InventoryHolder {
        private final MenuType type;
        private Inventory inventory;

        private ModeHolder(MenuType type) {
            this.type = type;
        }

        private MenuType getType() {
            return type;
        }

        private void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    private final CyberBootstrapPlugin plugin;

    public ModeMenuManager(CyberBootstrapPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return true;
        }
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        switch (mode) {
            case "bedwars", "bw" -> openBedWarsMenu(player);
            case "skywars", "sw" -> openSkyWarsMenu(player);
            case "duels", "duel" -> openDuelsMenu(player);
            case "mace", "pvp_mace" -> openPvpModeMenu(player, MenuType.MACE);
            case "spear", "pvp_spear" -> openPvpModeMenu(player, MenuType.SPEAR);
            case "elytra", "pvp_elytra" -> openPvpModeMenu(player, MenuType.ELYTRA);
            default -> Bukkit.dispatchCommand(player, "menu");
        }
        return true;
    }

    private void openBedWarsMenu(Player player) {
        ModeHolder holder = new ModeHolder(MenuType.BEDWARS);
        Inventory inv = Bukkit.createInventory(holder, 27, AMP.deserialize("&d&lBEDWARS &8» &fSelect Mode"));
        holder.setInventory(inv);
        fillBorder(inv, Material.MAGENTA_STAINED_GLASS_PANE);

        inv.setItem(11, makeItem(Material.RED_BED, "&d&lQUICK JOIN BEDWARS", List.of(
                "&7Join the active CyberBedWars queue",
                "&74-Team Void Islands · Auto Map Reset",
                "",
                "&a&lCLICK TO PLAY! &8(/bw autojoin)"
        ), true));

        inv.setItem(13, makeItem(Material.ENDER_PEARL, "&b&lJOIN CYBERBEDWARS", List.of(
                "&7Map: &bCyberBedWars &8(&74 Teams x 2 Players&8)",
                "&7Bronze/Iron Forges + Diamond & Gold Shrines",
                "",
                "&e&lCLICK TO JOIN! &8(/bw join CyberBedWars)"
        ), false));

        inv.setItem(15, makeItem(Material.PAPER, "&e&lYOUR BEDWARS STATS", List.of(
                "&7Inspect wins, kills, beds broken & KD.",
                "",
                "&b&lCLICK TO VIEW &8(/bw stats)"
        ), false));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK TO SERVER SELECTOR", List.of("&7Return to /menu"), false));
        player.openInventory(inv);
    }

    private void openSkyWarsMenu(Player player) {
        ModeHolder holder = new ModeHolder(MenuType.SKYWARS);
        Inventory inv = Bukkit.createInventory(holder, 27, AMP.deserialize("&e&lSKYWARS &8» &fSelect Mode"));
        holder.setInventory(inv);
        fillBorder(inv, Material.YELLOW_STAINED_GLASS_PANE);

        inv.setItem(11, makeItem(Material.ENDER_EYE, "&e&lQUICK JOIN SOLO SKYWARS", List.of(
                "&7Jump directly into &bCyberSky (8-Player Solo)&7!",
                "&7Loot island & MID chests, bridge & fight!",
                "",
                "&a&lCLICK TO PLAY! &8(/sw play SOLO)"
        ), true));

        inv.setItem(13, makeItem(Material.MAP, "&b&lSKYWARS MAP BROWSER", List.of(
                "&7Open the RealSkywars arena & status menu.",
                "",
                "&e&lCLICK TO OPEN &8(/sw)"
        ), false));

        inv.setItem(15, makeItem(Material.EMERALD, "&a&lKITS & COSMETICS SHOP", List.of(
                "&7Unlock SkyWars kits, cages & win effects.",
                "",
                "&b&lCLICK TO BROWSE &8(/sw shop)"
        ), false));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK TO SERVER SELECTOR", List.of("&7Return to /menu"), false));
        player.openInventory(inv);
    }

    private void openDuelsMenu(Player player) {
        ModeHolder holder = new ModeHolder(MenuType.DUELS);
        Inventory inv = Bukkit.createInventory(holder, 27, AMP.deserialize("&9&l1.8 DUELS &8» &fChoose Kit"));
        holder.setInventory(inv);
        fillBorder(inv, Material.BLUE_STAINED_GLASS_PANE);

        inv.setItem(10, makeItem(Material.SPLASH_POTION, "&b&lNODEBUFF &8(1v1)", List.of(
                "&7Classic 1.8 Pot PvP · Protection II + Pearls",
                "&a&lCLICK TO QUEUE"
        ), false));

        inv.setItem(12, makeItem(Material.SLIME_BALL, "&a&lSUMO &8(1v1)", List.of(
                "&7Pure knockback! Knock opponent off platform",
                "&a&lCLICK TO QUEUE"
        ), false));

        inv.setItem(14, makeItem(Material.DIAMOND_SWORD, "&e&lBOXING &8(1v1)", List.of(
                "&7First to 100 hits wins · Speed & Combos",
                "&a&lCLICK TO QUEUE"
        ), false));

        inv.setItem(16, makeItem(Material.GOLDEN_APPLE, "&6&lBUILD UHC &8(1v1)", List.of(
                "&7Rod, Bow, Lava/Water & Golden Heads",
                "&a&lCLICK TO QUEUE"
        ), false));

        inv.setItem(20, makeItem(Material.NETHER_STAR, "&d&lALL DUEL QUEUES", List.of(
                "&7Browse all 7 queues including 1.21 Mace/Spear/Elytra!",
                "&e&lCLICK TO OPEN &8(/queue)"
        ), true));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK TO SERVER SELECTOR", List.of("&7Return to /menu"), false));
        player.openInventory(inv);
    }

    private void openPvpModeMenu(Player player, MenuType type) {
        String title;
        Material accent;
        Material centerIcon;
        String arenaTitle;
        List<String> kitLore;
        switch (type) {
            case MACE -> {
                title = "&5&lCYBER-MACE &8» &fFFA or 1v1";
                accent = Material.PURPLE_STAINED_GLASS_PANE;
                centerIcon = Material.MACE;
                arenaTitle = "&d&lNEON COLOSSEUM";
                kitLore = List.of(
                        "&7Auto-equipped Gear on Entry:",
                        " &8• &dWind Breaker Mace &8(Density V, Wind Burst II)",
                        " &8• &bArmor Crusher Mace &8(Breach IV, Wind Burst I)",
                        " &8• &7Netherite Armor + Wind Charges + Totems + Gapples"
                );
            }
            case SPEAR -> {
                title = "&3&lCYBER-SPEAR &8» &fFFA or 1v1";
                accent = Material.CYAN_STAINED_GLASS_PANE;
                centerIcon = Material.NETHERITE_SPEAR;
                arenaTitle = "&b&lABYSSAL TRENCH";
                kitLore = List.of(
                        "&7Auto-equipped 1.21.11 Gear on Entry:",
                        " &8• &bCyber Lunge Spear &8(Netherite, Lunge III, Sharp V)",
                        " &8• &dTempest Spear &8(Diamond, Lunge II) + Tridents",
                        " &8• &7Netherite Armor (Depth Strider III) + Wind Charges + Totems"
                );
            }
            default -> {
                title = "&b&lCYBER-ELYTRA &8» &fFFA or 1v1";
                accent = Material.LIGHT_BLUE_STAINED_GLASS_PANE;
                centerIcon = Material.ELYTRA;
                arenaTitle = "&d&lSKYFORGE";
                kitLore = List.of(
                        "&7Auto-equipped 3D Aerial Gear on Entry:",
                        " &8• &bSkysmash Mace &8(Density V, Wind Burst II)",
                        " &8• &dSky Lancer Spear &8(Netherite, Lunge III, Sharp V)",
                        " &8• &7Elytra + Firework Rockets + Wind Charges + Totems"
                );
            }
        }

        ModeHolder holder = new ModeHolder(type);
        Inventory inv = Bukkit.createInventory(holder, 27, AMP.deserialize(title));
        holder.setInventory(inv);
        fillBorder(inv, accent);

        inv.setItem(11, makeItem(Material.IRON_AXE, "&a&lJOIN FFA ARENA &8(&fAuto-Kit&8)", List.of(
                "&7Drop straight into " + arenaTitle + "!",
                "&7Safe Glass Spawn Balcony -> Jump into PvP!",
                "&a&lFull Kit equipped automatically on spawn!",
                "",
                "&a&lCLICK TO JOIN FFA"
        ), true));

        inv.setItem(13, makeItem(centerIcon, arenaTitle + " &8LOADOUT", kitLore, true));

        inv.setItem(15, makeItem(Material.DIAMOND_SWORD, "&d&lQUEUE 1v1 DUEL", List.of(
                "&7Fight a dedicated 1v1 match on the",
                "&7separated 1v1 Duel Court with this exact kit!",
                "",
                "&d&lCLICK TO QUEUE 1v1"
        ), false));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK TO SERVER SELECTOR", List.of("&7Return to /menu"), false));
        player.openInventory(inv);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getView().getTopInventory().getHolder() instanceof ModeHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() == null
                || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return;
        }
        int slot = event.getRawSlot();
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);

        switch (holder.getType()) {
            case BEDWARS -> {
                if (slot == 11) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "bw autojoin");
                } else if (slot == 13) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "bw join CyberBedWars");
                } else if (slot == 15) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "bw stats");
                } else if (slot == 22) {
                    Bukkit.dispatchCommand(player, "menu");
                }
            }
            case SKYWARS -> {
                if (slot == 11) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "sw play SOLO");
                } else if (slot == 13) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "sw");
                } else if (slot == 15) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "sw shop");
                } else if (slot == 22) {
                    Bukkit.dispatchCommand(player, "menu");
                }
            }
            case DUELS -> {
                if (slot == 10) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "queue join Nodebuff 0");
                } else if (slot == 12) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "queue join Sumo 0");
                } else if (slot == 14) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "queue join Boxing 0");
                } else if (slot == 16) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "queue join BuildUHC 0");
                } else if (slot == 20) {
                    player.closeInventory();
                    Bukkit.dispatchCommand(player, "queue");
                } else if (slot == 22) {
                    Bukkit.dispatchCommand(player, "menu");
                }
            }
            case MACE -> handlePvpClick(player, slot, "pvp_mace", "Mace");
            case SPEAR -> handlePvpClick(player, slot, "pvp_spear", "Spear");
            case ELYTRA -> handlePvpClick(player, slot, "pvp_elytra", "Elytra");
        }
    }

    private void handlePvpClick(Player player, int slot, String worldName, String queueKit) {
        if (slot == 11) {
            player.closeInventory();
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv tp " + player.getName() + " " + worldName);
        } else if (slot == 15) {
            player.closeInventory();
            Bukkit.dispatchCommand(player, "queue join " + queueKit + " 0");
        } else if (slot == 22) {
            Bukkit.dispatchCommand(player, "menu");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        scheduleAutoKitIfFfa(event.getPlayer(), 4L);
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        scheduleAutoKitIfFfa(event.getPlayer(), 3L);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        scheduleAutoKitIfFfa(event.getPlayer(), 3L);
    }

    private void scheduleAutoKitIfFfa(Player player, long delayTicks) {
        String worldName = player.getWorld().getName();
        if (!"pvp_mace".equals(worldName) && !"pvp_spear".equals(worldName) && !"pvp_elytra".equals(worldName)) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || !player.getWorld().getName().equals(worldName)) {
                return;
            }
            Location loc = player.getLocation();
            // 1v1 Duel courts sit at x >= 145; only auto-equip FFA kit in the FFA arena zone!
            if (Math.abs(loc.getX()) >= 115.0 || Math.abs(loc.getZ()) >= 115.0) {
                return;
            }
            equipFfaKit(player, worldName);
        }, delayTicks);
    }

    public void equipFfaKit(Player player, String worldName) {
        var inv = player.getInventory();
        inv.clear();
        inv.setArmorContents(new ItemStack[4]);
        inv.setItemInOffHand(null);
        player.setFireTicks(0);
        player.setFreezeTicks(0);
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        AttributeInstance maxHp = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHp != null) {
            player.setHealth(maxHp.getValue());
        } else {
            player.setHealth(20.0);
        }

        switch (worldName) {
            case "pvp_mace" -> {
                inv.setHelmet(enchanted(Material.NETHERITE_HELMET, "&b&lCYBER Mace Helm", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setChestplate(enchanted(Material.NETHERITE_CHESTPLATE, "&b&lCYBER Mace Chest", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setLeggings(enchanted(Material.NETHERITE_LEGGINGS, "&b&lCYBER Mace Legs", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setBoots(enchanted(Material.NETHERITE_BOOTS, "&b&lCYBER Mace Boots", Map.of(Enchantment.PROTECTION, 4, Enchantment.FEATHER_FALLING, 4, Enchantment.UNBREAKING, 3)));
                inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(0, enchanted(Material.MACE, "&d&lWIND BREAKER MACE", Map.of(Enchantment.DENSITY, 5, Enchantment.WIND_BURST, 2, Enchantment.UNBREAKING, 3)));
                inv.setItem(1, enchanted(Material.MACE, "&b&lARMOR CRUSHER MACE", Map.of(Enchantment.BREACH, 4, Enchantment.WIND_BURST, 1, Enchantment.UNBREAKING, 3)));
                inv.setItem(2, enchanted(Material.NETHERITE_SWORD, "&b&lCYBER Blade", Map.of(Enchantment.SHARPNESS, 5, Enchantment.UNBREAKING, 3)));
                inv.setItem(3, new ItemStack(Material.WIND_CHARGE, 64));
                inv.setItem(4, new ItemStack(Material.GOLDEN_APPLE, 12));
                inv.setItem(5, enchanted(Material.SHIELD, "&7Shield", Map.of(Enchantment.UNBREAKING, 3)));
                inv.setItem(6, new ItemStack(Material.COOKED_BEEF, 16));
                inv.setItem(7, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(8, new ItemStack(Material.WIND_CHARGE, 64));
                player.sendMessage(AMP.deserialize("&5&lCYBER-MACE &8» &aFull Mace FFA Kit equipped! &7Jump off the Glass Balcony into combat! &8(/lobby to leave)"));
            }
            case "pvp_spear" -> {
                inv.setHelmet(enchanted(Material.NETHERITE_HELMET, "&3&lVANGUARD Helm", Map.of(Enchantment.PROTECTION, 4, Enchantment.RESPIRATION, 3, Enchantment.AQUA_AFFINITY, 1, Enchantment.UNBREAKING, 3)));
                inv.setChestplate(enchanted(Material.NETHERITE_CHESTPLATE, "&3&lVANGUARD Chest", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setLeggings(enchanted(Material.NETHERITE_LEGGINGS, "&3&lVANGUARD Legs", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setBoots(enchanted(Material.NETHERITE_BOOTS, "&3&lVANGUARD Boots", Map.of(Enchantment.PROTECTION, 4, Enchantment.DEPTH_STRIDER, 3, Enchantment.FEATHER_FALLING, 4, Enchantment.UNBREAKING, 3)));
                inv.setItemInOffHand(enchanted(Material.SHIELD, "&7Shield", Map.of(Enchantment.UNBREAKING, 3)));
                inv.setItem(0, enchanted(Material.NETHERITE_SPEAR, "&b&lCYBER LUNGE SPEAR", Map.of(Enchantment.SHARPNESS, 5, Enchantment.LUNGE, 3, Enchantment.FIRE_ASPECT, 2, Enchantment.UNBREAKING, 3)));
                inv.setItem(1, enchanted(Material.DIAMOND_SPEAR, "&d&lTEMPEST SPEAR", Map.of(Enchantment.SHARPNESS, 4, Enchantment.LUNGE, 2, Enchantment.KNOCKBACK, 1, Enchantment.UNBREAKING, 3)));
                inv.setItem(2, enchanted(Material.TRIDENT, "&3&lABYSSAL TRIDENT", Map.of(Enchantment.IMPALING, 5, Enchantment.LOYALTY, 3, Enchantment.UNBREAKING, 3)));
                inv.setItem(3, enchanted(Material.TRIDENT, "&b&lRIPTIDE LANCE", Map.of(Enchantment.RIPTIDE, 3, Enchantment.IMPALING, 5, Enchantment.UNBREAKING, 3)));
                inv.setItem(4, new ItemStack(Material.WIND_CHARGE, 64));
                inv.setItem(5, new ItemStack(Material.GOLDEN_APPLE, 12));
                inv.setItem(6, new ItemStack(Material.COOKED_BEEF, 16));
                inv.setItem(7, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                player.sendMessage(AMP.deserialize("&3&lCYBER-SPEAR &8» &aFull 1.21.11 Spear FFA Kit equipped! &7Leap into the Abyssal Trench! &8(/lobby to leave)"));
            }
            case "pvp_elytra" -> {
                inv.setHelmet(enchanted(Material.NETHERITE_HELMET, "&d&lSKYFORGE Helm", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setChestplate(enchanted(Material.ELYTRA, "&b&lSKYFORGE WINGS", Map.of(Enchantment.UNBREAKING, 3, Enchantment.MENDING, 1)));
                inv.setLeggings(enchanted(Material.NETHERITE_LEGGINGS, "&d&lSKYFORGE Legs", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setBoots(enchanted(Material.NETHERITE_BOOTS, "&d&lSKYFORGE Boots", Map.of(Enchantment.PROTECTION, 4, Enchantment.FEATHER_FALLING, 4, Enchantment.UNBREAKING, 3)));
                inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(0, enchanted(Material.MACE, "&b&lSKYSMASH MACE", Map.of(Enchantment.WIND_BURST, 2, Enchantment.DENSITY, 5, Enchantment.UNBREAKING, 3)));
                inv.setItem(1, enchanted(Material.NETHERITE_SPEAR, "&d&lSKY LANCER SPEAR", Map.of(Enchantment.SHARPNESS, 5, Enchantment.LUNGE, 3, Enchantment.UNBREAKING, 3)));
                inv.setItem(2, new ItemStack(Material.FIREWORK_ROCKET, 64));
                inv.setItem(3, new ItemStack(Material.WIND_CHARGE, 64));
                inv.setItem(4, new ItemStack(Material.GOLDEN_APPLE, 12));
                inv.setItem(5, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 1));
                inv.setItem(6, new ItemStack(Material.COOKED_BEEF, 16));
                inv.setItem(7, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(8, new ItemStack(Material.FIREWORK_ROCKET, 64));
                player.sendMessage(AMP.deserialize("&b&lCYBER-ELYTRA &8» &aFull SkyForge Elytra Kit equipped! &7Dive off the Launch Pad! &8(/lobby to leave)"));
            }
            default -> { }
        }
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.9f, 1.1f);
    }

    private ItemStack enchanted(Material mat, String name, Map<Enchantment, Integer> enchants) {
        ItemStack stack = new ItemStack(mat, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(AMP.deserialize(name));
            for (Map.Entry<Enchantment, Integer> e : enchants.entrySet()) {
                meta.addEnchant(e.getKey(), e.getValue(), true);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack makeItem(Material mat, String name, List<String> loreLines, boolean glow) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(AMP.deserialize(name));
        List<Component> lore = new ArrayList<>(loreLines.size());
        for (String line : loreLines) {
            lore.add(AMP.deserialize(line));
        }
        meta.lore(lore);
        if (glow) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }

    private void fillBorder(Inventory inv, Material accent) {
        ItemStack dark = makeItem(Material.BLACK_STAINED_GLASS_PANE, " ", List.of(), false);
        ItemStack trim = makeItem(accent, " ", List.of(), false);
        for (int i = 0; i < inv.getSize(); i++) {
            boolean edge = (i < 9 || i >= inv.getSize() - 9 || i % 9 == 0 || i % 9 == 8);
            inv.setItem(i, edge ? trim : dark);
        }
    }
}
