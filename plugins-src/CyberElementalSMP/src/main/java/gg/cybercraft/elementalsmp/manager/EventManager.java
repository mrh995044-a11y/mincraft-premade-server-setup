package gg.cybercraft.elementalsmp.manager;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class EventManager {

    public enum EventType { CONVERGENCE, HEIST }

    private final ElementalSmpPlugin plugin;
    private final Random random = new Random();
    private final Map<Location, BlockData> eventBlocks = new HashMap<>();
    private final List<UUID> spawnedMobs = new ArrayList<>();

    private EventType activeType = null;
    private Location anchorLocation = null;
    private UUID heistCarrier = null;
    private int secondsRemaining = 0;
    private int captureProgress = 0;
    private UUID leadingCapturer = null;
    private BukkitTask activeTicker = null;
    private BukkitTask autoScheduler = null;

    public EventManager(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
    }

    public void startScheduler() {
        stopScheduler();
        if (!plugin.getConfig().getBoolean("events.enabled", true)) {
            return;
        }
        long firstDelayTicks = Math.max(5L, plugin.getConfig().getLong("events.first-delay-minutes", 30L)) * 60L * 20L;
        long periodTicks = Math.max(30L, plugin.getConfig().getLong("events.interval-minutes", 180L)) * 60L * 20L;
        autoScheduler = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (activeType != null) {
                return;
            }
            World w = Bukkit.getWorld("elemental_smp");
            if (w == null || w.getPlayers().isEmpty()) {
                return;
            }
            startEvent(random.nextBoolean() ? EventType.CONVERGENCE : EventType.HEIST);
        }, firstDelayTicks, periodTicks);
    }

    public void stopScheduler() {
        if (autoScheduler != null) {
            autoScheduler.cancel();
            autoScheduler = null;
        }
    }

    public boolean isActive() {
        return activeType != null;
    }

    public String getStatusSummary() {
        if (activeType == null || anchorLocation == null) {
            return "&7No server event active right now. Admins can start one via &f/element event start <convergence|heist>&7.";
        }
        String coords = anchorLocation.getBlockX() + ", " + anchorLocation.getBlockY() + ", " + anchorLocation.getBlockZ();
        if (activeType == EventType.CONVERGENCE) {
            return "&6&lELEMENTAL CONVERGENCE &8| &7Coords: &e" + coords
                    + " &8| &7Capture: &a" + captureProgress + "% &8| &7Time Left: &f" + secondsRemaining + "s";
        }
        String carrierName = heistCarrier != null && Bukkit.getPlayer(heistCarrier) != null
                ? Bukkit.getPlayer(heistCarrier).getName() : "Unclaimed (reach altar!)";
        return "&5&lASTRAL CORE HEIST &8| &7Carrier: &d" + carrierName
                + " &8| &7Coords: &e" + coords + " &8| &7Time Left: &f" + secondsRemaining + "s";
    }

    public boolean startEvent(EventType type) {
        if (activeType != null) {
            return false;
        }
        World world = Bukkit.getWorld("elemental_smp");
        if (world == null) {
            return false;
        }
        int angleIdx = random.nextInt(360);
        double rad = Math.toRadians(angleIdx);
        int dist = 210 + random.nextInt(170);
        int x = (int) Math.round(Math.cos(rad) * dist);
        int z = (int) Math.round(Math.sin(rad) * dist);
        int y = Math.max(64, world.getHighestBlockYAt(x, z) + 1);
        Location loc = new Location(world, x + 0.5, y, z + 0.5);

        this.activeType = type;
        this.anchorLocation = loc;
        this.captureProgress = 0;
        this.leadingCapturer = null;
        this.heistCarrier = null;
        this.secondsRemaining = (type == EventType.CONVERGENCE) ? 480 : 180;

        buildEventAltar(loc, type == EventType.CONVERGENCE ? Material.CYAN_STAINED_GLASS : Material.PURPLE_STAINED_GLASS);

        if (type == EventType.CONVERGENCE) {
            spawnGuardians(loc);
            broadcastEvent("&6&l★ ELEMENTAL CONVERGENCE ★ &fA glowing Meteor Altar landed at &e"
                    + x + ", " + y + ", " + z + " &fin &bElemental SMP&f! Slay the Guardians & hold the Beacon for &a2x Core Fragments + $10,000&f!");
        } else {
            broadcastEvent("&5&l★ ASTRAL CORE HEIST ★ &fAn Astral Core spawned at &e"
                    + x + ", " + y + ", " + z + " &fin &bElemental SMP&f! Claim it & survive &d3 minutes &ffor a &eRare Light/Shadow Core + $25,000&f!");
        }

        activeTicker = Bukkit.getScheduler().runTaskTimer(plugin, this::tickEvent, 20L, 20L);
        return true;
    }

    public void stopEvent(boolean announceEnd) {
        if (activeTicker != null) {
            activeTicker.cancel();
            activeTicker = null;
        }
        for (Map.Entry<Location, BlockData> entry : eventBlocks.entrySet()) {
            entry.getKey().getBlock().setBlockData(entry.getValue(), false);
        }
        eventBlocks.clear();
        for (UUID id : spawnedMobs) {
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.isValid()) {
                e.remove();
            }
        }
        spawnedMobs.clear();
        if (announceEnd && activeType != null) {
            broadcastEvent("&7The &bElemental Event &7has concluded.");
        }
        activeType = null;
        anchorLocation = null;
        heistCarrier = null;
        captureProgress = 0;
        leadingCapturer = null;
    }

    public void onPlayerPvpDeathInEvent(Player victim, Player killer) {
        if (activeType == EventType.HEIST && heistCarrier != null && heistCarrier.equals(victim.getUniqueId())) {
            if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
                heistCarrier = killer.getUniqueId();
                secondsRemaining = Math.max(45, secondsRemaining);
                broadcastEvent("&5&l★ HEIST STOLEN! ★ &f" + killer.getName() + " &dslayed " + victim.getName()
                        + " &dand stole the Astral Core! &8(" + secondsRemaining + "s left)");
            } else {
                heistCarrier = null;
                anchorLocation = victim.getLocation();
                broadcastEvent("&5&l★ ASTRAL CORE DROPPED ★ &fDropped at &e"
                        + anchorLocation.getBlockX() + ", " + anchorLocation.getBlockY() + ", " + anchorLocation.getBlockZ() + "&f!");
            }
        }
    }

    private void tickEvent() {
        if (activeType == null || anchorLocation == null || anchorLocation.getWorld() == null) {
            stopEvent(false);
            return;
        }
        World w = anchorLocation.getWorld();
        if (activeType == EventType.CONVERGENCE) {
            w.spawnParticle(Particle.END_ROD, anchorLocation.clone().add(0, 1.5, 0), 12, 0.8, 1.2, 0.8, 0.04);
            List<Player> contenders = new ArrayList<>();
            for (Player p : w.getPlayers()) {
                if (p.getLocation().distanceSquared(anchorLocation) <= 49.0 && !p.isDead()) {
                    contenders.add(p);
                }
            }
            if (contenders.size() == 1) {
                Player solo = contenders.get(0);
                if (!solo.getUniqueId().equals(leadingCapturer)) {
                    leadingCapturer = solo.getUniqueId();
                    captureProgress = Math.max(10, captureProgress);
                }
                captureProgress = Math.min(100, captureProgress + 5);
                solo.sendActionBar(plugin.color("&6&lCONVERGENCE CAPTURE &8» &a" + captureProgress + "%"));
                if (captureProgress >= 100) {
                    awardConvergence(solo);
                    stopEvent(false);
                    return;
                }
            } else if (contenders.size() > 1) {
                for (Player c : contenders) {
                    c.sendActionBar(plugin.color("&c&lCONTESTED! &7Defeat rivals to capture &8(" + captureProgress + "%)"));
                }
            }
        } else if (activeType == EventType.HEIST) {
            if (heistCarrier == null) {
                w.spawnParticle(Particle.WITCH, anchorLocation.clone().add(0, 1.0, 0), 14, 0.6, 0.8, 0.6, 0.05);
                for (Player p : w.getPlayers()) {
                    if (p.getLocation().distanceSquared(anchorLocation) <= 25.0 && !p.isDead()) {
                        heistCarrier = p.getUniqueId();
                        broadcastEvent("&5&l★ " + p.getName() + " &dclaimed the Astral Core! Survive &e"
                                + secondsRemaining + "s &dto win!");
                        break;
                    }
                }
            } else {
                Player carrier = Bukkit.getPlayer(heistCarrier);
                if (carrier == null || !carrier.isOnline() || !plugin.isEnabledWorld(carrier.getWorld())) {
                    heistCarrier = null;
                    broadcastEvent("&5&l★ Astral Core Carrier disconnected — core reset to altar!");
                } else {
                    anchorLocation = carrier.getLocation();
                    carrier.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 40, 0, true, false, true));
                    carrier.sendActionBar(plugin.color("&5&lASTRAL CARRIER &8» &eSurvive " + secondsRemaining + "s!"));
                    if (secondsRemaining % 20 == 0) {
                        broadcastEvent("&5&lHEIST TRACKER &8» &d" + carrier.getName() + " &fis at &e"
                                + anchorLocation.getBlockX() + ", " + anchorLocation.getBlockY() + ", " + anchorLocation.getBlockZ()
                                + " &8(" + secondsRemaining + "s left)");
                    }
                }
            }
        }

        secondsRemaining--;
        if (secondsRemaining <= 0) {
            if (activeType == EventType.HEIST && heistCarrier != null) {
                Player winner = Bukkit.getPlayer(heistCarrier);
                if (winner != null) {
                    awardHeist(winner);
                }
            } else {
                broadcastEvent("&7The &bElemental Event &7timed out with no capturer.");
            }
            stopEvent(false);
        }
    }

    private void awardConvergence(Player winner) {
        giveOrDrop(winner, plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 2));
        if (random.nextInt(4) == 0) {
            String rare = random.nextBoolean() ? ItemManager.ID_LIGHT_CORE : ItemManager.ID_SHADOW_CORE;
            giveOrDrop(winner, plugin.getItemManager().createItem(rare, 1));
        }
        deposit(winner, 10000.0);
        winner.playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        broadcastEvent("&6&l★ CONVERGENCE WON! ★ &e" + winner.getName()
                + " &fcaptured the Elemental Convergence for &a2x Core Fragments & $10,000&f!");
    }

    private void awardHeist(Player winner) {
        String rare = random.nextBoolean() ? ItemManager.ID_LIGHT_CORE : ItemManager.ID_SHADOW_CORE;
        giveOrDrop(winner, plugin.getItemManager().createItem(rare, 1));
        giveOrDrop(winner, plugin.getItemManager().createItem(ItemManager.ID_REROLL, 2));
        deposit(winner, 25000.0);
        winner.playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.1f);
        broadcastEvent("&5&l★ ASTRAL HEIST WON! ★ &d" + winner.getName()
                + " &fsurvived the heist and claimed a &eRare Core, 2x Rerollers & $25,000&f!");
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        var left = player.getInventory().addItem(stack);
        for (ItemStack rem : left.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rem);
        }
    }

    private void deposit(Player player, double amount) {
        Economy econ = plugin.getEconomy();
        if (econ != null) {
            econ.depositPlayer(player, amount);
        }
    }

    private void buildEventAltar(Location center, Material glassMat) {
        World w = center.getWorld();
        if (w == null) return;
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                setTemp(w.getBlockAt(cx + dx, cy - 2, cz + dz), Material.IRON_BLOCK);
            }
        }
        setTemp(w.getBlockAt(cx, cy - 1, cz), Material.BEACON);
        setTemp(w.getBlockAt(cx, cy, cz), glassMat);
    }

    private void setTemp(Block b, Material mat) {
        Location key = b.getLocation();
        if (!eventBlocks.containsKey(key)) {
            eventBlocks.put(key, b.getBlockData().clone());
        }
        b.setType(mat, false);
    }

    private void spawnGuardians(Location center) {
        World w = center.getWorld();
        if (w == null) return;
        for (int i = 0; i < 2; i++) {
            Location spawn = center.clone().add(i == 0 ? 3.5 : -3.5, 0.5, 0);
            Skeleton sk = w.spawn(spawn, Skeleton.class, mob -> {
                mob.customName(plugin.color("&6&lElemental Guardian"));
                mob.setCustomNameVisible(true);
                mob.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 20 * 480, 0));
            });
            spawnedMobs.add(sk.getUniqueId());
        }
        Blaze blaze = w.spawn(center.clone().add(0, 1.5, 3.5), Blaze.class, mob -> {
            mob.customName(plugin.color("&c&lConvergence Spirit"));
            mob.setCustomNameVisible(true);
        });
        spawnedMobs.add(blaze.getUniqueId());
    }

    private void broadcastEvent(String msg) {
        var comp = plugin.color(plugin.getConfig().getString("messages.prefix", "&b&lCYBER&d&lCRAFT &8» ") + msg);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (plugin.isEnabledWorld(p.getWorld()) || p.hasPermission("cybercraft.staff")) {
                p.sendMessage(comp);
            }
        }
    }
}
