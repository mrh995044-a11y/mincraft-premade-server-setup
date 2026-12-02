package gg.cybercraft.elementalsmp.data;

import gg.cybercraft.elementalsmp.model.Element;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class PlayerData {

    private final UUID uuid;
    private volatile @Nullable Element element;
    private volatile int level;
    private volatile int rerollTokens;
    private volatile long chosenAt;

    public PlayerData(UUID uuid, @Nullable Element element, int level, int rerollTokens, long chosenAt) {
        this.uuid = uuid;
        this.element = element;
        this.level = clampLevel(level);
        this.rerollTokens = Math.max(0, rerollTokens);
        this.chosenAt = chosenAt;
    }

    public static int clampLevel(int level) {
        return Math.max(1, Math.min(3, level));
    }

    public UUID getUuid() {
        return uuid;
    }

    public @Nullable Element getElement() {
        return element;
    }

    public void setElement(@Nullable Element element) {
        this.element = element;
        this.chosenAt = element != null ? System.currentTimeMillis() : 0L;
    }

    public boolean hasElement() {
        return element != null;
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = clampLevel(level);
    }

    public int getRerollTokens() {
        return rerollTokens;
    }

    public void setRerollTokens(int rerollTokens) {
        this.rerollTokens = Math.max(0, rerollTokens);
    }

    public long getChosenAt() {
        return chosenAt;
    }
}
