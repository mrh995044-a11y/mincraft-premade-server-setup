package gg.cybercraft.elementalsmp.manager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CooldownManager {

    private final Map<UUID, Long> expirations = new ConcurrentHashMap<>();

    public boolean isOnCooldown(UUID uuid) {
        return getRemainingMillis(uuid) > 0L;
    }

    public long getRemainingMillis(UUID uuid) {
        Long until = expirations.get(uuid);
        if (until == null) {
            return 0L;
        }
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0L) {
            expirations.remove(uuid, until);
            return 0L;
        }
        return remaining;
    }

    public void setCooldownSeconds(UUID uuid, double seconds) {
        if (seconds <= 0.0) {
            expirations.remove(uuid);
            return;
        }
        expirations.put(uuid, System.currentTimeMillis() + Math.round(seconds * 1000.0));
    }

    public void clear(UUID uuid) {
        expirations.remove(uuid);
    }
}
