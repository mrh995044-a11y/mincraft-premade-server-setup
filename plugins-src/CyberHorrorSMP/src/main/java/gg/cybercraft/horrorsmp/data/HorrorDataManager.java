package gg.cybercraft.horrorsmp.data;

import gg.cybercraft.horrorsmp.HorrorSmpPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HorrorDataManager {

    private final HorrorSmpPlugin plugin;
    private final File file;
    private final Map<UUID, HorrorPlayerData> players = new ConcurrentHashMap<>();

    public HorrorDataManager(HorrorSmpPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    public HorrorPlayerData getOrCreate(UUID uuid) {
        return players.computeIfAbsent(uuid, HorrorPlayerData::new);
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = cfg.getConfigurationSection("players");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                HorrorPlayerData d = new HorrorPlayerData(uuid);
                d.setSanity(sec.getDouble(key + ".sanity", 100.0));
                d.setCursedTokens(sec.getInt(key + ".tokens", 10));
                d.setStalkersSlain(sec.getInt(key + ".stalkers", 0));
                d.setBloodMoonsSurvived(sec.getInt(key + ".bloodmoons", 0));
                d.setQuestStage(sec.getInt(key + ".quest-stage", 0));
                d.setQuestProgress(sec.getInt(key + ".quest-progress", 0));
                players.put(uuid, d);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    public void saveSync() {
        if (!plugin.getDataFolder().exists()) {
            //noinspection ResultOfMethodCallIgnored
            plugin.getDataFolder().mkdirs();
        }
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, HorrorPlayerData> e : players.entrySet()) {
            String base = "players." + e.getKey();
            HorrorPlayerData d = e.getValue();
            cfg.set(base + ".sanity", d.getSanity());
            cfg.set(base + ".tokens", d.getCursedTokens());
            cfg.set(base + ".stalkers", d.getStalkersSlain());
            cfg.set(base + ".bloodmoons", d.getBloodMoonsSurvived());
            cfg.set(base + ".quest-stage", d.getQuestStage());
            cfg.set(base + ".quest-progress", d.getQuestProgress());
        }
        try {
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save horror players.yml: " + ex.getMessage());
        }
    }
}
