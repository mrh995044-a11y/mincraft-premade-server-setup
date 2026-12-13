package gg.cybercraft.bootstrap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DuelsSeeder {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private final CyberBootstrapPlugin plugin;

    public DuelsSeeder(CyberBootstrapPlugin plugin) {
        this.plugin = plugin;
    }

    public void seedAndReload() {
        File duelsDir = new File(plugin.getDataFolder().getParentFile(), "Duels");
        if (!duelsDir.exists() && !duelsDir.mkdirs()) {
            plugin.getLogger().warning("Could not create plugins/Duels directory.");
            return;
        }

        boolean changed = false;

        File lobbyFile = new File(duelsDir, "lobby.json");
        if (!lobbyFile.exists() || lobbyFile.length() == 0) {
            writeJson(lobbyFile, loc("world", 0.5, 65.0, 2.5, 0.0f, 180.0f));
            changed = true;
        }

        File kitsFile = new File(duelsDir, "kits.json");
        if (isJsonEmpty(kitsFile)) {
            writeJson(kitsFile, buildStarterKits());
            changed = true;
        }

        File arenasFile = new File(duelsDir, "arenas.json");
        if (isJsonEmpty(arenasFile)) {
            writeJson(arenasFile, buildStarterArenas());
            changed = true;
        }

        File queuesFile = new File(duelsDir, "queues.json");
        if (ensureStarterQueues(queuesFile)) {
            changed = true;
        }

        patchDuelsConfig(new File(duelsDir, "config.yml"));

        if (changed && Bukkit.getPluginManager().isPluginEnabled("Duels")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "duels reload");
            plugin.getLogger().info("Pre-seeded Duels kits (7), arenas (4), queues (7) and reloaded Duels.");
        }
    }

    @SuppressWarnings("unchecked")
    private boolean ensureStarterQueues(File queuesFile) {
        if (isJsonEmpty(queuesFile)) {
            writeJson(queuesFile, buildStarterQueues());
            return true;
        }
        try {
            String raw = Files.readString(queuesFile.toPath(), StandardCharsets.UTF_8);
            List<Map<String, Object>> existing = GSON.fromJson(raw, List.class);
            if (existing == null) {
                writeJson(queuesFile, buildStarterQueues());
                return true;
            }
            java.util.Set<String> names = new java.util.HashSet<>();
            for (Map<String, Object> q : existing) {
                Object n = q.get("name");
                if (n != null) {
                    names.add(String.valueOf(n).toLowerCase(java.util.Locale.ROOT));
                }
            }
            boolean modified = false;
            for (Map<String, Object> starter : buildStarterQueues()) {
                String n = String.valueOf(starter.get("name")).toLowerCase(java.util.Locale.ROOT);
                if (!names.contains(n)) {
                    existing.add(starter);
                    modified = true;
                }
            }
            if (modified) {
                writeJson(queuesFile, existing);
            }
            return modified;
        } catch (Exception ex) {
            return false;
        }
    }

    private Map<String, Object> buildStarterKits() {
        Map<String, Object> kits = new LinkedHashMap<>();

        // 1. Nodebuff (1.8 Classic)
        Map<Integer, ItemStack> nodebuffInv = new LinkedHashMap<>();
        nodebuffInv.put(0, enchanted(Material.DIAMOND_SWORD, "&b&lNodebuff Sword", Map.of(Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 3, Enchantment.FIRE_ASPECT, 2)));
        nodebuffInv.put(1, new ItemStack(Material.ENDER_PEARL, 16));
        nodebuffInv.put(2, potion(Material.SPLASH_POTION, PotionType.LONG_SWIFTNESS));
        nodebuffInv.put(3, potion(Material.SPLASH_POTION, PotionType.LONG_FIRE_RESISTANCE));
        nodebuffInv.put(8, new ItemStack(Material.COOKED_BEEF, 64));
        for (int slot = 4; slot <= 35; slot++) {
            if (slot == 8) continue;
            nodebuffInv.put(slot, potion(Material.SPLASH_POTION, PotionType.STRONG_HEALING));
        }
        kits.put("Nodebuff", kit("Nodebuff",
                new ItemStack(Material.SPLASH_POTION),
                false,
                List.of(),
                armorSet(Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS,
                        Map.of(Enchantment.PROTECTION, 2, Enchantment.UNBREAKING, 3)),
                nodebuffInv,
                null));

        // 2. Sumo (1.8 Classic)
        kits.put("Sumo", kit("Sumo",
                new ItemStack(Material.SLIME_BALL),
                false,
                List.of("SUMO"),
                Map.of(),
                Map.of(0, new ItemStack(Material.STICK, 1)),
                null));

        // 3. Boxing (1.8 Classic)
        kits.put("Boxing", kit("Boxing",
                new ItemStack(Material.IRON_SWORD),
                false,
                List.of("BOXING"),
                Map.of(),
                Map.of(0, enchanted(Material.DIAMOND_SWORD, "&b&lBoxing Blade", Map.of(Enchantment.UNBREAKING, 3))),
                null));

        // 4. BuildUHC (1.8 Classic)
        Map<Integer, ItemStack> uhcInv = new LinkedHashMap<>();
        uhcInv.put(0, enchanted(Material.DIAMOND_SWORD, "&6&lBuildUHC Sword", Map.of(Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 3)));
        uhcInv.put(1, new ItemStack(Material.FISHING_ROD, 1));
        uhcInv.put(2, enchanted(Material.BOW, "&6&lBuildUHC Bow", Map.of(Enchantment.POWER, 3, Enchantment.INFINITY, 1)));
        uhcInv.put(3, new ItemStack(Material.GOLDEN_APPLE, 6));
        uhcInv.put(4, named(Material.GOLDEN_APPLE, "&6&lGolden Head", 3));
        uhcInv.put(5, new ItemStack(Material.LAVA_BUCKET, 1));
        uhcInv.put(6, new ItemStack(Material.WATER_BUCKET, 1));
        uhcInv.put(7, new ItemStack(Material.COBBLESTONE, 64));
        uhcInv.put(8, new ItemStack(Material.OAK_PLANKS, 64));
        uhcInv.put(9, new ItemStack(Material.ARROW, 1));
        kits.put("BuildUHC", kit("BuildUHC",
                new ItemStack(Material.GOLDEN_APPLE),
                false,
                List.of("UHC"),
                armorSet(Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS,
                        Map.of(Enchantment.PROTECTION, 2, Enchantment.UNBREAKING, 3)),
                uhcInv,
                null));

        // 5. Mace (1.21 arena-specific)
        Map<Integer, ItemStack> maceInv = new LinkedHashMap<>();
        maceInv.put(0, enchanted(Material.MACE, "&d&lWIND BREAKER MACE", Map.of(Enchantment.DENSITY, 5, Enchantment.WIND_BURST, 2, Enchantment.UNBREAKING, 3)));
        maceInv.put(1, enchanted(Material.MACE, "&b&lARMOR CRUSHER MACE", Map.of(Enchantment.BREACH, 4, Enchantment.WIND_BURST, 1, Enchantment.UNBREAKING, 3)));
        maceInv.put(2, enchanted(Material.NETHERITE_SWORD, "&b&lCYBER Blade", Map.of(Enchantment.SHARPNESS, 5, Enchantment.UNBREAKING, 3)));
        maceInv.put(3, new ItemStack(Material.WIND_CHARGE, 64));
        maceInv.put(4, new ItemStack(Material.GOLDEN_APPLE, 16));
        maceInv.put(5, enchanted(Material.SHIELD, "&7Shield", Map.of(Enchantment.UNBREAKING, 3)));
        maceInv.put(6, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 2));
        maceInv.put(7, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
        maceInv.put(8, new ItemStack(Material.COOKED_BEEF, 16));
        kits.put("Mace", kit("Mace",
                enchanted(Material.MACE, "&d&lMace 1v1", Map.of(Enchantment.WIND_BURST, 2)),
                true,
                List.of(),
                armorSet(Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS,
                        Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)),
                maceInv,
                new ItemStack(Material.TOTEM_OF_UNDYING, 1)));

        // 6. Spear (1.21.11 native Spears + Tridents)
        Map<Integer, ItemStack> spearInv = new LinkedHashMap<>();
        spearInv.put(0, enchanted(Material.NETHERITE_SPEAR, "&b&lCYBER LUNGE SPEAR", Map.of(Enchantment.SHARPNESS, 5, Enchantment.LUNGE, 3, Enchantment.FIRE_ASPECT, 2, Enchantment.UNBREAKING, 3)));
        spearInv.put(1, enchanted(Material.DIAMOND_SPEAR, "&d&lTEMPEST SPEAR", Map.of(Enchantment.SHARPNESS, 4, Enchantment.LUNGE, 2, Enchantment.KNOCKBACK, 1, Enchantment.UNBREAKING, 3)));
        spearInv.put(2, enchanted(Material.TRIDENT, "&3&lABYSSAL TRIDENT", Map.of(Enchantment.IMPALING, 5, Enchantment.LOYALTY, 3, Enchantment.UNBREAKING, 3)));
        spearInv.put(3, enchanted(Material.TRIDENT, "&b&lRIPTIDE LANCE", Map.of(Enchantment.RIPTIDE, 3, Enchantment.IMPALING, 5, Enchantment.UNBREAKING, 3)));
        spearInv.put(4, new ItemStack(Material.WIND_CHARGE, 64));
        spearInv.put(5, new ItemStack(Material.GOLDEN_APPLE, 16));
        spearInv.put(6, enchanted(Material.SHIELD, "&7Shield", Map.of(Enchantment.UNBREAKING, 3)));
        spearInv.put(7, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
        spearInv.put(8, new ItemStack(Material.COOKED_BEEF, 16));
        kits.put("Spear", kit("Spear",
                enchanted(Material.NETHERITE_SPEAR, "&3&lSpear 1v1", Map.of(Enchantment.LUNGE, 3, Enchantment.SHARPNESS, 5)),
                true,
                List.of(),
                armorSet(Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS,
                        Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)),
                spearInv,
                new ItemStack(Material.TOTEM_OF_UNDYING, 1)));

        // 7. Elytra (1.21.11 arena-specific)
        Map<Integer, ItemStack> elytraInv = new LinkedHashMap<>();
        elytraInv.put(0, enchanted(Material.MACE, "&b&lSKYSMASH MACE", Map.of(Enchantment.WIND_BURST, 2, Enchantment.DENSITY, 5, Enchantment.UNBREAKING, 3)));
        elytraInv.put(1, enchanted(Material.NETHERITE_SPEAR, "&d&lSKY LANCER SPEAR", Map.of(Enchantment.SHARPNESS, 5, Enchantment.LUNGE, 3, Enchantment.UNBREAKING, 3)));
        elytraInv.put(2, new ItemStack(Material.FIREWORK_ROCKET, 64));
        elytraInv.put(3, new ItemStack(Material.WIND_CHARGE, 64));
        elytraInv.put(4, new ItemStack(Material.GOLDEN_APPLE, 12));
        elytraInv.put(5, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 1));
        elytraInv.put(6, new ItemStack(Material.COOKED_BEEF, 16));
        elytraInv.put(7, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
        elytraInv.put(8, new ItemStack(Material.FIREWORK_ROCKET, 64));
        Map<Integer, ItemStack> elytraArmor = armorSet(
                Material.NETHERITE_HELMET, Material.ELYTRA, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS,
                Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3));
        elytraArmor.put(2, enchanted(Material.ELYTRA, "&b&lSKYFORGE WINGS", Map.of(Enchantment.UNBREAKING, 3, Enchantment.MENDING, 1)));
        kits.put("Elytra", kit("Elytra",
                new ItemStack(Material.ELYTRA),
                true,
                List.of(),
                elytraArmor,
                elytraInv,
                new ItemStack(Material.TOTEM_OF_UNDYING, 1)));

        return kits;
    }

    private List<Map<String, Object>> buildStarterArenas() {
        List<Map<String, Object>> arenas = new ArrayList<>();
        arenas.add(arena("arena1", List.of("Nodebuff", "Sumo", "Boxing", "BuildUHC"),
                loc("duels_arena1", -10.5, 65.0, 0.5, 0.0f, -90.0f),
                loc("duels_arena1", 10.5, 65.0, 0.5, 0.0f, 90.0f)));
        arenas.add(arena("mace1", List.of("Mace"),
                loc("pvp_mace", 188.5, 67.0, 0.5, 0.0f, -90.0f),
                loc("pvp_mace", 212.5, 67.0, 0.5, 0.0f, 90.0f)));
        arenas.add(arena("spear1", List.of("Spear"),
                loc("pvp_spear", 184.5, 63.0, 0.5, 0.0f, -90.0f),
                loc("pvp_spear", 216.5, 63.0, 0.5, 0.0f, 90.0f)));
        arenas.add(arena("elytra1", List.of("Elytra"),
                loc("pvp_elytra", 202.5, 77.0, 0.5, 0.0f, -90.0f),
                loc("pvp_elytra", 278.5, 77.0, 0.5, 0.0f, 90.0f)));
        return arenas;
    }

    private List<Map<String, Object>> buildStarterQueues() {
        String[] kitNames = {"Nodebuff", "Sumo", "Boxing", "BuildUHC", "Mace", "Spear", "Elytra"};
        List<Map<String, Object>> queues = new ArrayList<>();
        for (String kit : kitNames) {
            Map<String, Object> q = new LinkedHashMap<>();
            q.put("name", kit);
            q.put("kit", kit);
            q.put("bet", 0);
            q.put("teamSize", 1);
            q.put("rated", true);
            queues.add(q);
        }
        return queues;
    }

    private void patchDuelsConfig(File configFile) {
        if (!configFile.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(configFile);
        List<String> blacklist = new ArrayList<>(cfg.getStringList("duel.blacklisted-worlds"));
        for (String w : List.of("cyber_survival", "cyber_survival_nether", "cyber_survival_the_end",
                "elemental_smp", "elemental_smp_nether", "elemental_smp_the_end",
                "god_smp", "god_smp_nether", "god_smp_the_end",
                "horror_smp", "horror_smp_nether", "horror_smp_the_end",
                "unstable_smp", "unstable_great_sea", "unstable_farlands", "unstable_underworld",
                "bedwars_arena1", "skywars_arena1")) {
            if (!blacklist.contains(w)) {
                blacklist.add(w);
            }
        }
        cfg.set("duel.blacklisted-worlds", blacklist);
        cfg.set("duel.limit-teleportation.enabled", false);
        cfg.set("duel.force-allow-combat", true);
        cfg.set("duel.protect-kit-items", true);
        cfg.set("duel.teleport-delay", 0);
        try {
            cfg.save(configFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save Duels config.yml: " + ex.getMessage());
        }
    }

    private Map<String, Object> arena(String name, List<String> kits,
                                      Map<String, Object> pos1, Map<String, Object> pos2) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("disabled", false);
        map.put("kits", kits);
        Map<String, Object> positions = new LinkedHashMap<>();
        positions.put("1", pos1);
        positions.put("2", pos2);
        map.put("positions", positions);
        return map;
    }

    private Map<String, Object> kit(String name, ItemStack displayed, boolean arenaSpecific,
                                    List<String> characteristics,
                                    Map<Integer, ItemStack> armor,
                                    Map<Integer, ItemStack> inv,
                                    ItemStack offhand) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("displayed", toItemData(displayed));
        map.put("usePermission", false);
        map.put("arenaSpecific", arenaSpecific);
        map.put("characteristics", characteristics);

        Map<String, Object> items = new LinkedHashMap<>();
        items.put("ARMOR", toItemMap(armor));
        items.put("INVENTORY", toItemMap(inv));
        Map<Integer, ItemStack> off = new LinkedHashMap<>();
        if (offhand != null) {
            off.put(0, offhand);
        }
        items.put("OFFHAND", toItemMap(off));
        map.put("items", items);
        return map;
    }

    private Map<String, Object> toItemMap(Map<Integer, ItemStack> stacks) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<Integer, ItemStack> e : stacks.entrySet()) {
            out.put(String.valueOf(e.getKey()), toItemData(e.getValue()));
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toItemData(ItemStack stack) {
        YamlConfiguration tmp = new YamlConfiguration();
        tmp.set("item", stack);
        Map<String, Object> parsed = new Yaml().load(tmp.saveToString());
        Map<String, Object> wrapper = new LinkedHashMap<>();
        wrapper.put("item", parsed.get("item"));
        return wrapper;
    }

    private Map<String, Object> loc(String world, double x, double y, double z, float pitch, float yaw) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("world", world);
        m.put("x", x);
        m.put("y", y);
        m.put("z", z);
        m.put("pitch", pitch);
        m.put("yaw", yaw);
        return m;
    }

    private Map<Integer, ItemStack> armorSet(Material helm, Material chest, Material legs, Material boots,
                                             Map<Enchantment, Integer> enchants) {
        Map<Integer, ItemStack> armor = new LinkedHashMap<>();
        armor.put(1, enchanted(helm, null, enchants));
        armor.put(2, enchanted(chest, null, enchants));
        armor.put(3, enchanted(legs, null, enchants));
        armor.put(4, enchanted(boots, null, enchants));
        return armor;
    }

    private ItemStack enchanted(Material material, String name, Map<Enchantment, Integer> enchants) {
        ItemStack stack = new ItemStack(material, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            if (name != null) {
                Component comp = AMP.deserialize(name);
                meta.displayName(comp);
            }
            for (Map.Entry<Enchantment, Integer> e : enchants.entrySet()) {
                meta.addEnchant(e.getKey(), e.getValue(), true);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack named(Material material, String name, int amount) {
        ItemStack stack = new ItemStack(material, amount);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(AMP.deserialize(name));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack potion(Material material, PotionType type) {
        ItemStack stack = new ItemStack(material, 1);
        if (stack.getItemMeta() instanceof PotionMeta pm) {
            pm.setBasePotionType(type);
            stack.setItemMeta(pm);
        }
        return stack;
    }

    private boolean isJsonEmpty(File file) {
        if (!file.exists() || file.length() == 0) {
            return true;
        }
        try {
            String text = Files.readString(file.toPath(), StandardCharsets.UTF_8).trim();
            return text.isEmpty() || text.equals("{}") || text.equals("[]");
        } catch (IOException ex) {
            return false;
        }
    }

    private void writeJson(File file, Object payload) {
        try {
            Files.writeString(file.toPath(), GSON.toJson(payload), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed writing " + file.getName() + ": " + ex.getMessage());
        }
    }
}
