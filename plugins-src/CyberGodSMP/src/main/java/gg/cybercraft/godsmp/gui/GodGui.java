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

    public static final class Holder implements InventoryHolder {
        private Inventory inv;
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
        Holder holder = new Holder();
        Inventory inv = Bukkit.createInventory(holder, 36, plugin.color("&6&l✋ HAND OF GOD &8— &eDivine Powers"));
        holder.setInventory(inv);

        ItemStack glass = icon(Material.YELLOW_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, glass);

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

        inv.setItem(29, icon(Material.REDSTONE_TORCH, "&b&lVISUAL QUALITY: &f" + data.getQuality().name(), List.of(
                "&7Adjust Hand of God particle intensity",
                "&7to match your PC performance.",
                "",
                "&eClick to cycle LOW / MEDIUM / HIGH"
        )));

        inv.setItem(31, icon(Material.ENDER_PEARL, "&d&lWILDERNESS RTP", List.of(
                "&7Teleport safely into the 10,000 × 10,000",
                "&6God SMP &7Overworld wilderness!",
                "",
                "&aClick to Launch"
        )));

        inv.setItem(33, icon(Material.BOOK, "&6&lDIVINE GUIDE", List.of(
                "&7Left-Click Hand of God / &e/god &7» Open Menu",
                "&7Right-Click &7» Activate Selected Power",
                "&7Shift+Right-Click &7» Secondary Mode (Moon / Anchor)",
                "&7Unlock each locked power for &a" + unlockCost + " XP Levels!"
        )));

        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.8f, 1.3f);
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
