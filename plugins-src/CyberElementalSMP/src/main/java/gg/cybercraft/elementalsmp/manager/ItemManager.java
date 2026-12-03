package gg.cybercraft.elementalsmp.manager;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class ItemManager {

    public static final String ID_REROLL = "reroll_token";
    public static final String ID_MANA_CRYSTAL = "mana_crystal";
    public static final String ID_CORE_FRAGMENT = "core_fragment";
    public static final String ID_TALISMAN = "elemental_talisman";
    public static final String ID_LIGHT_CORE = "light_core";
    public static final String ID_SHADOW_CORE = "shadow_core";
    public static final String ID_SHARD = "elemental_shard";
    public static final String ID_CODEX = "elemental_codex";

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

    public ItemStack createItem(String id, int amount) {
        return switch (id) {
            case ID_REROLL -> buildItem(Material.NETHER_STAR, ID_REROLL, amount,
                    "&d&lELEMENTAL REROLLER",
                    List.of("&7Right-click inside &bElemental SMP",
                            "&7to swap your active Element!",
                            "",
                            "&8Craftable or purchased via /element shop"), true);

            case ID_MANA_CRYSTAL -> buildItem(Material.PRISMARINE_CRYSTALS, ID_MANA_CRYSTAL, amount,
                    "&b&lMANA CRYSTAL",
                    List.of("&7Right-click to restore &b+60 Mana&7!",
                            "&830s item cooldown inside Elemental SMP",
                            "",
                            "&7Recipe: Lapis + Glowstone + Amethyst"), true);

            case ID_CORE_FRAGMENT -> buildItem(Material.MAGMA_CREAM, ID_CORE_FRAGMENT, amount,
                    "&6&lCORE FRAGMENT",
                    List.of("&7Condensed Elemental Essence.",
                            "&7Used inside &f/element upgrade &7to reach",
                            "&7Level 2 & Level 3, or forge Rare Cores!",
                            "",
                            "&8Drops on PvP kills or crafted from ingots/pearls"), true);

            case ID_TALISMAN -> buildItem(Material.HEART_OF_THE_SEA, ID_TALISMAN, amount,
                    "&d&lELEMENTAL TALISMAN",
                    List.of("&7Hold in your &fOffhand &7inside Elemental SMP:",
                            " &8• &b+25 Max Mana",
                            " &8• &a+15% Mana Regeneration",
                            " &8• &e-15% Skill Cooldowns",
                            "",
                            "&8Crafted with Diamonds, Quartz & Netherite Scrap"), true);

            case ID_LIGHT_CORE -> buildItem(Material.SUNFLOWER, ID_LIGHT_CORE, amount,
                    "&e&l★ LIGHT CORE ★ &8(&7Rare Unlock&8)",
                    List.of("&7Right-click inside &bElemental SMP",
                            "&7to permanently unlock &e&lLIGHT &7element!",
                            "",
                            "&8Crafted with Gold Blocks, Glowstone & Nether Star"), true);

            case ID_SHADOW_CORE -> buildItem(Material.ECHO_SHARD, ID_SHADOW_CORE, amount,
                    "&5&l★ SHADOW CORE ★ &8(&7Rare Unlock&8)",
                    List.of("&7Right-click inside &bElemental SMP",
                            "&7to permanently unlock &5&lSHADOW &7element!",
                            "",
                            "&8Crafted with Crying Obsidian, Phantom Membranes & Nether Star"), true);

            case ID_SHARD -> buildItem(Material.AMETHYST_SHARD, ID_SHARD, amount,
                    "&d&lELEMENTAL SHARD",
                    List.of("&7Mined from rare Elemental SMP ores.",
                            "&7Right-click with &f4 Shards &7to condense",
                            "&7into &61x Core Fragment&7!"), true);

            case ID_CODEX -> buildItem(Material.ENCHANTED_BOOK, ID_CODEX, amount,
                    "&6&lELEMENTAL CODEX",
                    List.of("&7Left-Click &8» &dQuick-Cast Ready Skill!",
                            "&7Right-Click &8» &bOpen /element Hub",
                            "&7Sneak + Right-Click &8» &eView Recipes",
                            "",
                            "&8Tip: Empty-hand RMB / Shift+RMB / F also cast 1/2/3!"), true);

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

    public void registerRecipes() {
        registerShaped("recipe_reroller", createItem(ID_REROLL, 1),
                new String[]{"ABA", "BDB", "ABA"},
                'A', Material.AMETHYST_SHARD, 'B', Material.BLAZE_POWDER, 'D', Material.DIAMOND);

        registerShaped("recipe_mana_crystal", createItem(ID_MANA_CRYSTAL, 2),
                new String[]{"LGL", "GAG", "LGL"},
                'L', Material.LAPIS_LAZULI, 'G', Material.GLOWSTONE_DUST, 'A', Material.AMETHYST_SHARD);

        registerShaped("recipe_core_fragment", createItem(ID_CORE_FRAGMENT, 1),
                new String[]{"GPG", "PEP", "GPG"},
                'G', Material.GOLD_INGOT, 'P', Material.ENDER_PEARL, 'E', Material.EMERALD);

        registerShaped("recipe_talisman", createItem(ID_TALISMAN, 1),
                new String[]{"DQD", "QSQ", "DQD"},
                'D', Material.DIAMOND, 'Q', Material.QUARTZ, 'S', Material.NETHERITE_SCRAP);

        registerShaped("recipe_light_core", createItem(ID_LIGHT_CORE, 1),
                new String[]{"GBG", "BNB", "GBG"},
                'G', Material.GOLD_BLOCK, 'B', Material.GLOWSTONE, 'N', Material.NETHER_STAR);

        registerShaped("recipe_shadow_core", createItem(ID_SHADOW_CORE, 1),
                new String[]{"CPC", "PNP", "CPC"},
                'C', Material.CRYING_OBSIDIAN, 'P', Material.PHANTOM_MEMBRANE, 'N', Material.NETHER_STAR);
    }

    private void registerShaped(String keyName, ItemStack result, String[] shape, Object... bindings) {
        NamespacedKey key = new NamespacedKey(plugin, keyName);
        if (Bukkit.getRecipe(key) != null) {
            return;
        }
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape(shape[0], shape[1], shape[2]);
        for (int i = 0; i + 1 < bindings.length; i += 2) {
            char ch = (char) bindings[i];
            Material mat = (Material) bindings[i + 1];
            recipe.setIngredient(ch, mat);
        }
        Bukkit.addRecipe(recipe);
    }

    private ItemStack buildItem(Material mat, String id, int amount, String name, List<String> loreLines, boolean glow) {
        ItemStack stack = new ItemStack(mat, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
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
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, id);
        if (ID_REROLL.equals(id)) {
            meta.getPersistentDataContainer().set(legacyRerollKey, PersistentDataType.BYTE, (byte) 1);
        }
        stack.setItemMeta(meta);
        return stack;
    }
}
