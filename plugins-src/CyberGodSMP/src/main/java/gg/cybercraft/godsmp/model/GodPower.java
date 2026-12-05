package gg.cybercraft.godsmp.model;

import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public enum GodPower {

    CELESTIAL("Celestial Manipulation", "&6&l☀ CELESTIAL", Material.SUNFLOWER, 18.0,
            "Pull the Sun or Moon from the sky and hurl it for a radiant crater blast",
            "Shift+RMB calls a Lunar Stasis Wave"),
    TIME("Time Manipulation", "&e&l⏳ TIME", Material.CLOCK, 14.0,
            "Accelerate yourself (Speed/Haste/Regen) & bind a Time Anchor marker",
            "Shift+RMB sets/rewinds Anchor — auto-rewinds on lethal damage!"),
    REALITY("Reality Manipulation", "&d&l◈ REALITY", Material.AMETHYST_CLUSTER, 16.0,
            "Rewrite nearby terrain with a shimmering crystal & prismarine reality wave",
            "Purifies hazards & slows nearby enemies"),
    MATTER("Matter Manipulation", "&8&l💀 MATTER", Material.WITHER_ROSE, 20.0,
            "Snap fingers to disintegrate nearby hostile mobs into drifting ash & dust",
            "Deals armor-piercing shock damage to foes"),
    TELEKINESIS("Telekinesis", "&c&l◉ TELEKINESIS", Material.REDSTONE_BLOCK, 10.0,
            "Seize targeted entities in crimson energy and suspend them mid-air",
            "Cast again / Sneak+RMB to hurl or slam them violently"),
    SUPER_SPEED("Super Speed", "&b&l⚡ SUPER SPEED", Material.SUGAR, 16.0,
            "Move at hyper-velocity (Speed VI + Haste IV) while foes crawl in slow motion",
            "Leaves luminous afterimage particles"),
    HEAT_VISION("Heat Vision", "&4&l👁 HEAT VISION", Material.BLAZE_ROD, 8.0,
            "Fire piercing crimson lasers from your eyes cutting mobs & foliage",
            "Ignites struck targets instantly"),
    VOID("Void Erasure", "&5&l🌑 VOID", Material.CRYING_OBSIDIAN, 18.0,
            "Unleash a dark void cone that erases mobs & scorches shadow imprints",
            "Applies Wither II & Blindness to rivals"),
    ELECTROKINESIS("Electrokinesis", "&9&l🌩 ELECTROKINESIS", Material.LIGHTNING_ROD, 15.0,
            "Charge like a Tesla coil, surge skyward, chain lightning & thunder-dive slam",
            "Triggers shockwave explosion on landing");

    private final String displayName;
    private final String coloredName;
    private final Material icon;
    private final double cooldownSeconds;
    private final String primaryDesc;
    private final String secondaryDesc;

    GodPower(String displayName, String coloredName, Material icon, double cooldownSeconds,
             String primaryDesc, String secondaryDesc) {
        this.displayName = displayName;
        this.coloredName = coloredName;
        this.icon = icon;
        this.cooldownSeconds = cooldownSeconds;
        this.primaryDesc = primaryDesc;
        this.secondaryDesc = secondaryDesc;
    }

    public String getDisplayName() { return displayName; }
    public String getColoredName() { return coloredName; }
    public Material getIcon() { return icon; }
    public double getCooldownSeconds() { return cooldownSeconds; }
    public String getPrimaryDesc() { return primaryDesc; }
    public String getSecondaryDesc() { return secondaryDesc; }

    public static @Nullable GodPower fromString(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
