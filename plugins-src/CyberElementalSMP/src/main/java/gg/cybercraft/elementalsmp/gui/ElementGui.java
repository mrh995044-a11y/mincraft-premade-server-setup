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
                ? "&b&lCYBER&d&lCRAFT &8» &dSwapper / Reroll"
                : "&b&lCYBER&d&lCRAFT &8» &6Choose Your Element";
        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.SELECT, rerollMode);
        Inventory inv = Bukkit.createInventory(holder, 45, plugin.color(titleRaw));
        holder.setInventory(inv);
        fillBorder(inv);

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        inv.setItem(4, makeItem(Material.NETHER_STAR, "&d&l★ RANDOM ELEMENT ROLL ★",
                List.of("&7Roll one of the 4 Base Elements:",
                        " &cFire &8· &bWater &8· &aEarth &8· &fAir",
                        "",
                        "&d&lCLICK TO RANDOMLY ROLL!"), true));

        // 4 Base Elements
        inv.setItem(10, buildElementChoice(Element.FIRE, true));
        inv.setItem(12, buildElementChoice(Element.WATER, true));
        inv.setItem(14, buildElementChoice(Element.EARTH, true));
        inv.setItem(16, buildElementChoice(Element.AIR, true));

        // 4 Rare / Secret Elements
        inv.setItem(28, buildElementChoice(Element.LIGHTNING, data.hasUnlocked(Element.LIGHTNING)));
        inv.setItem(30, buildElementChoice(Element.ICE, data.hasUnlocked(Element.ICE)));
        inv.setItem(32, buildElementChoice(Element.LIGHT, data.hasUnlocked(Element.LIGHT)));
        inv.setItem(34, buildElementChoice(Element.SHADOW, data.hasUnlocked(Element.SHADOW)));

        inv.setItem(36, makeItem(Material.RED_BED, "&c&l◀ RETURN TO HOME LOBBY",
                List.of("&7Teleport back to Main Cyber-Lobby (/lobby)"), false));
        inv.setItem(40, makeItem(Material.BOOK, "&e&lVIEW CUSTOM RECIPES",
                List.of("&7Craft Elemental Swapper, Essence,", "&7Lightning/Ice/Light & Shadow Cores!"),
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
        infoLore.add("&7Tier &8» &e" + level + "&7/&e3 &8| &7Mana &8» &b" + (int) maxMana + " &8(&a+" + String.format("%.1f", regen) + "/s&8)");
        infoLore.add("&7K/D &8» &a" + data.getKills() + " &7Kills &8/ &c" + data.getDeaths() + " &7Deaths");
        infoLore.add("&7Mastered Base &8» &e" + countMasteredBase(data) + "&7/&e4 &8(Master all 4 → &5Shadow&8)");
        infoLore.add("&7Nation/Clan &8» " + (clan == null ? "&7None (/element clan)" : "&b[" + clan.getTag() + "] " + clan.getName()));
        infoLore.add("");
        infoLore.add("&b&lPASSIVE &8» &f" + el.getPassiveName());
        infoLore.add(" &8• &7" + el.getPassiveDesc());
        infoLore.add("");
        infoLore.add("&c&lWEAKNESS &8» &f" + el.getWeaknessName());
        infoLore.add(" &8• &7" + el.getWeaknessDesc());
        inv.setItem(4, makeItem(el.getIcon(), el.getColoredName() + " &8(&fTier " + level + "&8)", infoLore, true));

        inv.setItem(19, buildSkillCard(el, 1, level, "Right-Click Empty / /cast 1"));
        inv.setItem(20, buildSkillCard(el, 2, level, "Shift + Right-Click / /cast 2"));
        inv.setItem(21, buildSkillCard(el, 3, level, "Press F (Swap Hand) / /cast 3"));

        inv.setItem(23, makeItem(Material.MAGMA_CREAM, "&a&lUPGRADE ESSENCE TIER", List.of(
                "&7Upgrade Tier 1 → Tier 2 → Tier 3",
                "&7Pay with &61x Elemental Essence &7(or Vault Money)!",
                "",
                "&a&lCLICK TO OPEN UPGRADES"
        ), false));

        double tokenPrice = plugin.getConfig().getDouble("economy.reroll-token-price", 15000.0);
        inv.setItem(24, makeItem(Material.NETHER_STAR, "&d&lSWAPPER & MANA SHOP", List.of(
                "&7Buy Elemental Swappers (&a" + plugin.formatMoney(tokenPrice) + "&7)",
                "&7or instant Mana Crystals!",
                "",
                "&d&lCLICK TO OPEN SHOP"
        ), false));

        inv.setItem(25, makeItem(Material.CRAFTING_TABLE, "&e&lCUSTOM RECIPES (8)", List.of(
                "&7View 3x3 crafting recipes for:",
                " &8• &dElemental Swapper  &8• &6Elemental Essence",
                " &8• &eLightning/Light   &8• &5Shadow Core",
                "",
                "&e&lCLICK TO VIEW RECIPES"
        ), false));

        int heldTokens = plugin.getItemManager().countCustomItems(player, ItemManager.ID_REROLL);
        int totalTokens = heldTokens + data.getRerollTokens();
        inv.setItem(31, makeItem(Material.AMETHYST_SHARD, "&e&lUSE ELEMENTAL SWAPPER", List.of(
                "&7Available Swappers &8» &f" + totalTokens,
                "&7Switch or Random-Roll your Element.",
                "",
                totalTokens > 0 ? "&e&lCLICK TO SWAP ELEMENT" : "&cCraft or buy an Elemental Swapper!"
        ), totalTokens > 0));

        inv.setItem(36, makeItem(Material.RED_BED, "&c&l◀ RETURN TO HOME LOBBY", List.of(
                "&7Teleport back to Main Cyber-Lobby (/lobby)"
        ), false));

        inv.setItem(39, makeItem(Material.EXPERIENCE_BOTTLE, "&6&lELEMENTAL QUESTS", List.of(
                "&7Slay 20 Mobs, Mine 32 Ores, Cast 25 Skills",
                "&7Earn &6Elemental Essence &7through PvE!",
                "",
                "&6&lCLICK TO OPEN QUESTS"
        ), false));

        inv.setItem(41, makeItem(Material.BEACON, "&b&lEVENTS & RULES", List.of(
                "&7Live Event &8» " + plugin.getEventManager().getStatusSummary(),
                "&7Grace &8» &a15m PvP Protection after Drop (/element grace)",
                "&7Death Penalty &8» &c-1 Essence Tier + drops 1 Essence"
        ), plugin.getEventManager().isActive()));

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
        int essence = plugin.getItemManager().countCustomItems(player, ItemManager.ID_CORE_FRAGMENT);

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.UPGRADE, false);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&b&lELEMENT &8» &aTiers &8(&6Essence: " + essence + "&8)"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(11, buildTierItem(element, 1, currentLevel, 0.0, 0));
        inv.setItem(13, buildTierItem(element, 2, currentLevel, plugin.getUpgradeCost(2), 1));
        inv.setItem(15, buildTierItem(element, 3, currentLevel, plugin.getUpgradeCost(3), 1));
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

        inv.setItem(11, makeItem(Material.NETHER_STAR, "&d&lBUY ELEMENTAL SWAPPER", List.of(
                "&7Receive 1 physical Elemental Swapper",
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

        inv.setItem(15, makeItem(Material.TOTEM_OF_UNDYING, "&d&lBUY & SWAP NOW", List.of(
                "&7Pay &a" + plugin.formatMoney(price) + " &7to immediately",
                "&7swap or random-roll your Element.",
                "&7Your Balance &8» &f" + plugin.formatMoney(bal),
                "",
                "&d&lCLICK TO BUY & SWAP"
        ), false));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK", List.of("&7Return to Element Hub"), false));
        player.openInventory(inv);
    }

    public void openRecipesGui(Player player) {
        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.RECIPES, false);
        Inventory inv = Bukkit.createInventory(holder, 45, plugin.color("&b&lELEMENT &8» &eCustom Crafting Recipes"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(10, makeItem(Material.NETHER_STAR, "&d&lELEMENTAL SWAPPER", List.of(
                "&7Swap or Random-Roll your Element!",
                "&b&l3x3 RECIPE:",
                " &f[Diamond ] [ Netherite ] [Diamond ]",
                " &f[Amethyst] [Dragon Brth] [Amethyst]",
                " &f[Diamond ] [ Netherite ] [Diamond ]"
        ), true));

        inv.setItem(12, makeItem(Material.PRISMARINE_CRYSTALS, "&b&lMANA CRYSTAL (x2)", List.of(
                "&7Restores &b+60 Mana &7on right-click.",
                "&b&l3x3 RECIPE:",
                " &f[ Lapis  ] [Glowstone  ] [ Lapis  ]",
                " &f[Glowst. ] [ Amethyst  ] [Glowst. ]",
                " &f[ Lapis  ] [Glowstone  ] [ Lapis  ]"
        ), true));

        inv.setItem(14, makeItem(Material.MAGMA_CREAM, "&6&lELEMENTAL ESSENCE", List.of(
                "&7Right-Click to upgrade Element Tier!",
                "&b&l3x3 RECIPE:",
                " &f[  Gold  ] [Ender Pearl] [  Gold  ]",
                " &f[E.Pearl ] [  Emerald  ] [E.Pearl ]",
                " &f[  Gold  ] [Ender Pearl] [  Gold  ]"
        ), true));

        inv.setItem(16, makeItem(Material.HEART_OF_THE_SEA, "&d&lELEMENTAL TALISMAN", List.of(
                "&7Offhand: &b+25 Max Mana, +15% Regen, -15% CD",
                "&b&l3x3 RECIPE:",
                " &f[Diamond ] [  Quartz   ] [Diamond ]",
                " &f[ Quartz ] [Neth. Scrap] [ Quartz ]",
                " &f[Diamond ] [  Quartz   ] [Diamond ]"
        ), true));

        inv.setItem(28, makeItem(Material.LIGHTNING_ROD, "&e&l★ LIGHTNING CORE ★", List.of(
                "&7Right-click to unlock &e&lLIGHTNING&7!",
                "&b&l3x3 RECIPE:",
                " &f[Gold Blk] [Lightn. Rod] [Gold Blk]",
                " &f[Light.R.] [Heart Sea  ] [Light.R.]",
                " &f[Gold Blk] [Lightn. Rod] [Gold Blk]"
        ), true));

        inv.setItem(30, makeItem(Material.BLUE_ICE, "&3&l★ ICE CORE ★", List.of(
                "&7Right-click to unlock &3&lICE&7!",
                "&b&l3x3 RECIPE:",
                " &f[Blue Ice] [  Diamond  ] [Blue Ice]",
                " &f[Diamond ] [Heart Sea  ] [Diamond ]",
                " &f[Blue Ice] [  Diamond  ] [Blue Ice]"
        ), true));

        inv.setItem(32, makeItem(Material.SUNFLOWER, "&e&l★ LIGHT CORE ★", List.of(
                "&7Right-click to unlock &e&lLIGHT&7!",
                "&b&l3x3 RECIPE:",
                " &f[Gold Blk] [ Glowstone ] [Gold Blk]",
                " &f[Glowst. ] [Nether Star] [Glowst. ]",
                " &f[Gold Blk] [ Glowstone ] [Gold Blk]"
        ), true));

        inv.setItem(34, makeItem(Material.ECHO_SHARD, "&5&l★ SHADOW CORE ★", List.of(
                "&7Secret 1-of-1 Ultimate Element!",
                "&7(Or master Fire, Water, Earth & Air to Tier 3)",
                "&b&l3x3 RECIPE:",
                " &f[Cry.Obs ] [ Netherite ] [Cry.Obs ]",
                " &f[Diamond ] [Dragon Brth] [Diamond ]",
                " &f[Cry.Obs ] [ Netherite ] [Cry.Obs ]"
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

    private int countMasteredBase(PlayerData data) {
        int c = 0;
        for (Element e : List.of(Element.FIRE, Element.WATER, Element.EARTH, Element.AIR)) {
            if (data.getMasteredElements().contains(e)) c++;
        }
        return c;
    }

    private ItemStack buildElementChoice(Element el, boolean unlocked) {
        List<String> lore = new ArrayList<>();
        if (el.isRare()) {
            lore.add(unlocked ? "&a&l★ RARE ELEMENT UNLOCKED ★" : "&c&l★ LOCKED RARE ELEMENT ★");
        } else {
            lore.add("&a&l★ CORE STARTER ELEMENT ★");
        }
        lore.add("&b&lPASSIVE: &f" + el.getPassiveName());
        lore.add(" &8• &7" + el.getPassiveDesc());
        lore.add("");
        lore.add("&d&lTIER SKILLS (1 → 3):");
        for (int s = 1; s <= 3; s++) {
            lore.add(" &e[T" + s + "] &f" + el.getSkillName(s)
                    + " &8(" + (int) plugin.getAbilityService().getSkillManaCost(el, s) + "M, "
                    + String.format("%.0fs", plugin.getAbilityService().getSkillCooldown(el, s)) + ")");
        }
        lore.add("");
        lore.add("&c&lWEAKNESS: &f" + el.getWeaknessName());
        lore.add(" &8• &7" + el.getWeaknessDesc());
        lore.add("");
        if (!unlocked) {
            String unlockHint = switch (el) {
                case SHADOW -> "Craft Shadow Core OR master Fire, Water, Earth & Air to Tier 3!";
                case LIGHTNING -> "Craft Lightning Core OR slay Bosses (Wither/Warden/Dragon)!";
                case ICE -> "Craft Ice Core (see /element recipes)!";
                default -> "Craft Light Core (see /element recipes)!";
            };
            lore.add("&e" + unlockHint);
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
        lore.add(unlocked ? "&a&lUNLOCKED — CLICK TO CAST" : "&c&lLOCKED (Requires Tier " + slot + ")");

        Material mat = unlocked ? (slot == 3 ? Material.NETHER_STAR : (slot == 2 ? Material.BLAZE_POWDER : el.getIcon()))
                : Material.GRAY_DYE;
        return makeItem(mat, el.getColorCode() + "&lTIER " + slot + ": " + el.getSkillName(slot), lore, unlocked);
    }

    private ItemStack buildTierItem(Element element, int tier, int currentLevel, double cost, int essenceCost) {
        List<String> lore = new ArrayList<>();
        lore.add("&7Unlocks &8» &fTier " + tier + ": " + element.getSkillName(tier));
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
            lore.add("&6&lRIGHT-CLICK &8» &6Consume " + essenceCost + "x Elemental Essence ($0!)");
            lore.add("&e&lLEFT-CLICK  &8» &aPay " + plugin.formatMoney(cost));
            lore.add("");
            status = "&e&lCLICK TO UPGRADE";
        } else {
            mat = Material.RED_STAINED_GLASS_PANE;
            lore.add("&7Cost &8» &6" + essenceCost + "x Elemental Essence &7OR &a" + plugin.formatMoney(cost));
            lore.add("");
            status = "&cUnlock Tier " + (tier - 1) + " first";
        }
        lore.add(status);
        return makeItem(mat, element.getColorCode() + "&lTIER " + tier, lore, glow);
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
