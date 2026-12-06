package gg.cybercraft.elementalsmp.manager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CooldownManager {

    private final Map<String, Long> skillExpirations = new ConcurrentHashMap<>();
    private final Map<UUID, Long> manaCrystalExpirations = new ConcurrentHashMap<>();
    private final Map<UUID, Long> weaponExpirations = new ConcurrentHashMap<>();
    private final Map<UUID, Long> doubleJumpExpirations = new ConcurrentHashMap<>();
    private final Map<UUID, Long> riptideDashExpirations = new ConcurrentHashMap<>();
    private final Map<UUID, Long> combatTags = new ConcurrentHashMap<>();
    private final Map<UUID, Long> silenceTags = new ConcurrentHashMap<>();
    private final Map<UUID, Long> tempInvuln = new ConcurrentHashMap<>();
    private final Map<String, Long> killFarmGuards = new ConcurrentHashMap<>();

    private static String skillKey(UUID uuid, int slot) {
        return uuid + ":" + slot;
    }

    public long getRemainingMillis(UUID uuid, int slot) {
        String key = skillKey(uuid, slot);
        Long until = skillExpirations.get(key);
        if (until == null) return 0L;
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0L) {
            skillExpirations.remove(key, until);
            return 0L;
        }
        return remaining;
    }

    public void setCooldownSeconds(UUID uuid, int slot, double seconds) {
        String key = skillKey(uuid, slot);
        if (seconds <= 0.0) {
            skillExpirations.remove(key);
            return;
        }
        skillExpirations.put(key, System.currentTimeMillis() + Math.round(seconds * 1000.0));
    }

    public void clear(UUID uuid) {
        for (int slot = 1; slot <= 3; slot++) {
            skillExpirations.remove(skillKey(uuid, slot));
        }
        doubleJumpExpirations.remove(uuid);
        riptideDashExpirations.remove(uuid);
    }

    public long getDoubleJumpRemainingMillis(UUID uuid) {
        return getRemaining(doubleJumpExpirations, uuid);
    }

    public void setDoubleJumpCooldown(UUID uuid, double seconds) {
        doubleJumpExpirations.put(uuid, System.currentTimeMillis() + Math.round(seconds * 1000.0));
    }

    public long getRiptideDashRemainingMillis(UUID uuid) {
        return getRemaining(riptideDashExpirations, uuid);
    }

    public void setRiptideDashCooldown(UUID uuid, double seconds) {
        riptideDashExpirations.put(uuid, System.currentTimeMillis() + Math.round(seconds * 1000.0));
    }

    public long getManaCrystalRemainingMillis(UUID uuid) {
        return getRemaining(manaCrystalExpirations, uuid);
    }

    public void setManaCrystalCooldown(UUID uuid, double seconds) {
        manaCrystalExpirations.put(uuid, System.currentTimeMillis() + Math.round(seconds * 1000.0));
    }

    public long getWeaponSkillRemainingMillis(UUID uuid) {
        return getRemaining(weaponExpirations, uuid);
    }

    public void setWeaponSkillCooldown(UUID uuid, double seconds) {
        weaponExpirations.put(uuid, System.currentTimeMillis() + Math.round(seconds * 1000.0));
    }

    public void tagCombat(UUID uuid, int seconds) {
        combatTags.put(uuid, System.currentTimeMillis() + (seconds * 1000L));
    }

    public long getCombatRemainingMillis(UUID uuid) {
        return getRemaining(combatTags, uuid);
    }

    public void clearCombat(UUID uuid) {
        combatTags.remove(uuid);
    }

    public void silence(UUID uuid, int seconds) {
        silenceTags.put(uuid, System.currentTimeMillis() + (seconds * 1000L));
    }

    public long getSilenceRemainingMillis(UUID uuid) {
        return getRemaining(silenceTags, uuid);
    }

    public void grantTempInvuln(UUID uuid, long millis) {
        tempInvuln.put(uuid, System.currentTimeMillis() + millis);
    }

    public boolean hasTempInvuln(UUID uuid) {
        return getRemaining(tempInvuln, uuid) > 0L;
    }

    public boolean canGrantKillReward(UUID killer, UUID victim, long guardSeconds) {
        String key = killer + "->" + victim;
        long now = System.currentTimeMillis();
        Long until = killFarmGuards.get(key);
        if (until != null && until > now) {
            return false;
        }
        killFarmGuards.put(key, now + (guardSeconds * 1000L));
        return true;
    }

    private static long getRemaining(Map<UUID, Long> map, UUID uuid) {
        Long until = map.get(uuid);
        if (until == null) return 0L;
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0L) {
            map.remove(uuid, until);
            return 0L;
        }
        return remaining;
    }
}
