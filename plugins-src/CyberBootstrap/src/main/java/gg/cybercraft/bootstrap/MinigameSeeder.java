package gg.cybercraft.bootstrap;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MinigameSeeder {

    private static final Set<String> IGNORED_WORLD_FILES = Set.of("uid.dat", "session.dat", "session.lock", "raids.dat");

    private final CyberBootstrapPlugin plugin;

    public MinigameSeeder(CyberBootstrapPlugin plugin) {
        this.plugin = plugin;
    }

    public void seedAndReload() {
        seedBedWarsArena();
        seedRealSkywarsMap();
    }

    private void seedBedWarsArena() {
        World bwWorld = Bukkit.getWorld("bedwars_arena1");
        if (bwWorld == null) {
            plugin.getLogger().warning("bedwars_arena1 world missing; skipping CyberBedWars arena seed.");
            return;
        }
        File bwDir = new File(plugin.getDataFolder().getParentFile(), "BedWars");
        File arenasDir = new File(bwDir, "arenas");
        if (!arenasDir.exists() && !arenasDir.mkdirs()) {
            plugin.getLogger().warning("Could not create plugins/BedWars/arenas directory.");
            return;
        }

        File arenaFile = new File(arenasDir, "CyberBedWars.yml");
        boolean changed = false;
        if (!arenaFile.exists() || arenaFile.length() == 0) {
            YamlConfiguration cfg = new YamlConfiguration();
            cfg.set("name", "CyberBedWars");
            cfg.set("pauseCountdown", 15);
            cfg.set("gameTime", 1800);
            cfg.set("postGameWaiting", 5);
            cfg.set("world", "bedwars_arena1");
            cfg.set("pos1", "-72;40;-72;0;0");
            cfg.set("pos2", "72;138;72;0;0");
            cfg.set("lobbyPos1", "-26;118;-26;0;0");
            cfg.set("lobbyPos2", "26;136;26;0;0");
            cfg.set("lobbySpawnWorld", "bedwars_arena1");
            cfg.set("lobbySpawn", "0.5;121.0;-18.5;0.0;0.0");
            cfg.set("specSpawn", "0.5;94.0;0.5;0.0;40.0");
            cfg.set("minPlayers", 2);
            cfg.set("arenaTime", "DAY");
            cfg.set("arenaWeather", "CLEAR");
            cfg.set("customPrefix", "&d&l[BedWars]");

            // 4 symmetrical teams (Red North, Blue South, Green East, Yellow West)
            setTeam(cfg, "Red", "RED", 2, "0;73;-43;0;0", "0.5;73.0;-46.5;0.0;0.0");
            setTeam(cfg, "Blue", "BLUE", 2, "0;73;43;0;0", "0.5;73.0;46.5;180.0;0.0");
            setTeam(cfg, "Green", "LIME", 2, "43;73;0;0;0", "46.5;73.0;0.5;90.0;0.0");
            setTeam(cfg, "Yellow", "YELLOW", 2, "-43;73;0;0;0", "-46.5;73.0;0.5;-90.0;0.0");

            // Spawners: 4 team forges (bronze + iron), 4 diagonal iron/resource islands, 4 center gold shrines
            List<Map<String, Object>> spawners = new ArrayList<>();
            spawners.add(spawner("0.5;73.0;-48.5;0;0", "bronze", "Red Forge", "Red", 1.0, 48));
            spawners.add(spawner("0.5;73.0;-48.5;0;0", "iron", "Red Iron", "Red", 1.0, 12));
            spawners.add(spawner("0.5;73.0;48.5;0;0", "bronze", "Blue Forge", "Blue", 1.0, 48));
            spawners.add(spawner("0.5;73.0;48.5;0;0", "iron", "Blue Iron", "Blue", 1.0, 12));
            spawners.add(spawner("48.5;73.0;0.5;0;0", "bronze", "Green Forge", "Green", 1.0, 48));
            spawners.add(spawner("48.5;73.0;0.5;0;0", "iron", "Green Iron", "Green", 1.0, 12));
            spawners.add(spawner("-48.5;73.0;0.5;0;0", "bronze", "Yellow Forge", "Yellow", 1.0, 48));
            spawners.add(spawner("-48.5;73.0;0.5;0;0", "iron", "Yellow Iron", "Yellow", 1.0, 12));

            for (int[] diag : new int[][]{{32, 32}, {-32, 32}, {-32, -32}, {32, -32}}) {
                spawners.add(spawner((diag[0] + 0.5) + ";73.0;" + (diag[1] + 0.5) + ";0;0",
                        "iron", "&b&lIRON CRYSTAL", null, 1.5, 8));
            }
            for (int[] mid : new int[][]{{0, -4}, {0, 4}, {-4, 0}, {4, 0}}) {
                spawners.add(spawner((mid[0] + 0.5) + ";73.0;" + (mid[1] + 0.5) + ";0;0",
                        "gold", "&6&lGOLD SHRINE", null, 1.5, 6));
            }
            cfg.set("spawners", spawners);

            // 8 Villager Shop locations (2 per team island)
            cfg.set("stores", List.of(
                    "-3.5;73.0;-45.5;-90.0;0.0",
                    "4.5;73.0;-45.5;90.0;0.0",
                    "4.5;73.0;45.5;90.0;0.0",
                    "-3.5;73.0;45.5;-90.0;0.0",
                    "45.5;73.0;-3.5;0.0;0.0",
                    "45.5;73.0;4.5;180.0;0.0",
                    "-45.5;73.0;4.5;180.0;0.0",
                    "-45.5;73.0;-3.5;0.0;0.0"
            ));

            try {
                cfg.save(arenaFile);
                changed = true;
            } catch (IOException ex) {
                plugin.getLogger().warning("Failed saving CyberBedWars.yml: " + ex.getMessage());
            }
        } else {
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(arenaFile);
            if (!"-26;118;-26;0;0".equals(cfg.getString("lobbyPos1", ""))) {
                cfg.set("lobbyPos1", "-26;118;-26;0;0");
                cfg.set("lobbyPos2", "26;136;26;0;0");
                cfg.set("lobbySpawn", "0.5;121.0;-18.5;0.0;0.0");
                try {
                    cfg.save(arenaFile);
                    changed = true;
                } catch (IOException ex) {
                    plugin.getLogger().warning("Failed upgrading CyberBedWars.yml lobby bounds: " + ex.getMessage());
                }
            }
        }

        if (changed && Bukkit.getPluginManager().isPluginEnabled("BedWars")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "bw reload");
            plugin.getLogger().info("Seeded CyberBedWars (4-team BedWars arena, huge 49x49 Sky Citadel) and reloaded BedWars.");
        }
    }

    private void seedRealSkywarsMap() {
        World swWorld = Bukkit.getWorld("skywars_arena1");
        if (swWorld == null) {
            plugin.getLogger().warning("skywars_arena1 world missing; skipping CyberSky seed.");
            return;
        }
        swWorld.save();

        File rswDir = new File(plugin.getDataFolder().getParentFile(), "RealSkywars");
        File mapsFile = new File(rswDir, "maps.yml");
        boolean needsHugeSpecUpgrade = mapsFile.exists()
                && YamlConfiguration.loadConfiguration(mapsFile).getDouble("skywars_arena1.Locations.Spectator.Y", 0.0) < 100.0;

        File mapsTemplateDir = new File(rswDir, "maps/skywars_arena1");
        if (!mapsTemplateDir.exists() || needsHugeSpecUpgrade) {
            File worldFolder = swWorld.getWorldFolder();
            try {
                copyWorldFolder(worldFolder, mapsTemplateDir);
                plugin.getLogger().info("Saved skywars_arena1 template snapshot to plugins/RealSkywars/maps/skywars_arena1.");
            } catch (IOException ex) {
                plugin.getLogger().warning("Failed snapshotting skywars_arena1 template: " + ex.getMessage());
            }
        }

        boolean changed = false;
        if (!mapsFile.exists() || !containsKey(mapsFile, "skywars_arena1") || needsHugeSpecUpgrade) {
            YamlConfiguration cfg = mapsFile.exists()
                    ? YamlConfiguration.loadConfiguration(mapsFile)
                    : new YamlConfiguration();

            String key = "skywars_arena1";
            cfg.set(key + ".world", "skywars_arena1");
            cfg.set(key + ".type", "DEFAULT");
            cfg.set(key + ".number-of-players", 8);
            cfg.set(key + ".Settings.GameType", "SOLO");
            cfg.set(key + ".Settings.DisplayName", "&b&lCyberSky");
            cfg.set(key + ".Settings.Spectator", true);
            cfg.set(key + ".Settings.Instant-End", true);
            cfg.set(key + ".Settings.Border", true);
            cfg.set(key + ".Settings.Ranked", false);
            cfg.set(key + ".Settings.Unregistered", false);

            cfg.set(key + ".Locations.Spectator.X", 0.5);
            cfg.set(key + ".Locations.Spectator.Y", 102.0);
            cfg.set(key + ".Locations.Spectator.Z", -18.5);
            cfg.set(key + ".Locations.Spectator.Yaw", 0.0);
            cfg.set(key + ".Locations.Spectator.Pitch", 0.0);

            cfg.set(key + ".World.Border.POS1-X", -58.0);
            cfg.set(key + ".World.Border.POS1-Y", 35.0);
            cfg.set(key + ".World.Border.POS1-Z", -58.0);
            cfg.set(key + ".World.Border.POS2-X", 58.0);
            cfg.set(key + ".World.Border.POS2-Y", 125.0);
            cfg.set(key + ".World.Border.POS2-Z", 58.0);

            int[][] islands = {
                    {0, -36}, {25, -25}, {36, 0}, {25, 25},
                    {0, 36}, {-25, 25}, {-36, 0}, {-25, -25}
            };
            String[] faces = {"SOUTH", "SOUTH", "WEST", "NORTH", "NORTH", "NORTH", "EAST", "SOUTH"};

            for (int i = 0; i < islands.length; i++) {
                String cPath = key + ".Locations.Cages." + i;
                cfg.set(cPath + ".X", islands[i][0]);
                cfg.set(cPath + ".Y", 81);
                cfg.set(cPath + ".Z", islands[i][1]);
            }

            int chestId = 0;
            for (int i = 0; i < islands.length; i++) {
                int ix = islands[i][0];
                int iz = islands[i][1];
                chestId = addChest(cfg, key, chestId, ix + 2, 74, iz, faces[i], "NORMAL");
                chestId = addChest(cfg, key, chestId, ix, 74, iz + 2, faces[i], "NORMAL");
            }
            chestId = addChest(cfg, key, chestId, 18, 73, 0, "WEST", "NORMAL");
            chestId = addChest(cfg, key, chestId, -18, 73, 0, "EAST", "NORMAL");
            chestId = addChest(cfg, key, chestId, 0, 73, 18, "NORTH", "NORMAL");
            chestId = addChest(cfg, key, chestId, 0, 73, -18, "SOUTH", "NORMAL");

            chestId = addChest(cfg, key, chestId, -4, 75, -4, "SOUTH", "MID");
            chestId = addChest(cfg, key, chestId, 4, 75, -4, "SOUTH", "MID");
            chestId = addChest(cfg, key, chestId, -4, 75, 4, "NORTH", "MID");
            addChest(cfg, key, chestId, 4, 75, 4, "NORTH", "MID");

            try {
                cfg.save(mapsFile);
                changed = true;
            } catch (IOException ex) {
                plugin.getLogger().warning("Failed saving RealSkywars maps.yml: " + ex.getMessage());
            }
        }

        if (changed && Bukkit.getPluginManager().isPluginEnabled("RealSkywars")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "rsw reload");
            plugin.getLogger().info("Seeded CyberSky (8-island Solo SkyWars map) and reloaded RealSkywars.");
        }
    }

    private void setTeam(YamlConfiguration cfg, String key, String color, int maxPlayers, String bed, String spawn) {
        String p = "teams." + key;
        cfg.set(p + ".color", color);
        cfg.set(p + ".isNewColor", true);
        cfg.set(p + ".actualName", key);
        cfg.set(p + ".maxPlayers", maxPlayers);
        cfg.set(p + ".bed", bed);
        cfg.set(p + ".spawn", spawn);
    }

    private Map<String, Object> spawner(String loc, String type, String customName, String team,
                                        double startLevel, int maxSpawned) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("location", loc);
        m.put("type", type);
        m.put("customName", customName);
        m.put("hologramEnabled", true);
        m.put("startLevel", startLevel);
        if (team != null) {
            m.put("team", team);
        }
        m.put("maxSpawnedResources", maxSpawned);
        return m;
    }

    private int addChest(YamlConfiguration cfg, String mapKey, int id, int x, int y, int z, String face, String type) {
        String p = mapKey + ".Chests." + id;
        cfg.set(p + ".LocationX", x);
        cfg.set(p + ".LocationY", y);
        cfg.set(p + ".LocationZ", z);
        cfg.set(p + ".Face", face);
        cfg.set(p + ".Type", type);
        return id + 1;
    }

    private boolean containsKey(File file, String key) {
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        return cfg.isConfigurationSection(key);
    }

    private void copyWorldFolder(File source, File target) throws IOException {
        if (IGNORED_WORLD_FILES.contains(source.getName())) {
            return;
        }
        if (source.isDirectory()) {
            if (!target.exists() && !target.mkdirs()) {
                throw new IOException("Unable to create directory: " + target);
            }
            String[] children = source.list();
            if (children != null) {
                for (String child : children) {
                    copyWorldFolder(new File(source, child), new File(target, child));
                }
            }
            return;
        }
        try (InputStream in = Files.newInputStream(source.toPath());
             OutputStream out = Files.newOutputStream(target.toPath())) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        } catch (IOException ex) {
            plugin.getLogger().fine("Skipped locked file during world copy (" + source.getName() + "): " + ex.getMessage());
        }
    }
}
