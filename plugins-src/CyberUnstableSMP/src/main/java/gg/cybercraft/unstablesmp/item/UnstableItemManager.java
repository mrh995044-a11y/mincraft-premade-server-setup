package gg.cybercraft.unstablesmp.item;

import gg.cybercraft.unstablesmp.UnstableSmpPlugin;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class UnstableItemManager {

    public static final String ROD_NUKE = "nuke_rod";
    public static final String ROD_STAB = "stab_rod";
    public static final String ROD_DOGS = "dogs_rod";
    public static final String ROD_CHUNK = "chunk_rod";
    public static final String ROD_STASIS = "stasis_rod";
    public static final String TOKEN_PROTAGONIST = "protagonist_token";
    public static final String ORBITAL_CANNON = "orbital_stick_cannon";

    private final UnstableSmpPlugin plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey stasisKey;

    public UnstableItemManager(UnstableSmpPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "unstable_item_id");
        this.stasisKey = new NamespacedKey(plugin, "stasis_coords");
    }

    public @Nullable String getId(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        return stack.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
    }

    public @Nullable String getStasisCoords(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        return stack.getItemMeta().getPersistentDataContainer().get(stasisKey, PersistentDataType.STRING);
    }

    public void setStasisCoords(ItemStack stack, String encoded) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return;
        meta.getPersistentDataContainer().set(stasisKey, PersistentDataType.STRING, encoded);
        meta.lore(List.of(
                plugin.color("&7Bound Coordinates: &b" + encoded),
                plugin.color("&eCast Fishing Rod &7to warp back to your Stasis point!"),
                plugin.color("&dShift+Cast &7to re-bind current coordinates")
        ));
        stack.setItemMeta(meta);
    }

    public ItemStack createItem(String id) {
        return switch (id) {
            case ROD_NUKE -> build(Material.FISHING_ROD, id, "&c&l☢ NUKE STRIKE ROD", List.of(
                    "&7Orbital Strike Weapon (Unstable SMP)",
                    "&eAim up to 90 blocks away & cast to drop",
                    "&c5 waves of falling Orbital TNT!",
                    "&8One-time use (Protected spawns are safe)"
            ));
            case ROD_STAB -> build(Material.FISHING_ROD, id, "&6&l⚡ STAB SHOT ROD", List.of(
                    "&7Orbital Strike Weapon (Unstable SMP)",
                    "&eCast at target ground to drill a vertical",
                    "&6column blast down toward Bedrock!",
                    "&8One-time use"
            ));
            case ROD_DOGS -> build(Material.FISHING_ROD, id, "&b&l🐺 WOLF SWARM ROD", List.of(
                    "&7Orbital Summon Rod (Unstable SMP)",
                    "&eCast to unleash &b18 Speed II / Strength II",
                    "&7tamed attack wolves on nearby rivals!",
                    "&8One-time use"
            ));
            case ROD_CHUNK -> build(Material.ARMOR_STAND, id, "&4&l💥 CHUNK EATER BEACON", List.of(
                    "&7Heavy Orbital Weapon (Unstable SMP)",
                    "&ePlace in the wilderness to trigger a massive",
                    "&416×16 Orbital TNT Bombardment!",
                    "&8One-time use (Spawn regions protected)"
            ));
            case ROD_STASIS -> build(Material.FISHING_ROD, id, "&d&l🌀 ENDER STASIS ROD", List.of(
                    "&7Unstable Utility Rod",
                    "&dShift+Cast &7to bind current coordinates",
                    "&eNormal Cast &7to snap back instantaneously!"
            ));
            case TOKEN_PROTAGONIST -> build(Material.TOTEM_OF_UNDYING, id, "&e&l★ PROTAGONIST OVERDRIVE", List.of(
                    "&7Right-Click to activate &eProtagonist Passive",
                    "&7Saves you ONCE from lethal death (0.5❤)",
                    "&7with Strength II + Speed II + Resistance III!"
            ));
            case ORBITAL_CANNON -> build(Material.STICK, id, "&c&l⚡ ORBITAL STICK CANNON", List.of(
                    "&7Reusable Unstable Plasma Rail-Staff",
                    "&eRight-Click: &cOrbital Plasma Lance &7(55m beam + 12 DMG, 5s CD)",
                    "&dShift+Right-Click: &4Orbital TNT Barrage &7(3 sky drops, 12s CD)",
                    "&8Respects Safezones • Built for Unstable SMP PvP"
            ));
            default -> new ItemStack(Material.STICK);
        };
    }

    private ItemStack build(Material mat, String id, String name, List<String> loreRaw) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(plugin.color(name));
        meta.lore(loreRaw.stream().map(plugin::color).toList());
        meta.setEnchantmentGlintOverride(true);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        Integer cmd = switch (id) {
            case ROD_NUKE -> 3001;
            case ROD_STAB -> 3002;
            case ROD_DOGS -> 3003;
            case ROD_CHUNK -> 3004;
            case ROD_STASIS -> 3005;
            case TOKEN_PROTAGONIST -> 3006;
            case ORBITAL_CANNON -> 3007;
            default -> null;
        };
        if (cmd != null) {
            meta.setCustomModelData(cmd);
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(itemKey, PersistentDataType.STRING, id);
        stack.setItemMeta(meta);
        return stack;
    }
}
