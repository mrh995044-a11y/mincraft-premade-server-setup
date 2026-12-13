package gg.cybercraft.elementalsmp.manager;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class TemporaryBlockManager {

    private static final Set<Material> REPLACEABLE = Set.of(
            Material.AIR,
            Material.CAVE_AIR,
            Material.VOID_AIR,
            Material.SHORT_GRASS,
            Material.TALL_GRASS,
            Material.FERN,
            Material.LARGE_FERN,
            Material.SNOW
    );

    private final JavaPlugin plugin;
    private final Map<Location, BlockData> activeBlocks = new ConcurrentHashMap<>();

    public TemporaryBlockManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isTemporaryBlock(Location loc) {
        return activeBlocks.containsKey(toBlockKey(loc));
    }

    public void placeTemporaryBlocks(List<Location> locations, Material trapMaterial, long durationTicks) {
        List<Location> placed = new ArrayList<>();
        for (Location raw : locations) {
            if (raw.getWorld() != null && "elemental_smp".equals(raw.getWorld().getName())
                    && Math.abs(raw.getBlockX()) <= 44 && Math.abs(raw.getBlockZ()) <= 44
                    && raw.getBlockY() >= 175 && raw.getBlockY() <= 246) {
                continue;
            }
            Location key = toBlockKey(raw);
            if (activeBlocks.containsKey(key)) {
                continue;
            }
            Block block = key.getBlock();
            if (!REPLACEABLE.contains(block.getType())) {
                continue;
            }
            activeBlocks.put(key, block.getBlockData().clone());
            block.setType(trapMaterial, false);
            placed.add(key);
        }
        if (placed.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Location key : placed) {
                restoreBlock(key);
            }
        }, Math.max(20L, durationTicks));
    }

    public void restoreBlock(Location loc) {
        Location key = toBlockKey(loc);
        BlockData previous = activeBlocks.remove(key);
        if (previous != null && key.getWorld() != null) {
            key.getBlock().setBlockData(previous, false);
        }
    }

    public void restoreAll() {
        List<Location> keys = new ArrayList<>(activeBlocks.keySet());
        for (Location key : keys) {
            restoreBlock(key);
        }
    }

    private static Location toBlockKey(Location loc) {
        return new Location(loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }
}
