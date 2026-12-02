package gg.cybercraft.elementalsmp.gui;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.model.Element;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class ElementGui {

    private final ElementalSmpPlugin plugin;
    private final NamespacedKey tokenKey;

    public ElementGui(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
        this.tokenKey = new NamespacedKey(plugin, "reroll_token");
    }

    public NamespacedKey getTokenKey() {
        return tokenKey;
    }

    public ItemStack createRerollToken(int amount) {
        ItemStack stack = new ItemStack(Material.NETHER_STAR, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(plugin.color("&d&lELEMENT REROLL TOKEN"));
        meta.lore(List.of(
                plugin.color("&7Right-click inside &bElemental SMP"),
                plugin.color("&7to choose a new Element!"),
                Component.empty(),
                plugin.color("&8Stored safely until you pick an element.")
        ));
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(tokenKey, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }

    public boolean isRerollToken(ItemStack stack) {
        if (stack == null || stack.getType() != Material.NETHER_STAR || !stack.hasItemMeta()) {
            return false;
        }
        return stack.getItemMeta().getPersistentDataContainer().has(tokenKey, PersistentDataType.BYTE);
    }

    public void openSelectGui(Player player, boolean rerollMode) {
        String titleRaw = rerollMode
                ? "&b&lCYBER&d&lCRAFT &8» &dReroll Element"
                : "&b&lCYBER&d&lCRAFT &8» &bChoose Element";
        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.SELECT, rerollMode);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color(titleRaw));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(10, buildElementChoice(Element.FIRE));
        inv.setItem(12, buildElementChoice(Element.WATER));
        inv.setItem(14, buildElementChoice(Element.EARTH));
        inv.setItem(16, buildElementChoice(Element.AIR));

        player.openInventory(inv);
    }

    public void openMainGui(Player player) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (!data.hasElement()) {
            openSelectGui(player, false);
            return;
        }
        Element element = data.getElement();
        int level = data.getLevel();
        double cd = plugin.getAbilityCooldown(element, level);
        double dmg = plugin.getAbilityDamage(element, level);

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.MAIN, false);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&b&lCYBER&d&lCRAFT &8» &6Elemental SMP"));
        holder.setInventory(inv);
        fillBorder(inv);

        List<String> infoLore = new ArrayList<>();
        infoLore.add("&7Level &8» &e" + level + "&7/&e3");
        infoLore.add("&7Passive &8» &f" + element.getPassiveSummary());
        infoLore.add("&7Active &8» &f" + element.getActiveSummary());
        infoLore.add("&7Cooldown &8» &b" + String.format("%.1fs", cd));
        if (dmg > 0.0) {
            infoLore.add("&7Ability Damage &8» &c" + String.format("%.1f", dmg));
        }
        infoLore.add("");
        infoLore.add("&8Right-click with an empty hand to cast!");
        inv.setItem(11, makeItem(element.getIcon(), element.getColoredName() + " &8(&fLv." + level + "&8)", infoLore, true));

        inv.setItem(13, makeItem(Material.EXPERIENCE_BOTTLE, "&a&lUPGRADE ELEMENT", List.of(
                "&7Upgrade from Level 1 to Level 3",
                "&7to cut cooldowns & boost ability damage.",
                "",
                "&a&lCLICK TO OPEN UPGRADES"
        ), false));

        double tokenPrice = plugin.getConfig().getDouble("economy.reroll-token-price", 15000.0);
        inv.setItem(15, makeItem(Material.NETHER_STAR, "&d&lREROLL SHOP", List.of(
                "&7Buy Element Reroll Tokens",
                "&7Price &8» &a" + plugin.formatMoney(tokenPrice),
                "",
                "&d&lCLICK TO OPEN SHOP"
        ), false));

        int heldTokens = countHeldTokens(player);
        int totalTokens = heldTokens + data.getRerollTokens();
        inv.setItem(22, makeItem(Material.AMETHYST_SHARD, "&e&lUSE REROLL TOKEN", List.of(
                "&7Available Tokens &8» &f" + totalTokens,
                "&7Consume 1 token to pick a new element.",
                "",
                totalTokens > 0 ? "&e&lCLICK TO REROLL" : "&cBuy a token in the Reroll Shop!"
        ), totalTokens > 0));

        player.openInventory(inv);
    }

    public void openUpgradeGui(Player player) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (!data.hasElement()) {
            openSelectGui(player, false);
            return;
        }
        Element element = data.getElement();
        int currentLevel = data.getLevel();

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.UPGRADE, false);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&b&lELEMENT &8» &aUpgrades"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(11, buildTierItem(element, 1, currentLevel, 0.0));
        inv.setItem(13, buildTierItem(element, 2, currentLevel, plugin.getUpgradeCost(2)));
        inv.setItem(15, buildTierItem(element, 3, currentLevel, plugin.getUpgradeCost(3)));
        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK", List.of("&7Return to Element Menu"), false));

        player.openInventory(inv);
    }

    public void openShopGui(Player player) {
        double price = plugin.getConfig().getDouble("economy.reroll-token-price", 15000.0);
        double bal = plugin.getEconomy() != null ? plugin.getEconomy().getBalance(player) : 0.0;

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.SHOP, false);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&b&lELEMENT &8» &dReroll Shop"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(11, makeItem(Material.NETHER_STAR, "&d&lBUY REROLL TOKEN", List.of(
                "&7Receive 1 physical Reroll Token",
                "&7Cost &8» &a" + plugin.formatMoney(price),
                "&7Your Balance &8» &f" + plugin.formatMoney(bal),
                "",
                "&a&lCLICK TO PURCHASE"
        ), true));

        inv.setItem(15, makeItem(Material.TOTEM_OF_UNDYING, "&b&lBUY & REROLL NOW", List.of(
                "&7Pay &a" + plugin.formatMoney(price) + " &7to immediately",
                "&7choose a new Element.",
                "&7Your Balance &8» &f" + plugin.formatMoney(bal),
                "",
                "&b&lCLICK TO BUY & REROLL"
        ), false));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK", List.of("&7Return to Element Menu"), false));

        player.openInventory(inv);
    }

    public int countHeldTokens(Player player) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (isRerollToken(item)) {
                total += item.getAmount();
            }
        }
        return total;
    }

    public boolean consumeOneToken(Player player, PlayerData data) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (isRerollToken(item)) {
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                } else {
                    player.getInventory().setItem(i, null);
                }
                return true;
            }
        }
        if (data.getRerollTokens() > 0) {
            data.setRerollTokens(data.getRerollTokens() - 1);
            plugin.getDataManager().saveAsync();
            return true;
        }
        return false;
    }

    private ItemStack buildElementChoice(Element element) {
        double cd1 = plugin.getAbilityCooldown(element, 1);
        double dmg1 = plugin.getAbilityDamage(element, 1);
        List<String> lore = new ArrayList<>();
        lore.add("&b&lPASSIVE: &f" + element.getPassiveSummary());
        lore.add("&d&lACTIVE: &f" + element.getActiveSummary());
        lore.add("&7Base Cooldown &8» &f" + String.format("%.0fs", cd1));
        if (dmg1 > 0.0) {
            lore.add("&7Base Damage &8» &c" + String.format("%.1f", dmg1));
        }
        lore.add("");
        lore.add("&7Right-click with an &fempty hand &7to cast.");
        lore.add("");
        lore.add("&a&lCLICK TO SELECT " + element.name());
        return makeItem(element.getIcon(), element.getColoredName(), lore, true);
    }

    private ItemStack buildTierItem(Element element, int tier, int currentLevel, double cost) {
        double cd = plugin.getAbilityCooldown(element, tier);
        double dmg = plugin.getAbilityDamage(element, tier);
        List<String> lore = new ArrayList<>();
        lore.add("&7Cooldown &8» &b" + String.format("%.1fs", cd));
        if (dmg > 0.0) {
            lore.add("&7Ability Damage &8» &c" + String.format("%.1f", dmg));
        }
        if (element == Element.WATER) {
            double heal = plugin.getConfig().getDouble("elements.water.heal-health", 8.0) + (tier - 1) * 1.0;
            lore.add("&7Heal &8» &a" + String.format("%.1f", heal / 2.0) + " Hearts");
        } else if (element == Element.EARTH) {
            int dur = plugin.getConfig().getInt("elements.earth.trap-duration-seconds", 3) + (tier - 1);
            lore.add("&7Trap Duration &8» &a" + dur + "s");
        }
        lore.add("");

        Material mat;
        String status;
        boolean glow = false;
        if (currentLevel >= tier) {
            mat = Material.LIME_STAINED_GLASS_PANE;
            status = "&a&lUNLOCKED";
            glow = (currentLevel == tier);
        } else if (currentLevel + 1 == tier) {
            mat = Material.GOLD_BLOCK;
            lore.add("&7Upgrade Cost &8» &a" + plugin.formatMoney(cost));
            lore.add("");
            status = "&e&lCLICK TO UPGRADE";
        } else {
            mat = Material.RED_STAINED_GLASS_PANE;
            lore.add("&7Upgrade Cost &8» &a" + plugin.formatMoney(cost));
            lore.add("");
            status = "&cUnlock Level " + (tier - 1) + " first";
        }
        lore.add(status);
        return makeItem(mat, element.getColorCode() + "&lLEVEL " + tier, lore, glow);
    }

    private void fillBorder(Inventory inv) {
        ItemStack pane = makeItem(Material.GRAY_STAINED_GLASS_PANE, " ", List.of(), false);
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
        }
    }

    private ItemStack makeItem(Material material, String name, List<String> loreLines, boolean glow) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(plugin.color(name));
        if (!loreLines.isEmpty()) {
            List<Component> lore = new ArrayList<>(loreLines.size());
            for (String line : loreLines) {
                lore.add(plugin.color(line));
            }
            meta.lore(lore);
        }
        if (glow) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        stack.setItemMeta(meta);
        return stack;
    }
}
