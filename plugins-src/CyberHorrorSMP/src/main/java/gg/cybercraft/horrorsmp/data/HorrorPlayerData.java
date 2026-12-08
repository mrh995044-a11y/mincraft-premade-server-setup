package gg.cybercraft.horrorsmp.data;

import java.util.UUID;

public final class HorrorPlayerData {

    private final UUID uuid;
    private double sanity = 100.0;
    private int cursedTokens = 10;
    private int stalkersSlain = 0;
    private int bloodMoonsSurvived = 0;
    private int questStage = 0;
    private int questProgress = 0;
    private long lastMoveMillis = System.currentTimeMillis();
    private long lastZeroSanitySummonAt = 0L;
    private double lastX;
    private double lastY;
    private double lastZ;

    public HorrorPlayerData(UUID uuid) {
        this.uuid = uuid;
    }

    public UUID getUuid() { return uuid; }
    public double getSanity() { return sanity; }
    public void setSanity(double sanity) { this.sanity = Math.max(0.0, Math.min(100.0, sanity)); }
    public void addSanity(double delta) { setSanity(this.sanity + delta); }

    public long getLastZeroSanitySummonAt() { return lastZeroSanitySummonAt; }
    public void setLastZeroSanitySummonAt(long lastZeroSanitySummonAt) { this.lastZeroSanitySummonAt = lastZeroSanitySummonAt; }

    public int getCursedTokens() { return cursedTokens; }
    public void setCursedTokens(int cursedTokens) { this.cursedTokens = Math.max(0, cursedTokens); }
    public void addTokens(int delta) { this.cursedTokens = Math.max(0, this.cursedTokens + delta); }

    public int getStalkersSlain() { return stalkersSlain; }
    public void setStalkersSlain(int stalkersSlain) { this.stalkersSlain = Math.max(0, stalkersSlain); }

    public int getBloodMoonsSurvived() { return bloodMoonsSurvived; }
    public void setBloodMoonsSurvived(int bloodMoonsSurvived) { this.bloodMoonsSurvived = Math.max(0, bloodMoonsSurvived); }

    public int getQuestStage() { return questStage; }
    public void setQuestStage(int questStage) { this.questStage = Math.max(0, questStage); }

    public int getQuestProgress() { return questProgress; }
    public void setQuestProgress(int questProgress) { this.questProgress = Math.max(0, questProgress); }

    public int getQuestTarget() {
        return switch (questStage % 3) {
            case 0 -> 5;  // Slay 5 hostile monsters in Horror SMP
            case 1 -> 2;  // Slay 2 Shadow Stalkers
            default -> 1; // Survive 1 Blood Moon
        };
    }

    public String getQuestDescription() {
        return switch (questStage % 3) {
            case 0 -> "Slay " + getQuestTarget() + " Night Creatures in Horror SMP";
            case 1 -> "Banish " + getQuestTarget() + " Shadow Stalkers";
            default -> "Survive a Blood Moon Night";
        };
    }

    public int getQuestReward() {
        return switch (questStage % 3) {
            case 0 -> 15;
            case 1 -> 30;
            default -> 45;
        };
    }

    public boolean recordMovement(double x, double y, double z) {
        double d2 = (x - lastX) * (x - lastX) + (y - lastY) * (y - lastY) + (z - lastZ) * (z - lastZ);
        if (d2 > 0.04) {
            lastX = x;
            lastY = y;
            lastZ = z;
            lastMoveMillis = System.currentTimeMillis();
            return true;
        }
        return false;
    }

    public long getIdleMillis() {
        return System.currentTimeMillis() - lastMoveMillis;
    }
}
