package gg.cybercraft.elementalsmp.manager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CooldownManager {

    private final Map<String, Long> skillExpirations = new ConcurrentHashMap<>();
    private final Map<UUID, Long> manaCrystalExpirations = new ConcurrentHashMap<>();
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
        if (until == null) {
            return 0L;
        }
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
    }

    public long getManaCrystalRemainingMillis(UUID uuid) {
        Long until = manaCrystalExpirations.get(uuid);
        if (until == null) {
            return 0L;
        }
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0L) {
            manaCrystalExpirations.remove(uuid, until);
            return 0L;
        }
        return remaining;
    }

    public void setManaCrystalCooldown(UUID uuid, double seconds) {
        manaCrystalExpirations.put(uuid, System.currentTimeMillis() + Math.round(seconds * 1000.0));
    }

    public void tagCombat(UUID uuid, int seconds) {
        combatTags.put(uuid, System.currentTimeMillis() + (seconds * 1000L));
    }

    public long getCombatRemainingMillis(UUID uuid) {
        Long until = combatTags.get(uuid);
        if (until == null) {
            return 0L;
        }
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0L) {
            combatTags.remove(uuid, until);
            return 0L;
        }
        return remaining;
    }

    public void clearCombat(UUID uuid) {
        combatTags.remove(uuid);
    }

    public void silence(UUID uuid, int seconds) {
        silenceTags.put(uuid, System.currentTimeMillis() + (seconds * 1000L));
    }

    public long getSilenceRemainingMillis(UUID uuid) {
        Long until = silenceTags.get(uuid);
        if (until == null) {
            return 0L;
        }
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0L) {
            silenceTags.remove(uuid, until);
            return 0L;
        }
        return remaining;
    }

    public void grantTempInvuln(UUID uuid, long millis) {
        tempInvuln.put(uuid, System.currentTimeMillis() + millis);
    }

    public boolean hasTempInvuln(UUID uuid) {
        Long until = tempInvuln.get(uuid);
        if (until == null) {
            return false;
        }
        if (until <= System.currentTimeMillis()) {
            tempInvuln.remove(uuid, until);
            return false;
        }
        return true;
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
}
