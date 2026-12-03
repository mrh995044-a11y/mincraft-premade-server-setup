package gg.berrymc.core;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Firework;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.Random;

public final class AirdropManager implements CommandExecutor {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private final BerryCorePlugin plugin;
    private final Random random = new Random();
    private BukkitTask task;
    private long nextDropAtMillis = 0L;

    public AirdropManager(BerryCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (!plugin.getConfig().getBoolean("airdrop.enabled", true)) {
            return;
        }
        long intervalMinutes = Math.max(5L, plugin.getConfig().getLong("airdrop.interval-minutes", 60L));
        long intervalTicks = intervalMinutes * 60L * 20L;
        nextDropAtMillis = System.currentTimeMillis() + (intervalMinutes * 60_000L);
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            nextDropAtMillis = System.currentTimeMillis() + (intervalMinutes * 60_000L);
            spawnAirdrop();
        }, intervalTicks, intervalTicks);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public boolean spawnAirdrop() {
        String worldName = plugin.getConfig().getString("airdrop.world", "anarchy");
        World w = Bukkit.getWorld(worldName);
        if (w == null) {
            return false;
        }
        int minR = plugin.getConfig().getInt("airdrop.min-radius", 250);
        int maxR = plugin.getConfig().getInt("airdrop.max-radius", 2000);
        double angle = random.nextDouble() * Math.PI * 2.0;
        double dist = minR + random.nextDouble() * Math.max(100, maxR - minR);
        int x = (int) Math.round(Math.cos(angle) * dist);
        int z = (int) Math.round(Math.sin(angle) * dist);

        w.getChunkAt(x >> 4, z >> 4).load(true);
        int y = Math.max(64, w.getHighestBlockYAt(x, z) + 1);
        Block block = w.getBlockAt(x, y, z);
        block.setType(Material.CHEST, false);
        if (block.getState() instanceof Chest chest) {
            Inventory inv = chest.getBlockInventory();
            ItemStack sword = new ItemStack(Material.NETHERITE_SWORD, 1);
            ItemMeta meta = sword.getItemMeta();
            if (meta != null) {
                meta.addEnchant(Enchantment.DAMAGE_ALL, 5, true);
                meta.addEnchant(Enchantment.DURABILITY, 3, true);
                sword.setItemMeta(meta);
            }
            inv.setItem(4, sword);
            inv.setItem(12, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 2));
            inv.setItem(13, new ItemStack(Material.TOTEM_OF_UNDYING, 2));
            inv.setItem(14, new ItemStack(Material.DIAMOND, 16));
            inv.setItem(22, new ItemStack(Material.NETHERITE_INGOT, 4));
        }

        Location fxLoc = new Location(w, x + 0.5, y + 1.5, z + 0.5);
        w.spawn(fxLoc, Firework.class, fw -> {
            FireworkMeta fm = fw.getFireworkMeta();
            fm.addEffect(FireworkEffect.builder()
                    .withColor(Color.ORANGE, Color.RED)
                    .with(FireworkEffect.Type.BALL_LARGE)
                    .withTrail()
                    .build());
            fm.setPower(2);
            fw.setFireworkMeta(fm);
        });

        Bukkit.broadcast(AMP.deserialize("&c&l[ANARCHY AIRDROP] &6A Legendary Supply Crate landed at &eX:"
                + x + " Y:" + y + " Z:" + z + " &7(" + worldName + ")!"));
        return true;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("now")) {
            if (!sender.hasPermission("berrycore.admin")) {
                sender.sendMessage(AMP.deserialize("&cNo permission."));
                return true;
            }
            if (spawnAirdrop()) {
                sender.sendMessage(AMP.deserialize("&aSpawned Anarchy Airdrop!"));
            } else {
                sender.sendMessage(AMP.deserialize("&cTarget airdrop world is not loaded on this server."));
            }
            return true;
        }
        long rem = Math.max(0L, (nextDropAtMillis - System.currentTimeMillis()) / 1000L);
        sender.sendMessage(AMP.deserialize("&6&lANARCHY AIRDROP &8» &7Next drop in &e" + (rem / 60) + "m " + (rem % 60) + "s&7."));
        return true;
    }
}
