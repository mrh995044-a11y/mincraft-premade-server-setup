package gg.cybercraft.elementalsmp.model;

import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public enum Element {
    FIRE("fire", "&c&lFIRE", "&c", Material.BLAZE_POWDER, false, false,
            "Ember Forge", "Permanent Fire Resistance, Auto-Smelt Ores & Melee Fire Aspect",
            "Fire Aspect & Auto-Smelt", "Melee strikes ignite targets; iron/gold/copper ores auto-smelt",
            "Fireball Blast", "Launch an explosive fireball (15s CD)",
            "Inferno Dash", "Blaze forward leaving a scorching flame trail (22s CD)",
            "Aquatic Vulnerability", "+20% damage taken while submerged or in rain"),

    WATER("water", "&b&lWATER", "&b", Material.HEART_OF_THE_SEA, false, false,
            "Oceanic Flow", "Permanent Dolphin's Grace & Water Breathing",
            "Riptide Surge", "Left-click Relic in water or rain to launch forward",
            "Tidal Wave", "Knock back enemies & heal allies within 5 blocks (20s CD)",
            "Prison of Ice", "Encase nearby foes in temporary Packed Ice for 3s (28s CD)",
            "Nether Heat", "+20% mana cost inside the Nether"),

    EARTH("earth", "&a&lEARTH", "&a", Material.EMERALD_BLOCK, false, false,
            "Stonebound Titan", "+2 Max Hearts (+4 HP), Haste I underground & stone/dirt landing immunity",
            "Tectonic Landing", "Immune to kinetic/fall damage when landing on stone or dirt",
            "Seismic Slam", "Launch nearby enemies & deal 6 armor-piercing damage (18s CD)",
            "Bedrock Skin", "Gain Resistance II for 6 seconds (30s CD)",
            "Airborne Penalty", "-10% damage vs flying targets"),

    AIR("air", "&f&lAIR", "&f", Material.WIND_CHARGE, false, false,
            "Skywalker", "Permanent Speed I & complete Fall Damage immunity",
            "Double Jump", "Press jump in midair to leap skyward (3s CD)",
            "Wind Gust", "Propel yourself upward or blast enemies backward (12s CD)",
            "Suffocate", "Inflict Levitation & Blindness on nearby target for 3s (25s CD)",
            "Subterranean Drag", "-10% ability damage deep underground (Y < 16)"),

    LIGHTNING("lightning", "&e&l⚡ LIGHTNING", "&e", Material.LIGHTNING_ROD, false, false,
            "Storm Conduit", "Permanent Speed II & static arc strikes on critical hits",
            "Static Reflex", "Sprint bursts crackle with static sparks & Speed II",
            "Thunderbolt", "Call lightning onto aimed enemies in a 24-block beam (14s CD)",
            "Tempest Judgment", "Strike all nearby foes with chained lightning bolts (26s CD)",
            "Grounded Armor", "Slightly higher mana drain underground"),

    ICE("ice", "&3&l❄ FROST", "&3", Material.BLUE_ICE, false, false,
            "Permafrost Core", "Walk safely across powder snow, freeze immunity & frost hits slow foes",
            "Frostbite Touch", "Melee hits chill enemies with Slowness I",
            "Glacial Volley", "Fire piercing ice shards that slow & damage targets (14s CD)",
            "Blizzard Domain", "Summon a freezing storm encasing rivals in ice & Slowness III (28s CD)",
            "Solar Heat", "+15% mana cost in Nether/Blaze fire"),

    NATURE("nature", "&2&l🌿 NATURE", "&2", Material.SPORE_BLOSSOM, true, false,
            "Ancient Grove", "Permanent Regeneration I & passive saturation restoration",
            "Verdant Aura", "Rapid passive healing & immune to Poison",
            "Briar Snare", "Trap enemies in temporary mossy thorns + Poison II (16s CD)",
            "Overgrowth Burst", "Heal self + allies & knock back attackers with spore burst (26s CD)",
            "Awakened Element", "Crafted or forged via Nature Awakening Core"),

    SHADOW("shadow", "&5&l★ SHADOW / VOID ★", "&5", Material.DRAGON_EGG, true, true,
            "Void Sovereign (1-of-1)", "Night Vision, Speed I & steals 1 Core Tier from defeated players",
            "Shadow Step", "Teleport behind target or forward with brief Invisibility (12s CD)",
            "Void Pulse", "Unleash dark shockwave blinding & draining nearby enemies (18s CD)",
            "Abyssal Banish", "Empower strikes, silence abilities & siphon health on kill (28s CD)",
            "Mythic Uniqueness", "Only 1 player on the server can hold Shadow / Void");

    private final String configKey;
    private final String coloredName;
    private final String colorCode;
    private final Material icon;
    private final boolean rare;
    private final boolean mythic;
    private final String passiveName;
    private final String passiveDesc;
    private final String tier1Name;
    private final String tier1Desc;
    private final String tier2Name;
    private final String tier2Desc;
    private final String tier3Name;
    private final String tier3Desc;
    private final String noteTitle;
    private final String noteDesc;

    Element(String configKey, String coloredName, String colorCode, Material icon, boolean rare, boolean mythic,
            String passiveName, String passiveDesc,
            String tier1Name, String tier1Desc,
            String tier2Name, String tier2Desc,
            String tier3Name, String tier3Desc,
            String noteTitle, String noteDesc) {
        this.configKey = configKey;
        this.coloredName = coloredName;
        this.colorCode = colorCode;
        this.icon = icon;
        this.rare = rare;
        this.mythic = mythic;
        this.passiveName = passiveName;
        this.passiveDesc = passiveDesc;
        this.tier1Name = tier1Name;
        this.tier1Desc = tier1Desc;
        this.tier2Name = tier2Name;
        this.tier2Desc = tier2Desc;
        this.tier3Name = tier3Name;
        this.tier3Desc = tier3Desc;
        this.noteTitle = noteTitle;
        this.noteDesc = noteDesc;
    }

    public String getConfigKey() { return configKey; }
    public String getColoredName() { return coloredName; }
    public String getColorCode() { return colorCode; }
    public Material getIcon() { return icon; }
    public boolean isRare() { return rare; }
    public boolean isMythic() { return mythic; }
    public boolean isBaseStarter() { return !rare && !mythic; }
    public String getPassiveName() { return passiveName; }
    public String getPassiveDesc() { return passiveDesc; }
    public String getPassiveSummary() { return passiveName; }
    public String getWeaknessName() { return noteTitle; }
    public String getWeaknessDesc() { return noteDesc; }

    public String getSkillName(int tier) {
        return switch (tier) {
            case 2 -> tier2Name;
            case 3 -> tier3Name;
            default -> tier1Name;
        };
    }

    public String getSkillDesc(int tier) {
        return switch (tier) {
            case 2 -> tier2Desc;
            case 3 -> tier3Desc;
            default -> tier1Desc;
        };
    }

    public static @Nullable Element fromString(@Nullable String raw) {
        if (raw == null || raw.isBlank()) return null;
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if ("VOID".equals(normalized) || "SHADOW_VOID".equals(normalized)) return SHADOW;
        if ("FROST".equals(normalized)) return ICE;
        try {
            return Element.valueOf(normalized);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
