package gg.cybercraft.elementalsmp.gui;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.manager.ClanManager;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.model.Element;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class ElementGui {

    private final ElementalSmpPlugin plugin;

    public ElementGui(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
    }

    public void openSelectGui(Player player, boolean rerollMode) {
        String titleRaw = rerollMode
                ? "&b&lCYBER&d&lCRAFT &8» &dReroll Element"
                : "&b&lCYBER&d&lCRAFT &8» &6Choose Your Element";
        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.SELECT, rerollMode);
        Inventory inv = Bukkit.createInventory(holder, 45, plugin.color(titleRaw));
        holder.setInventory(inv);
        fillBorder(inv);

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        inv.setItem(10, buildElementChoice(Element.FIRE, true));
        inv.setItem(11, buildElementChoice(Element.WATER, true));
        inv.setItem(12, buildElementChoice(Element.EARTH, true));
        inv.setItem(14, buildElementChoice(Element.AIR, true));
        inv.setItem(15, buildElementChoice(Element.LIGHTNING, true));
        inv.setItem(16, buildElementChoice(Element.ICE, true));

        inv.setItem(30, buildElementChoice(Element.LIGHT, data.hasUnlocked(Element.LIGHT)));
        inv.setItem(32, buildElementChoice(Element.SHADOW, data.hasUnlocked(Element.SHADOW)));

        inv.setItem(40, makeItem(Material.BOOK, "&e&lVIEW CUSTOM RECIPES",
                List.of("&7Craft Light/Shadow Cores, Rerollers,", "&7Mana Crystals & Elemental Talismans!", "", "&e&lCLICK TO VIEW RECIPES"),
                false));

        player.openInventory(inv);
    }

    public void openMainGui(Player player) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (!data.hasElement()) {
            openSelectGui(player, false);
            return;
        }
        Element el = data.getElement();
        int level = data.getLevel();
        double maxMana = plugin.getAbilityService().getMaxMana(player, data);
        double regen = plugin.getAbilityService().getManaRegenPerSecond(player, data);
        ClanManager.Clan clan = plugin.getClanManager().getClanOf(player.getUniqueId());

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.MAIN, false);
        Inventory inv = Bukkit.createInventory(holder, 45, plugin.color("&b&lCYBER&d&lCRAFT &8» &6Elemental SMP"));
        holder.setInventory(inv);
        fillBorder(inv);

        List<String> infoLore = new ArrayList<>();
        infoLore.add("&7Level &8» &e" + level + "&7/&e3 &8| &7Mana &8» &b" + (int) maxMana + " &8(&a+" + String.format("%.1f", regen) + "/s&8)");
        infoLore.add("&7K/D &8» &a" + data.getKills() + " &7Kills &8/ &c" + data.getDeaths() + " &7Deaths");
        infoLore.add("&7Nation/Clan &8» " + (clan == null ? "&7None (/element clan)" : "&b[" + clan.getTag() + "] " + clan.getName()));
        infoLore.add("");
        infoLore.add("&b&lPASSIVE 1 &8» &f" + el.getPassive1Name());
        infoLore.add(" &8• &7" + el.getPassive1Desc());
        infoLore.add("&d&lPASSIVE 2 &8» &f" + el.getPassive2Name());
        infoLore.add(" &8• &7" + el.getPassive2Desc());
        infoLore.add("");
        infoLore.add("&c&lWEAKNESS &8» &f" + el.getWeaknessName());
        infoLore.add(" &8• &7" + el.getWeaknessDesc());
        inv.setItem(4, makeItem(el.getIcon(), el.getColoredName() + " &8(&fLv." + level + "&8)", infoLore, true));

        inv.setItem(19, buildSkillCard(el, 1, level, "Right-Click Empty Hand / /cast 1"));
        inv.setItem(20, buildSkillCard(el, 2, level, "Sneak + Right-Click / /cast 2"));
        inv.setItem(21, buildSkillCard(el, 3, level, "Press F (Empty Hand) / /cast 3"));

        inv.setItem(23, makeItem(Material.EXPERIENCE_BOTTLE, "&a&lUPGRADE ELEMENT", List.of(
                "&7Upgrade Level 1 → Level 3",
                "&7Unlocks Skill 2 & Skill 3 Ultimates!",
                "&7Pay via &aVault Money &7OR &6Core Fragments&7.",
                "",
                "&a&lCLICK TO OPEN UPGRADES"
        ), false));

        double tokenPrice = plugin.getConfig().getDouble("economy.reroll-token-price", 15000.0);
        inv.setItem(24, makeItem(Material.NETHER_STAR, "&d&lREROLL & MANA SHOP", List.of(
                "&7Buy Elemental Rerollers (&a" + plugin.formatMoney(tokenPrice) + "&7)",
                "&7or instant Mana Crystals!",
                "",
                "&d&lCLICK TO OPEN SHOP"
        ), false));

        inv.setItem(25, makeItem(Material.CRAFTING_TABLE, "&e&lCUSTOM RECIPES (6)", List.of(
                "&7View vanilla crafting grids for:",
                " &8• &dElemental Reroller  &8• &bMana Crystal",
                " &8• &6Core Fragment      &8• &dTalisman",
                " &8• &eLight Core (Rare)  &8• &5Shadow Core (Rare)",
                "",
                "&e&lCLICK TO VIEW RECIPES"
        ), false));

        int heldTokens = plugin.getItemManager().countCustomItems(player, ItemManager.ID_REROLL);
        int totalTokens = heldTokens + data.getRerollTokens();
        inv.setItem(31, makeItem(Material.AMETHYST_SHARD, "&e&lUSE ELEMENTAL REROLLER", List.of(
                "&7Available Rerollers &8» &f" + totalTokens,
                "&7Switch to any of your unlocked elements.",
                "",
                totalTokens > 0 ? "&e&lCLICK TO REROLL" : "&cBuy or craft an Elemental Reroller!"
        ), totalTokens > 0));

        inv.setItem(39, makeItem(Material.BEACON, "&6&lSERVER EVENTS STATUS", List.of(
                "&7Live Event &8»",
                " " + plugin.getEventManager().getStatusSummary(),
                "",
                "&8Events: Elemental Convergence & Astral Core Heist"
        ), plugin.getEventManager().isActive()));

        inv.setItem(41, makeItem(Material.BOOK, "&c&lRULES & CLAN COMMANDS", List.of(
                "&7Clans &8» &f/element clan create <name> <tag>",
                "&7Combat Tag &8» &c15s &7no-logout PvP lock",
                "&7Death Penalty &8» &c-1 Level (min Lv.1) + Core drop",
                "&7Anti-Farm &8» &e10 min &7reward cooldown per rival",
                "&7Full Guide &8» &f/element guide"
        ), false));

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
        int frags = plugin.getItemManager().countCustomItems(player, ItemManager.ID_CORE_FRAGMENT);

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.UPGRADE, false);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&b&lELEMENT &8» &aUpgrades &8(&6Frags: " + frags + "&8)"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(11, buildTierItem(element, 1, currentLevel, 0.0, 0));
        inv.setItem(13, buildTierItem(element, 2, currentLevel, plugin.getUpgradeCost(2), 4));
        inv.setItem(15, buildTierItem(element, 3, currentLevel, plugin.getUpgradeCost(3), 8));
        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK", List.of("&7Return to Element Hub"), false));

        player.openInventory(inv);
    }

    public void openShopGui(Player player) {
        double price = plugin.getConfig().getDouble("economy.reroll-token-price", 15000.0);
        double manaPrice = plugin.getConfig().getDouble("economy.mana-crystal-price", 2500.0);
        double bal = plugin.getEconomy() != null ? plugin.getEconomy().getBalance(player) : 0.0;

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.SHOP, false);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&b&lELEMENT &8» &dShop"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(11, makeItem(Material.NETHER_STAR, "&d&lBUY ELEMENTAL REROLLER", List.of(
                "&7Receive 1 physical Elemental Reroller",
                "&7Cost &8» &a" + plugin.formatMoney(price),
                "&7Your Balance &8» &f" + plugin.formatMoney(bal),
                "",
                "&a&lCLICK TO PURCHASE"
        ), true));

        inv.setItem(13, makeItem(Material.PRISMARINE_CRYSTALS, "&b&lBUY MANA CRYSTAL (x2)", List.of(
                "&7Right-click to restore &b+60 Mana &7instantly!",
                "&7Cost &8» &a" + plugin.formatMoney(manaPrice),
                "&7Your Balance &8» &f" + plugin.formatMoney(bal),
                "",
                "&b&lCLICK TO PURCHASE"
        ), true));

        inv.setItem(15, makeItem(Material.TOTEM_OF_UNDYING, "&d&lBUY & REROLL NOW", List.of(
                "&7Pay &a" + plugin.formatMoney(price) + " &7to immediately",
                "&7choose a new unlocked Element.",
                "&7Your Balance &8» &f" + plugin.formatMoney(bal),
                "",
                "&d&lCLICK TO BUY & REROLL"
        ), false));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK", List.of("&7Return to Element Hub"), false));

        player.openInventory(inv);
    }

    public void openRecipesGui(Player player) {
        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.RECIPES, false);
        Inventory inv = Bukkit.createInventory(holder, 45, plugin.color("&b&lELEMENT &8» &eCustom Crafting Recipes"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(10, makeItem(Material.NETHER_STAR, "&d&lELEMENTAL REROLLER", List.of(
                "&7Swap your Element anytime!",
                "&b&l3x3 RECIPE:",
                " &f[Amethyst] [Blaze Powder] [Amethyst]",
                " &f[Blaze P.] [   Diamond  ] [Blaze P.]",
                " &f[Amethyst] [Blaze Powder] [Amethyst]"
        ), true));

        inv.setItem(12, makeItem(Material.PRISMARINE_CRYSTALS, "&b&lMANA CRYSTAL (x2)", List.of(
                "&7Restores &b+60 Mana &7on right-click (30s CD).",
                "&b&l3x3 RECIPE:",
                " &f[ Lapis  ] [Glowstone D.] [ Lapis  ]",
                " &f[Glowst. ] [  Amethyst  ] [Glowst. ]",
                " &f[ Lapis  ] [Glowstone D.] [ Lapis  ]"
        ), true));

        inv.setItem(14, makeItem(Material.MAGMA_CREAM, "&6&lCORE FRAGMENT", List.of(
                "&7Upgrade element levels for &a$0 Vault cost!",
                "&b&l3x3 RECIPE:",
                " &f[  Gold  ] [Ender Pearl ] [  Gold  ]",
                " &f[E.Pearl ] [  Emerald   ] [E.Pearl ]",
                " &f[  Gold  ] [Ender Pearl ] [  Gold  ]"
        ), true));

        inv.setItem(16, makeItem(Material.HEART_OF_THE_SEA, "&d&lELEMENTAL TALISMAN", List.of(
                "&7Hold in Offhand: &b+25 Max Mana, +15% Regen, -15% CD",
                "&b&l3x3 RECIPE:",
                " &f[Diamond ] [   Quartz   ] [Diamond ]",
                " &f[ Quartz ] [Netherite Sc] [ Quartz ]",
                " &f[Diamond ] [   Quartz   ] [Diamond ]"
        ), true));

        inv.setItem(30, makeItem(Material.SUNFLOWER, "&e&l★ LIGHT CORE (Rare Unlock) ★", List.of(
                "&7Right-click to unlock &e&lLIGHT &7permanently!",
                "&b&l3x3 RECIPE:",
                " &f[Gold Blk] [ Glowstone  ] [Gold Blk]",
                " &f[Glowst. ] [Nether Star ] [Glowst. ]",
                " &f[Gold Blk] [ Glowstone  ] [Gold Blk]"
        ), true));

        inv.setItem(32, makeItem(Material.ECHO_SHARD, "&5&l★ SHADOW CORE (Rare Unlock) ★", List.of(
                "&7Right-click to unlock &5&lSHADOW &7permanently!",
                "&b&l3x3 RECIPE:",
                " &f[Cry.Obs ] [Phant. Membr] [Cry.Obs ]",
                " &f[Ph.Memb.] [Nether Star ] [Ph.Memb.]",
                " &f[Cry.Obs ] [Phant. Membr] [Cry.Obs ]"
        ), true));

        inv.setItem(40, makeItem(Material.ARROW, "&c&lBACK", List.of("&7Return to Element Hub"), false));
        player.openInventory(inv);
    }

    public boolean consumeOneToken(Player player, PlayerData data) {
        if (plugin.getItemManager().consumeCustomItems(player, ItemManager.ID_REROLL, 1)) {
            return true;
        }
        if (data.getRerollTokens() > 0) {
            data.setRerollTokens(data.getRerollTokens() - 1);
            plugin.getDataManager().saveAsync();
            return true;
        }
        return false;
    }

    private ItemStack buildElementChoice(Element el, boolean unlocked) {
        List<String> lore = new ArrayList<>();
        if (el.isRare()) {
            lore.add(unlocked ? "&a&l★ RARE ELEMENT UNLOCKED ★" : "&c&l★ LOCKED RARE ELEMENT ★");
        }
        lore.add("&b&lPASSIVES:");
        lore.add(" &81. &f" + el.getPassive1Name() + " &8- &7" + el.getPassive1Desc());
        lore.add(" &82. &f" + el.getPassive2Name() + " &8- &7" + el.getPassive2Desc());
        lore.add("");
        lore.add("&d&lSKILLS (Lv.1 → Lv.3):");
        for (int s = 1; s <= 3; s++) {
            lore.add(" &e[Lv." + s + "] &f" + el.getSkillName(s)
                    + " &8(" + (int) plugin.getAbilityService().getSkillManaCost(el, s) + "M, "
                    + String.format("%.0fs", plugin.getAbilityService().getSkillCooldown(el, s)) + ")");
        }
        lore.add("");
        lore.add("&c&lWEAKNESS: &f" + el.getWeaknessName());
        lore.add(" &8• &7" + el.getWeaknessDesc());
        lore.add("");
        if (!unlocked) {
            lore.add("&eCraft & use a &f" + (el == Element.LIGHT ? "Light Core" : "Shadow Core") + " &eor win Events!");
            return makeItem(Material.BARRIER, el.getColoredName() + " &c[LOCKED]", lore, false);
        }
        lore.add("&a&lCLICK TO SELECT " + el.name());
        return makeItem(el.getIcon(), el.getColoredName(), lore, true);
    }

    private ItemStack buildSkillCard(Element el, int slot, int playerLevel, String bind) {
        boolean unlocked = playerLevel >= slot;
        double cd = plugin.getAbilityService().getSkillCooldown(el, slot);
        double mana = plugin.getAbilityService().getSkillManaCost(el, slot);
        double dmg = plugin.getAbilityService().getSkillDamage(el, slot);

        List<String> lore = new ArrayList<>();
        lore.add("&7Description &8» &f" + el.getSkillDesc(slot));
        lore.add("&7Mana Cost &8» &b" + (int) mana + " Mana");
        lore.add("&7Cooldown &8» &e" + String.format("%.1fs", cd));
        if (dmg > 0.0) {
            lore.add("&7Base Damage &8» &c" + String.format("%.1f HP", dmg));
        }
        lore.add("&7Trigger &8» &f" + bind);
        lore.add("");
        lore.add(unlocked ? "&a&lUNLOCKED — CLICK TO CAST" : "&c&lLOCKED (Requires Level " + slot + ")");

        Material mat = unlocked ? (slot == 3 ? Material.NETHER_STAR : (slot == 2 ? Material.BLAZE_POWDER : el.getIcon()))
                : Material.GRAY_DYE;
        return makeItem(mat, el.getColorCode() + "&lSKILL " + slot + ": " + el.getSkillName(slot), lore, unlocked);
    }

    private ItemStack buildTierItem(Element element, int tier, int currentLevel, double cost, int fragCost) {
        List<String> lore = new ArrayList<>();
        lore.add("&7Unlocks &8» &fSkill " + tier + ": " + element.getSkillName(tier));
        lore.add(" &8• &7" + element.getSkillDesc(tier));
        int maxMana = switch (tier) { case 2 -> 125; case 3 -> 150; default -> 100; };
        int regen = switch (tier) { case 2 -> 10; case 3 -> 12; default -> 8; };
        lore.add("&7Mana Cap &8» &b" + maxMana + " &8(&a+" + regen + "/s&8)");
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
            lore.add("&e&lLEFT-CLICK  &8» &aPay " + plugin.formatMoney(cost));
            lore.add("&6&lRIGHT-CLICK &8» &6Consume " + fragCost + "x Core Fragments ($0!)");
            lore.add("");
            status = "&e&lCLICK TO UPGRADE";
        } else {
            mat = Material.RED_STAINED_GLASS_PANE;
            lore.add("&7Cost &8» &a" + plugin.formatMoney(cost) + " &7OR &6" + fragCost + "x Core Fragments");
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
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }
}
