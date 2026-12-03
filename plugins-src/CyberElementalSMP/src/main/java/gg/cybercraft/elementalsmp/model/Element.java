package gg.cybercraft.elementalsmp.model;

import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public enum Element {
    FIRE("fire", "&c&lFIRE", "&c", Material.FIRE_CHARGE, false,
            "Ember Skin", "Permanent Fire Resistance; melee hits ignite enemies for 3s (+ auto-smelt ores)",
            "Flame Burst", "Explosive fire ring around you knocking back & igniting nearby foes",
            "Fire Dash", "Blaze forward in a trail of flames damaging & igniting enemies in path",
            "Volcanic Meteor", "Hurl a massive meteor fireball that detonates & rains molten lava briefly",
            "Aquatic Vulnerability", "+25% damage taken & -20% damage dealt while submerged or in rain"),

    WATER("water", "&b&lWATER", "&b", Material.HEART_OF_THE_SEA, false,
            "Oceanic Grace", "Permanent Water Breathing, Dolphin's Grace & Conduit Power in water or rain",
            "Water Beam", "High-pressure hydro laser dealing heavy knockback & extinguishing fires",
            "Bubble Shield", "Encase yourself in a water barrier (Resistance III + Regeneration II for 5s)",
            "Tsunami Wave", "Summon a surging tidal wave that traps, drowns & crushes enemies",
            "Desiccation", "+30% Mana cost & +20% fire/lightning dmg taken in the Nether or while burning"),

    EARTH("earth", "&a&lEARTH", "&a", Material.GRASS_BLOCK, false,
            "Tectonic Body", "Permanent Haste I, +2 Bonus Hearts (+4 HP), and 15% Knockback Resistance",
            "Boulder Toss", "Rip a giant boulder from the earth and hurl it at high speed",
            "Seismic Slam", "Leap & slam the earth creating a shockwave that launches & slows enemies",
            "Tectonic Domain", "Raise protective obsidian/stone walls & trap nearby enemies in a pit",
            "Heavy Burden", "-15% dmg vs airborne targets & slight drag in deep water"),

    AIR("air", "&f&lAIR", "&f", Material.FEATHER, false,
            "Windborne", "Complete Fall Damage immunity + permanent Speed I",
            "Wind Gust", "Compressed air blast launching you skyward or blasting enemies back",
            "Tornado Dash", "Transform into a rapid wind vortex with brief invulnerability (1.5s)",
            "Suffocation Sphere", "Create a vacuum dome pulling targets in, suffocating & slamming them down",
            "Grounded Fragility", "+20% dmg taken from Earth/Maces & -15% dmg deep underground (Y<32)"),

    LIGHTNING("lightning", "&e&lLIGHTNING", "&e", Material.LIGHTNING_ROD, true,
            "Storm Surge", "Permanent Speed II; crits & 20% of hits call down a lightning strike",
            "Lightning Bolt", "Strike the targeted block or enemy with a direct bolt of lightning",
            "Thunder Step", "Teleport up to 15 blocks forward in an electric flash shocking nearby foes",
            "Storm Call", "Summon a localized thunderstorm repeatedly striking enemies within 12 blocks",
            "Grounding Earth", "+25% dmg taken from Earth/Ice; Thunder Step blocked inside cobwebs"),

    ICE("ice", "&3&lICE", "&3", Material.BLUE_ICE, true,
            "Permafrost Heart", "Freeze immunity + Resistance I on snow/ice; crouch over water for ice path",
            "Glacial Lance", "20b piercing ice spear (Slowness II + heavy freeze)",
            "Cryo Prison", "Encase foes in a temporary Packed Ice dome for 3.5s",
            "Absolute Zero", "7b blizzard storm (Slowness III, Mining Fatigue + Absorption)",
            "Thermal Melt", "+30% Fire damage taken; Cryo domes melt faster in the Nether"),

    LIGHT("light", "&e&l★ LIGHT ★", "&e", Material.NETHER_STAR, true,
            "Solar Halo", "Night Vision + Regen I in bright daylight + +35% dmg vs Undead",
            "Prism Ray", "18b golden laser piercing targets + Glowing (5s)",
            "Sanctuary Pulse", "Heal caster & clan allies while blinding nearby enemies",
            "Dawnbreaker Nova", "Radiant beacon pillar + Blindness + Resistance I & Speed II",
            "Eclipse Vulnerability", "+25% damage taken from Shadow in darkness"),

    SHADOW("shadow", "&5&l★ SHADOW ★", "&5", Material.ECHO_SHARD, true,
            "Umbral Veil", "Night Vision + Stealth Invisibility sneaking in low light; hits inflict Blindness + Wither",
            "Shadow Step", "Teleport directly behind the nearest enemy within 15 blocks",
            "Dark Tendrils", "Root nearby enemies in dark tendrils and drain their health to heal yourself",
            "Void Banishment", "Unleash a dark shockwave dealing true damage & silencing enemy abilities (10s)",
            "Solar Burn", "+25% damage taken from Light & -10% dmg in bright noon sun");

    private final String configKey;
    private final String coloredName;
    private final String colorCode;
    private final Material icon;
    private final boolean rare;
    private final String passiveName;
    private final String passiveDesc;
    private final String skill1Name;
    private final String skill1Desc;
    private final String skill2Name;
    private final String skill2Desc;
    private final String skill3Name;
    private final String skill3Desc;
    private final String weaknessName;
    private final String weaknessDesc;

    Element(String configKey, String coloredName, String colorCode, Material icon, boolean rare,
            String passiveName, String passiveDesc,
            String skill1Name, String skill1Desc,
            String skill2Name, String skill2Desc,
            String skill3Name, String skill3Desc,
            String weaknessName, String weaknessDesc) {
        this.configKey = configKey;
        this.coloredName = coloredName;
        this.colorCode = colorCode;
        this.icon = icon;
        this.rare = rare;
        this.passiveName = passiveName;
        this.passiveDesc = passiveDesc;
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
    public boolean isBaseStarter() { return !rare; }
    public String getPassiveName() { return passiveName; }
    public String getPassiveDesc() { return passiveDesc; }
    public String getPassive1Name() { return passiveName; }
    public String getPassive1Desc() { return passiveDesc; }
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
        return passiveName;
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
