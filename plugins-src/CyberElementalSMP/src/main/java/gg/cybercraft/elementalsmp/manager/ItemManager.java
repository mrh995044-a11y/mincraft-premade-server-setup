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
    public static final String ID_RELIC = "element_relic";
    public static final String ID_MANA_CRYSTAL = "mana_crystal";
    public static final String ID_TALISMAN = "elemental_talisman";

    private final ElementalSmpPlugin plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey legacyRerollKey;

    public ItemManager(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "custom_item");
        this.legacyRerollKey = new NamespacedKey(plugin, "reroll_token");
    }

    public @Nullable String getCustomId(@Nullable ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return null;
        }
        var pdc = stack.getItemMeta().getPersistentDataContainer();
        String id = pdc.get(itemKey, PersistentDataType.STRING);
        if ("elemental_codex".equals(id)) {
            return ID_RELIC;
        }
        if ("reroll_token".equals(id)) {
            return ID_REROLL;
        }
        if ("core_fragment".equals(id)) {
            return ID_CORE_FRAGMENT;
        }
        if (id != null) {
            return id;
        }
        if (pdc.has(legacyRerollKey, PersistentDataType.BYTE)) {
            return ID_REROLL;
        }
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
        lore.add("&bLeft-Click &8» &7Tier 1 / Info Hub");
        lore.add("&eRight-Click &8» &7Cast Tier 2 Ability");
        lore.add("&dShift+Right-Click &8» &7Cast Tier 3 Ultimate");
        lore.add("&cSoulbound &8• &7Cannot be dropped");
        return buildItem(mat, ID_RELIC, 1, name, lore, true);
    }

    public ItemStack createItem(String id, int amount) {
        return switch (id) {
            case ID_RELIC -> createRelicItem(null, 1);

            case ID_REROLL -> buildItem(Material.PAPER, ID_REROLL, amount,
                    "&b&lELEMENTAL REROLL SCROLL",
                    List.of("&7Right-click inside &6Elemental SMP",
                            "&7to randomly roll a new Base Element",
                            "&awhile keeping your current Core Tier!",
                            "",
                            "&8Recipe: 4 Diamond Blocks + 4 Blaze Rods + Heart of the Sea"), true);

            case ID_CORE_FRAGMENT -> buildItem(Material.MAGMA_CREAM, ID_CORE_FRAGMENT, amount,
                    "&6&lELEMENTAL CORE",
                    List.of("&7Dropped by defeated players in PvP!",
                            "&a&lRIGHT-CLICK &7to upgrade your Element:",
                            " &8• &eTier 1 → Tier 2 &7(1 Core)",
                            " &8• &dTier 2 → Tier 3 Max &7(1 Core)",
                            "",
                            "&7Also used (4 Cores + Dragon Egg + Nether Star)",
                            "&7to craft the &51-of-1 Shadow / Void Relic&7!"), true);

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

            default -> new ItemStack(Material.AIR);
        };
    }

    public int countCustomItems(Player player, String id) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (isCustomItem(item, id)) {
                total += item.getAmount();
            }
        }
        return total;
    }

    public boolean consumeCustomItems(Player player, String id, int needed) {
        if (countCustomItems(player, id) < needed) {
            return false;
        }
        int remaining = needed;
        for (int i = 0; i < player.getInventory().getSize() && remaining > 0; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (!isCustomItem(item, id)) {
                continue;
            }
            int take = Math.min(remaining, item.getAmount());
            if (item.getAmount() > take) {
                item.setAmount(item.getAmount() - take);
            } else {
                player.getInventory().setItem(i, null);
            }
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
            if (isBoundRelic(inv.getItem(i))) {
                inv.setItem(i, null);
            }
        }
    }

    public void registerRecipes() {
        // Reroll Scroll: 4 Diamond Blocks + 4 Blaze Rods + 1 Heart of the Sea
        Material corner = parseMat(plugin.getConfig().getString("recipes.reroll-scroll.corner", "DIAMOND_BLOCK"), Material.DIAMOND_BLOCK);
        Material edge = parseMat(plugin.getConfig().getString("recipes.reroll-scroll.edge", "BLAZE_ROD"), Material.BLAZE_ROD);
        Material center = parseMat(plugin.getConfig().getString("recipes.reroll-scroll.center", "HEART_OF_THE_SEA"), Material.HEART_OF_THE_SEA);
        registerShaped("recipe_reroll_scroll", createItem(ID_REROLL, 1),
                new String[]{"CBC", "BHB", "CBC"},
                'C', new RecipeChoice.MaterialChoice(corner),
                'B', new RecipeChoice.MaterialChoice(edge),
                'H', new RecipeChoice.MaterialChoice(center));

        // Shadow / Void Mythic Relic (1-of-1): Dragon Egg + Nether Star + 4 Elemental Cores
        Material eggMat = parseMat(plugin.getConfig().getString("recipes.shadow-void.top-center", "DRAGON_EGG"), Material.DRAGON_EGG);
        Material starMat = parseMat(plugin.getConfig().getString("recipes.shadow-void.center", "NETHER_STAR"), Material.NETHER_STAR);
        registerShaped("recipe_shadow_void", createItem(ID_SHADOW_CORE, 1),
                new String[]{"XEX", " N ", "X X"},
                'X', new RecipeChoice.ExactChoice(createItem(ID_CORE_FRAGMENT, 1)),
                'E', new RecipeChoice.MaterialChoice(eggMat),
                'N', new RecipeChoice.MaterialChoice(starMat));

        // Mana Crystal x2
        registerShaped("recipe_mana_crystal", createItem(ID_MANA_CRYSTAL, 2),
                new String[]{"LGL", "GAG", "LGL"},
                'L', new RecipeChoice.MaterialChoice(Material.LAPIS_LAZULI),
                'G', new RecipeChoice.MaterialChoice(Material.GLOWSTONE_DUST),
                'A', new RecipeChoice.MaterialChoice(Material.AMETHYST_SHARD));
    }

    private Material parseMat(String raw, Material fallback) {
        if (raw == null) return fallback;
        Material m = Material.matchMaterial(raw.trim());
        return m != null ? m : fallback;
    }

    private void registerShaped(String keyName, ItemStack result, String[] shape, Object... ingredients) {
        NamespacedKey key = new NamespacedKey(plugin, keyName);
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape(shape);
        for (int i = 0; i + 1 < ingredients.length; i += 2) {
            recipe.setIngredient((Character) ingredients[i], (RecipeChoice) ingredients[i + 1]);
        }
        Bukkit.addRecipe(recipe);
    }

    private ItemStack buildItem(Material material, String customId, int amount, String displayName,
                                List<String> loreLines, boolean glow) {
        ItemStack stack = new ItemStack(material, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(plugin.color(displayName));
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
            meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, customId);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
