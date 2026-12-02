package gg.cybercraft.elementalsmp.model;

import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public enum Element {
    FIRE("fire", "&c&lFIRE", "&c", Material.FIRE_CHARGE, "Fire Resistance", "Fireball"),
    WATER("water", "&b&lWATER", "&b", Material.HEART_OF_THE_SEA, "Conduit Power & Dolphin's Grace (in water)", "Tidal Dash + Heal"),
    EARTH("earth", "&a&lEARTH", "&a", Material.GRASS_BLOCK, "Resistance I", "Seismic Slam + Trap"),
    AIR("air", "&f&lAIR", "&f", Material.FEATHER, "Speed I & No Fall Damage", "Wind Burst Leap");

    private final String configKey;
    private final String coloredName;
    private final String colorCode;
    private final Material icon;
    private final String passiveSummary;
    private final String activeSummary;

    Element(String configKey, String coloredName, String colorCode, Material icon,
            String passiveSummary, String activeSummary) {
        this.configKey = configKey;
        this.coloredName = coloredName;
        this.colorCode = colorCode;
        this.icon = icon;
        this.passiveSummary = passiveSummary;
        this.activeSummary = activeSummary;
    }

    public String getConfigKey() {
        return configKey;
    }

    public String getColoredName() {
        return coloredName;
    }

    public String getColorCode() {
        return colorCode;
    }

    public Material getIcon() {
        return icon;
    }

    public String getPassiveSummary() {
        return passiveSummary;
    }

    public String getActiveSummary() {
        return activeSummary;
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
