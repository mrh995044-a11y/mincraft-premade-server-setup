package gg.cybercraft.godsmp.data;

import gg.cybercraft.godsmp.model.GodPower;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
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

    private final UUID uuid;
    private final Set<GodPower> unlockedPowers = Collections.synchronizedSet(EnumSet.noneOf(GodPower.class));
    private @Nullable GodPower activePower;
    private Quality quality = Quality.MEDIUM;
    private boolean opAllUnlocked = false;

    private @Nullable String anchorWorld;
    private double anchorX, anchorY, anchorZ;
    private long anchorExpiresMillis = 0L;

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
    public boolean isOpAllUnlocked() { return opAllUnlocked; }
    public void setOpAllUnlocked(boolean opAllUnlocked) { this.opAllUnlocked = opAllUnlocked; }

    public void setTimeAnchor(Location loc, long durationMillis) {
        this.anchorWorld = loc.getWorld() != null ? loc.getWorld().getName() : null;
        this.anchorX = loc.getX();
        this.anchorY = loc.getY();
        this.anchorZ = loc.getZ();
        this.anchorExpiresMillis = System.currentTimeMillis() + durationMillis;
    }

    public @Nullable Location getActiveTimeAnchor() {
        if (anchorWorld == null || System.currentTimeMillis() > anchorExpiresMillis) {
            return null;
        }
        World w = Bukkit.getWorld(anchorWorld);
        return w != null ? new Location(w, anchorX, anchorY, anchorZ) : null;
    }

    public void clearTimeAnchor() {
        this.anchorWorld = null;
        this.anchorExpiresMillis = 0L;
    }
}
