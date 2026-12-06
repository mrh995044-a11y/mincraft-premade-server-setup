package gg.cybercraft.elementalsmp.data;

import gg.cybercraft.elementalsmp.model.Element;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class PlayerDataManager {

    private final JavaPlugin plugin;
    private final File file;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();
    private final Object saveLock = new Object();

    public PlayerDataManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    public void load() {
        if (!file.exists()) {
            plugin.saveResource("players.yml", false);
        }
        cache.clear();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection playersSection = yaml.getConfigurationSection("players");
        if (playersSection == null) {
            return;
        }
        for (String key : playersSection.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                ConfigurationSection entry = playersSection.getConfigurationSection(key);
                if (entry == null) {
                    continue;
                }
                Element element = Element.fromString(entry.getString("element"));
                int level = entry.getInt("level", 1);
                int tokens = entry.getInt("reroll-tokens", 0);
                long chosenAt = entry.getLong("chosen-at", 0L);
                PlayerData data = new PlayerData(uuid, element, level, tokens, chosenAt);
                data.setAscensionPower(entry.getInt("ascension-power", 0));
                data.setKills(entry.getInt("kills", 0));
                data.setDeaths(entry.getInt("deaths", 0));
                data.setReceivedCodex(entry.getBoolean("received-codex", false));
                data.setGraceInitialized(entry.getBoolean("grace-initialized", false));
                data.setGraceUntilMillis(entry.getLong("grace-until", 0L));
                data.setQuestMobKills(entry.getInt("quest-mobs", 0));
                data.setQuestOresMined(entry.getInt("quest-ores", 0));
                data.setQuestSkillCasts(entry.getInt("quest-casts", 0));
                data.setQuestMobClaimed(entry.getBoolean("quest-mob-claimed", false));
                data.setQuestOreClaimed(entry.getBoolean("quest-ore-claimed", false));
                data.setQuestCastClaimed(entry.getBoolean("quest-cast-claimed", false));
                for (String uRaw : entry.getStringList("unlocked")) {
                    Element unlocked = Element.fromString(uRaw);
                    if (unlocked != null) {
                        data.unlockElement(unlocked);
                    }
                }
                for (String mRaw : entry.getStringList("mastered")) {
                    Element mastered = Element.fromString(mRaw);
                    if (mastered != null) {
                        data.markMastered(mastered);
                    }
                }
                cache.put(uuid, data);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Skipping invalid UUID in players.yml: " + key);
            }
        }
        plugin.getLogger().info("Loaded " + cache.size() + " player records from players.yml");
    }

    public PlayerData getOrCreate(UUID uuid) {
        return cache.computeIfAbsent(uuid, id -> new PlayerData(id, null, 1, 0, 0L));
    }

    public @Nullable UUID findShadowHolderExcept(UUID requester) {
        for (PlayerData d : cache.values()) {
            if (!d.getUuid().equals(requester) && d.getElement() == Element.SHADOW) {
                return d.getUuid();
            }
        }
        return null;
    }

    public void saveAsync() {
        if (!plugin.isEnabled()) {
            saveSync();
            return;
        }
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, this::saveSync);
    }

    public void saveSync() {
        synchronized (saveLock) {
            YamlConfiguration yaml = new YamlConfiguration();
            for (Map.Entry<UUID, PlayerData> entry : cache.entrySet()) {
                PlayerData data = entry.getValue();
                String base = "players." + entry.getKey();
                yaml.set(base + ".element", data.getElement() != null ? data.getElement().name() : "NONE");
                yaml.set(base + ".level", data.getLevel());
                yaml.set(base + ".ascension-power", data.getAscensionPower());
                yaml.set(base + ".reroll-tokens", data.getRerollTokens());
                yaml.set(base + ".chosen-at", data.getChosenAt());
                yaml.set(base + ".kills", data.getKills());
                yaml.set(base + ".deaths", data.getDeaths());
                yaml.set(base + ".received-codex", data.hasReceivedCodex());
                yaml.set(base + ".grace-initialized", data.isGraceInitialized());
                yaml.set(base + ".grace-until", data.getGraceUntilMillis());
                yaml.set(base + ".quest-mobs", data.getQuestMobKills());
                yaml.set(base + ".quest-ores", data.getQuestOresMined());
                yaml.set(base + ".quest-casts", data.getQuestSkillCasts());
                yaml.set(base + ".quest-mob-claimed", data.isQuestMobClaimed());
                yaml.set(base + ".quest-ore-claimed", data.isQuestOreClaimed());
                yaml.set(base + ".quest-cast-claimed", data.isQuestCastClaimed());
                List<String> unlockedNames = new ArrayList<>();
                for (Element u : data.getUnlockedElements()) {
                    unlockedNames.add(u.name());
                }
                yaml.set(base + ".unlocked", unlockedNames);
                List<String> masteredNames = new ArrayList<>();
                for (Element m : data.getMasteredElements()) {
                    masteredNames.add(m.name());
                }
                yaml.set(base + ".mastered", masteredNames);
            }
            try {
                yaml.save(file);
            } catch (IOException ex) {
                plugin.getLogger().log(Level.SEVERE, "Could not save players.yml", ex);
            }
        }
    }
}
