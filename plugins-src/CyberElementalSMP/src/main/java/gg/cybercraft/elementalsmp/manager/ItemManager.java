package gg.cybercraft.elementalsmp.manager;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.model.Element;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class ItemManager {

    public static final String ID_REROLL = "reroll_scroll";
    public static final String ID_CORE_FRAGMENT = "elemental_core";
    public static final String ID_SHADOW_CORE = "shadow_core";
    public static final String ID_NATURE_CORE = "nature_core";
    public static final String ID_STORM_CORE = "storm_core";
    public static final String ID_FROST_CORE = "frost_core";
    public static final String ID_RELIC = "element_relic";
    public static final String ID_MANA_CRYSTAL = "mana_crystal";
    public static final String ID_TALISMAN = "elemental_talisman";

    // Craftable Elemental Mod Weapons
    public static final String ID_WEAPON_INFERNO = "weapon_inferno_edge";
    public static final String ID_WEAPON_TIDAL = "weapon_tidal_trident";
    public static final String ID_WEAPON_TECTONIC = "weapon_tectonic_hammer";
    public static final String ID_WEAPON_STORM = "weapon_stormcaller_bow";
    public static final String ID_WEAPON_VOID = "weapon_abyssal_scythe";

    private final ElementalSmpPlugin plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey legacyRerollKey;

    public ItemManager(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "custom_item");
        this.legacyRerollKey = new NamespacedKey(plugin, "reroll_token");
    }

    public @Nullable String getCustomId(@Nullable ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) return null;
        var pdc = stack.getItemMeta().getPersistentDataContainer();
        String id = pdc.get(itemKey, PersistentDataType.STRING);
        if ("elemental_codex".equals(id)) return ID_RELIC;
        if ("reroll_token".equals(id)) return ID_REROLL;
        if ("core_fragment".equals(id)) return ID_CORE_FRAGMENT;
        if (id != null) return id;
        if (pdc.has(legacyRerollKey, PersistentDataType.BYTE)) return ID_REROLL;
        return null;
    }

    public boolean isCustomItem(@Nullable ItemStack stack, String expectedId) {
        return expectedId.equals(getCustomId(stack));
    }

    public boolean isBoundRelic(@Nullable ItemStack stack) {
        return ID_RELIC.equals(getCustomId(stack));
    }

    public ItemStack createRelicItem(@Nullable Element element, int tier) {
        Material mat = element != null ? element.getIcon() : Material.NETHER_STAR;
        String name = element != null
                ? element.getColoredName() + " &8[&eTier " + tier + " Core&8]"
                : "&d&lELEMENTAL RELIC";
        List<String> lore = new ArrayList<>();
        if (element != null) {
            lore.add("&7Passive &8» &f" + element.getPassiveName());
            lore.add(" &8• &7" + element.getPassiveDesc());
            lore.add("");
            lore.add("&e&lTier 1 &8» &f" + element.getSkillName(1));
            lore.add((tier >= 2 ? "&a&l" : "&8") + "Tier 2 &8» &f" + element.getSkillName(2) + " &8(Right-Click)");
            lore.add((tier >= 3 ? "&d&l" : "&8") + "Tier 3 &8» &f" + element.getSkillName(3) + " &8(Sneak+Right-Click)");
            lore.add("");
        }
        lore.add("&bLeft-Click &8» &7Tier 1 / Elemental Hub");
        lore.add("&eRight-Click &8» &7Cast Tier 2 Ability");
        lore.add("&dShift+Right-Click &8» &7Cast Tier 3 Ultimate");
        lore.add("&cSoulbound &8• &7Cannot be dropped");
        ItemStack relic = buildItem(mat, ID_RELIC, 1, name, lore, true);
        if (element != null) {
            ItemMeta meta = relic.getItemMeta();
            meta.setCustomModelData(2001 + element.ordinal());
            relic.setItemMeta(meta);
        }
        return relic;
    }

    public ItemStack createItem(String id, int amount) {
        return switch (id) {
            case ID_RELIC -> createRelicItem(null, 1);
            case ID_REROLL -> buildItem(Material.PAPER, ID_REROLL, amount,
                    "&b&lELEMENTAL REROLL SCROLL",
                    List.of("&7Right-click inside &6Elemental SMP",
                            "&7to roll a new Base Element (Fire/Water/Earth/Air/Lightning/Frost)",
                            "&awhile keeping your current Core Tier!",
                            "",
                            "&8Craft: 4 Diamond Blocks + 4 Blaze Rods + Heart of the Sea"), true);
            case ID_CORE_FRAGMENT -> buildItem(Material.MAGMA_CREAM, ID_CORE_FRAGMENT, amount,
                    "&6&lELEMENTAL CORE",
                    List.of("&7Dropped by players & Elemental Titans!",
                            "&a&lRIGHT-CLICK &7to upgrade your Element:",
                            " &8• &eTier 1 → Tier 2 &7(1 Core)",
                            " &8• &dTier 2 → Tier 3 Max &7(1 Core)",
                            "",
                            "&7Also used in &e/element forge &7for Mythic Relics & Weapons!"), true);
            case ID_NATURE_CORE -> buildItem(Material.SPORE_BLOSSOM, ID_NATURE_CORE, amount,
                    "&2&l🌿 NATURE AWAKENING CORE",
                    List.of("&7Right-click inside &6Elemental SMP",
                            "&7to awaken &2&lNATURE / VENOM &7(Regen + Briar Snare)!"), true);
            case ID_STORM_CORE -> buildItem(Material.COPPER_INGOT, ID_STORM_CORE, amount,
                    "&e&l⚡ STORM AWAKENING CORE",
                    List.of("&7Right-click inside &6Elemental SMP",
                            "&7to awaken &e&l⚡ LIGHTNING &7(Speed II + Thunderbolt)!"), true);
            case ID_FROST_CORE -> buildItem(Material.PACKED_ICE, ID_FROST_CORE, amount,
                    "&3&l❄ FROST AWAKENING CORE",
                    List.of("&7Right-click inside &6Elemental SMP",
                            "&7to awaken &3&l❄ FROST &7(Glacial Volley + Blizzard Domain)!"), true);
            case ID_SHADOW_CORE -> buildItem(Material.ECHO_SHARD, ID_SHADOW_CORE, amount,
                    "&5&l★ SHADOW / VOID RELIC ★ &8(&d1-of-1 Mythic&8)",
                    List.of("&7Right-click inside &6Elemental SMP",
                            "&7to claim the unique &5&lSHADOW / VOID &7element!",
                            " &8• &7Only 1 player on the server can hold it",
                            " &8• &7Shadow Step teleport + brief Invisibility",
                            " &8• &7Steals 1 Upgrade Tier from defeated foes!",
                            "",
                            "&8Craft: Dragon Egg + Nether Star + 4 Elemental Cores"), true);
            case ID_MANA_CRYSTAL -> buildItem(Material.PRISMARINE_CRYSTALS, ID_MANA_CRYSTAL, amount,
                    "&b&lMANA CRYSTAL",
                    List.of("&7Right-click to restore &b+60 Mana&7!",
                            "&830s cooldown inside Elemental SMP"), true);
            case ID_TALISMAN -> buildItem(Material.HEART_OF_THE_SEA, ID_TALISMAN, amount,
                    "&d&lELEMENTAL TALISMAN",
                    List.of("&7Keep in inventory to boost &b+25 Max Mana",
                            "&a+15% Mana Regen &7& &e-15% Cooldowns&7!"), true);
            case ID_WEAPON_INFERNO -> {
                ItemStack s = buildItem(Material.NETHERITE_SWORD, id, 1, "&c&l🔥 INFERNO EDGE",
                        List.of("&7Mythic Elemental Weapon",
                                "&cPassive: &7Ignites targets & triggers Fire Cleave!",
                                "&eRight-Click: &6Solar Flare Slash &8(12s CD)"), false);
                s.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
                s.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 3);
                s.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
                yield s;
            }
            case ID_WEAPON_TIDAL -> {
                ItemStack s = buildItem(Material.TRIDENT, id, 1, "&b&l🌊 TIDAL TRIDENT",
                        List.of("&7Mythic Elemental Weapon",
                                "&bPassive: &7Channeling storm bolts + Impaling V",
                                "&eSneak+RMB / LMB: &bMaelstrom Vortex &8(12s CD)"), false);
                s.addUnsafeEnchantment(Enchantment.IMPALING, 5);
                s.addUnsafeEnchantment(Enchantment.LOYALTY, 3);
                s.addUnsafeEnchantment(Enchantment.CHANNELING, 1);
                s.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
                yield s;
            }
            case ID_WEAPON_TECTONIC -> {
                ItemStack s = buildItem(Material.MACE, id, 1, "&a&l🪨 TECTONIC HAMMER",
                        List.of("&7Mythic Elemental Weapon",
                                "&aPassive: &7Crushing kinetic shockwave on heavy hits!",
                                "&eRight-Click: &aEarthshaker Slam &8(12s CD)"), false);
                s.addUnsafeEnchantment(Enchantment.DENSITY, 4);
                s.addUnsafeEnchantment(Enchantment.WIND_BURST, 2);
                s.addUnsafeEnchantment(Enchantment.UNBREAKING, 4);
                yield s;
            }
            case ID_WEAPON_STORM -> {
                ItemStack s = buildItem(Material.BOW, id, 1, "&e&l⚡ STORMCALLER BOW",
                        List.of("&7Mythic Elemental Weapon",
                                "&ePassive: &7Arrows summon a Lightning Bolt on impact!",
                                "&eSneak+Left-Click: &eSkyfall Arrow Fan &8(12s CD)"), false);
                s.addUnsafeEnchantment(Enchantment.POWER, 5);
                s.addUnsafeEnchantment(Enchantment.PUNCH, 2);
                s.addUnsafeEnchantment(Enchantment.FLAME, 1);
                s.addUnsafeEnchantment(Enchantment.INFINITY, 1);
                yield s;
            }
            case ID_WEAPON_VOID -> {
                ItemStack s = buildItem(Material.NETHERITE_HOE, id, 1, "&5&l🌑 ABYSSAL SCYTHE",
                        List.of("&7Mythic Elemental Weapon",
                                "&5Passive: &7Lifesteal +2 HP & inflicts Wither II on hits!",
                                "&eRight-Click: &5Void Crescent Dash &8(12s CD)"), false);
                s.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
                s.addUnsafeEnchantment(Enchantment.UNBREAKING, 4);
                yield s;
            }
            default -> new ItemStack(Material.AIR);
        };
    }

    public int countCustomItems(Player player, String id) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (isCustomItem(item, id)) total += item.getAmount();
        }
        return total;
    }

    public boolean consumeCustomItems(Player player, String id, int needed) {
        if (countCustomItems(player, id) < needed) return false;
        int remaining = needed;
        for (int i = 0; i < player.getInventory().getSize() && remaining > 0; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (!isCustomItem(item, id)) continue;
            int take = Math.min(remaining, item.getAmount());
            if (item.getAmount() > take) item.setAmount(item.getAmount() - take);
            else player.getInventory().setItem(i, null);
            remaining -= take;
        }
        return true;
    }

    public void syncRelicInInventory(Player player, @Nullable Element element, int tier) {
        ItemStack relic = createRelicItem(element, tier);
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isBoundRelic(inv.getItem(i))) {
                inv.setItem(i, relic);
                return;
            }
        }
        if (inv.getItem(8) == null || inv.getItem(8).getType().isAir()) {
            inv.setItem(8, relic);
        } else {
            var leftover = inv.addItem(relic);
            if (!leftover.isEmpty()) {
                ItemStack prev = inv.getItem(8);
                inv.setItem(8, relic);
                if (prev != null && !prev.getType().isAir()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), prev);
                }
            }
        }
    }

    public void stripRelics(Player player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isBoundRelic(inv.getItem(i))) inv.setItem(i, null);
        }
    }

    public void registerRecipes() {
        registerRerollRecipe();
        registerShadowRecipe();
        registerManaCrystalRecipe();
    }

    private void registerRerollRecipe() {
        NamespacedKey key = new NamespacedKey(plugin, "recipe_reroll_scroll");
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, createItem(ID_REROLL, 1));
        recipe.shape("CBC", "BHB", "CBC");
        recipe.setIngredient('C', mat("recipes.reroll-scroll.corner", Material.DIAMOND_BLOCK));
        recipe.setIngredient('B', mat("recipes.reroll-scroll.edge", Material.BLAZE_ROD));
        recipe.setIngredient('H', mat("recipes.reroll-scroll.center", Material.HEART_OF_THE_SEA));
        Bukkit.addRecipe(recipe);
    }

    private void registerShadowRecipe() {
        NamespacedKey key = new NamespacedKey(plugin, "recipe_shadow_void");
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, createItem(ID_SHADOW_CORE, 1));
        recipe.shape("CDC", "CNC", " E ");
        recipe.setIngredient('D', mat("recipes.shadow-void.top-center", Material.DRAGON_EGG));
        recipe.setIngredient('N', mat("recipes.shadow-void.center", Material.NETHER_STAR));
        recipe.setIngredient('E', Material.ECHO_SHARD);
        recipe.setIngredient('C', new RecipeChoice.ExactChoice(createItem(ID_CORE_FRAGMENT, 1)));
        Bukkit.addRecipe(recipe);
    }

    private void registerManaCrystalRecipe() {
        NamespacedKey key = new NamespacedKey(plugin, "recipe_mana_crystal");
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, createItem(ID_MANA_CRYSTAL, 2));
        recipe.shape(" A ", "ALA", " A ");
        recipe.setIngredient('A', Material.AMETHYST_SHARD);
        recipe.setIngredient('L', Material.LAPIS_BLOCK);
        Bukkit.addRecipe(recipe);
    }

    private Material mat(String path, Material fallback) {
        String raw = plugin.getConfig().getString(path, fallback.name());
        try {
            return Material.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private ItemStack buildItem(Material mat, String id, int amount, String displayName,
                                List<String> loreRaw, boolean glow) {
        ItemStack stack = new ItemStack(mat, amount);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(plugin.color(displayName));
        List<Component> lore = new ArrayList<>();
        for (String line : loreRaw) lore.add(plugin.color(line));
        meta.lore(lore);
        if (glow) {
            meta.setEnchantmentGlintOverride(true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        Integer cmd = customModelDataFor(id);
        if (cmd != null) {
            meta.setCustomModelData(cmd);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, id);
        stack.setItemMeta(meta);
        return stack;
    }

    public static @Nullable Integer customModelDataFor(String id) {
        return switch (id) {
            case ID_CORE_FRAGMENT -> 2009;
            case ID_NATURE_CORE -> 2010;
            case ID_SHADOW_CORE -> 2011;
            case ID_REROLL -> 2012;
            case ID_MANA_CRYSTAL -> 2013;
            case ID_TALISMAN -> 2014;
            case ID_STORM_CORE -> 2015;
            case ID_FROST_CORE -> 2016;
            case ID_WEAPON_INFERNO -> 2021;
            case ID_WEAPON_TIDAL -> 2022;
            case ID_WEAPON_TECTONIC -> 2023;
            case ID_WEAPON_STORM -> 2024;
            case ID_WEAPON_VOID -> 2025;
            default -> null;
        };
    }
}
