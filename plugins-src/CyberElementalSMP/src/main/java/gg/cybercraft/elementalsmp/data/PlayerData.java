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
    private volatile int level; // Elemental Core Tier: 1..3
    private volatile int ascensionPower; // 0..5 Elemental Ascension Power
    private volatile int rerollTokens;
    private volatile long chosenAt;
    private volatile int kills;
    private volatile int deaths;
    private volatile boolean receivedCodex;
    private volatile boolean graceInitialized;
    private volatile long graceUntilMillis;
    private volatile int questMobKills;
    private volatile int questOresMined;
    private volatile int questSkillCasts;
    private volatile boolean questMobClaimed;
    private volatile boolean questOreClaimed;
    private volatile boolean questCastClaimed;
    private final Set<Element> unlockedElements = Collections.synchronizedSet(EnumSet.noneOf(Element.class));
    private final Set<Element> masteredElements = Collections.synchronizedSet(EnumSet.noneOf(Element.class));

    private volatile double mana = 100.0;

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

    public void setLevel(int level) {
        this.level = clampLevel(level);
        if (this.level == 3 && this.element != null) {
            masteredElements.add(this.element);
        }
    }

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

    public boolean isGraceInitialized() { return graceInitialized; }
    public void setGraceInitialized(boolean graceInitialized) { this.graceInitialized = graceInitialized; }

    public long getGraceUntilMillis() { return graceUntilMillis; }
    public void setGraceUntilMillis(long graceUntilMillis) { this.graceUntilMillis = Math.max(0L, graceUntilMillis); }
    public long getRemainingGraceMillis() {
        long rem = graceUntilMillis - System.currentTimeMillis();
        return Math.max(0L, rem);
    }

    public boolean hasUnlocked(Element el) {
        if (el == null) return false;
        if (!el.isMythic()) {
            return true;
        }
        return unlockedElements.contains(el);
    }

    public void unlockElement(Element el) {
        if (el != null && el.isMythic()) {
            unlockedElements.add(el);
        }
    }

    public Set<Element> getUnlockedElements() {
        synchronized (unlockedElements) {
            return unlockedElements.isEmpty() ? EnumSet.noneOf(Element.class) : EnumSet.copyOf(unlockedElements);
        }
    }

    public void markMastered(Element el) {
        if (el != null) {
            masteredElements.add(el);
        }
    }

    public Set<Element> getMasteredElements() {
        synchronized (masteredElements) {
            return masteredElements.isEmpty() ? EnumSet.noneOf(Element.class) : EnumSet.copyOf(masteredElements);
        }
    }

    public int getQuestMobKills() { return questMobKills; }
    public void setQuestMobKills(int v) { this.questMobKills = Math.max(0, v); }
    public void incrementQuestMobKills() { this.questMobKills++; }

    public int getQuestOresMined() { return questOresMined; }
    public void setQuestOresMined(int v) { this.questOresMined = Math.max(0, v); }
    public void incrementQuestOresMined() { this.questOresMined++; }

    public int getQuestSkillCasts() { return questSkillCasts; }
    public void setQuestSkillCasts(int v) { this.questSkillCasts = Math.max(0, v); }
    public void incrementQuestSkillCasts() { this.questSkillCasts++; }

    public boolean isQuestMobClaimed() { return questMobClaimed; }
    public void setQuestMobClaimed(boolean v) { this.questMobClaimed = v; }

    public boolean isQuestOreClaimed() { return questOreClaimed; }
    public void setQuestOreClaimed(boolean v) { this.questOreClaimed = v; }

    public boolean isQuestCastClaimed() { return questCastClaimed; }
    public void setQuestCastClaimed(boolean v) { this.questCastClaimed = v; }

    public double getMana() { return mana; }
    public void setMana(double mana) { this.mana = Math.max(0.0, mana); }

    public int getAscensionPower() { return ascensionPower; }
    public void setAscensionPower(int power) { this.ascensionPower = Math.max(0, Math.min(5, power)); }
    public void addAscensionPower(int delta) { setAscensionPower(this.ascensionPower + delta); }
    public boolean isPhaseTwoAwakened() { return ascensionPower >= 3 || level >= 3; }
}
