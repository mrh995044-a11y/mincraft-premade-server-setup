package gg.cybercraft.elementalsmp.data;

import gg.cybercraft.elementalsmp.model.Element;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

public final class PlayerData {

    private final UUID uuid;
    private volatile @Nullable Element element;
    private volatile int level;
    private volatile int rerollTokens;
    private volatile long chosenAt;
    private volatile int kills;
    private volatile int deaths;
    private volatile boolean receivedCodex;
    private final Set<Element> unlockedElements = Collections.synchronizedSet(EnumSet.noneOf(Element.class));

    // Runtime transient state (reset safely on death / reconnect)
    private volatile double mana = 100.0;
    private volatile int meleeHitCounter = 0;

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

    public UUID getUuid() { return uuid; }
    public @Nullable Element getElement() { return element; }

    public void setElement(@Nullable Element element) {
        this.element = element;
        this.chosenAt = element != null ? System.currentTimeMillis() : 0L;
    }

    public boolean hasElement() { return element != null; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = clampLevel(level); }

    public int getRerollTokens() { return rerollTokens; }
    public void setRerollTokens(int rerollTokens) { this.rerollTokens = Math.max(0, rerollTokens); }

    public long getChosenAt() { return chosenAt; }

    public int getKills() { return kills; }
    public void setKills(int kills) { this.kills = Math.max(0, kills); }
    public void incrementKills() { this.kills++; }

    public int getDeaths() { return deaths; }
    public void setDeaths(int deaths) { this.deaths = Math.max(0, deaths); }
    public void incrementDeaths() { this.deaths++; }

    public boolean hasReceivedCodex() { return receivedCodex; }
    public void setReceivedCodex(boolean receivedCodex) { this.receivedCodex = receivedCodex; }

    public boolean hasUnlocked(Element el) {
        if (!el.isRare()) {
            return true;
        }
        return unlockedElements.contains(el);
    }

    public void unlockElement(Element el) {
        if (el != null && el.isRare()) {
            unlockedElements.add(el);
        }
    }

    public Set<Element> getUnlockedElements() {
        synchronized (unlockedElements) {
            return EnumSet.copyOf(unlockedElements);
        }
    }

    public double getMana() { return mana; }
    public void setMana(double mana) { this.mana = Math.max(0.0, mana); }

    public int nextMeleeHit() {
        meleeHitCounter = (meleeHitCounter + 1) % 1200;
        return meleeHitCounter;
    }
}
