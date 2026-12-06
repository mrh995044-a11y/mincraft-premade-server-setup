package gg.cybercraft.godsmp.data;

import gg.cybercraft.godsmp.model.GodPower;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class GodPlayerData {

    public enum Quality {
        LOW(0.45),
        MEDIUM(1.0),
        HIGH(1.8);

        private final double multiplier;
        Quality(double multiplier) { this.multiplier = multiplier; }
        public double getMultiplier() { return multiplier; }
    }

    public enum RealityBiomeChoice {
        CHERRY_GROVE("Cherry Grove", "&dCherry Grove", Biome.CHERRY_GROVE),
        DEEP_DARK("Deep Dark", "&3Deep Dark", Biome.DEEP_DARK),
        CRIMSON_FOREST("Crimson Forest", "&4Crimson Forest", Biome.CRIMSON_FOREST),
        ICE_SPIKES("Ice Spikes", "&bIce Spikes", Biome.ICE_SPIKES),
        MUSHROOM_FIELDS("Mushroom Fields", "&5Mushroom Fields", Biome.MUSHROOM_FIELDS);

        private final String label;
        private final String coloredLabel;
        private final Biome biome;

        RealityBiomeChoice(String label, String coloredLabel, Biome biome) {
            this.label = label;
            this.coloredLabel = coloredLabel;
            this.biome = biome;
        }

        public String getLabel() { return label; }
        public String getColoredLabel() { return coloredLabel; }
        public Biome getBiome() { return biome; }

        public RealityBiomeChoice next() {
            RealityBiomeChoice[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }

        public static RealityBiomeChoice fromString(@Nullable String raw) {
            if (raw == null || raw.isBlank()) return CHERRY_GROVE;
            for (RealityBiomeChoice c : values()) {
                if (c.name().equalsIgnoreCase(raw.trim()) || c.label.equalsIgnoreCase(raw.trim())) {
                    return c;
                }
            }
            return CHERRY_GROVE;
        }
    }

    private final UUID uuid;
    private final Set<GodPower> unlockedPowers = Collections.synchronizedSet(EnumSet.noneOf(GodPower.class));
    private @Nullable GodPower activePower;
    private Quality quality = Quality.MEDIUM;
    private RealityBiomeChoice realityBiome = RealityBiomeChoice.CHERRY_GROVE;
    private boolean hudEnabled = true;
    private boolean celestialSkyDarken = true;
    private boolean opAllUnlocked = false;

    private @Nullable String anchorWorld;
    private double anchorX, anchorY, anchorZ;
    private float anchorYaw, anchorPitch;
    private double anchorHealth = 20.0;
    private int anchorFood = 20;
    private long anchorExpiresMillis = 0L;
    private @Nullable List<UUID> anchorDisplayIds;

    public GodPlayerData(UUID uuid) {
        this.uuid = uuid;
    }

    public UUID getUuid() { return uuid; }
    public Set<GodPower> getUnlockedPowers() { return unlockedPowers; }
    public boolean isUnlocked(GodPower power) { return opAllUnlocked || unlockedPowers.contains(power); }
    public void unlock(GodPower power) { unlockedPowers.add(power); }
    public @Nullable GodPower getActivePower() { return activePower; }
    public void setActivePower(@Nullable GodPower activePower) { this.activePower = activePower; }
    public Quality getQuality() { return quality; }
    public void setQuality(Quality quality) { this.quality = quality; }
    public RealityBiomeChoice getRealityBiome() { return realityBiome; }
    public void setRealityBiome(RealityBiomeChoice realityBiome) { this.realityBiome = realityBiome; }
    public boolean isHudEnabled() { return hudEnabled; }
    public void setHudEnabled(boolean hudEnabled) { this.hudEnabled = hudEnabled; }
    public boolean isCelestialSkyDarken() { return celestialSkyDarken; }
    public void setCelestialSkyDarken(boolean celestialSkyDarken) { this.celestialSkyDarken = celestialSkyDarken; }
    public boolean isOpAllUnlocked() { return opAllUnlocked; }
    public void setOpAllUnlocked(boolean opAllUnlocked) { this.opAllUnlocked = opAllUnlocked; }

    public void setTimeAnchor(Location loc, double health, int food, long durationMillis, @Nullable List<UUID> displayIds) {
        this.anchorWorld = loc.getWorld() != null ? loc.getWorld().getName() : null;
        this.anchorX = loc.getX();
        this.anchorY = loc.getY();
        this.anchorZ = loc.getZ();
        this.anchorYaw = loc.getYaw();
        this.anchorPitch = loc.getPitch();
        this.anchorHealth = Math.max(4.0, health);
        this.anchorFood = Math.max(6, food);
        this.anchorExpiresMillis = System.currentTimeMillis() + durationMillis;
        this.anchorDisplayIds = displayIds;
    }

    public @Nullable Location getActiveTimeAnchor() {
        if (anchorWorld == null || System.currentTimeMillis() > anchorExpiresMillis) {
            return null;
        }
        World w = Bukkit.getWorld(anchorWorld);
        return w != null ? new Location(w, anchorX, anchorY, anchorZ, anchorYaw, anchorPitch) : null;
    }

    public double getAnchorHealth() { return anchorHealth; }
    public int getAnchorFood() { return anchorFood; }

    public @Nullable List<UUID> clearTimeAnchor() {
        this.anchorWorld = null;
        this.anchorExpiresMillis = 0L;
        List<UUID> ids = this.anchorDisplayIds;
        this.anchorDisplayIds = null;
        return ids;
    }
}
