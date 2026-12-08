package gg.cybercraft.godsmp.gui;

import gg.cybercraft.godsmp.GodSmpPlugin;
import gg.cybercraft.godsmp.data.GodPlayerData;
import gg.cybercraft.godsmp.model.GodPower;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public final class GodGui {

    public enum Page { POWERS, SETTINGS }

    public static final class Holder implements InventoryHolder {
        private final Page page;
        private Inventory inv;

        public Holder(Page page) { this.page = page; }
        public Page getPage() { return page; }
        public void setInventory(Inventory inv) { this.inv = inv; }

        @Override
        public @NotNull Inventory getInventory() { return inv; }
    }

    private static final int[] POWER_SLOTS = {10, 11, 12, 13, 14, 15, 16, 21, 23};

    private final GodSmpPlugin plugin;

    public GodGui(GodSmpPlugin plugin) {
        this.plugin = plugin;
    }

    public void openPowersMenu(Player player) {
        GodPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        Holder holder = new Holder(Page.POWERS);
        Inventory inv = Bukkit.createInventory(holder, 36, plugin.color("&6&l✋ HAND OF GOD &8— &eDivine Powers"));
        holder.setInventory(inv);

        ItemStack border = icon(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        ItemStack goldFill = icon(Material.YELLOW_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, (i < 9 || i >= 27 || i % 9 == 0 || i % 9 == 8) ? border : goldFill);
        }

        int unlockCost = plugin.getConfig().getInt("unlock-xp-levels", 30);
        boolean freeUnlock = player.getGameMode() == GameMode.CREATIVE || data.isOpAllUnlocked();

        GodPower[] all = GodPower.values();
        for (int i = 0; i < all.length && i < POWER_SLOTS.length; i++) {
            GodPower power = all[i];
            boolean unlocked = freeUnlock || data.isUnlocked(power);
            boolean selected = power == data.getActivePower();

            List<String> lore = new ArrayList<>();
            lore.add("&7" + power.getPrimaryDesc());
            lore.add("&8• &7" + power.getSecondaryDesc());
            lore.add("");
            lore.add("&7Cooldown: &b" + (int) power.getCooldownSeconds() + "s");
            lore.add("");
            if (selected) {
                lore.add("&a&l✔ CURRENTLY EQUIPPED");
            } else if (unlocked) {
                lore.add("&e▶ Click to Select Power");
            } else {
                lore.add("&c✖ LOCKED &8(&eUnlock Cost: &a" + unlockCost + " XP Levels&8)");
                lore.add("&7Your XP Levels: &f" + player.getLevel());
            }

            ItemStack item = icon(power.getIcon(), power.getColoredName() + (selected ? " &a[ACTIVE]" : ""), lore);
            if (selected) {
                ItemMeta meta = item.getItemMeta();
                meta.setEnchantmentGlintOverride(true);
                item.setItemMeta(meta);
            }
            inv.setItem(POWER_SLOTS[i], item);
        }

        inv.setItem(27, icon(Material.RED_BED, "&c&l◀ RETURN TO HOME LOBBY", List.of(
                "&7Teleport back to Main Cyber-Lobby (/lobby)"
        )));

        inv.setItem(28, icon(Material.REDSTONE_TORCH, "&b&lFX QUALITY: &f" + data.getQuality().name(), List.of(
                "&7Adjust 3D Display & particle intensity",
                "&7between &aLOW&7, &eMEDIUM&7, and &dHIGH&7.",
                "",
                "&eClick to cycle"
        )));

        inv.setItem(30, icon(Material.COMPARATOR, "&d&lHAND OF GOD SETTINGS", List.of(
                "&7Configure Reality Biome, Sky Darken,",
                "&7FX Quality & BossBar HUD options!",
                "",
                "&dClick to Open Settings (/hog settings)"
        )));

        inv.setItem(31, icon(Material.ENDER_PEARL, "&d&lWILDERNESS RTP", List.of(
                "&7Teleport safely into the 10,000 × 10,000",
                "&6God SMP &7Overworld wilderness!",
                "",
                "&aClick to Launch"
        )));

        int unlockedCount = freeUnlock ? 9 : data.getUnlockedPowers().size();
        inv.setItem(32, icon(Material.BEACON, "&6&l⚡ DIVINE AWAKENING", List.of(
                "&7Requires &e3+ Powers &8(&f" + unlockedCount + "/3&8)",
                "&7Unleashes 12s &6Golden Pantheon Crown&7,",
                "&a-40% Cooldowns &7+ Strength II + Resistance II!",
                "&7Hotkey: &eShift + Left-Click &7Hand of God",
                "",
                unlockedCount >= 3 ? "&a&lCLICK TO AWAKEN!" : "&cUnlock 3 powers first!"
        )));

        inv.setItem(34, icon(Material.BOOK, "&6&lDIVINE GUIDE", List.of(
                "&7Left-Click Hand of God / &e/god &7» Open Menu",
                "&7Sneak + [F] &7» Cycle Powers & Swap Texture Live",
                "&7Right-Click &7» Cast Active Power",
                "&7Shift+Right-Click &7» Moonfall / Time Anchor / Slam",
                "&7Unlock each power for &a" + unlockCost + " XP Levels!"
        )));

        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.8f, 1.3f);
    }

    public void openSettingsMenu(Player player) {
        GodPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        Holder holder = new Holder(Page.SETTINGS);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&d&l⚙ HAND OF GOD SETTINGS"));
        holder.setInventory(inv);

        ItemStack glass = icon(Material.PURPLE_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, glass);

        inv.setItem(10, icon(Material.REDSTONE_TORCH, "&b&lVISUAL FX QUALITY: &f" + data.getQuality().name(), List.of(
                "&7Controls particle density & 3D effect counts.",
                "&7Current: &e" + data.getQuality().name(),
                "",
                "&eClick to cycle LOW / MEDIUM / HIGH"
        )));

        inv.setItem(12, icon(Material.CHERRY_SAPLING, "&d&lREALITY TARGET BIOME: " + data.getRealityBiome().getColoredLabel(), List.of(
                "&7Choose which Minecraft biome",
                "&dReality Manipulation &7rewrites the world into!",
                "",
                "&eClick to cycle 5 Biomes"
        )));

        inv.setItem(14, icon(data.isCelestialSkyDarken() ? Material.CLOCK : Material.GLOWSTONE_DUST,
                "&6&lCELESTIAL SKY DARKEN: " + (data.isCelestialSkyDarken() ? "&aON" : "&cOFF"), List.of(
                        "&7Temporarily darkens your sky when pulling",
                        "&7down the Sun or Moon for cinematic impact.",
                        "",
                        "&eClick to Toggle"
                )));

        inv.setItem(16, icon(data.isHudEnabled() ? Material.EXPERIENCE_BOTTLE : Material.GLASS_BOTTLE,
                "&e&lDIVINE HUD BAR: " + (data.isHudEnabled() ? "&aVISIBLE" : "&cHIDDEN"), List.of(
                        "&7Show/Hide the Hand of God ActionBar",
                        "&7& BossBar cooldown indicator.",
                        "",
                        "&eClick to Toggle"
                )));

        inv.setItem(22, icon(Material.ARROW, "&e◀ Back to Powers Menu", List.of("&7Return to all 9 Divine Powers")));

        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
    }

    public GodPower getPowerAtSlot(int slot) {
        GodPower[] all = GodPower.values();
        for (int i = 0; i < POWER_SLOTS.length && i < all.length; i++) {
            if (POWER_SLOTS[i] == slot) return all[i];
        }
        return null;
    }

    private ItemStack icon(Material mat, String name, List<String> loreRaw) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(plugin.color(name));
        List<Component> lore = new ArrayList<>();
        for (String s : loreRaw) lore.add(plugin.color(s));
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        stack.setItemMeta(meta);
        return stack;
    }
}
