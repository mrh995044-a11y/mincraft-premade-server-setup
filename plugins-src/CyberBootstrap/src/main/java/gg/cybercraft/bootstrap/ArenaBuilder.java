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
     * Builds the colossal RedishSMP-inspired Dark Obsidian Gothic Cathedral (R=36, 72x72) at Y=200
     * with 4 grand Elemental Shrines, Mythic Forge & Titans showcases, central 1-of-1 Mythic
     * Shadow/Void Beacon Pedestal, and the South Obsidian Wilderness Portal at z=28.
     */
    public void buildElementalSanctuarySpawn(World world, int templeY) {
        if (world == null) {
            return;
        }
        int floorY = templeY - 1;
        for (Entity e : world.getEntities()) {
            if ((e instanceof TextDisplay || e instanceof ItemDisplay)
                    && e.getLocation().distanceSquared(new Location(world, 0.5, templeY + 2.0, 0.5)) < 2500) {
                e.remove();
            }
        }

        // Clear chamber interior & legacy compact roof
        for (int dx = -38; dx <= 38; dx++) {
            for (int dz = -38; dz <= 38; dz++) {
                if (dx * dx + dz * dz <= 1444) {
                    for (int y = floorY + 1; y <= floorY + 24; y++) {
                        world.getBlockAt(dx, y, dz).setType(Material.AIR, false);
                    }
                }
            }
        }

        // Circular Dark Obsidian Cathedral floor (R=36), gothic walls (R>=33), and vaulted dome sky oculus
        for (int dx = -36; dx <= 36; dx++) {
            for (int dz = -36; dz <= 36; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 > 1296) {
                    continue;
                }
                for (int y = floorY - 3; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.OBSIDIAN, false);
                }

                Material floorMat;
                if (r2 <= 25) {
                    floorMat = ((dx + dz) % 2 == 0) ? Material.CRYING_OBSIDIAN : Material.POLISHED_BLACKSTONE;
                } else if (r2 >= 1089) {
                    floorMat = Material.OBSIDIAN;
                } else if (Math.abs(dx) == 0 || Math.abs(dz) == 0) {
                    world.getBlockAt(dx, floorY - 1, dz).setType(Material.SHROOMLIGHT, false);
                    floorMat = Material.PURPLE_STAINED_GLASS;
                } else if (Math.abs(dx) == Math.abs(dz)) {
                    floorMat = Material.GILDED_BLACKSTONE;
                } else if (r2 >= 480 && r2 <= 540) {
                    floorMat = Material.GILDED_BLACKSTONE;
                } else {
                    floorMat = ((Math.abs(dx) + Math.abs(dz)) % 3 == 0)
                            ? Material.POLISHED_BLACKSTONE_BRICKS
                            : Material.DEEPSLATE_TILES;
                }
                world.getBlockAt(dx, floorY, dz).setType(floorMat, false);

                if (r2 >= 1089) {
                    boolean southPortalGap = (dz >= 26 && Math.abs(dx) <= 4);
                    if (!southPortalGap) {
                        for (int h = 1; h <= 15; h++) {
                            int y = floorY + h;
                            Material wallMat;
                            if (h == 1 || h == 15) {
                                wallMat = Material.OBSIDIAN;
                            } else if (h == 8) {
                                wallMat = Material.GILDED_BLACKSTONE;
                            } else if ((Math.abs(dx) <= 2 || Math.abs(dz) <= 2 || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 1)
                                    && h >= 4 && h <= 12) {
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

        // Ribbed Obsidian Dome Ceiling arching overhead with wide starlight oculus (r > 9)
        for (int dx = -34; dx <= 34; dx++) {
            for (int dz = -34; dz <= 34; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 <= 1156 && r2 >= 81) {
                    int domeOffset = Math.max(0, (int) Math.round((34.0 - Math.sqrt(r2)) * 0.30));
                    int roofY = floorY + 15 + domeOffset;
                    Material roofMat = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1 || Math.abs(dx) == Math.abs(dz))
                            ? Material.CRYING_OBSIDIAN
                            : Material.OBSIDIAN;
                    world.getBlockAt(dx, roofY, dz).setType(roofMat, false);
                }
            }
        }

        // 8 Interior Gilded Cathedral Pillars
        for (int[] col : new int[][]{{-24, -14}, {24, -14}, {-24, 14}, {24, 14}, {-14, -24}, {14, -24}, {-14, 24}, {14, 24}}) {
            for (int y = floorY + 1; y <= floorY + 14; y++) {
                world.getBlockAt(col[0], y, col[1]).setType(
                        (y % 4 == 0) ? Material.GILDED_BLACKSTONE : Material.CRYING_OBSIDIAN, false);
            }
            world.getBlockAt(col[0], floorY + 15, col[1]).setType(Material.SOUL_LANTERN, false);
        }

        // CENTRAL 1-OF-1 MYTHIC SHADOW / VOID PEDESTAL at (0, 200, 0)
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    world.getBlockAt(dx, floorY + 1, dz).setType(Material.POLISHED_BLACKSTONE, false);
                } else {
                    world.getBlockAt(dx, floorY + 1, dz).setType(Material.POLISHED_BLACKSTONE_SLAB, false);
                }
            }
        }
        world.getBlockAt(0, floorY - 1, 0).setType(Material.OBSIDIAN, false);
        world.getBlockAt(0, floorY, 0).setType(Material.BEACON, false);
        world.getBlockAt(0, floorY + 1, 0).setType(Material.PURPLE_STAINED_GLASS, false);
        world.getBlockAt(0, floorY + 2, 0).setType(Material.REINFORCED_DEEPSLATE, false);
        world.getBlockAt(0, floorY + 3, 0).setType(Material.END_PORTAL_FRAME, false);
        for (int[] corner : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
            world.getBlockAt(corner[0], floorY + 1, corner[1]).setType(Material.GILDED_BLACKSTONE, false);
            world.getBlockAt(corner[0], floorY + 2, corner[1]).setType(Material.SOUL_LANTERN, false);
        }
        spawnFloatingSymbol(world, 0.5, floorY + 4.55, 0.5, Material.DRAGON_EGG, 1.35f);
        spawnHologram(world, 0.5, floorY + 6.1, 0.5,
                "&5&l★ SHADOW / VOID &8(&d1-OF-1 MYTHIC&8)\n&7Craft: &dDragon Egg + Nether Star + 4 Elemental Cores\n&7Shift+LMB: &eQuick Burst &8| &7Casts arm &6Overcharge Strike!");

        // FOUR GRAND ELEMENTAL SHRINES at (±16, ±16)
        Object[][] pedestals = {
                {-16, -16, Material.BLAZE_POWDER, Material.RED_STAINED_GLASS, "&c&l🔥 FIRE &8(&7Offense&8)\n&7Passive: &fFire Res · Auto-Smelt · Fire Aspect\n&7Shift+LMB: &eEmber Surge &8| &7T2/T3: &eFireball / Inferno Dash"},
                {16, -16, Material.HEART_OF_THE_SEA, Material.CYAN_STAINED_GLASS, "&b&l🌊 WATER &8(&7Support & Mobility&8)\n&7Passive: &fDolphin's Grace · Water Breathing\n&7Shift+LMB: &bWave Dash &8| &7T2/T3: &bTidal Wave / Prison of Ice"},
                {16, 16, Material.EMERALD_BLOCK, Material.LIME_STAINED_GLASS, "&a&l⛰ EARTH &8(&7Defense & Tank&8)\n&7Passive: &f+2 Max Hearts · Haste I Underground\n&7Shift+LMB: &aStone Guard &8| &7T2/T3: &2Seismic Slam / Bedrock Skin"},
                {-16, 16, Material.WIND_CHARGE, Material.WHITE_STAINED_GLASS, "&f&l🌪 AIR &8(&7Speed & Evasion&8)\n&7Passive: &fSpeed I · No Fall · Double Jump\n&7Shift+LMB: &fGale Hop &8| &7T2/T3: &fWind Gust / Suffocate"}
        };
        for (Object[] p : pedestals) {
            int px = (int) p[0];
            int pz = (int) p[1];
            Material icon = (Material) p[2];
            Material glassGlow = (Material) p[3];
            String label = (String) p[4];

            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    world.getBlockAt(px + dx, floorY, pz + dz).setType(Material.POLISHED_BLACKSTONE, false);
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                        world.getBlockAt(px + dx, floorY + 1, pz + dz).setType(Material.GILDED_BLACKSTONE, false);
                        world.getBlockAt(px + dx, floorY + 2, pz + dz).setType(Material.END_ROD, false);
                    }
                }
            }
            world.getBlockAt(px, floorY, pz).setType(Material.SHROOMLIGHT, false);
            world.getBlockAt(px, floorY + 1, pz).setType(Material.GOLD_BLOCK, false);
            world.getBlockAt(px, floorY + 2, pz).setType(glassGlow, false);
            world.getBlockAt(px, floorY + 3, pz).setType(Material.GILDED_BLACKSTONE, false);

            spawnFloatingSymbol(world, px + 0.5, floorY + 4.45, pz + 0.5, icon, 1.3f);
            spawnHologram(world, px + 0.5, floorY + 6.0, pz + 0.5, label);
        }

        // West Showcase Alcove (-26, 0): Mythic Forge & Lightning/Frost
        world.getBlockAt(-26, floorY + 1, 0).setType(Material.ANVIL, false);
        world.getBlockAt(-26, floorY, -1).setType(Material.SHROOMLIGHT, false);
        world.getBlockAt(-26, floorY, 1).setType(Material.SHROOMLIGHT, false);
        spawnFloatingSymbol(world, -26.0, floorY + 3.0, 0.5, Material.NETHERITE_SWORD, 1.25f);
        spawnHologram(world, -26.0, floorY + 4.5, 0.5, "&e&l⚒ ELEMENTAL FORGE ⚒\n&7Craft Mythic Elemental Weapons!\n&fRun: &6/element forge");

        // East Showcase Alcove (+26, 0): Titans & Ascension
        world.getBlockAt(26, floorY + 1, 0).setType(Material.DRAGON_HEAD, false);
        world.getBlockAt(26, floorY, -1).setType(Material.SHROOMLIGHT, false);
        world.getBlockAt(26, floorY, 1).setType(Material.SHROOMLIGHT, false);
        spawnFloatingSymbol(world, 26.5, floorY + 3.0, 0.5, Material.NETHER_STAR, 1.25f);
        spawnHologram(world, 26.5, floorY + 4.5, 0.5, "&c&l☠ ELEMENTAL TITANS ☠\n&7Fight Phase 2 Herald Bosses!\n&fRun: &6/element boss &8| &e/element prestige");

        // SOUTH OBSIDIAN WILDERNESS PORTAL ARCHWAY (z=28)
        for (int dx = -3; dx <= 3; dx++) {
            world.getBlockAt(dx, floorY, 28).setType(Material.GILDED_BLACKSTONE, false);
            for (int h = 1; h <= 6; h++) {
                if (Math.abs(dx) == 3 || h == 6) {
                    world.getBlockAt(dx, floorY + h, 28).setType(Material.CRYING_OBSIDIAN, false);
                } else {
                    world.getBlockAt(dx, floorY + h, 28).setType(Material.PURPLE_STAINED_GLASS_PANE, false);
                }
            }
        }
        spawnHologram(world, 0.5, floorY + 7.4, 28.5,
                "&d&l▼ ENTER ELEMENTAL WILDERNESS ▼\n&fWalk through Portal or run &b/element rtp\n&a48h PvP Grace Period · 10,000 × 10,000 Border!");

        // NORTH SPAWN UTILITIES (Crate, Return Pad, Cathedral Welcome)
        world.getBlockAt(-8, floorY + 1, -20).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -7.5, floorY + 2.8, -19.5, "&6&lELEMENTAL CRATE\n&eClick for Roulette Rewards & /element");
        world.getBlockAt(8, floorY, -20).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(8, floorY - 1, -20).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 8.5, floorY + 2.2, -19.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");

        spawnHologram(world, 0.5, floorY + 5.2, -27.5,
                "&6&l⚡ GRAND ELEMENTAL CATHEDRAL ⚡\n&f6 Starter Elements + &2Nature &f+ &51-of-1 Shadow/Void\n&7Shift+LMB Quick Surge &8| &6Overcharge Resonance &8| &e/element");
    }

    public void buildGodSmpOlympusSpawn(World world, int templeY) {
        if (world == null) return;
        int floorY = templeY - 1;
        for (Entity e : world.getEntities()) {
            if ((e instanceof TextDisplay || e instanceof ItemDisplay)
                    && e.getLocation().distanceSquared(new Location(world, 0.5, templeY + 2.0, 0.5)) < 2500) {
                e.remove();
            }
        }
        fill(world, -38, floorY + 1, -38, 38, floorY + 24, 38, Material.AIR);
        for (int dx = -36; dx <= 36; dx++) {
            for (int dz = -36; dz <= 36; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 > 1296) continue;
                for (int y = floorY - 2; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.QUARTZ_BRICKS, false);
                }
                Material floor = (r2 <= 25) ? Material.GOLD_BLOCK
                        : (r2 >= 1150) ? Material.GOLD_BLOCK
                        : (Math.abs(dx) == 0 || Math.abs(dz) == 0) ? Material.GILDED_BLACKSTONE
                        : ((dx + dz) % 2 == 0) ? Material.SMOOTH_QUARTZ : Material.QUARTZ_BLOCK;
                world.getBlockAt(dx, floorY, dz).setType(floor, false);
                if (r2 >= 1156 && !(dz >= 26 && Math.abs(dx) <= 4)) {
                    world.getBlockAt(dx, floorY + 1, dz).setType(Material.QUARTZ_SLAB, false);
                }
            }
        }
        // 12 Towering 15-Block Olympus Colonnade Pillars
        int[][] cols = {
                {-26, -12}, {26, -12}, {-26, 12}, {26, 12},
                {-12, -26}, {12, -26}, {-12, 26}, {12, 26},
                {-20, -20}, {20, -20}, {-20, 20}, {20, 20}
        };
        for (int[] col : cols) {
            for (int y = floorY + 1; y <= floorY + 14; y++) {
                world.getBlockAt(col[0], y, col[1]).setType(Material.QUARTZ_PILLAR, false);
            }
            world.getBlockAt(col[0], floorY + 15, col[1]).setType(Material.GOLD_BLOCK, false);
            world.getBlockAt(col[0], floorY + 16, col[1]).setType(Material.SEA_LANTERN, false);
        }
        // Celestial Golden Pantheon Halo Canopy overhead (y = floorY + 16)
        for (int dx = -28; dx <= 28; dx++) {
            for (int dz = -28; dz <= 28; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 >= 576 && r2 <= 841) {
                    world.getBlockAt(dx, floorY + 16, dz).setType(
                            ((dx + dz) % 3 == 0) ? Material.GOLD_BLOCK : Material.YELLOW_STAINED_GLASS, false);
                }
            }
        }
        // 4 Divine Power Preview Brazier Shrines at (±16, ±16)
        Object[][] shrines = {
                {-16, -16, Material.ORANGE_STAINED_GLASS, "&6&l☀ ZEUS THUNDERBOLT"},
                {16, -16, Material.LIGHT_BLUE_STAINED_GLASS, "&b&l🔱 POSEIDON TIDAL WRATH"},
                {-16, 16, Material.PURPLE_STAINED_GLASS, "&d&l⏳ CHRONOS REALITY"},
                {16, 16, Material.LIME_STAINED_GLASS, "&e&l⚡ DIVINE AWAKENING"}
        };
        for (Object[] s : shrines) {
            int sx = (int) s[0], sz = (int) s[1];
            world.getBlockAt(sx, floorY + 1, sz).setType(Material.GOLD_BLOCK, false);
            world.getBlockAt(sx, floorY + 2, sz).setType((Material) s[2], false);
            world.getBlockAt(sx, floorY + 3, sz).setType(Material.END_ROD, false);
            spawnHologram(world, sx + 0.5, floorY + 4.4, sz + 0.5, (String) s[3]);
        }

        // West Olympus Titan Trophy & East Divine Awakening Pedestals
        world.getBlockAt(-25, floorY + 1, 0).setType(Material.GOLD_BLOCK, false);
        spawnFloatingSymbol(world, -24.5, floorY + 3.2, 0.5, Material.WITHER_SKELETON_SKULL, 1.35f);
        spawnHologram(world, -24.5, floorY + 4.8, 0.5,
                "&c&l⚔ OLYMPUS TITAN BOSS ⚔\n&7320 HP Scaled Titan · +30 XP Levels!\n&eRun: &6/god boss");
        world.getBlockAt(25, floorY + 1, 0).setType(Material.GOLD_BLOCK, false);
        spawnFloatingSymbol(world, 25.5, floorY + 3.2, 0.5, Material.TOTEM_OF_UNDYING, 1.35f);
        spawnHologram(world, 25.5, floorY + 4.8, 0.5,
                "&e&l✦ DIVINE AWAKENING ✦\n&7Shift+LMB or &6/god awaken\n&f-40% Cooldowns · 3D Golden Crown!");

        world.getBlockAt(0, floorY - 1, 0).setType(Material.GOLD_BLOCK, false);
        world.getBlockAt(0, floorY, 0).setType(Material.BEACON, false);
        world.getBlockAt(0, floorY + 1, 0).setType(Material.YELLOW_STAINED_GLASS, false);
        spawnFloatingSymbol(world, 0.5, floorY + 3.5, 0.5, Material.NETHER_STAR, 1.6f);
        spawnHologram(world, 0.5, floorY + 5.3, 0.5,
                "&6&l★ HAND OF GOD — GRAND OLYMPUS PANTHEON ★\n&e9 Divine Powers (30 XP Levels Each) · Kept on Death!\n&fCommands: &6/god &8| &6/god awaken &8| &6/god boss &8| &7Right-Click Relic");

        for (int dx = -3; dx <= 3; dx++) {
            world.getBlockAt(dx, floorY, 28).setType(Material.GOLD_BLOCK, false);
            for (int h = 1; h <= 6; h++) {
                world.getBlockAt(dx, floorY + h, 28).setType(
                        (Math.abs(dx) == 3 || h == 6) ? Material.QUARTZ_PILLAR : Material.YELLOW_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 0.5, floorY + 7.4, 28.5,
                "&e&l▼ ENTER GOD SMP WILDERNESS ▼\n&7Walk through Portal or run &6/god rtp &8(10,000 × 10,000)");
        world.getBlockAt(-8, floorY + 1, -20).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -7.5, floorY + 2.8, -19.5, "&6&lOLYMPUS CRATE\n&eClick for Roulette Rewards & /god");
        world.getBlockAt(8, floorY, -20).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(8, floorY - 1, -20).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 8.5, floorY + 2.2, -19.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");
    }

    public void buildUnstableCitadelSpawn(World world, int templeY) {
        if (world == null) return;
        int floorY = templeY - 1;
        for (Entity e : world.getEntities()) {
            if ((e instanceof TextDisplay || e instanceof ItemDisplay)
                    && e.getLocation().distanceSquared(new Location(world, 0.5, templeY + 2.0, 0.5)) < 2500) {
                e.remove();
            }
        }
        fill(world, -38, floorY + 1, -38, 38, floorY + 24, 38, Material.AIR);
        for (int dx = -36; dx <= 36; dx++) {
            for (int dz = -36; dz <= 36; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 > 1296) continue;
                for (int y = floorY - 2; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.DEEPSLATE_BRICKS, false);
                }
                Material floor = (r2 <= 25) ? Material.AMETHYST_BLOCK
                        : (r2 >= 1156) ? Material.OBSIDIAN
                        : (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) ? Material.CRYING_OBSIDIAN
                        : (Math.abs(dx) == Math.abs(dz)) ? Material.AMETHYST_BLOCK
                        : ((dx + dz) % 2 == 0) ? Material.POLISHED_BLACKSTONE : Material.DEEPSLATE_TILES;
                world.getBlockAt(dx, floorY, dz).setType(floor, false);
                if (r2 >= 1156 && !(dz >= 26 && Math.abs(dx) <= 4) && !(dx <= -26 && Math.abs(dz) <= 3)
                        && !(dx >= 26 && Math.abs(dz) <= 3) && !(dz <= -29 && Math.abs(dx) <= 3)) {
                    world.getBlockAt(dx, floorY + 1, dz).setType(Material.RED_STAINED_GLASS_PANE, false);
                }
            }
        }
        // Central Hardcore Orbital Beacon Core
        world.getBlockAt(0, floorY - 1, 0).setType(Material.AMETHYST_BLOCK, false);
        world.getBlockAt(0, floorY, 0).setType(Material.BEACON, false);
        world.getBlockAt(0, floorY + 1, 0).setType(Material.MAGENTA_STAINED_GLASS, false);
        // 8 Levitating Shattered Void Crystal Spires
        for (int[] shard : new int[][]{
                {-18, -18}, {18, -18}, {-18, 18}, {18, 18},
                {-25, -14}, {25, -14}, {-25, 14}, {25, 14}
        }) {
            for (int y = floorY + 8; y <= floorY + 16; y++) {
                world.getBlockAt(shard[0], y, shard[1]).setType(
                        (y % 3 == 0) ? Material.AMETHYST_BLOCK : Material.CRYING_OBSIDIAN, false);
            }
            world.getBlockAt(shard[0], floorY + 17, shard[1]).setType(Material.SOUL_LANTERN, false);
            world.getBlockAt(shard[0], floorY + 7, shard[1]).setType(Material.END_ROD, false);
        }
        spawnFloatingSymbol(world, 0.5, floorY + 3.5, 0.5, Material.TNT, 1.5f);
        spawnHologram(world, 0.5, floorY + 5.3, 0.5,
                "&4&l☠ UNSTABLE SMP — TRUE HARDCORE CITADEL ☠\n&c&l1 LIFE ONLY! &fDying Eliminates You Permanently From This Realm!\n&f4 Custom Realms · &c3D Orbital Strike Rods &f· &d/unstable status &8| &e/orbital");

        // West Realm Gate -> Great Sea (x=-27)
        for (int dz = -2; dz <= 2; dz++) {
            world.getBlockAt(-27, floorY, dz).setType(Material.PRISMARINE_BRICKS, false);
            for (int h = 1; h <= 5; h++) {
                world.getBlockAt(-27, floorY + h, dz).setType(
                        (Math.abs(dz) == 2 || h == 5) ? Material.PRISMARINE_BRICKS : Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, -26.5, floorY + 6.3, 0.5, "&b&l🌊 GREAT SEA REALM\n&7Flooded Archipelagos & Monuments");

        // East Realm Gate -> Farlands (x=27)
        for (int dz = -2; dz <= 2; dz++) {
            world.getBlockAt(27, floorY, dz).setType(Material.END_STONE_BRICKS, false);
            for (int h = 1; h <= 5; h++) {
                world.getBlockAt(27, floorY + h, dz).setType(
                        (Math.abs(dz) == 2 || h == 5) ? Material.END_STONE_BRICKS : Material.YELLOW_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 27.5, floorY + 6.3, 0.5, "&e&l⚡ SHATTERED FARLANDS\n&7Glitched Monoliths & Sky Spires");

        // North Realm Gate -> Underworld (z=-31)
        for (int dx = -2; dx <= 2; dx++) {
            world.getBlockAt(dx, floorY, -31).setType(Material.RED_NETHER_BRICKS, false);
            for (int h = 1; h <= 5; h++) {
                world.getBlockAt(dx, floorY + h, -31).setType(
                        (Math.abs(dx) == 2 || h == 5) ? Material.RED_NETHER_BRICKS : Material.RED_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 0.5, floorY + 6.3, -30.5, "&4&l🔥 THE UNDERWORLD\n&7Scorched Basalt Caverns & Magma Seas");

        // South Portal -> Wilderness Drop (z=28)
        for (int dx = -3; dx <= 3; dx++) {
            world.getBlockAt(dx, floorY, 28).setType(Material.AMETHYST_BLOCK, false);
            for (int h = 1; h <= 6; h++) {
                world.getBlockAt(dx, floorY + h, 28).setType(
                        (Math.abs(dx) == 3 || h == 6) ? Material.OBSIDIAN : Material.RED_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 0.5, floorY + 7.4, 28.5,
                "&c&l▼ DROP INTO SHATTERED LANDS ▼\n&4Warning: Hardcore Elimination Active! &7(/unstable rtp)");

        world.getBlockAt(-8, floorY + 1, -19).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -7.5, floorY + 2.8, -18.5, "&c&lORBITAL CRATE\n&eClick for Roulette Rewards & /unstable");
        world.getBlockAt(8, floorY, -19).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(8, floorY - 1, -19).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 8.5, floorY + 2.2, -18.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");
    }

    public void buildHorrorSanctumSpawn(World world, int templeY) {
        if (world == null) return;
        int floorY = templeY - 1;
        Location origin = new Location(world, 0.5, templeY + 2.0, 0.5);
        for (Entity e : world.getEntities()) {
            if ((e instanceof TextDisplay || e instanceof ItemDisplay || e instanceof Creaking)
                    && e.getLocation().distanceSquared(origin) < 2800) {
                e.remove();
            }
        }
        world.setDifficulty(Difficulty.HARD);
        world.setTime(18000L);
        world.setGameRule(GameRules.ADVANCE_TIME, false);

        fill(world, -38, floorY + 1, -38, 38, floorY + 26, 38, Material.AIR);
        for (int dx = -36; dx <= 36; dx++) {
            for (int dz = -36; dz <= 36; dz++) {
                int dist2 = dx * dx + dz * dz;
                if (dist2 > 1296) continue;
                for (int y = floorY - 2; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.DEEPSLATE_BRICKS, false);
                }
                Material floor;
                if (dist2 <= 12) {
                    floor = Material.CRYING_OBSIDIAN;
                } else if (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) {
                    floor = Material.PALE_OAK_PLANKS;
                } else if (Math.abs(dx) == Math.abs(dz) && dist2 < 650) {
                    floor = Material.CRIMSON_NYLIUM;
                } else if (dist2 >= 440) {
                    floor = Material.PALE_MOSS_BLOCK;
                } else {
                    floor = ((dx + dz) % 2 == 0) ? Material.DEEPSLATE_TILES : Material.POLISHED_BLACKSTONE;
                }
                world.getBlockAt(dx, floorY, dz).setType(floor, false);

                // Haunted pale-forest undergrowth, eyeblossoms & withered roses
                if (dist2 >= 400 && dist2 <= 1150 && Math.abs(dx) > 4 && Math.abs(dz) > 4) {
                    int hash = Math.abs(dx * 31 + dz * 17);
                    if (hash % 13 == 0) {
                        world.getBlockAt(dx, floorY + 1, dz).setType(Material.OPEN_EYEBLOSSOM, false);
                    } else if (hash % 19 == 0) {
                        world.getBlockAt(dx, floorY + 1, dz).setType(Material.PALE_MOSS_CARPET, false);
                    } else if (hash % 23 == 0) {
                        world.getBlockAt(dx, floorY + 1, dz).setType(Material.CLOSED_EYEBLOSSOM, false);
                    } else if (hash % 31 == 0) {
                        world.getBlockAt(dx, floorY + 1, dz).setType(Material.WITHER_ROSE, false);
                    }
                }
                // Perimeter Ruined Gothic Cathedral Walls & Iron Bars
                if (dist2 >= 1156 && !(dz >= 26 && Math.abs(dx) <= 4)) {
                    for (int h = 1; h <= 7; h++) {
                        Material wall = (h <= 2 || h == 7) ? Material.DEEPSLATE_BRICKS
                                : ((dx + dz) % 4 == 0) ? Material.CRYING_OBSIDIAN : Material.IRON_BARS;
                        if (h <= 3 || (dx + dz) % 3 == 0) {
                            world.getBlockAt(dx, floorY + h, dz).setType(wall, false);
                        }
                    }
                }
            }
        }

        // 8 Towering Haunted Gothic Ribcage Arches spanning overhead with hanging chains & soul lanterns
        for (int zArch : new int[]{-18, -6, 6, 18}) {
            for (int y = floorY + 1; y <= floorY + 16; y++) {
                world.getBlockAt(-28, y, zArch).setType(Material.DEEPSLATE_BRICKS, false);
                world.getBlockAt(28, y, zArch).setType(Material.DEEPSLATE_BRICKS, false);
            }
            for (int x = -28; x <= 28; x++) {
                int archY = floorY + 21 - Math.abs(x) / 5;
                world.getBlockAt(x, archY, zArch).setType(
                        (Math.abs(x) % 5 == 0) ? Material.BONE_BLOCK : Material.DEEPSLATE_BRICKS, false);
                if (Math.abs(x) == 10 || Math.abs(x) == 20) {
                    world.getBlockAt(x, archY - 1, zArch).setType(Material.IRON_CHAIN, false);
                    world.getBlockAt(x, archY - 2, zArch).setType(Material.IRON_CHAIN, false);
                    world.getBlockAt(x, archY - 3, zArch).setType(Material.SOUL_LANTERN, false);
                } else if (Math.abs(x) % 4 == 0) {
                    world.getBlockAt(x, archY - 1, zArch).setType(Material.PALE_HANGING_MOSS, false);
                }
            }
        }

        // 10 Ancient Twisted Pale Oak Trees with AWAKE Creaking Hearts & Hanging Moss Canopies
        int[][] treeRoots = {
                {-22, -20}, {22, -20}, {-28, -10}, {28, -10},
                {-28, 10}, {28, 10}, {-22, 20}, {22, 20}, {-14, 14}, {14, 14}
        };
        for (int[] t : treeRoots) {
            int tx = t[0], tz = t[1];
            for (int dy = 1; dy <= 9; dy++) {
                Block trunk = world.getBlockAt(tx, floorY + dy, tz);
                if (dy == 2) {
                    trunk.setType(Material.CREAKING_HEART, false);
                    if (trunk.getBlockData() instanceof org.bukkit.block.data.type.CreakingHeart chData) {
                        chData.setCreakingHeartState(org.bukkit.block.data.type.CreakingHeart.State.AWAKE);
                        chData.setNatural(true);
                        trunk.setBlockData(chData, false);
                    }
                } else {
                    trunk.setType(Material.PALE_OAK_LOG, false);
                }
            }
            for (int lx = -3; lx <= 3; lx++) {
                for (int lz = -3; lz <= 3; lz++) {
                    for (int ly = 8; ly <= 11; ly++) {
                        if (Math.abs(lx) + Math.abs(lz) + (ly - 8) <= 5) {
                            Block leaf = world.getBlockAt(tx + lx, floorY + ly, tz + lz);
                            if (leaf.getType().isAir()) {
                                leaf.setType(Material.PALE_OAK_LEAVES, false);
                            }
                        }
                    }
                    if (Math.abs(lx) <= 2 && Math.abs(lz) <= 2 && (lx != 0 || lz != 0) && ((lx + lz) & 1) == 0) {
                        Block vine = world.getBlockAt(tx + lx, floorY + 7, tz + lz);
                        if (vine.getType().isAir()) {
                            vine.setType(Material.PALE_HANGING_MOSS, false);
                        }
                    }
                }
            }
        }

        // Soul Lantern Pale Oak Pillars around inner ring
        for (int[] col : new int[][]{{-10, -10}, {10, -10}, {-10, 10}, {10, 10}, {0, -16}}) {
            for (int y = floorY + 1; y <= floorY + 6; y++) {
                world.getBlockAt(col[0], y, col[1]).setType(
                        (y == floorY + 3) ? Material.CREAKING_HEART : Material.PALE_OAK_LOG, false);
            }
            world.getBlockAt(col[0], floorY + 7, col[1]).setType(Material.SOUL_LANTERN, false);
        }

        // Center Pale Garden Sanctuary Shrine
        world.getBlockAt(0, floorY - 1, 0).setType(Material.CRYING_OBSIDIAN, false);
        world.getBlockAt(0, floorY, 0).setType(Material.BEACON, false);
        world.getBlockAt(0, floorY + 1, 0).setType(Material.RED_STAINED_GLASS, false);
        spawnFloatingSymbol(world, 0.5, floorY + 3.5, 0.5, Material.CREAKING_HEART, 1.55f);
        spawnHologram(world, 0.5, floorY + 5.4, 0.5,
                "&4&l☠ HORROR SMP — HAUNTED CATHEDRAL OF HEROBRINE ☠\n&cPerpetual Midnight · Immortal Heart-Linked Creakings · Skinwalkers · 3D Jumpscares\n&7Drop to Sanity 0% & He Summons Himself! &fCommands: &c/horror &8| &c/sanity");

        // West (-24, 0): Giant Blood-Chained Herobrine Summoning Pentagram
        for (int ax = -27; ax <= -21; ax++) {
            for (int az = -3; az <= 3; az++) {
                Material tile = (Math.abs(ax + 24) <= 1 && Math.abs(az) <= 1) ? Material.GOLD_BLOCK : Material.NETHER_WART_BLOCK;
                world.getBlockAt(ax, floorY, az).setType(tile, false);
            }
        }
        world.getBlockAt(-24, floorY + 1, 0).setType(Material.NETHERRACK, false);
        world.getBlockAt(-24, floorY + 2, 0).setType(Material.SOUL_FIRE, false);
        for (int[] rt : new int[][]{{-25, 0}, {-23, 0}, {-24, -1}, {-24, 1}, {-26, -2}, {-22, -2}, {-26, 2}, {-22, 2}}) {
            world.getBlockAt(rt[0], floorY + 1, rt[1]).setType(Material.REDSTONE_TORCH, false);
        }
        for (int[] spike : new int[][]{{-27, -3}, {-21, -3}, {-27, 3}, {-21, 3}}) {
            world.getBlockAt(spike[0], floorY + 1, spike[1]).setType(Material.BONE_BLOCK, false);
            world.getBlockAt(spike[0], floorY + 2, spike[1]).setType(Material.BONE_BLOCK, false);
            world.getBlockAt(spike[0], floorY + 3, spike[1]).setType(Material.WITHER_SKELETON_SKULL, false);
        }
        spawnHologram(world, -24.0, floorY + 4.8, 0.5,
                "&4&l⚡ HEROBRINE BLOOD ALTAR ⚡\n&7Ignite 3x3 Gold + Netherrack + Redstone Torches in the Wilds\n&c— Or let Sanity fall to 0% & Watch Him Hunt You!");

        // East (24, 0): Bone Crypt & Creaking Heart Altar
        for (int ax = 21; ax <= 27; ax++) {
            for (int az = -3; az <= 3; az++) {
                world.getBlockAt(ax, floorY, az).setType(Material.DEEPSLATE_BRICKS, false);
            }
        }
        for (int[] cage : new int[][]{{22, -2}, {26, -2}, {22, 2}, {26, 2}}) {
            for (int y = floorY + 1; y <= floorY + 3; y++) {
                world.getBlockAt(cage[0], y, cage[1]).setType(Material.BONE_BLOCK, false);
            }
            world.getBlockAt(cage[0], floorY + 4, cage[1]).setType(Material.SOUL_LANTERN, false);
        }
        world.getBlockAt(24, floorY + 1, 0).setType(Material.SOUL_CAMPFIRE, false);
        spawnFloatingSymbol(world, 24.5, floorY + 3.2, 0.5, Material.WITHER_SKELETON_SKULL, 1.35f);
        spawnHologram(world, 24.5, floorY + 4.8, 0.5,
                "&c&l☠ CREAKING CRYPT & SKINWALKERS ☠\n&7Creakings are IMMORTAL until their Pale Oak Heart is broken!\n&7Hunt Weeping Shades & Flesh Harvesters in the dark!");

        // Soul Fire Braziers
        for (int[] brazier : new int[][]{{-7, -7}, {7, -7}, {-7, 7}, {7, 7}}) {
            world.getBlockAt(brazier[0], floorY + 1, brazier[1]).setType(Material.SOUL_SAND, false);
            world.getBlockAt(brazier[0], floorY + 2, brazier[1]).setType(Material.SOUL_FIRE, false);
        }

        // 4 Non-Lethal Sanctuary Creaking Watchers (freeze when gazed upon!)
        NamespacedKey watcherKey = new NamespacedKey("cyberbootstrap", "spawn_watcher");
        for (double[] wPos : new double[][]{{-19.5, -14.5, -135}, {20.5, -14.5, 135}, {-19.5, 14.5, -45}, {20.5, 14.5, 45}}) {
            Location wLoc = new Location(world, wPos[0], floorY + 1.0, wPos[1], (float) wPos[2], 0f);
            world.spawn(wLoc, Creaking.class, c -> {
                c.customName(AMPERSAND.deserialize("&8&l☠ SANCTUARY WATCHER"));
                c.setCustomNameVisible(true);
                c.setInvulnerable(true);
                c.setPersistent(true);
                c.setRemoveWhenFarAway(false);
                c.getPersistentDataContainer().set(watcherKey, PersistentDataType.BYTE, (byte) 1);
            });
        }

        // South Wilderness Drop Portal (z=28)
        for (int dx = -3; dx <= 3; dx++) {
            world.getBlockAt(dx, floorY, 28).setType(Material.CRYING_OBSIDIAN, false);
            for (int h = 1; h <= 6; h++) {
                world.getBlockAt(dx, floorY + h, 28).setType(
                        (Math.abs(dx) == 3 || h == 6) ? Material.PALE_OAK_LOG : Material.RED_STAINED_GLASS_PANE, false);
            }
        }
        spawnHologram(world, 0.5, floorY + 7.4, 28.5,
                "&4&l▼ DROP INTO THE PALE NIGHTMARE WILDS ▼\n&7Walk through Portal or run &c/horror rtp &8(10,000 × 10,000)");
        world.getBlockAt(-8, floorY + 1, -20).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -7.5, floorY + 2.8, -19.5, "&c&lCURSED CRATE\n&eClick for Roulette Rewards & /horror");
        world.getBlockAt(8, floorY, -20).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(8, floorY - 1, -20).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 8.5, floorY + 2.2, -19.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");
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
     * Builds Grand Cyber-Survival Spawn Town (R=28, 56x56) around (0, spawnY, 0)
     * PLUS the huge 49x49 Floating Sky Crate Citadel at Y=148.
     */
    public void buildSurvivalSpawnPlaza(World world, int spawnY) {
        if (world == null) {
            return;
        }
        for (Entity e : world.getEntities()) {
            if (e instanceof TextDisplay && e.getLocation().distanceSquared(new Location(world, 0.5, spawnY, 0.5)) < 1600) {
                e.remove();
            }
        }
        int floorY = spawnY - 1;
        for (int dx = -28; dx <= 28; dx++) {
            for (int dz = -28; dz <= 28; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 > 784) {
                    continue;
                }
                for (int y = floorY + 1; y <= floorY + 10; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.AIR, false);
                }
                for (int y = floorY - 3; y <= floorY - 1; y++) {
                    world.getBlockAt(dx, y, dz).setType(Material.STONE_BRICKS, false);
                }
                Material mat = (r2 <= 25) ? Material.POLISHED_ANDESITE
                        : (r2 >= 676) ? Material.OAK_LOG
                        : (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) ? Material.SMOOTH_STONE
                        : ((dx + dz) % 4 == 0) ? Material.DEEPSLATE_TILES : Material.STONE_BRICKS;
                world.getBlockAt(dx, floorY, dz).setType(mat, false);
            }
        }
        world.getBlockAt(0, floorY, 0).setType(Material.SEA_LANTERN, false);
        for (int[] c : new int[][]{{-18, -18}, {18, -18}, {-18, 18}, {18, 18}, {-10, 0}, {10, 0}, {0, -10}, {0, 10}}) {
            for (int y = floorY + 1; y <= floorY + 5; y++) {
                world.getBlockAt(c[0], y, c[1]).setType(Material.OAK_LOG, false);
            }
            world.getBlockAt(c[0], floorY + 6, c[1]).setType(Material.LANTERN, false);
        }
        // North Smithy & Crafting Pavilion
        world.getBlockAt(0, floorY + 1, -16).setType(Material.CRAFTING_TABLE, false);
        world.getBlockAt(-1, floorY + 1, -16).setType(Material.ANVIL, false);
        world.getBlockAt(1, floorY + 1, -16).setType(Material.BLAST_FURNACE, false);
        world.getBlockAt(2, floorY + 1, -16).setType(Material.GRINDSTONE, false);
        // East Enchanting Pavilion
        world.getBlockAt(16, floorY + 1, 0).setType(Material.ENCHANTING_TABLE, false);
        for (int dz = -2; dz <= 2; dz++) {
            world.getBlockAt(18, floorY + 1, dz).setType(Material.BOOKSHELF, false);
            world.getBlockAt(18, floorY + 2, dz).setType(Material.BOOKSHELF, false);
        }
        // West Banker & Auction Vault
        world.getBlockAt(-16, floorY + 1, 0).setType(Material.ENDER_CHEST, false);
        world.getBlockAt(-16, floorY + 1, -1).setType(Material.BARREL, false);
        world.getBlockAt(-16, floorY + 1, 1).setType(Material.BARREL, false);

        spawnHologram(world, 0.5, floorY + 4.2, -5.5,
                "&a&lCYBER-SURVIVAL GRAND SPAWN TOWN\n&7Golden Shovel: &eClaim Land &8| &7/jobs: &aEarn Money &8| &7/ah & &7QuickShop\n&cSafezone ±34 blocks — Open PvP & Wilderness Beyond!");

        buildSkyModeLobby(world, 148, 0, 0, 24, Material.LIME_STAINED_GLASS, Material.OAK_PLANKS,
                "&a&lCYBER-SURVIVAL GRAND SKY CITADEL", "&a&l▼ JUMP DOWN TO ENTER SURVIVAL TOWN ▼");
    }

    public void buildAllModeSkyLobbies() {
        World home = Bukkit.getWorld("world");
        if (home != null) {
            home.getBlockAt(-6, 65, -2).setType(Material.ENDER_CHEST, false);
            home.getBlockAt(6, 65, -2).setType(Material.ENDER_CHEST, false);
            spawnHologram(home, -5.5, 66.8, -1.5, "&6&lMYSTERY CRATE\n&eClick for Daily Roulette Reward!");
            spawnHologram(home, 6.5, 66.8, -1.5, "&b&lSERVER CRATE\n&eClick for Kits & Selector!");
        }

        // Clear legacy tiny sky balconies before building colossal citadels
        clearLegacyRegion(Bukkit.getWorld("skywars_arena1"), -11, 93, -11, 11, 100, 11);
        clearLegacyRegion(Bukkit.getWorld("pvp_mace"), -6, 82, -6, 6, 87, 6);
        clearLegacyRegion(Bukkit.getWorld("pvp_spear"), -6, 82, -23, 6, 87, -13);
        clearLegacyRegion(Bukkit.getWorld("pvp_elytra"), -6, 85, -6, 6, 90, 6);

        buildSkyModeLobby(Bukkit.getWorld("bedwars_arena1"), 121, 0, 0, 24,
                Material.MAGENTA_STAINED_GLASS, Material.CYAN_STAINED_GLASS,
                "&d&lBEDWARS GRAND SKY CITADEL", "&d&l▼ JUMP TO START BEDWARS ▼");
        buildSkyModeLobby(Bukkit.getWorld("skywars_arena1"), 102, 0, 0, 24,
                Material.YELLOW_STAINED_GLASS, Material.SMOOTH_QUARTZ,
                "&e&lSKYWARS GRAND SKY CITADEL", "&e&l▼ JUMP TO START SKYWARS ▼");
        buildSkyModeLobby(Bukkit.getWorld("duels_arena1"), 85, 0, 0, 24,
                Material.BLUE_STAINED_GLASS, Material.SMOOTH_QUARTZ,
                "&9&l1.8 DUELS GRAND CITADEL", "&9&l▼ JUMP INTO DUELS COLOSSEUM ▼");
        buildSkyModeLobby(Bukkit.getWorld("pvp_mace"), 96, 0, 0, 22,
                Material.PURPLE_STAINED_GLASS, Material.POLISHED_BLACKSTONE,
                "&5&lCYBER-MACE GRAND SKY DECK", "&5&l▼ DIVE INTO NEON COLOSSEUM ▼");
        buildSkyModeLobby(Bukkit.getWorld("pvp_spear"), 98, 0, 0, 22,
                Material.CYAN_STAINED_GLASS, Material.DARK_PRISMARINE,
                "&3&lCYBER-SPEAR GRAND SKY DECK", "&3&l▼ DIVE INTO ABYSSAL TRENCH ▼");
        buildSkyModeLobby(Bukkit.getWorld("pvp_elytra"), 106, 0, 0, 22,
                Material.MAGENTA_STAINED_GLASS, Material.POLISHED_BLACKSTONE_BRICKS,
                "&b&lCYBER-ELYTRA GRAND SKYFORGE", "&b&l▼ GLIDE INTO AERIAL PVP ▼");
    }

    private void clearLegacyRegion(World world, int x1, int y1, int z1, int x2, int y2, int z2) {
        if (world == null) return;
        for (Entity e : world.getEntities()) {
            if (e instanceof TextDisplay && e.getLocation().getY() >= y1 - 2 && e.getLocation().getY() <= y2 + 10) {
                e.remove();
            }
        }
        fill(world, x1, y1, z1, x2, y2, z2, Material.AIR);
    }

    private void buildSkyModeLobby(World world, int standY, int holeX, int holeZ, int radius,
                                   Material trimMat, Material deckMat,
                                   String lobbyTitle, String holeTitle) {
        if (world == null) {
            return;
        }
        int floorY = standY - 1;
        for (Entity e : world.getEntities()) {
            if (e instanceof TextDisplay && e.getLocation().getY() >= floorY - 3 && e.getLocation().getY() <= floorY + 18) {
                e.remove();
            }
        }
        fill(world, -radius - 1, floorY + 1, -radius - 1, radius + 1, floorY + 14, radius + 1, Material.AIR);
        fill(world, -radius, floorY - 1, -radius, radius, floorY - 1, radius, Material.POLISHED_DEEPSLATE);
        fill(world, -radius, floorY, -radius, radius, floorY, radius, deckMat);

        // Glowing axial inlays & diamond center ring
        for (int i = -radius; i <= radius; i++) {
            world.getBlockAt(i, floorY, 0).setType(trimMat, false);
            world.getBlockAt(0, floorY, i).setType(trimMat, false);
            world.getBlockAt(i, floorY, -radius).setType(trimMat, false);
            world.getBlockAt(i, floorY, radius).setType(trimMat, false);
            world.getBlockAt(-radius, floorY, i).setType(trimMat, false);
            world.getBlockAt(radius, floorY, i).setType(trimMat, false);

            world.getBlockAt(i, floorY + 1, -radius).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(i, floorY + 1, radius).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(-radius, floorY + 1, i).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
            world.getBlockAt(radius, floorY + 1, i).setType(Material.LIGHT_BLUE_STAINED_GLASS_PANE, false);
        }

        // 4 Towering Corner Beacon Pavilions & Overhead Sky Arches
        for (int[] c : new int[][]{{-radius, -radius}, {radius, -radius}, {-radius, radius}, {radius, radius}}) {
            for (int y = floorY + 1; y <= floorY + 7; y++) {
                world.getBlockAt(c[0], y, c[1]).setType((y % 2 == 0) ? trimMat : Material.POLISHED_BLACKSTONE, false);
            }
            world.getBlockAt(c[0], floorY + 8, c[1]).setType(Material.SEA_LANTERN, false);
        }
        for (int x = -radius; x <= radius; x++) {
            int archY = floorY + 11 - Math.abs(x) / 6;
            world.getBlockAt(x, archY, 0).setType(
                    (Math.abs(x) % 4 == 0) ? Material.SEA_LANTERN : trimMat, false);
        }

        // Fun Mini-Parkour Side Trail on the East & West Wings while waiting
        int wingX = radius - 5;
        world.getBlockAt(wingX, floorY + 1, -6).setType(Material.CYAN_CONCRETE, false);
        world.getBlockAt(wingX, floorY + 2, -2).setType(Material.SEA_LANTERN, false);
        world.getBlockAt(wingX, floorY + 3, 2).setType(Material.MAGENTA_CONCRETE, false);
        world.getBlockAt(wingX, floorY + 4, 6).setType(Material.GOLD_BLOCK, false);
        spawnHologram(world, wingX + 0.5, floorY + 5.6, 6.5, "&e&l★ SKY PARKOUR TOP ★\n&7Practice Jumps Before Drop!");

        // Grand 5x5 Central Drop Hole at (holeX, holeZ)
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

        int padZ = -(radius - 8);
        world.getBlockAt(-10, floorY + 1, padZ).setType(Material.ENDER_CHEST, false);
        spawnHologram(world, -9.5, floorY + 2.8, padZ + 0.5, "&6&lMODE CRATE\n&eClick for Roulette Reward & Menu!");
        world.getBlockAt(10, floorY, padZ).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(10, floorY - 1, padZ).setType(Material.SEA_LANTERN, false);
        spawnHologram(world, 10.5, floorY + 2.2, padZ + 0.5, "&a&l◀ HOME LOBBY PAD\n&7Step here or /lobby");

        spawnHologram(world, holeX + 0.5, floorY + 3.4, holeZ + 0.5, holeTitle);
        spawnHologram(world, 0.5, floorY + 4.4, -(radius - 3.5), lobbyTitle);
    }

    public void buildParkourMarkers(World world) {
        if (world == null) return;
        // Inner Plaza Parkour Start (11, 66, 8) -> Finish (19, 70, 16)
        world.getBlockAt(11, 65, 8).setType(Material.GOLD_BLOCK, false);
        world.getBlockAt(11, 66, 8).setType(Material.LIGHT_WEIGHTED_PRESSURE_PLATE, false);
        world.getBlockAt(19, 69, 16).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(19, 70, 16).setType(Material.HEAVY_WEIGHTED_PRESSURE_PLATE, false);

        // East Coliseum Parkour Start (55, 67, 8) -> Finish (66, 73, 7)
        world.getBlockAt(55, 66, 8).setType(Material.GOLD_BLOCK, false);
        world.getBlockAt(55, 67, 8).setType(Material.LIGHT_WEIGHTED_PRESSURE_PLATE, false);
        world.getBlockAt(66, 72, 7).setType(Material.EMERALD_BLOCK, false);
        world.getBlockAt(66, 73, 7).setType(Material.HEAVY_WEIGHTED_PRESSURE_PLATE, false);

        spawnHologram(world, 11.5, 67.8, 8.5, "&e&l⚡ PARKOUR START\n&7Step on Gold Plate to Race Timer!");
        spawnHologram(world, 19.5, 71.8, 16.5, "&a&l★ PARKOUR FINISH ★\n&7+$500 Coins & +75 XP!");
        spawnHologram(world, 55.5, 68.8, 8.5, "&e&l⚡ COLISEUM PARKOUR START\n&7Step on Gold Plate to Begin!");
        spawnHologram(world, 66.5, 74.8, 7.5, "&a&l★ COLISEUM FINISH ★\n&7+$500 Coins & +75 XP!");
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
