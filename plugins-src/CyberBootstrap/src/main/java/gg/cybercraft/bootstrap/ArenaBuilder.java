package gg.cybercraft.bootstrap;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ArenaBuilder {

    public record BlockOp(String worldName, int x1, int y1, int z1,
                          int x2, int y2, int z2, Material material) {
        public long volume() {
            return (long) (Math.abs(x2 - x1) + 1)
                    * (Math.abs(y2 - y1) + 1)
                    * (Math.abs(z2 - z1) + 1);
        }
    }

    private final CyberBootstrapPlugin plugin;

    public ArenaBuilder(CyberBootstrapPlugin plugin) {
        this.plugin = plugin;
    }

    public void buildCyberLobbyHub(World world) {
        if (world == null) {
            return;
        }

        // Clear generous air volume above platform before building
        fill(world, -20, 65, -20, 20, 76, 20, Material.AIR);

        // Structural underside and base deck
        fill(world, -16, 61, -16, 16, 61, 16, Material.BLACK_CONCRETE);
        fill(world, -18, 62, -18, 18, 62, 18, Material.POLISHED_DEEPSLATE);
        fill(world, -18, 63, -18, 18, 63, 18, Material.POLISHED_BLACKSTONE_BRICKS);
        fill(world, -18, 64, -18, 18, 64, 18, Material.POLISHED_BLACKSTONE_BRICKS);

        // Smooth quartz main walkways
        fill(world, -2, 64, -15, 3, 64, 15, Material.SMOOTH_QUARTZ);
        fill(world, -15, 64, -2, 15, 64, 3, Material.SMOOTH_QUARTZ);

        // Central spawn medallion around (0, 64, 2)
        fill(world, -5, 64, -4, 5, 64, 6, Material.SMOOTH_QUARTZ);
        fill(world, -3, 64, -1, 3, 64, 5, Material.CYAN_STAINED_GLASS);
        fill(world, -3, 63, -1, 3, 63, 5, Material.SEA_LANTERN);
        fill(world, -1, 64, 1, 1, 64, 3, Material.QUARTZ_BLOCK);
        world.getBlockAt(0, 63, 2).setType(Material.SEA_LANTERN, false);
        world.getBlockAt(0, 64, 2).setType(Material.AMETHYST_BLOCK, false);

        // Neon trim strips
        fill(world, -14, 64, -14, 14, 64, -14, Material.MAGENTA_STAINED_GLASS);
        fill(world, -14, 63, -14, 14, 63, -14, Material.SEA_LANTERN);
        fill(world, -14, 64, 14, 14, 64, 14, Material.CYAN_STAINED_GLASS);
        fill(world, -14, 63, 14, 14, 63, 14, Material.SEA_LANTERN);

        // Protective glass-pane perimeter railings so players cannot walk into void
        for (int i = -18; i <= 18; i++) {
            world.getBlockAt(i, 65, -18).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(i, 65, 18).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(-18, 65, i).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(18, 65, i).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
        }

        // Corner beacon pillars
        int[] corners = {-18, 18};
        for (int cx : corners) {
            for (int cz : corners) {
                world.getBlockAt(cx, 64, cz).setType(Material.AMETHYST_BLOCK, false);
                world.getBlockAt(cx, 65, cz).setType(Material.SEA_LANTERN, false);
                world.getBlockAt(cx, 66, cz).setType(Material.SEA_LANTERN, false);
                world.getBlockAt(cx, 67, cz).setType(Material.AMETHYST_BLOCK, false);
            }
        }

        // 9 NPC pedestals matching setup/lobby-npcs.txt coordinates (north arc)
        int[][] pedestals = {
                {-13, -8}, {-10, -10}, {-7, -11}, {-4, -12}, {0, -13},
                {4, -12}, {7, -11}, {10, -10}, {13, -8}
        };
        for (int[] p : pedestals) {
            world.getBlockAt(p[0], 63, p[1]).setType(Material.SEA_LANTERN, false);
            world.getBlockAt(p[0], 64, p[1]).setType(Material.CHISELED_POLISHED_BLACKSTONE, false);
        }

        // Mini lobby parkour lane inside east plaza
        world.getBlockAt(8, 65, 6).setType(Material.CYAN_CONCRETE, false);
        world.getBlockAt(10, 66, 8).setType(Material.MAGENTA_CONCRETE, false);
        world.getBlockAt(12, 67, 10).setType(Material.CYAN_CONCRETE, false);
        world.getBlockAt(14, 68, 12).setType(Material.GOLD_BLOCK, false);
    }

    public void buildClassicDuelsColosseum(World world) {
        if (world == null) {
            return;
        }
        fill(world, -18, 65, -18, 18, 74, 18, Material.AIR);
        fill(world, -18, 63, -18, 18, 63, 18, Material.POLISHED_BLACKSTONE_BRICKS);
        fill(world, -16, 64, -16, 16, 64, 16, Material.SMOOTH_QUARTZ);
        fill(world, -14, 64, -14, 14, 64, 14, Material.STONE_BRICKS);
        fill(world, -3, 64, -3, 3, 64, 3, Material.CYAN_TERRACOTTA);
        world.getBlockAt(0, 64, 0).setType(Material.SEA_LANTERN, false);

        // Arena perimeter walls
        for (int i = -17; i <= 17; i++) {
            for (int y = 65; y <= 69; y++) {
                Material wall = (y == 69) ? Material.IRON_BARS
                        : (y == 66 && Math.floorMod(i, 6) == 0 ? Material.SEA_LANTERN : Material.POLISHED_BLACKSTONE_BRICKS);
                world.getBlockAt(i, y, -17).setType(wall, false);
                world.getBlockAt(i, y, 17).setType(wall, false);
                world.getBlockAt(-17, y, i).setType(wall, false);
                world.getBlockAt(17, y, i).setType(wall, false);
            }
        }

        // Spawn pad indicators at (-10, 64, 0) and (10, 64, 0)
        fill(world, -11, 64, -1, -9, 64, 1, Material.LIGHT_BLUE_CONCRETE);
        fill(world, 9, 64, -1, 11, 64, 1, Material.RED_CONCRETE);
    }

    public void buildSafeWaitingPad(World world, Material accent) {
        if (world == null) {
            return;
        }
        // Preserve existing builds if center already has blocks at y=64
        if (world.getBlockAt(0, 64, 0).getType() != Material.AIR) {
            return;
        }
        fill(world, -8, 63, -8, 8, 63, 8, Material.POLISHED_BLACKSTONE_BRICKS);
        fill(world, -8, 64, -8, 8, 64, 8, Material.SMOOTH_QUARTZ);
        fill(world, -2, 64, -2, 2, 64, 2, accent);
        world.getBlockAt(0, 63, 0).setType(Material.SEA_LANTERN, false);
        for (int i = -8; i <= 8; i++) {
            world.getBlockAt(i, 65, -8).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(i, 65, 8).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(-8, 65, i).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(8, 65, i).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
        }
    }

    public List<BlockOp> loadBundledArenaOps() {
        List<BlockOp> ops = new ArrayList<>();
        String[] resources = {
                "arena-builds/mace-colosseum.txt",
                "arena-builds/spear-abyss.txt",
                "arena-builds/elytra-skyforge.txt"
        };
        for (String res : resources) {
            try (InputStream in = plugin.getResource(res)) {
                if (in == null) {
                    plugin.getLogger().warning("Missing bundled arena resource: " + res);
                    continue;
                }
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        BlockOp op = parseArenaLine(line.trim());
                        if (op != null) {
                            ops.add(op);
                        }
                    }
                }
            } catch (IOException ex) {
                plugin.getLogger().warning("Error reading " + res + ": " + ex.getMessage());
            }
        }
        return ops;
    }

    public void executeBlockOpsAsyncTicked(List<BlockOp> ops, Runnable onComplete) {
        if (ops.isEmpty()) {
            onComplete.run();
            return;
        }
        final int[] index = {0};
        final int maxBlocksPerSlice = 20000;

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            long blocksPlaced = 0;
            while (index[0] < ops.size()) {
                BlockOp op = ops.get(index[0]);
                long vol = op.volume();
                if (blocksPlaced > 0 && blocksPlaced + vol > maxBlocksPerSlice) {
                    break;
                }
                World world = Bukkit.getWorld(op.worldName());
                if (world != null) {
                    fill(world, op.x1(), op.y1(), op.z1(), op.x2(), op.y2(), op.z2(), op.material());
                }
                blocksPlaced += vol;
                index[0]++;
            }

            if (index[0] >= ops.size()) {
                task.cancel();
                onComplete.run();
            }
        }, 1L, 2L);
    }

    private BlockOp parseArenaLine(String line) {
        if (line.isEmpty() || line.startsWith("#")) {
            return null;
        }
        // Supported forms:
        // execute in <world> run fill x1 y1 z1 x2 y2 z2 <material>
        // execute in <world> run setblock x y z <material>
        String[] parts = line.split("\\s+");
        if (parts.length < 9 || !parts[0].equals("execute") || !parts[1].equals("in") || !parts[3].equals("run")) {
            return null;
        }
        String worldName = parts[2].replace("minecraft:", "");
        try {
            if (parts[4].equals("fill") && parts.length >= 12) {
                int x1 = Integer.parseInt(parts[5]);
                int y1 = Integer.parseInt(parts[6]);
                int z1 = Integer.parseInt(parts[7]);
                int x2 = Integer.parseInt(parts[8]);
                int y2 = Integer.parseInt(parts[9]);
                int z2 = Integer.parseInt(parts[10]);
                Material mat = parseMaterial(parts[11]);
                if (mat != null) {
                    return new BlockOp(worldName, x1, y1, z1, x2, y2, z2, mat);
                }
            } else if (parts[4].equals("setblock") && parts.length >= 9) {
                int x = Integer.parseInt(parts[5]);
                int y = Integer.parseInt(parts[6]);
                int z = Integer.parseInt(parts[7]);
                Material mat = parseMaterial(parts[8]);
                if (mat != null) {
                    return new BlockOp(worldName, x, y, z, x, y, z, mat);
                }
            }
        } catch (NumberFormatException ex) {
            plugin.getLogger().warning("Skipping malformed arena line: " + line);
        }
        return null;
    }

    private Material parseMaterial(String raw) {
        String clean = raw.toUpperCase(Locale.ROOT).replace("MINECRAFT:", "");
        Material mat = Material.matchMaterial(clean);
        if (mat == null) {
            plugin.getLogger().warning("Unknown material in arena script: " + raw);
        }
        return mat;
    }

    private void fill(World world, int x1, int y1, int z1, int x2, int y2, int z2, Material material) {
        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.max(world.getMinHeight(), Math.min(y1, y2));
        int maxY = Math.min(world.getMaxHeight() - 1, Math.max(y1, y2));
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (block.getType() != material) {
                        block.setType(material, false);
                    }
                }
            }
        }
    }
}
