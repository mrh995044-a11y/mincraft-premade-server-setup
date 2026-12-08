package gg.cybercraft.elementalsmp.gui;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.manager.ClanManager;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.model.Element;
import gg.cybercraft.elementalsmp.service.AbilityService;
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
import java.util.UUID;

public final class ElementGui {

    private final ElementalSmpPlugin plugin;

    public ElementGui(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
    }

    public void openSelectGui(Player player, boolean rerollMode) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        boolean firstPick = !rerollMode && !data.hasElement();
        String titleRaw = rerollMode
                ? "&b&lCYBER&d&lCRAFT &8» &bReroll Scroll"
                : firstPick
                    ? "&b&lCYBER&d&lCRAFT &8» &6Choose Your Element"
                    : "&b&lCYBER&d&lCRAFT &8» &6Elemental Sanctuary";
        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.SELECT, rerollMode);
        Inventory inv = Bukkit.createInventory(holder, 45, plugin.color(titleRaw));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(4, withCmd(makeItem(Material.PAPER, "&b&l★ ROLL RANDOM ELEMENT ★",
                List.of("&7Randomly roll one of the 6 Base Elements:",
                        " &cFire &8· &bWater &8· &aEarth &8· &fAir &8· &eLightning &8· &3Frost",
                        "&aKeeps your current Core Tier!",
                        "",
                        rerollMode ? "&b&lCLICK TO REROLL NOW!"
                                : (firstPick ? "&a&lCLICK TO ROLL RANDOMLY!"
                                    : "&eUse a Reroll Scroll to change Element!")), true), 2012));

        inv.setItem(10, buildElementPreview(Element.FIRE, firstPick, rerollMode));
        inv.setItem(11, buildElementPreview(Element.WATER, firstPick, rerollMode));
        inv.setItem(12, buildElementPreview(Element.EARTH, firstPick, rerollMode));
        inv.setItem(14, buildElementPreview(Element.AIR, firstPick, rerollMode));
        inv.setItem(15, buildElementPreview(Element.LIGHTNING, firstPick, rerollMode));
        inv.setItem(16, buildElementPreview(Element.ICE, firstPick, rerollMode));

        inv.setItem(29, buildElementPreview(Element.NATURE, false, false));

        UUID shadowHolder = plugin.getDataManager().findShadowHolderExcept(null);
        String holderName = shadowHolder != null ? Bukkit.getOfflinePlayer(shadowHolder).getName() : null;
        inv.setItem(33, makeItem(Material.DRAGON_EGG, "&5&l★ SHADOW / VOID &8(&d1-of-1 MYTHIC&8)", List.of(
                "&7Hidden Unique Mythic Element",
                "&7Status &8» " + (holderName == null ? "&a&lUNCLAIMED!" : "&cHeld by &f" + holderName),
                "&7Craft &8» &dDragon Egg + Nether Star + 4 Elemental Cores",
                "&7Power &8» &5Shadow Step &7+ Steals 1 Tier from defeated players!"
        ), shadowHolder == null));

        inv.setItem(36, makeItem(Material.RED_BED, "&c&l◀ RETURN TO HOME LOBBY",
                List.of("&7Teleport back to Main Cyber-Lobby (/lobby)"), false));
        inv.setItem(40, makeItem(Material.CRAFTING_TABLE, "&e&lVIEW CRAFTING RECIPES",
                List.of("&7Reroll Scroll · Shadow / Void Mythic Relic · Mana Crystal"), false));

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
        long graceMs = data.getRemainingGraceMillis();

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.MAIN, false);
        Inventory inv = Bukkit.createInventory(holder, 45, plugin.color("&b&lCYBER&d&lCRAFT &8» &6Elemental SMP"));
        holder.setInventory(inv);
        fillBorder(inv);

        List<String> infoLore = new ArrayList<>();
        infoLore.add("&7Core Tier &8» &eTier " + level + "&7/&e3 &8(" + level + " Cores)");
        infoLore.add("&7Ascension Power &8» &d⚡ " + data.getAscensionPower() + "&7/5"
                + (data.isPhaseTwoAwakened() ? " &a[AWAKENED]" : " &8(Reach P3 for Fusion)"));
        infoLore.add("&7Mana &8» &b" + (int) maxMana + " &8(&a+" + String.format("%.1f", regen) + "/s&8)");
        infoLore.add("&7K/D &8» &a" + data.getKills() + " &7Kills &8/ &c" + data.getDeaths() + " &7Deaths");
        infoLore.add("&7PvP Grace &8» " + (graceMs > 0L ? "&a" + AbilityService.formatDuration(graceMs) + " left" : "&cInactive"));
        infoLore.add("&7Clan &8» " + (clan == null ? "&7None (/element clan)" : "&b[" + clan.getTag() + "] " + clan.getName()));
        infoLore.add("");
        infoLore.add("&b&lPASSIVE &8» &f" + el.getPassiveName());
        infoLore.add(" &8• &7" + el.getPassiveDesc());
        infoLore.add("&e&lCOMBO &8» &fShift+LMB Relic: &eT1 Surge (6s CD)");
        infoLore.add("&d&lRESONANCE &8» &fSkills arm Overcharge (+3.5 Burst)");
        infoLore.add(data.getAscensionPower() >= 2
                ? "&a&lAEGIS &8» &fLow-HP Absorption Shield ACTIVE!"
                : "&7&lAEGIS &8» &8Unlocks at Ascension P2");
        inv.setItem(4, makeItem(el.getIcon(), el.getColoredName() + " &8(&fTier " + level + "&8)", infoLore, true));

        inv.setItem(19, buildSkillCard(el, 1, level, "Passive / Shift+Left-Click Surge"));
        inv.setItem(20, buildSkillCard(el, 2, level, "Right-Click / /ecast 2"));
        inv.setItem(21, buildSkillCard(el, 3, level, "Sneak+Right-Click / F / /ecast 3"));

        inv.setItem(23, makeItem(Material.MAGMA_CREAM, "&6&lUPGRADE CORES (TIER 1–3)", List.of(
                "&7Kill players to drop &6Elemental Cores&7!",
                "&7Right-click a Core (or click here) to upgrade:",
                " &8• &eTier 1 → Tier 2 &8(1 Core)",
                " &8• &dTier 2 → Tier 3 &8(1 Core)",
                "",
                "&a&lCLICK TO VIEW UPGRADES"
        ), false));

        inv.setItem(24, makeItem(Material.NETHER_STAR, "&d&lSMP SHOP", List.of(
                "&7Purchase Mana Crystals or Reroll Scrolls",
                "&7using Economy Coins (/balance).",
                "",
                "&d&lCLICK TO OPEN SHOP"
        ), false));

        inv.setItem(25, makeItem(Material.ANVIL, "&6&lELEMENTAL FORGE & WEAPONS", List.of(
                "&7Forge Mythic Mod-Style Elemental Weapons,",
                "&2Nature Awakening Core &7& &dElemental Talisman",
                "&7using Elemental Cores + Coins!",
                "",
                "&6&lCLICK TO OPEN FORGE"
        ), true));

        inv.setItem(34, makeItem(Material.CRAFTING_TABLE, "&e&lCRAFTING RECIPES", List.of(
                "&7View recipes for:",
                " &8• &bReroll Scroll &7(4 Diamond Blocks + 4 Blaze Rods + Heart of Sea)",
                " &8• &5Shadow / Void 1-of-1 &7(Dragon Egg + Nether Star + 4 Cores)",
                "",
                "&e&lCLICK TO VIEW RECIPES"
        ), false));

        int scrolls = plugin.getItemManager().countCustomItems(player, ItemManager.ID_REROLL) + data.getRerollTokens();
        inv.setItem(31, makeItem(Material.PAPER, "&b&lUSE REROLL SCROLL", List.of(
                "&7Owned Scrolls &8» &f" + scrolls,
                "&7Randomly rolls a new Starter Element",
                "&awhile preserving your Tier " + level + " Cores!",
                "",
                scrolls > 0 ? "&b&lCLICK TO REROLL" : "&cCraft a Reroll Scroll or /element shop!"
        ), scrolls > 0));

        inv.setItem(36, makeItem(Material.RED_BED, "&c&l◀ RETURN TO HOME LOBBY", List.of(
                "&7Teleport back to Main Cyber-Lobby (/lobby)"
        ), false));

        inv.setItem(39, makeItem(Material.EXPERIENCE_BOTTLE, "&6&lWILDERNESS RTP & QUESTS", List.of(
                "&7Click to check PvE Quests & Grace status",
                "&7Or run &b/element rtp &7to launch into Wilderness!"
        ), false));

        inv.setItem(41, makeItem(Material.BEACON, "&b&lSMP RULES & BORDER", List.of(
                "&7World Border &8» &f10,000 × 10,000",
                "&7Combat Tag &8» &c15s (Logout = Instant Death + Core Drop)",
                "&7PvP Restrictions &8» &eNo Off-Hand Totems · 10s Pearl CD · No Anchor PvP",
                "&7Grace Period &8» &a48h Initial PvP Protection (/element grace off)"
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
        int cores = plugin.getItemManager().countCustomItems(player, ItemManager.ID_CORE_FRAGMENT);

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.UPGRADE, false);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&b&lELEMENT &8» &6Cores: " + cores + " &8(Tier " + currentLevel + "/3)"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(11, buildTierItem(element, 1, currentLevel));
        inv.setItem(13, buildTierItem(element, 2, currentLevel));
        inv.setItem(15, buildTierItem(element, 3, currentLevel));
        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK", List.of("&7Return to Element Hub"), false));

        player.openInventory(inv);
    }

    public void openShopGui(Player player) {
        double price = plugin.getConfig().getDouble("economy.reroll-token-price", 25000.0);
        double manaPrice = plugin.getConfig().getDouble("economy.mana-crystal-price", 2500.0);
        double bal = plugin.getEconomy() != null ? plugin.getEconomy().getBalance(player) : 0.0;

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.SHOP, false);
        Inventory inv = Bukkit.createInventory(holder, 27, plugin.color("&b&lELEMENT &8» &dShop"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(11, withCmd(makeItem(Material.PAPER, "&b&lBUY REROLL SCROLL", List.of(
                "&7Receive 1 physical Reroll Scroll",
                "&7Cost &8» &a" + plugin.formatMoney(price),
                "&7Your Balance &8» &f" + plugin.formatMoney(bal),
                "",
                "&a&lCLICK TO PURCHASE"
        ), true), 2012));

        inv.setItem(13, withCmd(makeItem(Material.PRISMARINE_CRYSTALS, "&b&lBUY MANA CRYSTAL (x2)", List.of(
                "&7Right-click to restore &b+60 Mana &7instantly!",
                "&7Cost &8» &a" + plugin.formatMoney(manaPrice),
                "&7Your Balance &8» &f" + plugin.formatMoney(bal),
                "",
                "&b&lCLICK TO PURCHASE"
        ), true), 2013));

        inv.setItem(15, makeItem(Material.NETHER_STAR, "&d&lBUY & REROLL NOW", List.of(
                "&7Pay &a" + plugin.formatMoney(price) + " &7to immediately",
                "&7roll a random Starter Element (keeps Core Tier).",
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

        inv.setItem(11, makeItem(Material.PAPER, "&b&lREROLL SCROLL", List.of(
                "&7Reassigns random Starter Element (keeps Tier!)",
                "&e&l3x3 CRAFTING RECIPE:",
                " &f[Diamond Blk] [ Blaze Rod  ] [Diamond Blk]",
                " &f[ Blaze Rod ] [Heart of Sea] [ Blaze Rod ]",
                " &f[Diamond Blk] [ Blaze Rod  ] [Diamond Blk]"
        ), true));

        inv.setItem(13, makeItem(Material.MAGMA_CREAM, "&6&lELEMENTAL CORE", List.of(
                "&7Earned by &cdefeating players in PvP&7!",
                "&7Dying to a player drops 1 Core (min Tier 1).",
                "&7Consume 1 Core to upgrade Tier 1 → 2 → 3 (max)!"
        ), true));

        inv.setItem(15, makeItem(Material.DRAGON_EGG, "&5&l★ SHADOW / VOID &8(&d1-of-1 MYTHIC&8)", List.of(
                "&7Craftable ONCE across the entire server!",
                "&e&l3x3 CRAFTING RECIPE:",
                " &f[ Elem. Core] [ Dragon Egg ] [ Elem. Core]",
                " &f[   Empty   ] [ Nether Star] [   Empty   ]",
                " &f[ Elem. Core] [   Empty    ] [ Elem. Core]"
        ), true));

        inv.setItem(31, makeItem(Material.PRISMARINE_CRYSTALS, "&b&lMANA CRYSTAL (x2)", List.of(
                "&7Right-click to restore &b+60 Mana&7.",
                "&e&l3x3 CRAFTING RECIPE:",
                " &f[   Lapis   ] [ Glowstone  ] [   Lapis   ]",
                " &f[ Glowstone ] [  Amethyst  ] [ Glowstone ]",
                " &f[   Lapis   ] [ Glowstone  ] [   Lapis   ]"
        ), true));

        inv.setItem(40, makeItem(Material.ARROW, "&c&lBACK", List.of("&7Return to Element Hub"), false));
        player.openInventory(inv);
    }

    public void openForgeGui(Player player) {
        int cores = plugin.getItemManager().countCustomItems(player, ItemManager.ID_CORE_FRAGMENT);
        double bal = plugin.getEconomy() != null ? plugin.getEconomy().getBalance(player) : 0.0;

        GuiHolder holder = new GuiHolder(GuiHolder.GuiType.FORGE, false);
        Inventory inv = Bukkit.createInventory(holder, 36, plugin.color("&6&l⚒ ELEMENTAL FORGE &8(Cores: " + cores + ")"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(10, forgeCard(Material.NETHERITE_SWORD, 2021, "&c&l🔥 INFERNO EDGE",
                "Sharpness V + Fire Aspect III + Solar Flare Cleave (RMB)", 2, 40000, bal, cores));
        inv.setItem(11, forgeCard(Material.TRIDENT, 2022, "&b&l🌊 TIDAL TRIDENT",
                "Impaling V + Loyalty III + Maelstrom Vortex (Sneak+RMB)", 2, 40000, bal, cores));
        inv.setItem(12, forgeCard(Material.MACE, 2023, "&a&l🪨 TECTONIC HAMMER",
                "Density IV + Wind Burst II + Earthshaker Slam (RMB)", 2, 45000, bal, cores));
        inv.setItem(13, forgeCard(Material.BOW, 2024, "&e&l⚡ STORMCALLER BOW",
                "Power V + Lightning Arrows + Skyfall Fan (Sneak+LMB)", 2, 40000, bal, cores));
        inv.setItem(14, forgeCard(Material.NETHERITE_HOE, 2025, "&5&l🌑 ABYSSAL SCYTHE",
                "Sharpness V + +2 HP Lifesteal + Void Crescent Dash (RMB)", 2, 45000, bal, cores));
        inv.setItem(15, forgeCard(Material.SPORE_BLOSSOM, 2010, "&2&l🌿 NATURE AWAKENING CORE",
                "Unlocks Awakened Nature/Venom Element!", 2, 30000, bal, cores));
        inv.setItem(16, forgeCard(Material.HEART_OF_THE_SEA, 2014, "&d&lELEMENTAL TALISMAN",
                "+25 Max Mana, +15% Regen & -15% Cooldowns", 1, 20000, bal, cores));

        inv.setItem(20, forgeCard(Material.COPPER_INGOT, 2015, "&e&l⚡ STORM AWAKENING CORE",
                "Awakens the ⚡ Lightning Element (Speed II + Thunderbolt)", 2, 25000, bal, cores));
        inv.setItem(21, forgeCard(Material.PACKED_ICE, 2016, "&3&l❄ FROST AWAKENING CORE",
                "Awakens the ❄ Frost Element (Glacial Volley + Blizzard)", 2, 25000, bal, cores));

        var activeBoss = plugin.getBossManager().getActiveBoss();
        List<String> bossLore = activeBoss != null
                ? List.of("&aActive Boss: " + plugin.getBossManager().getActiveBossTitle(),
                        "&7Location: &e" + activeBoss.getLocation().getBlockX() + ", "
                                + activeBoss.getLocation().getBlockY() + ", " + activeBoss.getLocation().getBlockZ(),
                        "&7Drops: &62x Elemental Cores + Awakening Core + Mythic Weapon")
                : List.of("&7No World Boss active right now.",
                        "&7Titan & Abyssal Leviathan spawn automatically!",
                        "&7Admins can trigger with &e/element boss [titan|leviathan]");
        inv.setItem(24, makeItem(Material.WITHER_SKELETON_SKULL, "&6&l★ WORLD BOSS RADAR ★", bossLore, activeBoss != null));

        inv.setItem(31, makeItem(Material.ARROW, "&c&lBACK", List.of("&7Return to Element Hub"), false));
        player.openInventory(inv);
    }

    private ItemStack forgeCard(Material mat, int customModelData, String title, String effectDesc, int reqCores, double price, double bal, int haveCores) {
        ItemStack card = makeItem(mat, title, List.of(
                "&7" + effectDesc,
                "",
                "&6Cost &8» &e" + reqCores + "x Elemental Core &7+ &a" + plugin.formatMoney(price),
                "&7You Have &8» &e" + haveCores + " Cores &8| &a" + plugin.formatMoney(bal),
                "",
                "&a&lCLICK TO FORGE!"
        ), true);
        ItemMeta meta = card.getItemMeta();
        if (meta != null && customModelData > 0) {
            meta.setCustomModelData(customModelData);
            card.setItemMeta(meta);
        }
        return card;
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

    private ItemStack buildElementPreview(Element el, boolean firstPick, boolean rerollMode) {
        List<String> lore = new ArrayList<>(List.of(
                "&bPassive &8» &f" + el.getPassiveName(),
                " &8• &7" + el.getPassiveDesc(),
                "",
                "&eTier 1 &8» &f" + el.getSkillName(1) + " &8- &7" + el.getSkillDesc(1),
                "&aTier 2 &8» &f" + el.getSkillName(2) + " &8- &7" + el.getSkillDesc(2),
                "&dTier 3 &8» &f" + el.getSkillName(3) + " &8- &7" + el.getSkillDesc(3)
        ));
        if (firstPick) {
            lore.add("");
            lore.add("&a&lCLICK TO CHOOSE THIS ELEMENT!");
        } else if (el == Element.NATURE) {
            lore.add("");
            lore.add("&2Unlock via &aNature Awakening Core &7(/element forge)");
        } else if (rerollMode) {
            lore.add("");
            lore.add("&7Click the &bRoll Paper &7above to Reroll!");
        }
        ItemStack preview = makeItem(el.getIcon(), el.getColoredName(), lore, firstPick);
        ItemMeta meta = preview.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(2001 + el.ordinal());
            preview.setItemMeta(meta);
        }
        return preview;
    }

    private ItemStack buildSkillCard(Element el, int slot, int playerTier, String bindHint) {
        boolean unlocked = playerTier >= slot;
        double cd = plugin.getAbilityService().getSkillCooldown(el, slot);
        double dmg = plugin.getAbilityService().getSkillDamage(el, slot);
        List<String> lore = new ArrayList<>();
        lore.add("&7" + el.getSkillDesc(slot));
        lore.add("");
        if (slot > 1 || el == Element.SHADOW || el == Element.AIR || el == Element.WATER) {
            lore.add("&7Cooldown &8» &f" + String.format("%.0fs", cd)
                    + (dmg > 0 ? " &8| &7Damage &8» &c" + String.format("%.1f", dmg) : ""));
        }
        lore.add("&7Trigger &8» &b" + bindHint);
        lore.add(unlocked ? "&a&lUNLOCKED" : "&cRequires Tier " + slot + " (" + slot + " Cores)");
        Material mat = unlocked ? el.getIcon() : Material.GRAY_DYE;
        return makeItem(mat, el.getColorCode() + "&lTier " + slot + ": " + el.getSkillName(slot), lore, unlocked);
    }

    private ItemStack buildTierItem(Element el, int tier, int currentTier) {
        boolean unlocked = currentTier >= tier;
        boolean next = (currentTier + 1 == tier);
        List<String> lore = new ArrayList<>();
        lore.add("&7Unlocks &8» &f" + el.getSkillName(tier));
        lore.add(" &8• &7" + el.getSkillDesc(tier));
        lore.add("");
        if (unlocked) {
            lore.add("&a&lUNLOCKED (" + tier + " Core" + (tier > 1 ? "s" : "") + ")");
        } else if (next) {
            lore.add("&6Cost &8» &e1x Elemental Core &7(or &a" + plugin.formatMoney(plugin.getUpgradeCost(tier)) + "&7)");
            lore.add("&e&lLEFT-CLICK &7to pay with &61x Elemental Core");
            lore.add("&a&lRIGHT-CLICK &7to pay with Coins");
        } else {
            lore.add("&cUnlock Tier " + (tier - 1) + " first!");
        }
        Material mat = unlocked ? Material.EMERALD_BLOCK : (next ? Material.GOLD_BLOCK : Material.REDSTONE_BLOCK);
        return makeItem(mat, (unlocked ? "&a&l" : next ? "&e&l" : "&c&l") + "TIER " + tier + " CORE", lore, next);
    }

    private ItemStack withCmd(ItemStack stack, int cmd) {
        ItemMeta meta = stack.getItemMeta();
        if (meta != null && cmd > 0) {
            meta.setCustomModelData(cmd);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack makeItem(Material mat, String name, List<String> loreLines, boolean glow) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(plugin.color(name));
            List<Component> lore = new ArrayList<>(loreLines.size());
            for (String line : loreLines) {
                lore.add(plugin.color(line));
            }
            meta.lore(lore);
            if (glow) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private void fillBorder(Inventory inv) {
        ItemStack pane = makeItem(Material.BLACK_STAINED_GLASS_PANE, " ", List.of(), false);
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
        }
    }
}
