package gg.cybercraft.horrorsmp.item;

import gg.cybercraft.horrorsmp.HorrorSmpPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class HorrorItemManager {

    public enum RelicType {
        CURSED_LANTERN("cursed_lantern", Material.SOUL_LANTERN, 4001, 20,
                "&3&lCURSED SOUL LANTERN",
                List.of("&7Holding restores &bSanity &7steadily", "&7and exposes hidden &5Shadow Stalkers&7.")),
        BLOODLETTER_BLADE("bloodletter_blade", Material.NETHERITE_SWORD, 4002, 55,
                "&4&lBLOODLETTER GREATSWORD",
                List.of("&7Crimson runeblade forged in dread.", "&7Drains &cHP &7& restores &b+8% Sanity &7on slay.")),
        PHANTOM_TOTEM("phantom_totem", Material.TOTEM_OF_UNDYING, 4003, 45,
                "&5&lPHANTOM DEATH TOTEM",
                List.of("&7Keep in offhand to cheat death", "&7and unleash a &5Spectral Shockwave&7.")),
        NIGHTMARE_CROWN("nightmare_crown", Material.CARVED_PUMPKIN, 4004, 35,
                "&c&lNIGHTMARE WARDEN MASK",
                List.of("&7Wear as helmet for &eNight Vision", "&7& passive protection from Hallucinations.")),
        SANITY_ELIXIR("sanity_elixir", Material.AMETHYST_SHARD, 4005, 12,
                "&b&lCURSED SANITY ELIXIR",
                List.of("&7Right-Click to restore &b+45% Sanity", "&7and cleanse Darkness immediately.")),
        VOID_WHISPERS_TOME("void_whispers_tome", Material.ECHO_SHARD, 4006, 50,
                "&5&lTOME OF WHISPERS",
                List.of("&7Right-Click to unleash a &53D Screaming Vortex", "&7that fears & withers nearby enemies! &8(16s CD)"));

        private final String id;
        private final Material material;
        private final int customModelData;
        private final int cost;
        private final String displayName;
        private final List<String> lore;

        RelicType(String id, Material material, int customModelData, int cost, String displayName, List<String> lore) {
            this.id = id;
            this.material = material;
            this.customModelData = customModelData;
            this.cost = cost;
            this.displayName = displayName;
            this.lore = lore;
        }

        public String getId() { return id; }
        public Material getMaterial() { return material; }
        public int getCustomModelData() { return customModelData; }
        public int getCost() { return cost; }
        public String getDisplayName() { return displayName; }
        public List<String> getLore() { return lore; }

        public static RelicType byId(String id) {
            if (id == null) return null;
            for (RelicType r : values()) {
                if (r.id.equalsIgnoreCase(id)) return r;
            }
            return null;
        }
    }

    private final HorrorSmpPlugin plugin;
    private final NamespacedKey relicKey;

    public HorrorItemManager(HorrorSmpPlugin plugin) {
        this.plugin = plugin;
        this.relicKey = new NamespacedKey(plugin, "horror_relic");
    }

    public ItemStack createRelic(RelicType type) {
        ItemStack stack = new ItemStack(type.getMaterial());
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(plugin.color(type.getDisplayName()));
        List<Component> lines = new ArrayList<>();
        for (String line : type.getLore()) {
            lines.add(plugin.color(line));
        }
        lines.add(plugin.color("&8Horror SMP Relic · CMD " + type.getCustomModelData()));
        meta.lore(lines);
        meta.setCustomModelData(type.getCustomModelData());
        meta.getPersistentDataContainer().set(relicKey, PersistentDataType.STRING, type.getId());
        if (type == RelicType.BLOODLETTER_BLADE) {
            meta.addEnchant(Enchantment.SHARPNESS, 5, true);
            meta.addEnchant(Enchantment.LOOTING, 3, true);
            meta.addEnchant(Enchantment.UNBREAKING, 3, true);
        } else {
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    public RelicType getRelicType(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        String raw = stack.getItemMeta().getPersistentDataContainer().get(relicKey, PersistentDataType.STRING);
        return RelicType.byId(raw);
    }
}
