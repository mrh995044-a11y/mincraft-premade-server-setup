package gg.cybercraft.godsmp.data;

import gg.cybercraft.godsmp.GodSmpPlugin;
import gg.cybercraft.godsmp.model.GodPower;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class GodDataManager {

    private final GodSmpPlugin plugin;
    private final File file;
    private final Map<UUID, GodPlayerData> cache = new ConcurrentHashMap<>();

    public GodDataManager(GodSmpPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    public void load() {
        cache.clear();
        if (!file.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = yaml.getConfigurationSection("players");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                ConfigurationSection p = sec.getConfigurationSection(key);
                if (p == null) continue;
                GodPlayerData data = new GodPlayerData(uuid);
                for (String raw : p.getStringList("unlocked")) {
                    GodPower gp = GodPower.fromString(raw);
                    if (gp != null) data.unlock(gp);
                }
                data.setActivePower(GodPower.fromString(p.getString("active")));
                try {
                    data.setQuality(GodPlayerData.Quality.valueOf(p.getString("quality", "MEDIUM")));
                } catch (IllegalArgumentException ignored) { }
                data.setRealityBiome(GodPlayerData.RealityBiomeChoice.fromString(p.getString("reality-biome", "CHERRY_GROVE")));
                data.setHudEnabled(p.getBoolean("hud-enabled", true));
                data.setCelestialSkyDarken(p.getBoolean("sky-darken", true));
                data.setOpAllUnlocked(p.getBoolean("op-unlocked", false));
                cache.put(uuid, data);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    public synchronized void saveSync() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, GodPlayerData> e : cache.entrySet()) {
            String base = "players." + e.getKey();
            GodPlayerData d = e.getValue();
            List<String> unlocked = new ArrayList<>();
            synchronized (d.getUnlockedPowers()) {
                for (GodPower gp : d.getUnlockedPowers()) unlocked.add(gp.name());
            }
            yaml.set(base + ".unlocked", unlocked);
            yaml.set(base + ".active", d.getActivePower() != null ? d.getActivePower().name() : null);
            yaml.set(base + ".quality", d.getQuality().name());
            yaml.set(base + ".reality-biome", d.getRealityBiome().name());
            yaml.set(base + ".hud-enabled", d.isHudEnabled());
            yaml.set(base + ".sky-darken", d.isCelestialSkyDarken());
            yaml.set(base + ".op-unlocked", d.isOpAllUnlocked());
        }
        try {
            if (file.getParentFile() != null) file.getParentFile().mkdirs();
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save CyberGodSMP players.yml: " + ex.getMessage());
        }
    }

    public void saveAsync() {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, this::saveSync);
    }

    public GodPlayerData getOrCreate(UUID uuid) {
        return cache.computeIfAbsent(uuid, id -> {
            GodPlayerData d = new GodPlayerData(id);
            d.unlock(GodPower.CELESTIAL);
            d.setActivePower(GodPower.CELESTIAL);
            return d;
        });
    }
}
