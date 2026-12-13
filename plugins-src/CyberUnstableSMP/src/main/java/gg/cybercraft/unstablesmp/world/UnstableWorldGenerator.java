package gg.cybercraft.unstablesmp.world;

import org.bukkit.Material;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Random;

/**
 * Generates 4 Unstable SMP realms using pure Paper 1.21.11 ChunkGenerator API:
 * - shattered: Amplified Shattered Overworld (spires, canyons, floating amethyst/obsidian islands)
 * - great_sea: Deep Great Sea ocean with vibrant coral reefs, prismarine ruins & tropical islands
 * - farlands: Iconic Far Lands striped cliffs, glitch sky platforms & crystal monoliths
 * - underworld: Cavernous Underworld under an obsidian canopy with soul-fire stalactites & lava seas
 */
public final class UnstableWorldGenerator extends ChunkGenerator {

    public enum RealmStyle {
        SHATTERED,
        GREAT_SEA,
        FARLANDS,
        UNDERWORLD;

        public static RealmStyle fromId(String id) {
            if (id == null) return SHATTERED;
            String low = id.toLowerCase(Locale.ROOT);
            if (low.contains("great_sea") || low.contains("sea")) return GREAT_SEA;
            if (low.contains("farlands") || low.contains("far")) return FARLANDS;
            if (low.contains("underworld") || low.contains("under")) return UNDERWORLD;
            return SHATTERED;
        }
    }

    private final RealmStyle style;

    public UnstableWorldGenerator(RealmStyle style) {
        this.style = style;
    }

    @Override
    public void generateNoise(@NotNull WorldInfo worldInfo, @NotNull Random random,
                              int chunkX, int chunkZ, @NotNull ChunkData chunk) {
        long seed = worldInfo.getSeed();
        SimplexOctaveGenerator baseNoise = new SimplexOctaveGenerator(seed, 4);
        baseNoise.setScale(0.012);
        SimplexOctaveGenerator detailNoise = new SimplexOctaveGenerator(seed + 1337L, 3);
        detailNoise.setScale(0.045);

        int minY = worldInfo.getMinHeight();
        for (int x = 0; x < 16; x++) {
            int wx = (chunkX << 4) + x;
            for (int z = 0; z < 16; z++) {
                int wz = (chunkZ << 4) + z;
                chunk.setBlock(x, minY, z, Material.BEDROCK);

                switch (style) {
                    case SHATTERED -> generateShatteredColumn(chunk, random, baseNoise, detailNoise, minY, x, z, wx, wz);
                    case GREAT_SEA -> generateGreatSeaColumn(chunk, random, baseNoise, detailNoise, minY, x, z, wx, wz);
                    case FARLANDS -> generateFarlandsColumn(chunk, random, baseNoise, detailNoise, minY, x, z, wx, wz);
                    case UNDERWORLD -> generateUnderworldColumn(chunk, random, baseNoise, detailNoise, minY, x, z, wx, wz);
                }
            }
        }
    }

    private void generateShatteredColumn(ChunkData chunk, Random rng, SimplexOctaveGenerator base,
                                         SimplexOctaveGenerator detail, int minY, int x, int z, int wx, int wz) {
        double n = base.noise(wx, wz, 0.55, 0.5, true);
        double d = detail.noise(wx, wz, 0.5, 0.5, true);
        double ridge = Math.pow(Math.max(0.0, 1.0 - Math.abs(n)), 2.2);
        int topY = (int) Math.round(66 + n * 28 + ridge * 62 + d * 12);
        topY = Math.max(minY + 12, Math.min(182, topY));

        if (topY > minY + 1) {
            int deepTop = Math.min(topY - 3, 8);
            if (deepTop > minY + 1) chunk.setRegion(x, minY + 1, z, x + 1, deepTop, z + 1, Material.DEEPSLATE);
            if (topY - 3 > Math.max(minY + 1, deepTop)) {
                chunk.setRegion(x, Math.max(minY + 1, deepTop), z, x + 1, topY - 3, z + 1, Material.STONE);
            }
        }

        if (topY > 122) {
            chunk.setRegion(x, topY - 3, z, x + 1, topY, z + 1, Material.DEEPSLATE_BRICKS);
            chunk.setBlock(x, topY, z, topY > 138 ? Material.SNOW_BLOCK : Material.MOSS_BLOCK);
            if (rng.nextInt(38) == 0 && Math.abs(wx) > 35) {
                chunk.setBlock(x, topY + 1, z, Material.AMETHYST_CLUSTER);
            }
        } else if (topY < 58) {
            chunk.setRegion(x, Math.max(minY + 1, topY - 2), z, x + 1, topY + 1, z + 1, Material.SAND);
            if (topY < 62) chunk.setRegion(x, topY + 1, z, x + 1, 63, z + 1, Material.WATER);
        } else {
            chunk.setRegion(x, topY - 3, z, x + 1, topY, z + 1, Material.DIRT);
            chunk.setBlock(x, topY, z, Material.GRASS_BLOCK);
            if (rng.nextInt(40) == 0 && Math.abs(wx) > 35) {
                placeMiniTree(chunk, x, topY + 1, z, Material.OAK_LOG, Material.OAK_LEAVES);
            }
        }

        // Floating unstable sky islands & crystal outcrops above valleys
        double sky = detail.noise(wx * 0.36, wz * 0.36, 0.5, 0.5, true);
        if (sky > 0.62 && topY < 108) {
            int fy = 128 + (int) Math.round((sky - 0.62) * 48);
            chunk.setBlock(x, fy - 2, z, Material.CRYING_OBSIDIAN);
            chunk.setBlock(x, fy - 1, z, Material.AMETHYST_BLOCK);
            chunk.setBlock(x, fy, z, Material.MOSS_BLOCK);
            if (sky > 0.72 && rng.nextInt(6) == 0) {
                chunk.setBlock(x, fy + 1, z, Material.LANTERN);
            }
        }
        sprinkleOres(chunk, rng, minY, topY - 4, x, z, false);
    }

    private void generateGreatSeaColumn(ChunkData chunk, Random rng, SimplexOctaveGenerator base,
                                        SimplexOctaveGenerator detail, int minY, int x, int z, int wx, int wz) {
        double n = base.noise(wx, wz, 0.5, 0.5, true);
        double d = detail.noise(wx, wz, 0.5, 0.5, true);
        int floorY = (int) Math.round(44 + n * 24 + d * 8);
        floorY = Math.max(minY + 8, Math.min(94, floorY));

        chunk.setRegion(x, minY + 1, z, x + 1, Math.min(floorY, 6), z + 1, Material.DEEPSLATE);
        if (floorY > 6) chunk.setRegion(x, 6, z, x + 1, floorY - 2, z + 1, Material.STONE);

        if (floorY >= 64) {
            chunk.setRegion(x, floorY - 2, z, x + 1, floorY, z + 1, floorY <= 65 ? Material.SAND : Material.DIRT);
            chunk.setBlock(x, floorY, z, floorY <= 65 ? Material.SAND : Material.GRASS_BLOCK);
            if (floorY > 66 && rng.nextInt(24) == 0 && Math.abs(wx) > 35) {
                placeMiniTree(chunk, x, floorY + 1, z, Material.JUNGLE_LOG, Material.JUNGLE_LEAVES);
            }
        } else {
            boolean prismarineZone = n > 0.14;
            chunk.setRegion(x, Math.max(minY + 1, floorY - 2), z, x + 1, floorY + 1, z + 1,
                    prismarineZone ? Material.PRISMARINE_BRICKS : Material.SAND);
            chunk.setRegion(x, floorY + 1, z, x + 1, 64, z + 1, Material.WATER);

            if (floorY > 47 && floorY < 59 && d > 0.25 && rng.nextInt(5) == 0) {
                Material[] corals = {
                        Material.BRAIN_CORAL_BLOCK, Material.TUBE_CORAL_BLOCK,
                        Material.FIRE_CORAL_BLOCK, Material.HORN_CORAL_BLOCK
                };
                int h = 1 + rng.nextInt(3);
                Material coral = corals[Math.floorMod(wx + wz, corals.length)];
                for (int dy = 1; dy <= h && floorY + dy < 63; dy++) {
                    chunk.setBlock(x, floorY + dy, z, coral);
                }
            } else if (prismarineZone && rng.nextInt(24) == 0) {
                chunk.setBlock(x, floorY + 1, z, Material.SEA_LANTERN);
            }
        }
        sprinkleOres(chunk, rng, minY, floorY - 4, x, z, false);
    }

    private void generateFarlandsColumn(ChunkData chunk, Random rng, SimplexOctaveGenerator base,
                                        SimplexOctaveGenerator detail, int minY, int x, int z, int wx, int wz) {
        double stripe = Math.sin(wx * 0.22) * Math.cos(wz * 0.22);
        double macro = base.noise(wx * 0.65, wz * 0.65, 0.5, 0.5, true);
        int topY = (int) Math.round(78 + stripe * 44 + macro * 26);
        if (((wx >> 3) + (wz >> 3)) % 5 == 0 && Math.abs(detail.noise(wx, wz, 0.5, 0.5, true)) > 0.24) {
            topY = Math.min(160, topY + 28);
        }
        topY = Math.max(minY + 10, Math.min(168, topY));

        chunk.setRegion(x, minY + 1, z, x + 1, Math.min(topY, 6), z + 1, Material.DEEPSLATE);
        if (topY > 6) chunk.setRegion(x, 6, z, x + 1, topY - 2, z + 1, Material.STONE);
        chunk.setRegion(x, topY - 2, z, x + 1, topY, z + 1, Material.TERRACOTTA);

        int band = Math.floorMod((wx + wz) >> 3, 5);
        Material cap = switch (band) {
            case 0 -> Material.CHERRY_LEAVES;
            case 1 -> Material.GRASS_BLOCK;
            case 2 -> Material.AMETHYST_BLOCK;
            case 3 -> Material.CRYING_OBSIDIAN;
            default -> Material.MYCELIUM;
        };
        chunk.setBlock(x, topY, z, cap);
        boolean outsideSpawn = Math.abs(wx) > 42 || Math.abs(wz) > 42;
        if (cap == Material.GRASS_BLOCK && rng.nextInt(36) == 0 && outsideSpawn) {
            placeMiniTree(chunk, x, topY + 1, z, Material.CHERRY_LOG, Material.CHERRY_LEAVES);
        }
        // High glitched sky ribbons
        if (stripe > 0.78 && topY < 130 && outsideSpawn) {
            chunk.setBlock(x, 144, z, Material.MAGENTA_STAINED_GLASS);
            chunk.setBlock(x, 145, z, Material.AMETHYST_BLOCK);
        }
        sprinkleOres(chunk, rng, minY, topY - 4, x, z, false);
    }

    private void generateUnderworldColumn(ChunkData chunk, Random rng, SimplexOctaveGenerator base,
                                          SimplexOctaveGenerator detail, int minY, int x, int z, int wx, int wz) {
        double n = base.noise(wx, wz, 0.5, 0.5, true);
        double d = detail.noise(wx, wz, 0.5, 0.5, true);
        int floorY = (int) Math.round(36 + n * 24 + d * 10);
        floorY = Math.max(minY + 6, Math.min(84, floorY));

        chunk.setRegion(x, minY + 1, z, x + 1, floorY, z + 1, Material.BLACKSTONE);
        if (floorY < 28) {
            chunk.setRegion(x, floorY + 1, z, x + 1, 29, z + 1, Material.LAVA);
        } else {
            chunk.setBlock(x, floorY, z, n > 0.25 ? Material.CRIMSON_NYLIUM : (n < -0.25 ? Material.SOUL_SOIL : Material.BASALT));
            if (n > 0.34 && rng.nextInt(24) == 0) {
                chunk.setBlock(x, floorY + 1, z, Material.SHROOMLIGHT);
            } else if (n < -0.35 && rng.nextInt(26) == 0) {
                chunk.setBlock(x, floorY + 1, z, Material.SOUL_LANTERN);
            }
        }
        // Obsidian Underworld canopy ceiling + hanging stalactites
        int ceilY = 148 + (int) Math.round(d * 5);
        chunk.setRegion(x, ceilY, z, x + 1, ceilY + 5, z + 1, Material.OBSIDIAN);
        if (d > 0.45) {
            int stalLen = 4 + (int) Math.round((d - 0.45) * 20);
            chunk.setRegion(x, ceilY - stalLen, z, x + 1, ceilY - 1, z + 1, Material.BLACKSTONE);
            if (rng.nextInt(8) == 0) {
                chunk.setBlock(x, ceilY - stalLen - 1, z, Material.SOUL_LANTERN);
            }
        } else if (rng.nextInt(45) == 0) {
            chunk.setBlock(x, ceilY - 1, z, Material.GLOWSTONE);
        }
        sprinkleOres(chunk, rng, minY, floorY - 3, x, z, true);
    }

    private void placeMiniTree(ChunkData chunk, int x, int baseY, int z, Material log, Material leaves) {
        if (x < 1 || x > 14 || z < 1 || z > 14) return;
        for (int dy = 0; dy < 4; dy++) chunk.setBlock(x, baseY + dy, z, log);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                chunk.setBlock(x + dx, baseY + 3, z + dz, leaves);
                if (dx == 0 || dz == 0) chunk.setBlock(x + dx, baseY + 4, z + dz, leaves);
            }
        }
    }

    private void sprinkleOres(ChunkData chunk, Random rng, int minY, int maxY, int x, int z, boolean underworld) {
        if (maxY <= minY + 3) return;
        for (int i = 0; i < 3; i++) {
            int y = minY + 2 + rng.nextInt(Math.max(1, maxY - minY - 2));
            if (underworld) {
                if (rng.nextInt(12) == 0) chunk.setBlock(x, y, z, Material.ANCIENT_DEBRIS);
                else if (rng.nextInt(4) == 0) chunk.setBlock(x, y, z, Material.NETHER_GOLD_ORE);
            } else {
                int roll = rng.nextInt(22);
                if (roll == 0 && y < 24) chunk.setBlock(x, y, z, Material.DEEPSLATE_DIAMOND_ORE);
                else if (roll <= 2) chunk.setBlock(x, y, z, Material.IRON_ORE);
                else if (roll == 3 && y < 40) chunk.setBlock(x, y, z, Material.GOLD_ORE);
                else if (roll == 4) chunk.setBlock(x, y, z, Material.COAL_ORE);
            }
        }
    }

    @Override public boolean shouldGenerateNoise() { return false; }
    @Override public boolean shouldGenerateSurface() { return false; }
    @Override public boolean shouldGenerateCaves() { return true; }
    @Override public boolean shouldGenerateDecorations() { return true; }
    @Override public boolean shouldGenerateMobs() { return true; }
    @Override public boolean shouldGenerateStructures() { return false; }
}
