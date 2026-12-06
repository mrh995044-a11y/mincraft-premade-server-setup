package gg.cybercraft.bootstrap;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.CaveVines;
import org.bukkit.block.data.type.CaveVinesPlant;
import org.bukkit.entity.Creaking;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ArenaBuilder {

    private static final LegacyComponentSerializer AMPERSAND = LegacyComponentSerializer.legacyAmpersand();

    public record BlockOp(String worldName, int x1, int y1, int z1,
                          int x2, int y2, int z2, Material material, BlockData blockData, boolean applyPhysics) {
        public BlockOp(String worldName, int x1, int y1, int z1,
                       int x2, int y2, int z2, Material material) {
            this(worldName, x1, y1, z1, x2, y2, z2, material, null, false);
        }

        public BlockOp(String worldName, int x1, int y1, int z1,
                       int x2, int y2, int z2, Material material, boolean applyPhysics) {
            this(worldName, x1, y1, z1, x2, y2, z2, material, null, applyPhysics);
        }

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

    /**
     * Synchronously lays down the core spawn plaza so anyone spawning on boot 1 is safe,
     * and returns async-ticked ops for the 4 towering cyberpunk skyscrapers, giant glowing
     * willow trees, cascading waterfalls, 4 floating holographic islands, and 5 beacon portals.
     */
    public List<BlockOp> buildCyberLobbyHub(World world) {
        List<BlockOp> asyncOps = new ArrayList<>();
        if (world == null) {
            return asyncOps;
        }
        String w = world.getName();

        // Immediate tiny core landing pad around (0, 65, 2) so boot-1 spawn is 100% safe without stalling chunk init
        fill(world, -10, 65, -10, 10, 74, 10, Material.AIR);
        fill(world, -10, 62, -10, 10, 62, 10, Material.POLISHED_BASALT);
        fill(world, -10, 63, -10, 10, 63, 10, Material.POLISHED_DEEPSLATE);
        fill(world, -10, 64, -10, 10, 64, 10, Material.DEEPSLATE_TILES);
        fill(world, -3, 64, -1, 3, 64, 5, Material.CYAN_STAINED_GLASS);
        fill(world, -1, 64, 1, 1, 64, 3, Material.POLISHED_BASALT);
        world.getBlockAt(0, 63, 2).setType(Material.SEA_LANTERN, false);
        world.getBlockAt(0, 64, 2).setType(Material.AMETHYST_BLOCK, false);

        // 1. GRAND CENTRAL SPAWN PLAZA (paced asynchronously after world creation)
        asyncOps.add(new BlockOp(w, -23, 65, -23, 23, 74, 23, Material.AIR));
        asyncOps.add(new BlockOp(w, -23, 60, -23, 23, 60, 23, Material.BLACK_CONCRETE));
        asyncOps.add(new BlockOp(w, -23, 61, -23, 23, 61, 23, Material.SMOOTH_BASALT));
        asyncOps.add(new BlockOp(w, -23, 62, -23, 23, 62, 23, Material.POLISHED_BASALT));
        asyncOps.add(new BlockOp(w, -23, 63, -23, 23, 63, 23, Material.POLISHED_DEEPSLATE));
        asyncOps.add(new BlockOp(w, -23, 64, -23, 23, 64, 23, Material.DEEPSLATE_TILES));

        // Recessed under-floor illuminated aqua channels with glass walkways above
        for (int side : new int[]{-7, 7}) {
            asyncOps.add(new BlockOp(w, side, 62, -20, side, 62, 20, Material.PRISMARINE_BRICKS));
            asyncOps.add(new BlockOp(w, side, 63, -20, side, 63, 20, Material.SEA_LANTERN));
            asyncOps.add(new BlockOp(w, side, 64, -20, side, 64, 20, Material.CYAN_STAINED_GLASS));

            asyncOps.add(new BlockOp(w, -20, 62, side, 20, 62, side, Material.PRISMARINE_BRICKS));
            asyncOps.add(new BlockOp(w, -20, 63, side, 20, 63, side, Material.SEA_LANTERN));
            asyncOps.add(new BlockOp(w, -20, 64, side, 20, 64, side, Material.MAGENTA_STAINED_GLASS));
        }

        // Main deepslate & basalt crossroads trimmed with neon sea lantern conduits
        asyncOps.add(new BlockOp(w, -2, 64, -21, 3, 64, 21, Material.POLISHED_DEEPSLATE));
        asyncOps.add(new BlockOp(w, -21, 64, -2, 21, 64, 3, Material.POLISHED_DEEPSLATE));
        asyncOps.add(new BlockOp(w, -1, 64, -18, 1, 64, 18, Material.POLISHED_BASALT));
        asyncOps.add(new BlockOp(w, -18, 64, -1, 18, 64, 1, Material.POLISHED_BASALT));

        // Neon light veins along main avenues
        for (int s : new int[]{-19, 6}) {
            int e = (s == -19) ? -6 : 19;
            asyncOps.add(new BlockOp(w, -3, 63, s, -3, 63, e, Material.SEA_LANTERN));
            asyncOps.add(new BlockOp(w, -3, 64, s, -3, 64, e, Material.CYAN_STAINED_GLASS));
            asyncOps.add(new BlockOp(w, 4, 63, s, 4, 63, e, Material.SEA_LANTERN));
            asyncOps.add(new BlockOp(w, 4, 64, s, 4, 64, e, Material.MAGENTA_STAINED_GLASS));

            asyncOps.add(new BlockOp(w, s, 63, -3, e, 63, -3, Material.SEA_LANTERN));
            asyncOps.add(new BlockOp(w, s, 64, -3, e, 64, -3, Material.CYAN_STAINED_GLASS));
            asyncOps.add(new BlockOp(w, s, 63, 4, e, 63, 4, Material.SEA_LANTERN));
            asyncOps.add(new BlockOp(w, s, 64, 4, e, 64, 4, Material.MAGENTA_STAINED_GLASS));
        }

        // Central concentric cyber-lotus spawn medallion around (0, 64, 2)
        asyncOps.add(new BlockOp(w, -6, 63, -4, 6, 63, 8, Material.SEA_LANTERN));
        asyncOps.add(new BlockOp(w, -6, 64, -4, 6, 64, 8, Material.POLISHED_DEEPSLATE));
        asyncOps.add(new BlockOp(w, -4, 64, -2, 4, 64, 6, Material.MAGENTA_STAINED_GLASS));
        asyncOps.add(new BlockOp(w, -3, 64, -1, 3, 64, 5, Material.CYAN_STAINED_GLASS));
        asyncOps.add(new BlockOp(w, -1, 64, 1, 1, 64, 3, Material.POLISHED_BASALT));
        asyncOps.add(new BlockOp(w, 0, 63, 2, 0, 63, 2, Material.SEA_LANTERN));
        asyncOps.add(new BlockOp(w, 0, 64, 2, 0, 64, 2, Material.AMETHYST_BLOCK));

        // Perimeter glowing balustrades (leave wide portal doorways at cardinal centers)
        for (int i = -23; i <= 23; i++) {
            boolean northOpen = Math.abs(i) <= 4;
            boolean southOpen = Math.abs(i) <= 3;
            boolean sideOpen = Math.abs(i) <= 3;
            if (!northOpen) {
                Material pane = (Math.floorMod(i, 2) == 0) ? Material.CYAN_STAINED_GLASS_PANE : Material.MAGENTA_STAINED_GLASS_PANE;
                asyncOps.add(new BlockOp(w, i, 65, -23, i, 65, -23, pane));
            }
            if (!southOpen) {
                Material pane = (Math.floorMod(i, 2) == 0) ? Material.MAGENTA_STAINED_GLASS_PANE : Material.CYAN_STAINED_GLASS_PANE;
                asyncOps.add(new BlockOp(w, i, 65, 23, i, 65, 23, pane));
            }
            if (!sideOpen) {
                asyncOps.add(new BlockOp(w, -23, 65, i, -23, 65, i, Material.CYAN_STAINED_GLASS_PANE));
                asyncOps.add(new BlockOp(w, 23, 65, i, 23, 65, i, Material.MAGENTA_STAINED_GLASS_PANE));
            }
        }

        // 12 NPC pedestals matching north semicircle facing spawn
        int[][] pedestals = {
                {-19, -9}, {-16, -6}, {-13, -8}, {-10, -10}, {-7, -11}, {-4, -12}, {0, -13},
                {4, -12}, {7, -11}, {10, -10}, {13, -8}, {16, -6}
        };
        for (int idx = 0; idx < pedestals.length; idx++) {
            int[] p = pedestals[idx];
            asyncOps.add(new BlockOp(w, p[0], 63, p[1], p[0], 63, p[1], Material.SEA_LANTERN));
            asyncOps.add(new BlockOp(w, p[0], 64, p[1], p[0], 64, p[1], Material.CHISELED_POLISHED_BLACKSTONE));
            Material trim = (idx % 2 == 0) ? Material.CYAN_STAINED_GLASS_PANE : Material.MAGENTA_STAINED_GLASS_PANE;
            asyncOps.add(new BlockOp(w, p[0] - 1, 64, p[1], p[0] - 1, 64, p[1], Material.POLISHED_DEEPSLATE));
            asyncOps.add(new BlockOp(w, p[0] + 1, 64, p[1], p[0] + 1, 64, p[1], Material.POLISHED_DEEPSLATE));
            asyncOps.add(new BlockOp(w, p[0] - 1, 65, p[1] - 1, p[0] - 1, 65, p[1] - 1, trim));
            asyncOps.add(new BlockOp(w, p[0] + 1, 65, p[1] - 1, p[0] + 1, 65, p[1] - 1, trim));
        }

        // Mini cyber parkour spire inside east plaza leading toward NE skyscraper terrace
        asyncOps.add(new BlockOp(w, 11, 65, 8, 11, 65, 8, Material.CYAN_CONCRETE));
        asyncOps.add(new BlockOp(w, 13, 66, 10, 13, 66, 10, Material.SEA_LANTERN));
        asyncOps.add(new BlockOp(w, 15, 67, 12, 15, 67, 12, Material.MAGENTA_CONCRETE));
        asyncOps.add(new BlockOp(w, 17, 68, 14, 17, 68, 14, Material.SEA_LANTERN));
        asyncOps.add(new BlockOp(w, 19, 69, 16, 19, 69, 16, Material.AMETHYST_BLOCK));

        // 2. BIOPHILIC FLOWER / MOSS PLANTER COURTYARDS around plaza corners
        for (int[] corner : new int[][]{{-16, 15}, {16, 15}, {-16, -15}, {16, -15}}) {
            addMossPlanterOps(asyncOps, w, corner[0], 64, corner[1]);
        }

        // 3. FOUR TOWERING FUTURISTIC SKYSCRAPERS WITH CASCADING WATERFALLS & GIANT WILLOWS
        addSkyscraperOps(asyncOps, w, -28, -28, true, true);
        addSkyscraperOps(asyncOps, w, 28, -28, false, true);
        addSkyscraperOps(asyncOps, w, -28, 28, true, false);
        addSkyscraperOps(asyncOps, w, 28, 28, false, false);

        // High neon sky-bridges linking skyscraper terraces at y=86
        addSkyBridgeX(asyncOps, w, -21, 21, -28, 86);
        addSkyBridgeX(asyncOps, w, -21, 21, 28, 86);
        addSkyBridgeZ(asyncOps, w, -28, -21, 21, 86);
        addSkyBridgeZ(asyncOps, w, 28, -21, 21, 86);

        // Giant glowing biophilic willow trees intertwined around all 4 skyscrapers + inner terraces
        addGiantGlowingWillowOps(asyncOps, w, -20, 65, -20, 16);
        addGiantGlowingWillowOps(asyncOps, w, 20, 65, -20, 17);
        addGiantGlowingWillowOps(asyncOps, w, -20, 65, 20, 18);
        addGiantGlowingWillowOps(asyncOps, w, 20, 65, 20, 16);

        // 4. CUSTOM FUTURISTIC OBSIDIAN + STAINED GLASS + BEACON PORTALS
        addCyberPortalOps(asyncOps, w, 0, 65, -23, true, Material.CYAN_STAINED_GLASS_PANE, Material.CYAN_STAINED_GLASS);
        addCyberPortalOps(asyncOps, w, 0, 65, 23, true, Material.MAGENTA_STAINED_GLASS_PANE, Material.MAGENTA_STAINED_GLASS);
        addCyberPortalOps(asyncOps, w, -23, 65, 0, false, Material.LIME_STAINED_GLASS_PANE, Material.LIME_STAINED_GLASS);
        addCyberPortalOps(asyncOps, w, 23, 65, 0, false, Material.ORANGE_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS);

        // Central Spawn Plaza Beacon at (0, 60, -4) shooting purple beam
        addBeaconOps(asyncOps, w, 0, 60, -4, Material.PURPLE_STAINED_GLASS);

        // 5. FOUR FLOATING HOLOGRAPHIC ISLANDS AROUND THE SKYLINE
        addFloatingHolographicIslandOps(asyncOps, w, -37, 86, 0, Material.CYAN_STAINED_GLASS_PANE);
        addFloatingHolographicIslandOps(asyncOps, w, 37, 86, 0, Material.MAGENTA_STAINED_GLASS_PANE);
        addFloatingHolographicIslandOps(asyncOps, w, 0, 90, 37, Material.CYAN_STAINED_GLASS_PANE);
        addFloatingHolographicIslandOps(asyncOps, w, 0, 92, -37, Material.MAGENTA_STAINED_GLASS_PANE);

        // 6. GRAND EXPANSION: 150x150 CYBER-CITY BOULEVARDS, COLISEUM, ARBORETUM & NEW SMP PORTALS
        asyncOps.addAll(buildGrandLobbyExpansionOps(w));

        return asyncOps;
    }

    public List<BlockOp> buildGrandLobbyExpansionOps(String w) {
        List<BlockOp> ops = new ArrayList<>();
        // Cardinal 9-wide avenues reaching out from inner plaza (±24) to outer districts (±74)
        ops.add(new BlockOp(w, -4, 65, -74, 4, 76, -24, Material.AIR));
        ops.add(new BlockOp(w, -4, 63, -74, 4, 63, -24, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, -4, 64, -74, 4, 64, -24, Material.DEEPSLATE_TILES));
        ops.add(new BlockOp(w, -2, 63, -72, -2, 63, -24, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, -2, 64, -72, -2, 64, -24, Material.CYAN_STAINED_GLASS));
        ops.add(new BlockOp(w, 2, 63, -72, 2, 63, -24, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, 2, 64, -72, 2, 64, -24, Material.MAGENTA_STAINED_GLASS));

        ops.add(new BlockOp(w, -4, 65, 24, 4, 76, 74, Material.AIR));
        ops.add(new BlockOp(w, -4, 63, 24, 4, 63, 74, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, -4, 64, 24, 4, 64, 74, Material.DEEPSLATE_TILES));
        ops.add(new BlockOp(w, -2, 63, 24, -2, 63, 72, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, -2, 64, 24, -2, 64, 72, Material.CYAN_STAINED_GLASS));
        ops.add(new BlockOp(w, 2, 63, 24, 2, 63, 72, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, 2, 64, 24, 2, 64, 72, Material.MAGENTA_STAINED_GLASS));

        ops.add(new BlockOp(w, 24, 65, -4, 74, 76, 4, Material.AIR));
        ops.add(new BlockOp(w, 24, 63, -4, 74, 63, 4, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, 24, 64, -4, 74, 64, 4, Material.DEEPSLATE_TILES));
        ops.add(new BlockOp(w, 24, 63, -2, 72, 63, -2, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, 24, 64, -2, 72, 64, -2, Material.ORANGE_STAINED_GLASS));
        ops.add(new BlockOp(w, 24, 63, 2, 72, 63, 2, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, 24, 64, 2, 72, 64, 2, Material.CYAN_STAINED_GLASS));

        ops.add(new BlockOp(w, -74, 65, -4, -24, 76, 4, Material.AIR));
        ops.add(new BlockOp(w, -74, 63, -4, -24, 63, 4, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, -74, 64, -4, -24, 64, 4, Material.DEEPSLATE_TILES));
        ops.add(new BlockOp(w, -72, 63, -2, -24, 63, -2, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, -72, 64, -2, -24, 64, -2, Material.LIME_STAINED_GLASS));
        ops.add(new BlockOp(w, -72, 63, 2, -24, 63, 2, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, -72, 64, 2, -24, 64, 2, Material.CYAN_STAINED_GLASS));

        // Outer Ring Cyber-Boulevard Promenade (connecting all 4 districts at radius ~46)
        ops.add(new BlockOp(w, -50, 64, -48, 50, 64, -44, Material.POLISHED_BLACKSTONE_BRICKS));
        ops.add(new BlockOp(w, -50, 64, 44, 50, 64, 48, Material.POLISHED_BLACKSTONE_BRICKS));
        ops.add(new BlockOp(w, -50, 64, -48, -46, 64, 48, Material.POLISHED_BLACKSTONE_BRICKS));
        ops.add(new BlockOp(w, 46, 64, -48, 50, 64, 48, Material.POLISHED_BLACKSTONE_BRICKS));
        ops.add(new BlockOp(w, -48, 63, -46, 48, 63, -46, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, -48, 64, -46, 48, 64, -46, Material.CYAN_STAINED_GLASS));
        ops.add(new BlockOp(w, -48, 63, 46, 48, 63, 46, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, -48, 64, 46, 48, 64, 46, Material.MAGENTA_STAINED_GLASS));

        // New North SMP Mega-Portals on North Promenade (z=-42): God SMP (-28) & Unstable SMP (+28)
        ops.add(new BlockOp(w, -33, 64, -44, -23, 64, -38, Material.QUARTZ_BRICKS));
        ops.add(new BlockOp(w, -30, 64, -43, -26, 64, -41, Material.GOLD_BLOCK));
        addCyberPortalOps(ops, w, -28, 65, -42, true, Material.YELLOW_STAINED_GLASS_PANE, Material.GOLD_BLOCK);
        addBeaconOps(ops, w, -28, 60, -39, Material.YELLOW_STAINED_GLASS);

        ops.add(new BlockOp(w, 23, 64, -44, 33, 64, -38, Material.CRYING_OBSIDIAN));
        ops.add(new BlockOp(w, 26, 64, -43, 30, 64, -41, Material.AMETHYST_BLOCK));
        addCyberPortalOps(ops, w, 28, 65, -42, true, Material.RED_STAINED_GLASS_PANE, Material.AMETHYST_BLOCK);
        addBeaconOps(ops, w, 28, 60, -39, Material.RED_STAINED_GLASS);

        // South Promenade Mega-Portal (z=+42): Horror SMP (-28)
        ops.add(new BlockOp(w, -33, 64, 38, -23, 64, 44, Material.CRYING_OBSIDIAN));
        ops.add(new BlockOp(w, -30, 64, 41, -26, 64, 43, Material.RED_NETHER_BRICKS));
        addCyberPortalOps(ops, w, -28, 65, 42, true, Material.RED_STAINED_GLASS_PANE, Material.RED_STAINED_GLASS);
        addBeaconOps(ops, w, -28, 60, 39, Material.RED_STAINED_GLASS);

        // EAST DISTRICT (x=50..74, z=-18..18): Cyber Coliseum & Parkour Plaza
        ops.add(new BlockOp(w, 50, 65, -18, 74, 78, 18, Material.AIR));
        ops.add(new BlockOp(w, 50, 63, -18, 74, 63, 18, Material.SMOOTH_BASALT));
        ops.add(new BlockOp(w, 50, 64, -18, 74, 64, 18, Material.POLISHED_BLACKSTONE));
        ops.add(new BlockOp(w, 54, 64, -14, 70, 64, 14, Material.DEEPSLATE_TILES));
        ops.add(new BlockOp(w, 58, 64, -8, 66, 64, 8, Material.CYAN_CONCRETE));
        ops.add(new BlockOp(w, 50, 65, -18, 74, 67, -18, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, 50, 65, 18, 74, 67, 18, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, 74, 65, -18, 74, 67, 18, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, 60, 64, -2, 64, 64, 2, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, 61, 64, -1, 63, 64, 1, Material.AMETHYST_BLOCK));
        // Parkour platforms rising across the East Coliseum
        ops.add(new BlockOp(w, 55, 66, 8, 56, 66, 9, Material.CYAN_CONCRETE));
        ops.add(new BlockOp(w, 58, 68, 11, 59, 68, 12, Material.MAGENTA_CONCRETE));
        ops.add(new BlockOp(w, 62, 70, 11, 63, 70, 12, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, 66, 72, 7, 67, 72, 8, Material.EMERALD_BLOCK));

        // WEST DISTRICT (x=-74..-50, z=-18..18): Enchanted Biophilic Arboretum
        ops.add(new BlockOp(w, -74, 65, -18, -50, 82, 18, Material.AIR));
        ops.add(new BlockOp(w, -74, 63, -18, -50, 63, 18, Material.DIRT));
        ops.add(new BlockOp(w, -74, 64, -18, -50, 64, 18, Material.MOSS_BLOCK));
        ops.add(new BlockOp(w, -70, 64, -4, -50, 64, 4, Material.SMOOTH_QUARTZ));
        ops.add(new BlockOp(w, -66, 63, -12, -58, 63, -6, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, -66, 64, -12, -58, 64, -6, Material.WATER));
        ops.add(new BlockOp(w, -66, 63, 6, -58, 63, 12, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, -66, 64, 6, -58, 64, 12, Material.WATER));
        addGiantGlowingWillowOps(ops, w, -68, 65, -14, 14);
        addGiantGlowingWillowOps(ops, w, -68, 65, 14, 14);

        // NORTH GRAND PANTHEON (x=-18..18, z=-74..-50)
        ops.add(new BlockOp(w, -18, 65, -74, 18, 84, -50, Material.AIR));
        ops.add(new BlockOp(w, -18, 63, -74, 18, 63, -50, Material.POLISHED_BLACKSTONE));
        ops.add(new BlockOp(w, -18, 64, -74, 18, 64, -50, Material.QUARTZ_BRICKS));
        ops.add(new BlockOp(w, -6, 64, -66, 6, 64, -58, Material.GOLD_BLOCK));
        addBeaconOps(ops, w, 0, 60, -62, Material.LIGHT_BLUE_STAINED_GLASS);
        for (int px : new int[]{-14, 14}) {
            for (int pz : new int[]{-70, -54}) {
                ops.add(new BlockOp(w, px, 65, pz, px, 76, pz, Material.QUARTZ_PILLAR));
                ops.add(new BlockOp(w, px, 77, pz, px, 77, pz, Material.SEA_LANTERN));
            }
        }
        ops.add(new BlockOp(w, -15, 78, -71, 15, 78, -53, Material.POLISHED_DEEPSLATE));

        // SOUTH ARCADE & OBSERVATION DECK (x=-18..18, z=50..74)
        ops.add(new BlockOp(w, -18, 65, 50, 18, 78, 74, Material.AIR));
        ops.add(new BlockOp(w, -18, 63, 50, 18, 63, 74, Material.SMOOTH_BASALT));
        ops.add(new BlockOp(w, -18, 64, 50, 18, 64, 74, Material.DEEPSLATE_TILES));
        ops.add(new BlockOp(w, -12, 64, 56, 12, 64, 68, Material.PURPLE_STAINED_GLASS));
        ops.add(new BlockOp(w, -12, 63, 56, 12, 63, 68, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, -18, 65, 74, 18, 66, 74, Material.CYAN_STAINED_GLASS_PANE));

        // 4 EMERALD SKY LAUNCH PADS (boost players cleanly across districts & rooftops)
        for (int[] pad : new int[][]{{0, 16}, {15, 0}, {-15, 0}, {0, -34}}) {
            ops.add(new BlockOp(w, pad[0] - 1, 63, pad[1] - 1, pad[0] + 1, 63, pad[1] + 1, Material.SEA_LANTERN));
            ops.add(new BlockOp(w, pad[0] - 1, 64, pad[1] - 1, pad[0] + 1, 64, pad[1] + 1, Material.CYAN_STAINED_GLASS));
            ops.add(new BlockOp(w, pad[0], 64, pad[1], pad[0], 64, pad[1], Material.EMERALD_BLOCK));
        }

        // 4 CARDINAL NEON BOULEVARD ARCHES (at +/-34 blocks)
        for (int zArch : new int[]{-34, 34}) {
            ops.add(new BlockOp(w, -5, 65, zArch, -5, 73, zArch, Material.POLISHED_BLACKSTONE));
            ops.add(new BlockOp(w, 5, 65, zArch, 5, 73, zArch, Material.POLISHED_BLACKSTONE));
            ops.add(new BlockOp(w, -5, 73, zArch, 5, 73, zArch, Material.SEA_LANTERN));
            ops.add(new BlockOp(w, -5, 74, zArch, 5, 74, zArch, Material.CYAN_STAINED_GLASS));
        }
        for (int xArch : new int[]{-34, 34}) {
            ops.add(new BlockOp(w, xArch, 65, -5, xArch, 73, -5, Material.POLISHED_BLACKSTONE));
            ops.add(new BlockOp(w, xArch, 65, 5, xArch, 73, 5, Material.POLISHED_BLACKSTONE));
            ops.add(new BlockOp(w, xArch, 73, -5, xArch, 73, 5, Material.SEA_LANTERN));
            ops.add(new BlockOp(w, xArch, 74, -5, xArch, 74, 5, Material.MAGENTA_STAINED_GLASS));
        }

        // 4 CORNER CYBER-CITY SPIRE OBELISKS (at +/-56, +/-56)
        for (int[] ob : new int[][]{{-56, -56}, {56, -56}, {-56, 56}, {56, 56}}) {
            ops.add(new BlockOp(w, ob[0] - 3, 64, ob[1] - 3, ob[0] + 3, 64, ob[1] + 3, Material.POLISHED_BLACKSTONE_BRICKS));
            ops.add(new BlockOp(w, ob[0] - 1, 65, ob[1] - 1, ob[0] + 1, 82, ob[1] + 1, Material.DEEPSLATE_TILES));
            ops.add(new BlockOp(w, ob[0], 83, ob[1], ob[0], 89, ob[1], Material.AMETHYST_BLOCK));
            ops.add(new BlockOp(w, ob[0], 90, ob[1], ob[0], 92, ob[1], Material.SEA_LANTERN));
        }

        return ops;
    }

    /**
     * Builds the RedishSMP-inspired Dark Obsidian Chamber at Y=200 around (0, 200, 0)
     * with 4 glowing Gold Pedestals displaying floating Fire/Water/Earth/Air ItemDisplay symbols,
     * a central 1-of-1 Mythic Shadow/Void Pedestal, and the South Obsidian Wilderness Portal.
     */
    public void buildElementalSanctuarySpawn(World world, int templeY) {
        if (world == null) {
            return;
        }
        int floorY = templeY - 1;
        // Idempotent cleanup of old holograms & ItemDisplays inside the chamber
        for (Entity e : world.getEntities()) {
            if ((e instanceof TextDisplay || e instanceof ItemDisplay)
                    && e.getLocation().distanceSquared(new Location(world, 0.5, templeY + 2.0, 0.5)) < 900) {
                e.remove();
            }
        }

        // Clear chamber interior
        for (int dx = -20; dx <= 20; dx++) {
            for (int dz = -20; dz <= 20; dz++) {
                if (dx * dx + dz * dz <= 400) {
                    for (int y = floorY + 1; y <= floorY + 17; y++) {
                        world.getBlockAt(dx, y, dz).setType(Material.AIR, false);
                    }
                }
            }
        }

        // Circular Dark Obsidian Chamber floor, walls, and ribbed dome skylight
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 > 324) {
                    continue;
                }
                for (int y = floorY - 3; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.OBSIDIAN, false);
                }

                // Glowing recessed gold/obsidian conduits + deepslate floor
                Material floorMat;
                if (r2 <= 12) {
                    floorMat = ((dx + dz) % 2 == 0) ? Material.CRYING_OBSIDIAN : Material.POLISHED_BLACKSTONE;
                } else if (r2 >= 270) {
                    floorMat = Material.OBSIDIAN;
                } else if (Math.abs(dx) == 0 || Math.abs(dz) == 0) {
                    world.getBlockAt(dx, floorY - 1, dz).setType(Material.SHROOMLIGHT, false);
                    floorMat = Material.PURPLE_STAINED_GLASS;
                } else if (Math.abs(dx) == Math.abs(dz)) {
                    floorMat = Material.GILDED_BLACKSTONE;
                } else {
                    floorMat = ((Math.abs(dx) + Math.abs(dz)) % 3 == 0)
                            ? Material.POLISHED_BLACKSTONE_BRICKS
                            : Material.DEEPSLATE_TILES;
                }
                world.getBlockAt(dx, floorY, dz).setType(floorMat, false);

                // Dark Obsidian Perimeter Walls (r2 >= 260) with Purple Stained Glass slits & Gilded trim
                if (r2 >= 256) {
                    boolean southPortalGap = (dz > 12 && Math.abs(dx) <= 2);
                    if (!southPortalGap) {
                        for (int h = 1; h <= 10; h++) {
                            int y = floorY + h;
                            Material wallMat;
                            if (h == 1 || h == 10) {
                                wallMat = Material.OBSIDIAN;
                            } else if (h == 5) {
                                wallMat = Material.GILDED_BLACKSTONE;
                            } else if ((Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && h >= 3 && h <= 8) {
                                wallMat = Material.PURPLE_STAINED_GLASS_PANE;
                            } else {
                                wallMat = ((dx + dz + h) % 4 == 0) ? Material.CRYING_OBSIDIAN : Material.OBSIDIAN;
                            }
                            world.getBlockAt(dx, y, dz).setType(wallMat, false);
                        }
                    }
                }
            }
        }

        // Ribbed Obsidian Dome Ceiling with central starlight oculus (r > 5)
        for (int dx = -17; dx <= 17; dx++) {
            for (int dz = -17; dz <= 17; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 <= 289 && r2 >= 28) {
                    int domeOffset = Math.max(0, (int) Math.round((17.0 - Math.sqrt(r2)) * 0.45));
                    int roofY = floorY + 11 + domeOffset;
                    Material roofMat = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1 || Math.abs(dx) == Math.abs(dz))
                            ? Material.CRYING_OBSIDIAN
                            : Material.OBSIDIAN;
                    world.getBlockAt(dx, roofY, dz).setType(roofMat, false);
                }
            }
        }

        // CENTRAL 1-OF-1 MYTHIC SHADOW / VOID PEDESTAL at (0, 200, 0)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    world.getBlockAt(dx, floorY + 1, dz).setType(Material.POLISHED_BLACKSTONE, false);
                } else {
                    world.getBlockAt(dx, floorY + 1, dz).setType(Material.POLISHED_BLACKSTONE_SLAB, false);
                }
            }
        }
        world.getBlockAt(0, floorY + 1, 0).setType(Material.CRYING_OBSIDIAN, false);
        world.getBlockAt(0, floorY + 2, 0).setType(Material.REINFORCED_DEEPSLATE, false);
        world.getBlockAt(0, floorY + 3, 0).setType(Material.END_PORTAL_FRAME, false);
        for (int[] corner : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
            world.getBlockAt(corner[0], floorY + 1, corner[1]).setType(Material.GILDED_BLACKSTONE, false);
            world.getBlockAt(corner[0], floorY + 2, corner[1]).setType(Material.SOUL_LANTERN, false);
        }
        spawnFloatingSymbol(world, 0.5, floorY + 4.45, 0.5, Material.DRAGON_EGG, 1.15f);
        spawnHologram(world, 0.5, floorY + 5.75, 0.5,
                "&5&l★ SHADOW / VOID &8(&d1-OF-1 MYTHIC&8)\n&7Craft: &dDragon Egg + Nether Star + 4 Elemental Cores\n&7Right-Click: &5Shadow Step &8| &7Steals 1 Core Tier on Kill!");

        // FOUR GLOWING GOLD PEDESTALS (Fire, Water, Earth, Air)
        Object[][] pedestals = {
                {-8, -8, Material.BLAZE_POWDER, Material.RED_STAINED_GLASS, "&c&l🔥 FIRE &8(&7Offense&8)\n&7Passive: &fFire Res · Auto-Smelt · Fire Aspect\n&7T2: &eFireball Blast &8| &7T3: &cInferno Dash"},
                {8, -8, Material.HEART_OF_THE_SEA, Material.CYAN_STAINED_GLASS, "&b&l🌊 WATER &8(&7Support & Mobility&8)\n&7Passive: &fDolphin's Grace · Water Breathing\n&7T2: &bTidal Wave &8| &7T3: &3Prison of Ice"},
                {8, 8, Material.EMERALD_BLOCK, Material.LIME_STAINED_GLASS, "&a&l⛰ EARTH &8(&7Defense & Tank&8)\n&7Passive: &f+2 Max Hearts · Haste I Underground\n&7T2: &2Seismic Slam &8| &7T3: &7Bedrock Skin"},
                {-8, 8, Material.WIND_CHARGE, Material.WHITE_STAINED_GLASS, "&f&l🌪 AIR &8(&7Speed & Evasion&8)\n&7Passive: &fSpeed I · No Fall · Double Jump\n&7T2: &fWind Gust &8| &7T3: &bSuffocate"}
        };
        for (Object[] p : pedestals) {
            int px = (int) p[0];
            int pz = (int) p[1];
            Material icon = (Material) p[2];
            Material glassGlow = (Material) p[3];
            String label = (String) p[4];

            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    world.getBlockAt(px + dx, floorY, pz + dz).setType(Material.POLISHED_BLACKSTONE, false);
                    if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                        world.getBlockAt(px + dx, floorY + 1, pz + dz).setType(Material.END_ROD, false);
                    }
                }
            }
            world.getBlockAt(px, floorY, pz).setType(Material.SHROOMLIGHT, false);
            world.getBlockAt(px, floorY + 1, pz).setType(Material.GOLD_BLOCK, false);
            world.getBlockAt(px, floorY + 2, pz).setType(glassGlow, false);
            world.getBlockAt(px, floorY + 3, pz).setType(Material.GILDED_BLACKSTONE, false);

            spawnFloatingSymbol(world, px + 0.5, floorY + 4.35, pz + 0.5, icon, 1.15f);
            spawnHologram(world, px + 0.5, floorY + 5.75, pz + 0.5, label);
        }

        // SOUTH OBSIDIAN WILDERNESS PORTAL ARCHWAY (z=14)
        for (int dx = -3; dx <= 3; dx++) {
            world.getBlockAt(dx, floorY, 14).setType(Material.GILDED_BLACKSTONE, false);
            for (int h = 1; h <= 5; h++) {
                if (Math.abs(dx) == 3 || h == 5) {
                    world.getBlockAt(dx, floorY + h, 14).setType(Material.CRYING_OBSIDIAN, false);
                } else {
                    world.getBlockAt(dx, floorY + h, 14).setType(Material.PURPLE_STAINED_GLASS_PANE, false);
                }
            }
        }
        spawnHologram(world, 0.5, floorY + 6.4, 14.5,
                "&d&l▼ ENTER ELEMENTAL WILDERNESS ▼\n&fWalk through Portal or run &b/element rtp\n&a48h PvP Grace Period · 10,000 × 10,000 Border!");

        // NORTH SPAWN UTILITIES (Crate, Return Pad, Chamber Welcome)
        world.getBlockAt(-5, floorY + 1, -12).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -4.5, floorY + 2.8, -11.5, "&6&lELEMENTAL CRATE\n&eClick for Rewards & /element");
        world.getBlockAt(5, floorY, -12).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(5, floorY - 1, -12).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 5.5, floorY + 2.2, -11.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");

        spawnHologram(world, 0.5, floorY + 4.6, -13.5,
                "&6&l⚡ ELEMENTAL SANCTUARY ⚡\n&f6 Starter Elements + &2Nature &f+ &51-of-1 Shadow/Void\n&7Forge Mythic Weapons (&e/element forge&7) & Hunt Titans (&6/element boss&7)!");
    }

    public void buildGodSmpOlympusSpawn(World world, int templeY) {
        if (world == null) return;
        int floorY = templeY - 1;
        for (Entity e : world.getEntities()) {
            if ((e instanceof TextDisplay || e instanceof ItemDisplay)
                    && e.getLocation().distanceSquared(new Location(world, 0.5, templeY + 2.0, 0.5)) < 900) {
                e.remove();
            }
        }
        fill(world, -19, floorY + 1, -19, 19, floorY + 16, 19, Material.AIR);
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 > 324) continue;
                for (int y = floorY - 2; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.QUARTZ_BRICKS, false);
                }
                Material floor = (r2 <= 16) ? Material.GOLD_BLOCK
                        : (Math.abs(dx) == 0 || Math.abs(dz) == 0) ? Material.GILDED_BLACKSTONE
                        : ((dx + dz) % 2 == 0) ? Material.SMOOTH_QUARTZ : Material.QUARTZ_BLOCK;
                world.getBlockAt(dx, floorY, dz).setType(floor, false);
            }
        }
        for (int[] col : new int[][]{{-12, -12}, {12, -12}, {-12, 12}, {12, 12}, {-14, 0}, {14, 0}, {0, -14}}) {
            for (int y = floorY + 1; y <= floorY + 9; y++) {
                world.getBlockAt(col[0], y, col[1]).setType(Material.QUARTZ_PILLAR, false);
            }
            world.getBlockAt(col[0], floorY + 10, col[1]).setType(Material.GOLD_BLOCK, false);
            world.getBlockAt(col[0], floorY + 11, col[1]).setType(Material.SEA_LANTERN, false);
        }
        // Celestial Golden Halo Canopy overhead (y = floorY + 11)
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -14; dz <= 14; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 >= 144 && r2 <= 200) {
                    world.getBlockAt(dx, floorY + 11, dz).setType(
                            ((dx + dz) % 3 == 0) ? Material.GOLD_BLOCK : Material.YELLOW_STAINED_GLASS, false);
                }
            }
        }
        // 4 Divine Power Preview Brazier Shrines
        Object[][] shrines = {
                {-9, -6, Material.ORANGE_STAINED_GLASS}, {9, -6, Material.LIGHT_BLUE_STAINED_GLASS},
                {-9, 6, Material.PURPLE_STAINED_GLASS}, {9, 6, Material.LIME_STAINED_GLASS}
        };
        for (Object[] s : shrines) {
            int sx = (int) s[0], sz = (int) s[1];
            world.getBlockAt(sx, floorY + 1, sz).setType(Material.GOLD_BLOCK, false);
            world.getBlockAt(sx, floorY + 2, sz).setType((Material) s[2], false);
            world.getBlockAt(sx, floorY + 3, sz).setType(Material.END_ROD, false);
        }
        world.getBlockAt(0, floorY - 1, 0).setType(Material.GOLD_BLOCK, false);
        world.getBlockAt(0, floorY, 0).setType(Material.BEACON, false);
        world.getBlockAt(0, floorY + 1, 0).setType(Material.YELLOW_STAINED_GLASS, false);
        spawnFloatingSymbol(world, 0.5, floorY + 3.2, 0.5, Material.NETHER_STAR, 1.45f);
        spawnHologram(world, 0.5, floorY + 4.9, 0.5,
                "&6&l★ HAND OF GOD — OLYMPUS TEMPLE ★\n&e9 Divine Powers (30 XP Levels Each) · Kept on Death!\n&fCommands: &6/god &8| &6/hog settings &8| &7Right-Click Relic");

        for (int dx = -3; dx <= 3; dx++) {
            world.getBlockAt(dx, floorY, 14).setType(Material.GOLD_BLOCK, false);
            for (int h = 1; h <= 5; h++) {
                world.getBlockAt(dx, floorY + h, 14).setType(
                        (Math.abs(dx) == 3 || h == 5) ? Material.QUARTZ_PILLAR : Material.YELLOW_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 0.5, floorY + 6.4, 14.5,
                "&e&l▼ ENTER GOD SMP WILDERNESS ▼\n&7Walk through Portal or run &6/god rtp &8(10,000 × 10,000)");
        world.getBlockAt(-5, floorY + 1, -12).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -4.5, floorY + 2.8, -11.5, "&6&lOLYMPUS CRATE\n&eClick for Rewards & /god");
        world.getBlockAt(5, floorY, -12).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(5, floorY - 1, -12).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 5.5, floorY + 2.2, -11.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");
    }

    public void buildUnstableCitadelSpawn(World world, int templeY) {
        if (world == null) return;
        int floorY = templeY - 1;
        for (Entity e : world.getEntities()) {
            if ((e instanceof TextDisplay || e instanceof ItemDisplay)
                    && e.getLocation().distanceSquared(new Location(world, 0.5, templeY + 2.0, 0.5)) < 900) {
                e.remove();
            }
        }
        fill(world, -19, floorY + 1, -19, 19, floorY + 16, 19, Material.AIR);
        for (int dx = -17; dx <= 17; dx++) {
            for (int dz = -17; dz <= 17; dz++) {
                if (dx * dx + dz * dz > 289) continue;
                for (int y = floorY - 2; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.DEEPSLATE_BRICKS, false);
                }
                Material floor = (Math.abs(dx) <= 2 && Math.abs(dz) <= 2) ? Material.AMETHYST_BLOCK
                        : (Math.abs(dx) == 0 || Math.abs(dz) == 0) ? Material.CRYING_OBSIDIAN
                        : ((dx + dz) % 2 == 0) ? Material.POLISHED_BLACKSTONE : Material.DEEPSLATE_TILES;
                world.getBlockAt(dx, floorY, dz).setType(floor, false);
            }
        }
        // Floating Shattered Void Crystal Shards & Orbital Beacon Core
        world.getBlockAt(0, floorY - 1, 0).setType(Material.AMETHYST_BLOCK, false);
        world.getBlockAt(0, floorY, 0).setType(Material.BEACON, false);
        world.getBlockAt(0, floorY + 1, 0).setType(Material.MAGENTA_STAINED_GLASS, false);
        for (int[] shard : new int[][]{{-9, -9}, {9, -9}, {-9, 9}, {9, 9}}) {
            for (int y = floorY + 7; y <= floorY + 11; y++) {
                world.getBlockAt(shard[0], y, shard[1]).setType(
                        (y == floorY + 9) ? Material.AMETHYST_BLOCK : Material.CRYING_OBSIDIAN, false);
            }
            world.getBlockAt(shard[0], floorY + 12, shard[1]).setType(Material.SOUL_LANTERN, false);
        }
        spawnFloatingSymbol(world, 0.5, floorY + 3.2, 0.5, Material.TNT, 1.3f);
        spawnHologram(world, 0.5, floorY + 4.9, 0.5,
                "&c&l⚡ UNSTABLE SMP — SHATTERED CITADEL ⚡\n&f4 Custom Realms · &c3D Orbital Strike Rods &f· &dProtagonist Overdrive\n&7Shop & Info: &c/unstable &8| &7Strike: &e/orbital <wolf|wither|tnt>");

        // West Realm Gate -> Great Sea
        for (int dz = -2; dz <= 2; dz++) {
            for (int h = 1; h <= 4; h++) {
                world.getBlockAt(-13, floorY + h, dz).setType(
                        (Math.abs(dz) == 2 || h == 4) ? Material.PRISMARINE_BRICKS : Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, -12.5, floorY + 5.2, 0.5, "&b&l🌊 GREAT SEA REALM\n&7Flooded Archipelagos & Monuments");

        // East Realm Gate -> Farlands
        for (int dz = -2; dz <= 2; dz++) {
            for (int h = 1; h <= 4; h++) {
                world.getBlockAt(13, floorY + h, dz).setType(
                        (Math.abs(dz) == 2 || h == 4) ? Material.END_STONE_BRICKS : Material.YELLOW_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 13.5, floorY + 5.2, 0.5, "&e&l⚡ SHATTERED FARLANDS\n&7Glitched Monoliths & Sky Spires");

        // North Realm Gate -> Underworld
        for (int dx = -2; dx <= 2; dx++) {
            for (int h = 1; h <= 4; h++) {
                world.getBlockAt(dx, floorY + h, -13).setType(
                        (Math.abs(dx) == 2 || h == 4) ? Material.RED_NETHER_BRICKS : Material.RED_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 0.5, floorY + 5.2, -12.5, "&4&l🔥 THE UNDERWORLD\n&7Scorched Basalt Caverns & Magma Seas");

        // South Portal -> Wilderness Drop
        for (int dx = -3; dx <= 3; dx++) {
            world.getBlockAt(dx, floorY, 14).setType(Material.AMETHYST_BLOCK, false);
            for (int h = 1; h <= 5; h++) {
                world.getBlockAt(dx, floorY + h, 14).setType(
                        (Math.abs(dx) == 3 || h == 5) ? Material.OBSIDIAN : Material.RED_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 0.5, floorY + 6.4, 14.5,
                "&c&l▼ DROP INTO SHATTERED LANDS ▼\n&7Walk through Portal or run &c/unstable rtp");

        world.getBlockAt(-5, floorY + 1, -9).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -4.5, floorY + 2.8, -8.5, "&c&lORBITAL CRATE\n&eClick for Rods & /unstable");
        world.getBlockAt(5, floorY, -9).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(5, floorY - 1, -9).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 5.5, floorY + 2.2, -8.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");
    }

    public void buildHorrorSanctumSpawn(World world, int templeY) {
        if (world == null) return;
        int floorY = templeY - 1;
        Location origin = new Location(world, 0.5, templeY + 2.0, 0.5);
        for (Entity e : world.getEntities()) {
            if ((e instanceof TextDisplay || e instanceof ItemDisplay || e instanceof Creaking)
                    && e.getLocation().distanceSquared(origin) < 1300) {
                e.remove();
            }
        }
        world.setDifficulty(Difficulty.HARD);
        world.setTime(18000L);
        world.setGameRule(GameRules.ADVANCE_TIME, false);

        fill(world, -22, floorY + 1, -22, 22, floorY + 18, 22, Material.AIR);
        for (int dx = -20; dx <= 20; dx++) {
            for (int dz = -20; dz <= 20; dz++) {
                int dist2 = dx * dx + dz * dz;
                if (dist2 > 400) continue;
                for (int y = floorY - 2; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.DEEPSLATE_BRICKS, false);
                }
                Material floor;
                if (dist2 <= 6) {
                    floor = Material.CRYING_OBSIDIAN;
                } else if (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) {
                    floor = Material.PALE_OAK_PLANKS;
                } else if (dist2 >= 210) {
                    floor = Material.PALE_MOSS_BLOCK;
                } else {
                    floor = ((dx + dz) % 2 == 0) ? Material.DEEPSLATE_TILES : Material.POLISHED_BLACKSTONE;
                }
                world.getBlockAt(dx, floorY, dz).setType(floor, false);

                if (dist2 >= 210 && dist2 <= 360 && Math.abs(dx) > 3 && Math.abs(dz) > 3) {
                    int hash = Math.abs(dx * 31 + dz * 17);
                    if (hash % 11 == 0) {
                        world.getBlockAt(dx, floorY + 1, dz).setType(Material.OPEN_EYEBLOSSOM, false);
                    } else if (hash % 17 == 0) {
                        world.getBlockAt(dx, floorY + 1, dz).setType(Material.PALE_MOSS_CARPET, false);
                    } else if (hash % 23 == 0) {
                        world.getBlockAt(dx, floorY + 1, dz).setType(Material.CLOSED_EYEBLOSSOM, false);
                    }
                }
            }
        }

        // 6 Ancient Pale Oak Trees with exposed Creaking Hearts & Hanging Moss canopies
        int[][] treeRoots = {{-14, -11}, {14, -11}, {-15, 6}, {15, 6}, {-9, 12}, {9, 12}};
        for (int[] t : treeRoots) {
            int tx = t[0], tz = t[1];
            for (int dy = 1; dy <= 7; dy++) {
                world.getBlockAt(tx, floorY + dy, tz).setType(
                        dy == 2 ? Material.CREAKING_HEART : Material.PALE_OAK_LOG, false);
            }
            for (int lx = -2; lx <= 2; lx++) {
                for (int lz = -2; lz <= 2; lz++) {
                    for (int ly = 6; ly <= 8; ly++) {
                        if (Math.abs(lx) + Math.abs(lz) + (ly - 6) <= 4) {
                            Block leaf = world.getBlockAt(tx + lx, floorY + ly, tz + lz);
                            if (leaf.getType().isAir()) {
                                leaf.setType(Material.PALE_OAK_LEAVES, false);
                            }
                        }
                    }
                    if (Math.abs(lx) <= 1 && Math.abs(lz) <= 1 && (lx != 0 || lz != 0) && ((lx + lz) & 1) == 0) {
                        Block vine = world.getBlockAt(tx + lx, floorY + 5, tz + lz);
                        if (vine.getType().isAir()) {
                            vine.setType(Material.PALE_HANGING_MOSS, false);
                        }
                    }
                }
            }
        }

        // Soul Lantern Pale Oak Pillars around inner ring
        for (int[] col : new int[][]{{-8, -8}, {8, -8}, {-8, 8}, {8, 8}, {0, -15}}) {
            for (int y = floorY + 1; y <= floorY + 5; y++) {
                world.getBlockAt(col[0], y, col[1]).setType(
                        (y == floorY + 3) ? Material.CREAKING_HEART : Material.PALE_OAK_LOG, false);
            }
            world.getBlockAt(col[0], floorY + 6, col[1]).setType(Material.SOUL_LANTERN, false);
        }

        // Center Pale Garden Sanctuary Shrine
        world.getBlockAt(0, floorY - 1, 0).setType(Material.CRYING_OBSIDIAN, false);
        world.getBlockAt(0, floorY, 0).setType(Material.BEACON, false);
        world.getBlockAt(0, floorY + 1, 0).setType(Material.PURPLE_STAINED_GLASS, false);
        spawnFloatingSymbol(world, 0.5, floorY + 3.2, 0.5, Material.CREAKING_HEART, 1.35f);
        spawnHologram(world, 0.5, floorY + 5.0, 0.5,
                "&4&l☠ HORROR SMP — PALE OAK NIGHTMARE ☠\n&7Perpetual Midnight · Pale Garden Creakings · Herobrine · Sanity\n&fHub: &c/horror &8| &c/sanity &8| &c/horror shop &8| &7Rituals & Obelisks");

        // West Herobrine Altar Showcase Alcove (x=-12, z=0)
        for (int ax = -13; ax <= -11; ax++) {
            for (int az = -1; az <= 1; az++) {
                world.getBlockAt(ax, floorY, az).setType(Material.GOLD_BLOCK, false);
            }
        }
        world.getBlockAt(-12, floorY + 1, 0).setType(Material.NETHERRACK, false);
        world.getBlockAt(-12, floorY + 2, 0).setType(Material.SOUL_FIRE, false);
        for (int[] rt : new int[][]{{-13, 0}, {-11, 0}, {-12, -1}, {-12, 1}}) {
            world.getBlockAt(rt[0], floorY + 1, rt[1]).setType(Material.REDSTONE_TORCH, false);
        }
        spawnHologram(world, -12.0, floorY + 4.3, 0.5,
                "&4&l⚡ HEROBRINE ALTAR ⚡\n&7Build 3x3 Gold + Netherrack + Redstone Torches\n&7& ignite in the Wilds — &cHe watches every shadow!");

        // Soul Fire Braziers
        for (int[] brazier : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) {
            world.getBlockAt(brazier[0], floorY + 1, brazier[1]).setType(Material.SOUL_SAND, false);
            world.getBlockAt(brazier[0], floorY + 2, brazier[1]).setType(Material.SOUL_FIRE, false);
        }

        // 2 Non-Lethal Sanctuary Creaking Watchers (freeze when gazed upon!)
        NamespacedKey watcherKey = new NamespacedKey("cyberbootstrap", "spawn_watcher");
        for (double wx : new double[]{-10.5, 11.5}) {
            Location wLoc = new Location(world, wx, floorY + 1.0, 6.5, wx < 0 ? -135f : 135f, 0f);
            world.spawn(wLoc, Creaking.class, c -> {
                c.customName(AMPERSAND.deserialize("&8&l☠ SANCTUARY WATCHER"));
                c.setCustomNameVisible(true);
                c.setInvulnerable(true);
                c.setPersistent(true);
                c.setRemoveWhenFarAway(false);
                c.getPersistentDataContainer().set(watcherKey, PersistentDataType.BYTE, (byte) 1);
            });
        }

        // South Wilderness Drop Portal
        for (int dx = -3; dx <= 3; dx++) {
            world.getBlockAt(dx, floorY, 14).setType(Material.CRYING_OBSIDIAN, false);
            for (int h = 1; h <= 5; h++) {
                world.getBlockAt(dx, floorY + h, 14).setType(
                        (Math.abs(dx) == 3 || h == 5) ? Material.PALE_OAK_LOG : Material.RED_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 0.5, floorY + 6.4, 14.5,
                "&4&l▼ DROP INTO THE PALE NIGHTMARE WILDS ▼\n&7Walk through Portal or run &c/horror rtp &8(10,000 × 10,000)");
        world.getBlockAt(-5, floorY + 1, -12).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -4.5, floorY + 2.8, -11.5, "&c&lCURSED CRATE\n&eClick for Rewards & /horror");
        world.getBlockAt(5, floorY, -12).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(5, floorY - 1, -12).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 5.5, floorY + 2.2, -11.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");
    }

    private void spawnFloatingSymbol(World world, double x, double y, double z, Material mat, float scale) {
        Location loc = new Location(world, x, y, z);
        world.spawn(loc, ItemDisplay.class, id -> {
            id.setItemStack(new ItemStack(mat));
            id.setBillboard(Display.Billboard.CENTER);
            id.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);
            id.setBrightness(new Display.Brightness(15, 15));
            id.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    id.getTransformation().getLeftRotation(),
                    new Vector3f(scale, scale, scale),
                    id.getTransformation().getRightRotation()
            ));
        });
    }

    /**
     * Builds Cyber-Survival Spawn Town around (0, spawnY, 0) PLUS the floating Sky Crate Lobby at Y=148.
     */
    public void buildSurvivalSpawnPlaza(World world, int spawnY) {
        if (world == null) {
            return;
        }
        int floorY = spawnY - 1;
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                if (dx * dx + dz * dz > 100) {
                    continue;
                }
                for (int y = floorY + 1; y <= floorY + 8; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.AIR, false);
                }
                for (int y = floorY - 3; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.STONE_BRICKS, false);
                }
                int r2 = dx * dx + dz * dz;
                Material mat = (r2 <= 9) ? Material.POLISHED_ANDESITE
                        : (r2 >= 80) ? Material.OAK_LOG
                        : ((dx == 0 || dz == 0) ? Material.SMOOTH_STONE : Material.STONE_BRICKS);
                world.getBlockAt(dx, floorY, dz).setType(mat, false);
            }
        }
        world.getBlockAt(0, floorY, 0).setType(Material.SEA_LANTERN, false);
        for (int[] c : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) {
            for (int y = floorY + 1; y <= floorY + 4; y++) {
                world.getBlockAt(c[0], y, c[1]).setType(Material.OAK_LOG, false);
            }
            world.getBlockAt(c[0], floorY + 5, c[1]).setType(Material.LANTERN, false);
        }
        world.getBlockAt(4, floorY + 1, 0).setType(Material.CRAFTING_TABLE, false);
        world.getBlockAt(4, floorY + 1, 1).setType(Material.ENDER_CHEST, false);
        world.getBlockAt(4, floorY + 1, -1).setType(Material.ANVIL, false);
        world.getBlockAt(-4, floorY + 1, 0).setType(Material.ENCHANTING_TABLE, false);
        spawnHologram(world, 0.5, floorY + 3.8, -3.5,
                "&a&lCYBER-SURVIVAL SPAWN TOWN\n&7Golden Shovel: &eClaim Land &8| &7/jobs: &aEarn Money &8| &7/ah &7& &7QuickShop\n&cSafezone ±20 blocks — Open PvP & Wilderness Beyond!");

        buildSkyModeLobby(world, 148, 0, 0, Material.LIME_STAINED_GLASS, Material.OAK_PLANKS,
                "&a&lCYBER-SURVIVAL CRATE LOBBY", "&a&l▼ JUMP IN TO START SURVIVAL ▼");
    }

    public void buildAllModeSkyLobbies() {
        World home = Bukkit.getWorld("world");
        if (home != null) {
            home.getBlockAt(-6, 65, -2).setType(Material.ENDER_CHEST, false);
            home.getBlockAt(6, 65, -2).setType(Material.ENDER_CHEST, false);
            spawnHologram(home, -5.5, 66.8, -1.5, "&6&lMYSTERY CRATE\n&eClick for Daily Reward!");
            spawnHologram(home, 6.5, 66.8, -1.5, "&b&lSERVER CRATE\n&eClick for Kits & Selector!");
        }

        buildSkyModeLobby(Bukkit.getWorld("bedwars_arena1"), 121, 0, 0,
                Material.MAGENTA_STAINED_GLASS, Material.CYAN_STAINED_GLASS,
                "&d&lBEDWARS CRATE LOBBY", "&d&l▼ JUMP TO START BEDWARS ▼");
        buildSkyModeLobby(Bukkit.getWorld("skywars_arena1"), 95, 0, 0,
                Material.YELLOW_STAINED_GLASS, Material.SMOOTH_QUARTZ,
                "&e&lSKYWARS CRATE LOBBY", "&e&l▼ JUMP TO START SKYWARS ▼");
        buildSkyModeLobby(Bukkit.getWorld("duels_arena1"), 85, 0, 0,
                Material.BLUE_STAINED_GLASS, Material.SMOOTH_QUARTZ,
                "&9&l1.8 DUELS CRATE LOBBY", "&9&l▼ JUMP INTO DUELS ARENA ▼");

        addBalconyCrateAndHole(Bukkit.getWorld("pvp_mace"), 84, 0, 2, 0, -3, "&5&lMACE CRATE LOBBY");
        addBalconyCrateAndHole(Bukkit.getWorld("pvp_spear"), 84, 0, -16, 0, -21, "&3&lSPEAR CRATE LOBBY");
        addBalconyCrateAndHole(Bukkit.getWorld("pvp_elytra"), 87, 0, 2, 0, -3, "&b&lELYTRA CRATE LOBBY");
    }

    private void buildSkyModeLobby(World world, int standY, int holeX, int holeZ,
                                   Material trimMat, Material deckMat,
                                   String lobbyTitle, String holeTitle) {
        if (world == null) {
            return;
        }
        int floorY = standY - 1;
        fill(world, -9, floorY + 1, -9, 9, floorY + 7, 9, Material.AIR);
        fill(world, -9, floorY, -9, 9, floorY, 9, deckMat);
        for (int i = -9; i <= 9; i++) {
            world.getBlockAt(i, floorY, -9).setType(trimMat, false);
            world.getBlockAt(i, floorY, 9).setType(trimMat, false);
            world.getBlockAt(-9, floorY, i).setType(trimMat, false);
            world.getBlockAt(9, floorY, i).setType(trimMat, false);
            world.getBlockAt(i, floorY + 1, -9).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(i, floorY + 1, 9).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(-9, floorY + 1, i).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(9, floorY + 1, i).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
        }
        for (int[] c : new int[][]{{-9, -9}, {9, -9}, {-9, 9}, {9, 9}}) {
            world.getBlockAt(c[0], floorY + 2, c[1]).setType(Material.SEA_LANTERN, false);
        }

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    for (int y = floorY - 3; y <= floorY + 1; y++) {
                        world.getBlockAt(holeX + dx, y, holeZ + dz).setType(Material.AIR, false);
                    }
                } else {
                    world.getBlockAt(holeX + dx, floorY, holeZ + dz).setType(Material.SEA_LANTERN, false);
                }
            }
        }

        world.getBlockAt(-5, floorY + 1, -6).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -4.5, floorY + 2.8, -5.5, "&6&lMODE CRATE\n&eClick for Daily Reward & Menu!");
        world.getBlockAt(5, floorY, -6).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(5, floorY - 1, -6).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 5.5, floorY + 2.2, -5.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");

        spawnHologram(world, holeX + 0.5, floorY + 3.2, holeZ + 0.5, holeTitle);
        spawnHologram(world, 0.5, floorY + 3.5, -7.2, lobbyTitle);
    }

    private void addBalconyCrateAndHole(World world, int standY, int holeX, int holeZ,
                                        int backCenterX, int backCenterZ, String title) {
        if (world == null) {
            return;
        }
        int floorY = standY - 1;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.getBlockAt(holeX + dx, floorY, holeZ + dz).setType(Material.AIR, false);
                world.getBlockAt(holeX + dx, floorY + 1, holeZ + dz).setType(Material.AIR, false);
            }
        }
        world.getBlockAt(backCenterX - 3, floorY + 1, backCenterZ).setType(Material.ENDER_CHEST, false);
        world.getBlockAt(backCenterX + 3, floorY, backCenterZ).setType(Material.EMERALD_BLOCK, false);
        spawnHologram(world, backCenterX - 2.5, floorY + 2.7, backCenterZ + 0.5, "&6&lMODE CRATE");
        spawnHologram(world, backCenterX + 3.5, floorY + 2.2, backCenterZ + 0.5, "&a&l◀ HOME LOBBY");
        spawnHologram(world, holeX + 0.5, floorY + 2.9, holeZ + 0.5, "&b&l▼ JUMP TO FIGHT ▼");
        spawnHologram(world, backCenterX + 0.5, floorY + 3.6, backCenterZ + 0.5, title);
    }

    public void spawnLobbyHolograms(World world) {
        if (world == null) {
            return;
        }
        // Clear any old holographic TextDisplay entities near spawn & outer plazas to stay idempotent
        for (Entity e : world.getEntities()) {
            if (e instanceof TextDisplay && e.getLocation().distanceSquared(new Location(world, 0, 70, 0)) < 10000) {
                e.remove();
            }
        }

        spawnHologram(world, 0.5, 68.8, -3.5,
                "&b&lCYBER&d&lCRAFT &fNETWORK\n&7Purpur 1.21.11 &8· &f1.8 – 1.21+ Crossplay\n&eUse Hotbar Items, Portals, or &b/menu");

        spawnHologram(world, 0.5, 72.2, -22.5,
                "&d&l★ GRAND NETWORK STARGATE ★\n&7Walk to NPCs or use &b/menu &7to Launch!");
        spawnHologram(world, 22.5, 70.5, 0.5,
                "&6&lELEMENTAL SMP\n&e8 Elements · Forge · Titans + &5★Shadow/Void\n&7/cyberwarp elemental_smp");
        spawnHologram(world, -22.5, 70.5, 0.5,
                "&a&lCYBER-SURVIVAL\n&7Claims · QuickShop · Auctions · Jobs\n&7/cyberwarp cyber_survival");
        spawnHologram(world, 0.5, 70.5, 22.5,
                "&5&l1.21 PvP & 1.8 DUELS\n&dMace &8· &bSpear &8· &fElytra &8· &9Classic Duels");
        spawnHologram(world, 19.5, 71.0, 16.5,
                "&d&lCYBER PARKOUR\n&7Use &fCyber Wings (Feather) &7to Explore Districts!");

        spawnHologram(world, -27.5, 70.5, -41.5,
                "&6&l★ GOD SMP (HAND OF GOD) ★\n&e9 Divine Powers · 30 XP Levels\n&7/cyberwarp god_smp");
        spawnHologram(world, 28.5, 70.5, -41.5,
                "&c&l⚡ UNSTABLE SMP ⚡\n&f4 Custom Realms · Orbital Strike Rods\n&7/cyberwarp unstable_smp");
        spawnHologram(world, -27.5, 70.5, 41.5,
                "&4&l☠ HORROR SMP ☠\n&cSanity Meter · Blood Moon · Shadow Stalkers\n&7/cyberwarp horror_smp");
        spawnHologram(world, 62.5, 70.5, 0.5,
                "&b&lCYBER COLISEUM & PARKOUR\n&7East District · Sparring & Sky Parkour!");
        spawnHologram(world, -62.5, 70.5, 0.5,
                "&2&lENCHANTED ARBORETUM\n&7West District · Glowing Willow Gardens!");
        spawnHologram(world, 0.5, 70.5, -60.5,
                "&d&lGRAND CYBER PANTHEON\n&7North Promenade · Explore All 11 Modes!");
        spawnHologram(world, 0.5, 66.8, 16.5, "&a&l▲ LAUNCH PAD ▲\n&7Step to Rocket High!");
        spawnHologram(world, 0.5, 66.8, -33.5, "&a&l▲ SMP PROMENADE BOOST ▲\n&7Step to Launch North!");
    }

    private void spawnHologram(World world, double x, double y, double z, String legacyText) {
        Location loc = new Location(world, x, y, z);
        world.spawn(loc, TextDisplay.class, td -> {
            td.text(AMPERSAND.deserialize(legacyText));
            td.setBillboard(Display.Billboard.CENTER);
            td.setShadowed(true);
            td.setBackgroundColor(Color.fromARGB(135, 10, 12, 24));
            td.setLineWidth(240);
            td.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    td.getTransformation().getLeftRotation(),
                    new Vector3f(1.1f, 1.1f, 1.1f),
                    td.getTransformation().getRightRotation()
            ));
        });
    }

    private void addMossPlanterOps(List<BlockOp> ops, String w, int cx, int y, int cz) {
        ops.add(new BlockOp(w, cx - 2, y, cz - 2, cx + 2, y, cz + 2, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, cx - 1, y, cz - 1, cx + 1, y, cz + 1, Material.MOSS_BLOCK));
        ops.add(new BlockOp(w, cx - 1, y + 1, cz - 1, cx - 1, y + 1, cz - 1, Material.FLOWERING_AZALEA));
        ops.add(new BlockOp(w, cx + 1, y + 1, cz + 1, cx + 1, y + 1, cz + 1, Material.PINK_PETALS));
        ops.add(new BlockOp(w, cx, y + 1, cz, cx, y + 1, cz, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, cx, y + 2, cz, cx, y + 2, cz, Material.CYAN_STAINED_GLASS));
    }

    private void addSkyscraperOps(List<BlockOp> ops, String w, int cx, int cz, boolean cyanPrimary, boolean northSide) {
        int baseY = 54;
        int topY = 98;
        Material neonA = cyanPrimary ? Material.CYAN_STAINED_GLASS : Material.MAGENTA_STAINED_GLASS;
        Material neonB = cyanPrimary ? Material.MAGENTA_STAINED_GLASS : Material.CYAN_STAINED_GLASS;

        // Tower foundation + lower plaza collar
        ops.add(new BlockOp(w, cx - 5, baseY, cz - 5, cx + 5, 64, cz + 5, Material.POLISHED_BASALT));
        ops.add(new BlockOp(w, cx - 4, 65, cz - 4, cx + 4, 84, cz + 4, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, cx - 3, 65, cz - 3, cx + 3, 84, cz + 3, Material.AIR));

        // Window bands & cyberpunk recessed frames
        for (int y = 66; y <= 82; y += 4) {
            ops.add(new BlockOp(w, cx - 4, y, cz - 3, cx - 4, y + 2, cz + 3, Material.TINTED_GLASS));
            ops.add(new BlockOp(w, cx + 4, y, cz - 3, cx + 4, y + 2, cz + 3, Material.TINTED_GLASS));
            ops.add(new BlockOp(w, cx - 3, y, cz - 4, cx + 3, y + 2, cz - 4, Material.TINTED_GLASS));
            ops.add(new BlockOp(w, cx - 3, y, cz + 4, cx + 3, y + 2, cz + 4, Material.TINTED_GLASS));
        }

        // Upper tapered tower section (y=85..topY)
        ops.add(new BlockOp(w, cx - 3, 85, cz - 3, cx + 3, topY, cz + 3, Material.DEEPSLATE_TILES));
        ops.add(new BlockOp(w, cx - 2, 85, cz - 2, cx + 2, topY - 1, cz + 2, Material.AIR));
        for (int y = 87; y <= topY - 3; y += 3) {
            ops.add(new BlockOp(w, cx - 3, y, cz - 2, cx - 3, y + 1, cz + 2, Material.CYAN_STAINED_GLASS));
            ops.add(new BlockOp(w, cx + 3, y, cz - 2, cx + 3, y + 1, cz + 2, Material.CYAN_STAINED_GLASS));
            ops.add(new BlockOp(w, cx - 2, y, cz - 3, cx + 2, y + 1, cz - 3, Material.MAGENTA_STAINED_GLASS));
            ops.add(new BlockOp(w, cx - 2, y, cz + 3, cx + 2, y + 1, cz + 3, Material.MAGENTA_STAINED_GLASS));
        }

        // Vertical glowing neon corner ribs backed by Sea Lanterns
        int[][] corners = {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}};
        for (int i = 0; i < corners.length; i++) {
            int rx = cx + corners[i][0];
            int rz = cz + corners[i][1];
            Material glass = (i % 2 == 0) ? neonA : neonB;
            ops.add(new BlockOp(w, rx, 65, rz, rx, 84, rz, glass));
        }
        for (int y = 68; y <= 84; y += 4) {
            ops.add(new BlockOp(w, cx - 4, y, cz, cx - 4, y, cz, Material.SEA_LANTERN));
            ops.add(new BlockOp(w, cx + 4, y, cz, cx + 4, y, cz, Material.SEA_LANTERN));
            ops.add(new BlockOp(w, cx, y, cz - 4, cx, y, cz - 4, Material.SEA_LANTERN));
            ops.add(new BlockOp(w, cx, y, cz + 4, cx, y, cz + 4, Material.SEA_LANTERN));
        }

        // Biophilic terrace ring at y=76
        ops.add(new BlockOp(w, cx - 5, 75, cz - 5, cx + 5, 75, cz + 5, Material.POLISHED_BASALT));
        ops.add(new BlockOp(w, cx - 4, 75, cz - 4, cx + 4, 75, cz + 4, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, cx - 5, 76, cz - 5, cx - 4, 76, cz - 4, Material.MOSS_BLOCK));
        ops.add(new BlockOp(w, cx + 4, 76, cz + 4, cx + 5, 76, cz + 5, Material.MOSS_BLOCK));

        // Rooftop neon crown + glowing spire antenna
        ops.add(new BlockOp(w, cx - 3, topY, cz - 3, cx + 3, topY, cz + 3, Material.POLISHED_BASALT));
        ops.add(new BlockOp(w, cx - 2, topY + 1, cz - 2, cx + 2, topY + 1, cz + 2, neonA));
        ops.add(new BlockOp(w, cx - 1, topY + 2, cz - 1, cx + 1, topY + 2, cz + 1, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, cx, topY + 3, cz, cx, topY + 8, cz, Material.END_ROD));
        ops.add(new BlockOp(w, cx, topY + 9, cz, cx, topY + 9, cz, Material.AMETHYST_BLOCK));

        // CASCADING WATERFALL down inner-facing wall into walled Prismarine Catch Basin!
        int wfX = cx + (cx < 0 ? 5 : -5);
        int wfZ = cz + (northSide ? 4 : -4);
        int sideStep = cx < 0 ? 1 : -1;
        // Backing & containment chute so water drops cleanly inside channel
        ops.add(new BlockOp(w, wfX, 62, wfZ - 1, wfX, 81, wfZ - 1, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, wfX, 62, wfZ + 1, wfX, 81, wfZ + 1, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, wfX + sideStep, 63, wfZ - 1, wfX + sideStep, 80, wfZ + 1, Material.CYAN_STAINED_GLASS_PANE));
        ops.add(new BlockOp(w, wfX + sideStep, 63, wfZ, wfX + sideStep, 80, wfZ, Material.LIGHT_BLUE_STAINED_GLASS_PANE));
        // Illuminated Sea Lantern wall behind water column
        for (int y = 64; y <= 80; y += 3) {
            ops.add(new BlockOp(w, wfX - sideStep, y, wfZ, wfX - sideStep, y, wfZ, Material.SEA_LANTERN));
        }
        // Catch basin at ground level
        ops.add(new BlockOp(w, wfX - 1, 61, wfZ - 2, wfX + 1, 61, wfZ + 2, Material.PRISMARINE_BRICKS));
        ops.add(new BlockOp(w, wfX, 62, wfZ, wfX, 62, wfZ, Material.SEA_LANTERN));
        // Water column inside contained chute
        ops.add(new BlockOp(w, wfX, 63, wfZ, wfX, 81, wfZ, Material.WATER, false));
    }

    private void addSkyBridgeX(List<BlockOp> ops, String w, int x1, int x2, int z, int y) {
        ops.add(new BlockOp(w, x1, y, z - 1, x2, y, z + 1, Material.CYAN_STAINED_GLASS));
        ops.add(new BlockOp(w, x1, y, z, x2, y, z, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, x1, y + 1, z - 1, x2, y + 1, z - 1, Material.MAGENTA_STAINED_GLASS_PANE));
        ops.add(new BlockOp(w, x1, y + 1, z + 1, x2, y + 1, z + 1, Material.MAGENTA_STAINED_GLASS_PANE));
    }

    private void addSkyBridgeZ(List<BlockOp> ops, String w, int x, int z1, int z2, int y) {
        ops.add(new BlockOp(w, x - 1, y, z1, x + 1, y, z2, Material.MAGENTA_STAINED_GLASS));
        ops.add(new BlockOp(w, x, y, z1, x, y, z2, Material.SEA_LANTERN));
        ops.add(new BlockOp(w, x - 1, y + 1, z1, x - 1, y + 1, z2, Material.CYAN_STAINED_GLASS_PANE));
        ops.add(new BlockOp(w, x + 1, y + 1, z1, x + 1, y + 1, z2, Material.CYAN_STAINED_GLASS_PANE));
    }

    private void addGiantGlowingWillowOps(List<BlockOp> ops, String w, int tx, int baseY, int tz, int height) {
        // Twisted mangrove wood trunk & spreading root buttresses
        ops.add(new BlockOp(w, tx - 1, baseY, tz - 1, tx + 1, baseY, tz + 1, Material.MANGROVE_ROOTS));
        for (int dy = 0; dy < height; dy++) {
            int ox = (dy > height / 2) ? (tx < 0 ? 1 : -1) : 0;
            int oz = (dy > height * 2 / 3) ? (tz < 0 ? 1 : -1) : 0;
            ops.add(new BlockOp(w, tx + ox, baseY + dy, tz + oz, tx + ox, baseY + dy, tz + oz, Material.MANGROVE_WOOD));
            if (dy < height / 2) {
                ops.add(new BlockOp(w, tx, baseY + dy, tz, tx, baseY + dy, tz, Material.DARK_OAK_WOOD));
            }
        }
        int cx = tx + (tx < 0 ? 1 : -1);
        int cz = tz + (tz < 0 ? 1 : -1);
        int crownY = baseY + height;

        // Lush flowering azalea dome canopy
        ops.add(new BlockOp(w, cx - 4, crownY - 1, cz - 4, cx + 4, crownY + 1, cz + 4, Material.AZALEA_LEAVES));
        ops.add(new BlockOp(w, cx - 3, crownY + 1, cz - 3, cx + 3, crownY + 2, cz + 3, Material.FLOWERING_AZALEA_LEAVES));
        ops.add(new BlockOp(w, cx - 1, crownY, cz - 1, cx + 1, crownY, cz + 1, Material.SHROOMLIGHT));

        // Hanging glowing willow tendrils around the rim (glow berries / shroomlights / lanterns)
        int[][] rims = {
                {-4, -2}, {-4, 2}, {4, -2}, {4, 2},
                {-2, -4}, {2, -4}, {-2, 4}, {2, 4},
                {-3, -3}, {3, -3}, {-3, 3}, {3, 3}
        };
        for (int i = 0; i < rims.length; i++) {
            int vx = cx + rims[i][0];
            int vz = cz + rims[i][1];
            int len = 3 + (i % 4);
            ops.add(new BlockOp(w, vx, crownY - 1 - len, vz, vx, crownY - 2, vz, Material.CAVE_VINES_PLANT));
            ops.add(new BlockOp(w, vx, crownY - 2 - len, vz, vx, crownY - 2 - len, vz, Material.CAVE_VINES));
            if (i % 3 == 0) {
                ops.add(new BlockOp(w, vx, crownY - 1, vz, vx, crownY - 1, vz, Material.SHROOMLIGHT));
            } else if (i % 3 == 1) {
                ops.add(new BlockOp(w, vx, crownY - 2, vz, vx, crownY - 2, vz, Material.SPORE_BLOSSOM));
            }
        }
    }

    private void addCyberPortalOps(List<BlockOp> ops, String w, int px, int baseY, int pz,
                                   boolean alongX, Material paneMat, Material beaconTint) {
        if (alongX) {
            // Obsidian + Crying Obsidian + Glass portal frame with transparent center for beacon beam
            ops.add(new BlockOp(w, px - 4, baseY - 1, pz, px + 4, baseY - 1, pz, Material.POLISHED_BASALT));
            ops.add(new BlockOp(w, px - 4, baseY, pz, px - 4, baseY + 6, pz, Material.OBSIDIAN));
            ops.add(new BlockOp(w, px + 4, baseY, pz, px + 4, baseY + 6, pz, Material.OBSIDIAN));
            ops.add(new BlockOp(w, px - 3, baseY, pz, px - 3, baseY + 5, pz, Material.CRYING_OBSIDIAN));
            ops.add(new BlockOp(w, px + 3, baseY, pz, px + 3, baseY + 5, pz, Material.CRYING_OBSIDIAN));
            ops.add(new BlockOp(w, px - 3, baseY + 6, pz, px + 3, baseY + 6, pz, Material.CRYING_OBSIDIAN));
            ops.add(new BlockOp(w, px - 2, baseY + 7, pz, px + 2, baseY + 7, pz, Material.OBSIDIAN));
            ops.add(new BlockOp(w, px - 2, baseY + 1, pz, px + 2, baseY + 5, pz, paneMat));
            ops.add(new BlockOp(w, px, baseY + 6, pz, px, baseY + 7, pz, beaconTint));
            ops.add(new BlockOp(w, px - 4, baseY + 7, pz, px - 4, baseY + 8, pz, Material.END_ROD));
            ops.add(new BlockOp(w, px + 4, baseY + 7, pz, px + 4, baseY + 8, pz, Material.END_ROD));
        } else {
            ops.add(new BlockOp(w, px, baseY - 1, pz - 4, px, baseY - 1, pz + 4, Material.POLISHED_BASALT));
            ops.add(new BlockOp(w, px, baseY, pz - 4, px, baseY + 6, pz - 4, Material.OBSIDIAN));
            ops.add(new BlockOp(w, px, baseY, pz + 4, px, baseY + 6, pz + 4, Material.OBSIDIAN));
            ops.add(new BlockOp(w, px, baseY, pz - 3, px, baseY + 5, pz - 3, Material.CRYING_OBSIDIAN));
            ops.add(new BlockOp(w, px, baseY, pz + 3, px, baseY + 5, pz + 3, Material.CRYING_OBSIDIAN));
            ops.add(new BlockOp(w, px, baseY + 6, pz - 3, px, baseY + 6, pz + 3, Material.CRYING_OBSIDIAN));
            ops.add(new BlockOp(w, px, baseY + 7, pz - 2, px, baseY + 7, pz + 2, Material.OBSIDIAN));
            ops.add(new BlockOp(w, px, baseY + 1, pz - 2, px, baseY + 5, pz + 2, paneMat));
            ops.add(new BlockOp(w, px, baseY + 6, pz, px, baseY + 7, pz, beaconTint));
            ops.add(new BlockOp(w, px, baseY + 7, pz - 4, px, baseY + 8, pz - 4, Material.END_ROD));
            ops.add(new BlockOp(w, px, baseY + 7, pz + 4, px, baseY + 8, pz + 4, Material.END_ROD));
        }
        // Live Beacon Beam piercing straight up through the transparent portal field & keystone
        addBeaconOps(ops, w, px, baseY - 5, pz, beaconTint);
    }

    private void addBeaconOps(List<BlockOp> ops, String w, int x, int beaconBaseY, int z, Material glassTint) {
        ops.add(new BlockOp(w, x - 1, beaconBaseY, z - 1, x + 1, beaconBaseY, z + 1, Material.IRON_BLOCK));
        ops.add(new BlockOp(w, x, beaconBaseY + 1, z, x, beaconBaseY + 1, z, Material.BEACON));
        ops.add(new BlockOp(w, x, beaconBaseY + 2, z, x, beaconBaseY + 4, z, glassTint));
    }

    private void addFloatingHolographicIslandOps(List<BlockOp> ops, String w, int cx, int cy, int cz, Material ringPane) {
        // Tapered crystal & deepslate underside
        ops.add(new BlockOp(w, cx, cy - 5, cz, cx, cy - 4, cz, Material.AMETHYST_CLUSTER));
        ops.add(new BlockOp(w, cx, cy - 3, cz, cx, cy - 3, cz, Material.AMETHYST_BLOCK));
        ops.add(new BlockOp(w, cx - 1, cy - 2, cz - 1, cx + 1, cy - 2, cz + 1, Material.POLISHED_DEEPSLATE));
        ops.add(new BlockOp(w, cx - 2, cy - 1, cz - 2, cx + 2, cy - 1, cz + 2, Material.POLISHED_BASALT));
        // Mossy grass cap + central lantern
        ops.add(new BlockOp(w, cx - 3, cy, cz - 3, cx + 3, cy, cz + 3, Material.MOSS_BLOCK));
        ops.add(new BlockOp(w, cx, cy, cz, cx, cy, cz, Material.SEA_LANTERN));
        // Miniature glowing tree
        ops.add(new BlockOp(w, cx, cy + 1, cz, cx, cy + 3, cz, Material.MANGROVE_WOOD));
        ops.add(new BlockOp(w, cx - 2, cy + 3, cz - 2, cx + 2, cy + 4, cz + 2, Material.FLOWERING_AZALEA_LEAVES));
        ops.add(new BlockOp(w, cx, cy + 4, cz, cx, cy + 4, cz, Material.SHROOMLIGHT));
        // Holographic stained glass orbit nodes around the island
        int[][] holoPts = {{-5, 0}, {5, 0}, {0, -5}, {0, 5}, {-4, -4}, {4, -4}, {-4, 4}, {4, 4}};
        for (int i = 0; i < holoPts.length; i++) {
            int hx = cx + holoPts[i][0];
            int hz = cz + holoPts[i][1];
            ops.add(new BlockOp(w, hx, cy + 1, hz, hx, cy + 1, hz, ringPane));
            if (i % 2 == 0) {
                ops.add(new BlockOp(w, hx, cy, hz, hx, cy, hz, Material.END_ROD));
            }
        }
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

        fill(world, -11, 64, -1, -9, 64, 1, Material.LIGHT_BLUE_CONCRETE);
        fill(world, 9, 64, -1, 11, 64, 1, Material.RED_CONCRETE);
    }

    public void buildSafeWaitingPad(World world, Material accent) {
        if (world == null) {
            return;
        }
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
                "arena-builds/elytra-skyforge.txt",
                "arena-builds/bedwars-islands.txt",
                "arena-builds/skywars-islands.txt"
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
        final int maxBlocksPerSlice = 4000;
        final long maxNanosPerSlice = 28_000_000L; // keep every tick well below Paper's 10s watchdog

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            long start = System.nanoTime();
            long blocksPlaced = 0;
            while (index[0] < ops.size()) {
                BlockOp op = ops.get(index[0]);
                long vol = op.volume();
                if (blocksPlaced > 0 && (blocksPlaced + vol > maxBlocksPerSlice
                        || (System.nanoTime() - start) >= maxNanosPerSlice)) {
                    break;
                }
                World world = Bukkit.getWorld(op.worldName());
                if (world != null) {
                    fillWithSpecials(world, op.x1(), op.y1(), op.z1(),
                            op.x2(), op.y2(), op.z2(), op.material(), op.blockData(), op.applyPhysics());
                }
                blocksPlaced += vol;
                index[0]++;
                if ((System.nanoTime() - start) >= maxNanosPerSlice) {
                    break;
                }
            }

            if (index[0] >= ops.size()) {
                task.cancel();
                Bukkit.getScheduler().runTaskLater(plugin, onComplete, 5L);
            }
        }, 2L, 2L);
    }

    private BlockOp parseArenaLine(String line) {
        if (line.isEmpty() || line.startsWith("#")) {
            return null;
        }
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
                BlockData bd = parseBlockData(parts[11]);
                if (bd != null) {
                    return new BlockOp(worldName, x1, y1, z1, x2, y2, z2, bd.getMaterial(), bd, false);
                }
            } else if (parts[4].equals("setblock") && parts.length >= 9) {
                int x = Integer.parseInt(parts[5]);
                int y = Integer.parseInt(parts[6]);
                int z = Integer.parseInt(parts[7]);
                BlockData bd = parseBlockData(parts[8]);
                if (bd != null) {
                    return new BlockOp(worldName, x, y, z, x, y, z, bd.getMaterial(), bd, false);
                }
            }
        } catch (NumberFormatException ex) {
            plugin.getLogger().warning("Skipping malformed arena line: " + line);
        }
        return null;
    }

    private BlockData parseBlockData(String raw) {
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        if (!lower.contains("[")) {
            Material mat = parseMaterial(raw);
            return mat != null ? mat.createBlockData() : null;
        }
        try {
            return Bukkit.createBlockData(lower.startsWith("minecraft:") ? lower : "minecraft:" + lower);
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Unknown block data in arena script: " + raw);
            return null;
        }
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
        fillWithSpecials(world, x1, y1, z1, x2, y2, z2, material, null, false);
    }

    private void fillWithSpecials(World world, int x1, int y1, int z1,
                                  int x2, int y2, int z2, Material material, BlockData blockData, boolean applyPhysics) {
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
                    if (blockData != null) {
                        block.setBlockData(blockData, applyPhysics);
                    } else if (block.getType() != material) {
                        block.setType(material, applyPhysics);
                    }
                    if (material == Material.CAVE_VINES && block.getBlockData() instanceof CaveVines cv) {
                        cv.setBerries(true);
                        block.setBlockData(cv, false);
                    } else if (material == Material.CAVE_VINES_PLANT && block.getBlockData() instanceof CaveVinesPlant cvp) {
                        cvp.setBerries(true);
                        block.setBlockData(cvp, false);
                    }
                }
            }
        }
    }
}
