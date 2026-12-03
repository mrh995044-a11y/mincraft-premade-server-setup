package gg.cybercraft.elementalsmp.model;

import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public enum Element {
    FIRE("fire", "&c&lFIRE", "&c", Material.FIRE_CHARGE, false,
            "Ember Skin", "Permanent Fire Resistance (immune to fire & lava)",
            "Blazing Strikes (Fire Aspect II)", "Melee hits ignite enemies (4s burn) + Auto-smelts Iron/Gold/Copper ores",
            "Ignis Fireball", "Launch magma fireball (AoE + 3s burn)",
            "Flame Dash", "Blaze forward damaging & igniting enemies in path",
            "Solar Nova", "6b solar blast + upward knockback + Absorption shield",
            "Aquatic Vulnerability", "+25% damage taken & -20% damage dealt while in water/rain"),

    WATER("water", "&b&lWATER", "&b", Material.HEART_OF_THE_SEA, false,
            "Abyssal Affinity", "Water Breathing + Conduit Power & Dolphin's Grace in water/rain",
            "Aquatic Regeneration", "Regeneration I & cleansing flow when submerged or in rain",
            "Tidal Surge", "Surge forward, heal +6.0 HP & splash nearby enemies",
            "Riptide Vortex", "Pull nearby enemies inward + Slowness II",
            "Leviathan Maelstrom", "Summon healing Reg II aura for allies + AoE knockback wave",
            "Desiccation", "+30% Mana cost & +20% fire/lightning dmg taken in the Nether or while burning"),

    EARTH("earth", "&a&lEARTH", "&a", Material.GRASS_BLOCK, false,
            "Titan Hide", "Permanent Resistance I (-20% incoming damage)",
            "Stonebreaker's Might (Haste II)", "Haste II underground/with tools + 50% Knockback Resistance",
            "Seismic Slam", "5.5b shockwave launching enemies & trapping them in cobweb/dirt",
            "Obsidian Bastion", "Temporary 4s basalt shield dome + Absorption II (8 HP)",
            "Tectonic Fracture", "12b earth spike beam + Slowness III + tremor trap",
            "Heavy Burden", "-15% dmg vs airborne targets & slower movement in midair/water"),

    AIR("air", "&f&lAIR", "&f", Material.FEATHER, false,
            "Skyborn", "Zero Fall Damage + permanent Speed I",
            "Gale Reflex", "+15% Attack Speed & Speed II burst after leaps or crits",
            "Wind Burst Leap", "Vault skyward with 4b Wind Charge radial knockback",
            "Cyclone Pull", "10b vacuum gust yanking targets into the sky",
            "Tempest Tornado", "4s levitating vortex damaging enemies & deflecting arrows",
            "Grounded Fragility", "+20% dmg taken from Earth/Maces & -15% dmg deep underground (Y<32)"),

    LIGHTNING("lightning", "&e&lLIGHTNING", "&e", Material.LIGHTNING_ROD, false,
            "Storm Charged", "Immune to lightning strikes + Speed I (Speed II in rain/storms)",
            "Static Discharge", "Every 4th melee hit shocks target for +3.0 true dmg & Glowing",
            "Voltaic Bolt", "18b instant lightning beam strike (safe, zero fire)",
            "Flash Step", "Blink up to 10b forward triggering a 4b thunder blast",
            "Thunderlord's Judgment", "Call 3 storm strikes across 6.5b zone + Weakness I",
            "Grounding Earth", "+25% dmg taken from Earth/Ice; Flash Step blocked inside cobwebs"),

    ICE("ice", "&3&lICE", "&3", Material.BLUE_ICE, false,
            "Permafrost Heart", "Freeze immune + Resistance I on ice & snow biomes",
            "Frostbite Aura", "Melee hits inflict Slowness I + Freeze; Sneak over water walks on ice",
            "Glacial Lance", "20b piercing ice spear (Slowness II + heavy freeze)",
            "Cryo Prison", "Encase foes in a temporary Packed Ice dome for 3.5s",
            "Absolute Zero", "7b blizzard storm (Slowness III, Mining Fatigue + Absorption I)",
            "Thermal Melt", "+30% Fire damage taken; Cryo domes melt 35% faster in the Nether"),

    LIGHT("light", "&e&l★ LIGHT ★", "&e", Material.NETHER_STAR, true,
            "Solar Halo", "Night Vision + Regeneration I in bright daylight (light >= 12)",
            "Radiant Smite (Smite II)", "+35% bonus melee dmg vs Undead + cleanses Wither/Poison/Blindness",
            "Prism Ray", "18b golden laser piercing targets + Glowing (5s)",
            "Sanctuary Pulse", "Heal caster & clan allies +7.0 HP while blinding foes",
            "Dawnbreaker Nova", "6.5b radiant beacon pillar + Blindness + Resistance I & Speed II",
            "Eclipse Vulnerability", "+25% damage taken from Shadow; no regen in deep darkness (light <= 3)"),

    SHADOW("shadow", "&5&l★ SHADOW ★", "&5", Material.ECHO_SHARD, true,
            "Umbral Veil", "Night Vision + Sneak in shadows (light <= 7) for Stealth + Speed I",
            "Soul Leech (Vampiric Edge)", "Kills heal +4.0 HP; every 3rd hit inflicts Wither I + steals 1.5 HP",
            "Void Fang", "16b dark bolt inflicting damage + Blindness I",
            "Phantom Blink", "Teleport behind targeted enemy within 12b + backstab + Darkness",
            "Abyssal Domain", "8b void field (Darkness + Wither II on foes, Strength I + Speed II)",
            "Solar Burn", "+25% damage taken from Light; -10% dmg & slower mana in bright noon sun");

    private final String configKey;
    private final String coloredName;
    private final String colorCode;
    private final Material icon;
    private final boolean rare;
    private final String passive1Name;
    private final String passive1Desc;
    private final String passive2Name;
    private final String passive2Desc;
    private final String skill1Name;
    private final String skill1Desc;
    private final String skill2Name;
    private final String skill2Desc;
    private final String skill3Name;
    private final String skill3Desc;
    private final String weaknessName;
    private final String weaknessDesc;

    Element(String configKey, String coloredName, String colorCode, Material icon, boolean rare,
            String passive1Name, String passive1Desc,
            String passive2Name, String passive2Desc,
            String skill1Name, String skill1Desc,
            String skill2Name, String skill2Desc,
            String skill3Name, String skill3Desc,
            String weaknessName, String weaknessDesc) {
        this.configKey = configKey;
        this.coloredName = coloredName;
        this.colorCode = colorCode;
        this.icon = icon;
        this.rare = rare;
        this.passive1Name = passive1Name;
        this.passive1Desc = passive1Desc;
        this.passive2Name = passive2Name;
        this.passive2Desc = passive2Desc;
        this.skill1Name = skill1Name;
        this.skill1Desc = skill1Desc;
        this.skill2Name = skill2Name;
        this.skill2Desc = skill2Desc;
        this.skill3Name = skill3Name;
        this.skill3Desc = skill3Desc;
        this.weaknessName = weaknessName;
        this.weaknessDesc = weaknessDesc;
    }

    public String getConfigKey() { return configKey; }
    public String getColoredName() { return coloredName; }
    public String getColorCode() { return colorCode; }
    public Material getIcon() { return icon; }
    public boolean isRare() { return rare; }
    public String getPassive1Name() { return passive1Name; }
    public String getPassive1Desc() { return passive1Desc; }
    public String getPassive2Name() { return passive2Name; }
    public String getPassive2Desc() { return passive2Desc; }
    public String getSkill1Name() { return skill1Name; }
    public String getSkill1Desc() { return skill1Desc; }
    public String getSkill2Name() { return skill2Name; }
    public String getSkill2Desc() { return skill2Desc; }
    public String getSkill3Name() { return skill3Name; }
    public String getSkill3Desc() { return skill3Desc; }
    public String getWeaknessName() { return weaknessName; }
    public String getWeaknessDesc() { return weaknessDesc; }

    public String getSkillName(int slot) {
        return switch (slot) {
            case 2 -> skill2Name;
            case 3 -> skill3Name;
            default -> skill1Name;
        };
    }

    public String getSkillDesc(int slot) {
        return switch (slot) {
            case 2 -> skill2Desc;
            case 3 -> skill3Desc;
            default -> skill1Desc;
        };
    }

    public String getPassiveSummary() {
        return passive1Name + " & " + passive2Name;
    }

    public String getActiveSummary() {
        return skill1Name + " / " + skill2Name + " / " + skill3Name;
    }

    public static @Nullable Element fromString(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Element.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
