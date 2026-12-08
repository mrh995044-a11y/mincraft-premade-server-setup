package gg.cybercraft.horrorsmp.gui;

import gg.cybercraft.horrorsmp.HorrorSmpPlugin;
import gg.cybercraft.horrorsmp.data.HorrorPlayerData;
import gg.cybercraft.horrorsmp.item.HorrorItemManager;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class HorrorGui {

    public enum MenuType { HUB, SHOP }

    public static final class HorrorHolder implements InventoryHolder {
        private final MenuType type;
        private Inventory inv;
        public HorrorHolder(MenuType type) { this.type = type; }
        public MenuType getType() { return type; }
        public void setInventory(Inventory inv) { this.inv = inv; }
        @Override
        public @NotNull Inventory getInventory() { return inv; }
    }

    private final HorrorSmpPlugin plugin;
    private final Random random = new Random();

    public HorrorGui(HorrorSmpPlugin plugin) {
        this.plugin = plugin;
    }

    public void openHub(Player player) {
        HorrorPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        HorrorHolder holder = new HorrorHolder(MenuType.HUB);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&4&l☠ HORROR SMP &8» &cCursed Hub"));
        holder.setInventory(inv);
        fillBorder(inv, Material.RED_STAINED_GLASS_PANE);

        inv.setItem(4, makeItem(Material.SOUL_LANTERN, "&4&lYOUR NIGHTMARE STATUS", List.of(
                "&7Sanity &8» &f" + String.format("%.0f%%", data.getSanity()),
                "&7Cursed Tokens &8» &d" + data.getCursedTokens(),
                "&7Shadow Stalkers Slain &8» &c" + data.getStalkersSlain(),
                "&7Blood Moons Survived &8» &5" + data.getBloodMoonsSurvived()
        ), true));

        inv.setItem(10, makeItem(Material.NETHERITE_SWORD, "&c&lCURSED RELIC MARKET", List.of(
                "&7Spend &dCursed Tokens &7on 6 custom 3D artifacts:",
                "&7Lantern, Bloodletter Blade, Phantom Totem,",
                "&7Nightmare Mask, Sanity Elixir & Whispers Tome!",
                "",
                "&e&lCLICK TO OPEN SHOP"
        ), true));

        inv.setItem(12, makeItem(Material.WRITABLE_BOOK, "&e&lACTIVE HORROR QUEST", List.of(
                "&7Task: &f" + data.getQuestDescription(),
                "&7Progress: &a" + data.getQuestProgress() + "/" + data.getQuestTarget(),
                "&7Reward: &d+" + data.getQuestReward() + " Cursed Tokens"
        ), false));

        inv.setItem(14, makeItem(Material.CRIMSON_FUNGUS, "&5&lBLOOD RITUAL GAMBLE &8(10 Tokens)", List.of(
                "&7Test your fate in the cursed circle:",
                "&a• 45% &7Win &d+25 Cursed Tokens",
                "&d• 25% &7Receive a &bSanity Elixir",
                "&c• 30% &7Summon a Shadow Apparition!",
                "",
                "&5&lCLICK TO PERFORM RITUAL"
        ), true));

        inv.setItem(16, makeItem(Material.CRYING_OBSIDIAN, "&4&lRAISE HAUNTED OBELISK &8(25 Tokens)", List.of(
                "&7Conjure a Cursed Obelisk + loot chest",
                "&7guarded by a Shadow Stalker in the wild!",
                "",
                "&c&lCLICK TO SUMMON"
        ), false));

        inv.setItem(18, makeItem(Material.NETHERRACK, "&4&l⚡ HEROBRINE ALTAR & GUIDE", List.of(
                "&7Build & ignite in the wilds:",
                " &8• &e3x3 Gold Base &7+ &cNetherrack &7center",
                " &8• &c4 Redstone Torches &7+ &eFlint & Steel",
                "&7Use &5Cursed&7/&fPurified Diamond &7on altar!",
                "",
                "&c&lCLICK TO PRINT GUIDE"
        ), true));

        inv.setItem(22, makeItem(Material.ENDER_PEARL, "&a&lRANDOM TELEPORT &8(/horror rtp)", List.of(
                "&7Drop safely into the cursed wilderness.",
                "",
                "&a&lCLICK TO TELEPORT"
        ), false));

        inv.setItem(26, makeItem(Material.RED_BED, "&c&l◀ RETURN TO HOME LOBBY", List.of(
                "&7Teleport back to Main Cyber-Lobby (/lobby)"
        ), false));

        player.openInventory(inv);
    }

    public void openShop(Player player) {
        HorrorPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        HorrorHolder holder = new HorrorHolder(MenuType.SHOP);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&4&l☠ CURSED RELIC SHOP &8» &d" + data.getCursedTokens() + " Tokens"));
        holder.setInventory(inv);
        fillBorder(inv, Material.BLACK_STAINED_GLASS_PANE);

        int[] slots = {10, 11, 12, 14, 15, 16};
        HorrorItemManager.RelicType[] relics = HorrorItemManager.RelicType.values();
        for (int i = 0; i < relics.length && i < slots.length; i++) {
            HorrorItemManager.RelicType rt = relics[i];
            ItemStack item = plugin.getItemManager().createRelic(rt);
            ItemMeta meta = item.getItemMeta();
            List<Component> lore = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
            lore.add(Component.empty());
            lore.add(plugin.color("&7Cost: &d" + rt.getCost() + " Cursed Tokens"));
            lore.add(plugin.color(data.getCursedTokens() >= rt.getCost() ? "&a&lCLICK TO PURCHASE" : "&cNot enough Cursed Tokens!"));
            meta.lore(lore);
            item.setItemMeta(meta);
            inv.setItem(slots[i], item);
        }

        inv.setItem(22, makeItem(Material.ARROW, "&e&l◀ BACK TO HORROR HUB", List.of("&7Return to /horror menu"), false));
        player.openInventory(inv);
    }

    public void handleClick(Player player, HorrorHolder holder, int slot) {
        HorrorPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (holder.getType() == MenuType.HUB) {
            if (slot == 10) {
                openShop(player);
            } else if (slot == 14) {
                player.closeInventory();
                performBloodRitual(player, data);
            } else if (slot == 16) {
                player.closeInventory();
                plugin.getHorrorEngine().buildHauntedObelisk(player);
            } else if (slot == 18) {
                player.closeInventory();
                player.performCommand("horror guide");
            } else if (slot == 22) {
                player.closeInventory();
                player.performCommand("horror rtp");
            } else if (slot == 26) {
                player.closeInventory();
                player.performCommand("lobby");
            }
            return;
        }

        if (holder.getType() == MenuType.SHOP) {
            if (slot == 22) {
                openHub(player);
                return;
            }
            int[] slots = {10, 11, 12, 14, 15, 16};
            HorrorItemManager.RelicType[] relics = HorrorItemManager.RelicType.values();
            for (int i = 0; i < slots.length && i < relics.length; i++) {
                if (slot == slots[i]) {
                    HorrorItemManager.RelicType rt = relics[i];
                    if (data.getCursedTokens() < rt.getCost()) {
                        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.9f, 1.0f);
                        plugin.sendPrefixed(player, "&cYou need &d" + rt.getCost() + " Cursed Tokens &7(you have &f" + data.getCursedTokens() + "&7).");
                        return;
                    }
                    data.addTokens(-rt.getCost());
                    player.getInventory().addItem(plugin.getItemManager().createRelic(rt));
                    player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
                    plugin.sendPrefixed(player, "&aPurchased " + rt.getDisplayName() + "&a!");
                    openShop(player);
                    return;
                }
            }
        }
    }

    public void performBloodRitual(Player player, HorrorPlayerData data) {
        if (data.getCursedTokens() < 10) {
            plugin.sendPrefixed(player, "&cYou need &d10 Cursed Tokens &cto perform a Blood Ritual!");
            return;
        }
        data.addTokens(-10);
        int roll = random.nextInt(100);
        if (roll < 45) {
            data.addTokens(25);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.3f);
            plugin.sendPrefixed(player, "&5&lBLOOD RITUAL &8» &aThe spirits favored you! &d+25 Cursed Tokens!");
        } else if (roll < 70) {
            player.getInventory().addItem(plugin.getItemManager().createRelic(HorrorItemManager.RelicType.SANITY_ELIXIR));
            player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0f, 1.2f);
            plugin.sendPrefixed(player, "&5&lBLOOD RITUAL &8» &bManifested a &lCursed Sanity Elixir!");
        } else {
            data.addSanity(-15.0);
            plugin.getHorrorEngine().spawn3DWatcherApparition(player);
            plugin.getHorrorEngine().triggerJumpscare(player);
            plugin.sendPrefixed(player, "&5&lBLOOD RITUAL &8» &4The spirits rejected your offering...");
        }
    }

    private void fillBorder(Inventory inv, Material pane) {
        ItemStack glass = new ItemStack(pane);
        ItemMeta meta = glass.getItemMeta();
        meta.displayName(Component.text(" "));
        glass.setItemMeta(meta);
        for (int i = 0; i < inv.getSize(); i++) {
            int row = i / 9;
            int col = i % 9;
            if (row == 0 || row == (inv.getSize() / 9) - 1 || col == 0 || col == 8) {
                inv.setItem(i, glass);
            }
        }
    }

    private ItemStack makeItem(Material mat, String name, List<String> loreLines, boolean glow) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(plugin.color(name));
        List<Component> lore = new ArrayList<>();
        for (String line : loreLines) lore.add(plugin.color(line));
        meta.lore(lore);
        if (glow) {
            meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        stack.setItemMeta(meta);
        return stack;
    }
}
