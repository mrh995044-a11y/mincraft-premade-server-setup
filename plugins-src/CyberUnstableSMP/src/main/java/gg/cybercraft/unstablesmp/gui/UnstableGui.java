package gg.cybercraft.unstablesmp.gui;

import gg.cybercraft.unstablesmp.UnstableSmpPlugin;
import gg.cybercraft.unstablesmp.item.UnstableItemManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class UnstableGui {

    public static final class Holder implements InventoryHolder {
        private Inventory inv;
        public void setInventory(Inventory inv) { this.inv = inv; }
        @Override public @NotNull Inventory getInventory() { return inv; }
    }

    private final UnstableSmpPlugin plugin;

    public UnstableGui(UnstableSmpPlugin plugin) {
        this.plugin = plugin;
    }

    public void openMainMenu(Player player) {
        Holder holder = new Holder();
        Inventory inv = Bukkit.createInventory(holder, 36, plugin.color("&c&l⚠ UNSTABLE SMP &8— &4TRUE HARDCORE (1 LIFE)"));
        holder.setInventory(inv);

        ItemStack filler = icon(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, filler);

        boolean elim = plugin.getService().isEliminated(player.getUniqueId());
        inv.setItem(4, icon(elim ? Material.SKELETON_SKULL : Material.TOTEM_OF_UNDYING,
                elim ? "&4&l☠ STATUS: PERMANENTLY ELIMINATED" : "&a&l✔ STATUS: ALIVE (1 HARDCORE LIFE)",
                List.of(
                        "&7Unstable SMP is &4TRUE HARDCORE&7:",
                        "&cIf you die, you CANNOT play Unstable SMP anymore!",
                        "",
                        "&7Total Eliminated Players &8» &c" + plugin.getService().getEliminatedCount()
                )));

        inv.setItem(10, icon(Material.AMETHYST_CLUSTER, "&c&lSHATTERED OVERWORLD", List.of(
                "&7Towering jagged spires, floating sky-shards,",
                "&7crystal canyons, and the Unstable Citadel.",
                "", "&aClick to RTP into Shattered Overworld!"
        )));
        inv.setItem(12, icon(Material.PRISMARINE_SHARD, "&b&lTHE GREAT SEA", List.of(
                "&7Deep ocean trenches, coral reefs, submerged",
                "&7sea-lantern ruins, and lush smuggler islands.",
                "", "&aClick to RTP into The Great Sea!"
        )));
        inv.setItem(14, icon(Material.CHERRY_SAPLING, "&d&lTHE FAR LANDS", List.of(
                "&7Iconic vertical Far Lands cliffs, floating",
                "&7chunklands, and rainbow cherry spires!",
                "", "&aClick to RTP into The Far Lands!"
        )));
        inv.setItem(16, icon(Material.CRIMSON_NYLIUM, "&4&lTHE UNDERWORLD", List.of(
                "&7Subterranean obsidian-canopy abyss with",
                "&7lava falls, basalt pillars & Ancient Debris!",
                "", "&aClick to RTP into The Underworld!"
        )));

        inv.setItem(22, icon(Material.RED_BED, "&c&l◀ RETURN TO HOME LOBBY", List.of(
                "&7Teleport back to Main Cyber-Lobby (/lobby)"
        )));

        inv.setItem(28, priceIcon(UnstableItemManager.ROD_NUKE, 15000));
        inv.setItem(29, priceIcon(UnstableItemManager.ROD_STAB, 10000));
        inv.setItem(30, priceIcon(UnstableItemManager.ROD_DOGS, 12000));
        inv.setItem(31, priceIcon(UnstableItemManager.ROD_CHUNK, 25000));
        inv.setItem(32, priceIcon(UnstableItemManager.ROD_STASIS, 8000));
        inv.setItem(33, priceIcon(UnstableItemManager.ORBITAL_CANNON, 40000));
        inv.setItem(34, priceIcon(UnstableItemManager.TOKEN_PROTAGONIST, 35000));

        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.1f);
    }

    private ItemStack priceIcon(String itemId, double price) {
        ItemStack stack = plugin.getItemManager().createItem(itemId);
        ItemMeta meta = stack.getItemMeta();
        List<Component> lore = meta.lore() != null ? new java.util.ArrayList<>(meta.lore()) : new java.util.ArrayList<>();
        lore.add(plugin.color(""));
        lore.add(plugin.color("&ePrice: &a" + plugin.formatMoney(price) + " &7(Click to Buy)"));
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack icon(Material mat, String name, List<String> loreRaw) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(plugin.color(name));
        meta.lore(loreRaw.stream().map(plugin::color).toList());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        stack.setItemMeta(meta);
        return stack;
    }
}
