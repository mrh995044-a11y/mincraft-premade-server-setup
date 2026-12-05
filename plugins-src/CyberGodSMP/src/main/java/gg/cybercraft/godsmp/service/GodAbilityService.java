package gg.cybercraft.godsmp.service;

import gg.cybercraft.godsmp.GodSmpPlugin;
import gg.cybercraft.godsmp.data.GodPlayerData;
import gg.cybercraft.godsmp.model.GodPower;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class GodAbilityService {

    private final GodSmpPlugin plugin;
    private final Map<UUID, Map<GodPower, Long>> cooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> telekinesisHold = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> bossBars = new ConcurrentHashMap<>();
    private final Map<Location, BlockData> tempBlocks = new ConcurrentHashMap<>();
    private final Set<UUID> electroDivePending = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Boolean> damageCheckResults = new ConcurrentHashMap<>();

    public GodAbilityService(GodSmpPlugin plugin) {
        this.plugin = plugin;
    }

    public void recordDamageResult(UUID target, boolean allowed) {
        damageCheckResults.put(target, allowed);
    }

    public boolean canAffectTarget(LivingEntity target, Player caster) {
        if (target.getUniqueId().equals(caster.getUniqueId())) return false;
        if (target instanceof Player victim) {
            if (!victim.getWorld().getPVP()
                    || victim.getGameMode() == GameMode.CREATIVE
                    || victim.getGameMode() == GameMode.SPECTATOR) {
                return false;
            }
        }
        damageCheckResults.put(target.getUniqueId(), Boolean.FALSE);
        try {
            target.damage(0.01, caster);
            return Boolean.TRUE.equals(damageCheckResults.get(target.getUniqueId()));
        } finally {
            damageCheckResults.remove(target.getUniqueId());
        }
    }

    public boolean isProtectedSpawnLocation(Location loc) {
        World w = loc.getWorld();
        if (w == null) return true;
        return w.getName().equals("god_smp")
                && Math.abs(loc.getX()) <= 26.0
                && Math.abs(loc.getZ()) <= 26.0
                && loc.getY() >= 180.0;
    }

    public long getCooldownRemainingMillis(UUID uuid, GodPower power) {
        Map<GodPower, Long> map = cooldowns.get(uuid);
        if (map == null) return 0L;
        Long until = map.get(power);
        if (until == null) return 0L;
        long rem = until - System.currentTimeMillis();
        return Math.max(0L, rem);
    }

    private void setCooldown(UUID uuid, GodPower power, double seconds) {
        cooldowns.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>())
                .put(power, System.currentTimeMillis() + (long) (seconds * 1000.0));
    }

    public void clearPlayer(Player player) {
        BossBar bar = bossBars.remove(player.getUniqueId());
        if (bar != null) player.hideBossBar(bar);
        telekinesisHold.remove(player.getUniqueId());
        electroDivePending.remove(player.getUniqueId());
    }

    public void restoreAllTempBlocks() {
        for (Map.Entry<Location, BlockData> e : tempBlocks.entrySet()) {
            Location loc = e.getKey();
            if (loc.getWorld() != null) loc.getBlock().setBlockData(e.getValue(), false);
        }
        tempBlocks.clear();
    }

    private void setTempBlock(Block block, Material mat, long restoreTicks) {
        Location key = block.getLocation();
        if (isProtectedSpawnLocation(key)) return;
        if (!tempBlocks.containsKey(key)) {
            tempBlocks.put(key, block.getBlockData().clone());
        }
        block.setType(mat, false);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            BlockData orig = tempBlocks.remove(key);
            if (orig != null && key.getWorld() != null) {
                key.getBlock().setBlockData(orig, false);
            }
        }, restoreTicks);
    }

    public void tickHud(Player player, GodPlayerData data) {
        GodPower active = data.getActivePower();
        if (active == null) active = GodPower.CELESTIAL;
        long cd = getCooldownRemainingMillis(player.getUniqueId(), active);
        String cdStr = cd > 0L ? "&c" + String.format("%.1fs", cd / 1000.0) : "&aREADY";
        int unlocked = data.isOpAllUnlocked() ? GodPower.values().length : data.getUnlockedPowers().size();

        player.sendActionBar(plugin.color(
                "&6&l✋ HAND OF GOD &8| " + active.getColoredName() + " &8[" + cdStr + "&8] &8| &ePowers: &f"
                        + unlocked + "/9 &8| &b/god"));

        BossBar bar = bossBars.computeIfAbsent(player.getUniqueId(),
                id -> BossBar.bossBar(plugin.color("&6&lHAND OF GOD"), 1.0f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS));
        bar.name(plugin.color("&6&lHAND OF GOD &8» " + active.getColoredName()
                + " &8| &7Anchor: " + (data.getActiveTimeAnchor() != null ? "&aSET" : "&7None")
                + " &8| &7Menu: &e/god"));
        double maxCd = active.getCooldownSeconds() * 1000.0;
        float progress = maxCd > 0 ? (float) Math.max(0.0, Math.min(1.0, 1.0 - (cd / maxCd))) : 1.0f;
        bar.progress(progress);
        player.showBossBar(bar);

        if (electroDivePending.contains(player.getUniqueId()) && player.isOnGround() && player.getFallDistance() < 1.5f) {
            electroDivePending.remove(player.getUniqueId());
            triggerElectroDiveSlam(player, data);
        }
    }

    public boolean activate(Player player, GodPlayerData data, boolean secondary) {
        GodPower power = data.getActivePower();
        if (power == null) power = GodPower.CELESTIAL;

        if (player.getGameMode() != GameMode.CREATIVE && !data.isUnlocked(power)) {
            plugin.sendPrefixed(player, power.getColoredName() + " &cis locked! Open &e/god &cto unlock for &a30 XP Levels&c.");
            return false;
        }

        // Telekinesis second cast releases/hurls held target without full cooldown block
        if (power == GodPower.TELEKINESIS && telekinesisHold.containsKey(player.getUniqueId())) {
            releaseTelekinesis(player, data);
            return true;
        }

        long rem = getCooldownRemainingMillis(player.getUniqueId(), power);
        if (rem > 0L) {
            plugin.sendPrefixed(player, power.getColoredName() + " &cis recharging: &f" + String.format("%.1fs", rem / 1000.0));
            return false;
        }

        double q = data.getQuality().getMultiplier();
        switch (power) {
            case CELESTIAL -> castCelestial(player, secondary, q);
            case TIME -> castTime(player, data, secondary, q);
            case REALITY -> castReality(player, q);
            case MATTER -> castMatter(player, q);
            case TELEKINESIS -> castTelekinesis(player, q);
            case SUPER_SPEED -> castSuperSpeed(player, q);
            case HEAT_VISION -> castHeatVision(player, q);
            case VOID -> castVoid(player, q);
            case ELECTROKINESIS -> castElectrokinesis(player, q);
        }

        setCooldown(player.getUniqueId(), power, power.getCooldownSeconds());
        return true;
    }

    private void castCelestial(Player player, boolean lunar, double q) {
        World w = player.getWorld();
        Location start = player.getEyeLocation().clone().add(0, 1.8, 0);
        Vector dir = player.getEyeLocation().getDirection().normalize();
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.7f, lunar ? 1.4f : 0.8f);
        player.sendMessage(plugin.color(lunar ? "&b&l☽ MOONFALL! &7Hurling a Lunar orb..." : "&6&l☀ SOLAR DROP! &7Pulling the Sun into your hand..."));
        w.spawnParticle(lunar ? Particle.END_ROD : Particle.FLAME, start, (int) (35 * q), 0.7, 0.7, 0.7, 0.06);

        new BukkitRunnable() {
            int step = 0;
            Location cur = start.clone();

            @Override
            public void run() {
                if (!player.isOnline() || step > 24) {
                    explodeCelestial(player, cur, lunar, q);
                    cancel();
                    return;
                }
                cur.add(dir.clone().multiply(1.4));
                w.spawnParticle(lunar ? Particle.SNOWFLAKE : Particle.FLAME, cur, (int) (18 * q), 0.45, 0.45, 0.45, 0.02);
                w.spawnParticle(Particle.FIREWORK, cur, 2, 0.1, 0.1, 0.1, 0.02);
                if (!cur.getBlock().isPassable() || hasLivingHit(cur, player)) {
                    explodeCelestial(player, cur, lunar, q);
                    cancel();
                }
                step++;
            }
        }.runTaskTimer(plugin, 2L, 1L);
    }

    private boolean hasLivingHit(Location loc, Player caster) {
        for (Entity e : loc.getWorld().getNearbyEntities(loc, 1.5, 1.5, 1.5)) {
            if (e instanceof LivingEntity && !e.getUniqueId().equals(caster.getUniqueId())) return true;
        }
        return false;
    }

    private void explodeCelestial(Player player, Location impact, boolean lunar, double q) {
        World w = impact.getWorld();
        if (w == null) return;
        w.spawnParticle(Particle.EXPLOSION_EMITTER, impact, 2);
        w.spawnParticle(lunar ? Particle.SOUL_FIRE_FLAME : Particle.LAVA, impact, (int) (55 * q), 2.5, 1.4, 2.5, 0.08);
        w.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.4f, 0.6f);

        for (Entity e : w.getNearbyEntities(impact, 6.5, 6.5, 6.5)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.damage(10.0, player);
                if (lunar) {
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 3));
                    le.setFreezeTicks(140);
                } else {
                    le.setFireTicks(140);
                }
            }
        }
        if (!isProtectedSpawnLocation(impact)) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dz * dz <= 10) {
                        Block top = w.getHighestBlockAt(impact.getBlockX() + dx, impact.getBlockZ() + dz);
                        if (top.getType().isSolid() && top.getType() != Material.BEDROCK) {
                            setTempBlock(top, lunar ? Material.PACKED_ICE : Material.MAGMA_BLOCK, 200L);
                        }
                    }
                }
            }
        }
    }

    private void castTime(Player player, GodPlayerData data, boolean anchorMode, double q) {
        if (anchorMode) {
            Location existing = data.getActiveTimeAnchor();
            if (existing != null) {
                data.clearTimeAnchor();
                player.teleport(existing);
                player.setHealth(Math.min(20.0, Math.max(player.getHealth(), 16.0)));
                player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 1));
                player.playSound(existing, Sound.BLOCK_BELL_RESONATE, 1.0f, 1.5f);
                player.getWorld().spawnParticle(Particle.PORTAL, existing.clone().add(0, 1, 0), (int) (40 * q), 0.5, 1.0, 0.5, 0.3);
                plugin.sendPrefixed(player, "&e&l⏳ TIME REWOUND! &7Returned to your Time Anchor.");
                return;
            }
            data.setTimeAnchor(player.getLocation(), 90_000L);
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.4f);
            player.getWorld().spawnParticle(Particle.ENCHANT, player.getLocation().add(0, 1, 0), (int) (35 * q), 0.5, 1.0, 0.5, 0.4);
            plugin.sendPrefixed(player, "&e&l⏳ TIME ANCHOR SET! &7Active for 90s (auto-rewinds if you would die!).");
            return;
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 160, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.5f, 1.8f);
        player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1, 0), (int) (25 * q), 0.6, 0.8, 0.6, 0.05);
        plugin.sendPrefixed(player, "&e&l⏳ TIME ACCELERATION! &7You move outside normal time for 8s.");
    }

    private void castReality(Player player, double q) {
        Location center = player.getLocation();
        World w = player.getWorld();
        w.playSound(center, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1.4f, 0.8f);
        w.spawnParticle(Particle.WITCH, center.clone().add(0, 1, 0), (int) (50 * q), 3.0, 1.0, 3.0, 0.1);
        Material[] palette = {Material.AMETHYST_BLOCK, Material.PRISMARINE_BRICKS, Material.MOSS_BLOCK, Material.SEA_LANTERN};
        if (!isProtectedSpawnLocation(center)) {
            int cx = center.getBlockX();
            int cz = center.getBlockZ();
            int cy = center.getBlockY() - 1;
            int idx = 0;
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    if (dx * dx + dz * dz <= 25) {
                        Block b = w.getBlockAt(cx + dx, cy, cz + dz);
                        if (b.getType().isSolid() && b.getType() != Material.BEDROCK) {
                            setTempBlock(b, palette[(idx++) % palette.length], 240L);
                        }
                    }
                }
            }
        }
        for (Entity e : w.getNearbyEntities(center, 7.0, 5.0, 7.0)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 120, 1));
                le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0));
                le.damage(4.0, player);
            }
        }
        plugin.sendPrefixed(player, "&d&l◈ REALITY REWRITTEN! &7Terrain & space warped for 12s.");
    }

    private void castMatter(Player player, double q) {
        Location center = player.getLocation();
        World w = player.getWorld();
        w.playSound(center, Sound.ENTITY_WITHER_BREAK_BLOCK, 1.1f, 0.7f);
        w.spawnParticle(Particle.ASH, center.clone().add(0, 1, 0), (int) (90 * q), 4.5, 1.5, 4.5, 0.05);
        int disintegrated = 0;
        for (Entity e : w.getNearbyEntities(center, 9.0, 6.0, 9.0)) {
            if (!(e instanceof LivingEntity le) || !canAffectTarget(le, player)) continue;
            w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, le.getLocation().add(0, 1, 0), (int) (25 * q), 0.4, 0.6, 0.4, 0.04);
            if (le instanceof Monster && !(le instanceof org.bukkit.entity.Boss)) {
                le.setHealth(0.0);
                disintegrated++;
            } else {
                le.damage(8.0, player);
                le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1));
            }
        }
        plugin.sendPrefixed(player, "&8&l💀 MATTER SNAP! &7Disintegrated &f" + disintegrated + " &7mobs into dust.");
    }

    private void castTelekinesis(Player player, double q) {
        LivingEntity target = findLookTarget(player, 16.0);
        if (target == null || !canAffectTarget(target, player)) {
            plugin.sendPrefixed(player, "&cLook directly at a mob or player within 16 blocks to seize them!");
            return;
        }
        telekinesisHold.put(player.getUniqueId(), target.getUniqueId());
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.6f);
        plugin.sendPrefixed(player, "&c&l◉ TELEKINESIS! &7Holding target — Right-Click again to hurl!");

        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline() || target.isDead() || ticks > 65
                        || !target.getUniqueId().equals(telekinesisHold.get(player.getUniqueId()))) {
                    cancel();
                    return;
                }
                Location anchor = player.getEyeLocation().clone().add(player.getEyeLocation().getDirection().multiply(4.2));
                Vector pull = anchor.toVector().subtract(target.getLocation().toVector()).multiply(0.45);
                target.setVelocity(pull);
                target.setFallDistance(0.0f);
                drawLine(player.getEyeLocation(), target.getLocation().add(0, 1.0, 0), Particle.DUST, Color.RED, q);
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    private void releaseTelekinesis(Player player, GodPlayerData data) {
        UUID targetId = telekinesisHold.remove(player.getUniqueId());
        if (targetId == null) return;
        Entity e = Bukkit.getEntity(targetId);
        if (e instanceof LivingEntity target && target.isValid()) {
            Vector launch = player.getEyeLocation().getDirection().normalize().multiply(2.4);
            launch.setY(Math.max(0.55, launch.getY() + 0.35));
            target.setVelocity(launch);
            target.damage(5.0, player);
            player.playSound(player.getLocation(), Sound.ENTITY_BREEZE_SHOOT, 1.0f, 0.7f);
            target.getWorld().spawnParticle(Particle.EXPLOSION, target.getLocation(), 1);
            plugin.sendPrefixed(player, "&c&l◉ HURLED!");
        }
    }

    private void castSuperSpeed(Player player, double q) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 4));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 160, 3));
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 160, 1));
        player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1.0f, 1.8f);
        for (Entity e : player.getNearbyEntities(8.0, 5.0, 8.0)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 120, 3));
            }
        }
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline() || ticks >= 120) {
                    cancel();
                    return;
                }
                player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, player.getLocation().add(0, 0.6, 0),
                        (int) (6 * q), 0.2, 0.4, 0.2, 0.02);
                ticks += 4;
            }
        }.runTaskTimer(plugin, 0L, 4L);
        plugin.sendPrefixed(player, "&b&l⚡ SUPER SPEED! &7World slowed down around you for 8s.");
    }

    private void castHeatVision(Player player, double q) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        World w = player.getWorld();
        player.playSound(eye, Sound.ENTITY_GUARDIAN_ATTACK, 1.0f, 0.6f);
        drawLine(eye, eye.clone().add(dir.clone().multiply(26.0)), Particle.DUST, Color.fromRGB(255, 35, 35), q);

        for (double d = 1.5; d <= 26.0; d += 1.0) {
            Location pt = eye.clone().add(dir.clone().multiply(d));
            Block b = pt.getBlock();
            if (!isProtectedSpawnLocation(pt) && b.getType().name().contains("LEAVES")) {
                b.breakNaturally();
            } else if (b.getType().isSolid() && b.getType() != Material.GLASS && !b.getType().name().contains("GLASS")) {
                w.spawnParticle(Particle.FLAME, pt, (int) (12 * q), 0.2, 0.2, 0.2, 0.04);
                break;
            }
            for (Entity e : w.getNearbyEntities(pt, 1.35, 1.35, 1.35)) {
                if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                    le.damage(8.0, player);
                    le.setFireTicks(100);
                }
            }
        }
    }

    private void castVoid(Player player, double q) {
        Location origin = player.getEyeLocation();
        Vector dir = origin.getDirection().normalize();
        World w = player.getWorld();
        w.playSound(origin, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8f, 0.55f);
        for (double d = 2.0; d <= 12.0; d += 1.5) {
            Location pt = origin.clone().add(dir.clone().multiply(d));
            w.spawnParticle(Particle.SQUID_INK, pt, (int) (16 * q), 1.0, 0.8, 1.0, 0.02);
            if (!isProtectedSpawnLocation(pt)) {
                Block below = w.getHighestBlockAt(pt);
                if (below.getType().isSolid() && below.getType() != Material.BEDROCK) {
                    setTempBlock(below, Material.BLACK_CONCRETE, 160L);
                }
            }
            for (Entity e : w.getNearbyEntities(pt, 2.2, 2.2, 2.2)) {
                if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                    le.damage(8.5, player);
                    le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 100, 1));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0));
                }
            }
        }
        plugin.sendPrefixed(player, "&5&l🌑 VOID CONE! &7Scorched shadows left across the terrain.");
    }

    private void castElectrokinesis(Player player, double q) {
        Location loc = player.getLocation();
        World w = player.getWorld();
        w.playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 1.2f);
        w.spawnParticle(Particle.ELECTRIC_SPARK, loc.clone().add(0, 1, 0), (int) (45 * q), 1.5, 1.0, 1.5, 0.2);

        Vector launch = player.getLocation().getDirection().multiply(0.95);
        launch.setY(1.15);
        player.setVelocity(launch);
        player.setFallDistance(0.0f);
        electroDivePending.add(player.getUniqueId());

        int hits = 0;
        for (Entity e : w.getNearbyEntities(loc, 10.0, 6.0, 10.0)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player) && hits < 5) {
                w.strikeLightningEffect(le.getLocation());
                le.damage(6.0, player);
                hits++;
            }
        }
    }

    private void triggerElectroDiveSlam(Player player, GodPlayerData data) {
        Location loc = player.getLocation();
        World w = player.getWorld();
        double q = data.getQuality().getMultiplier();
        w.strikeLightningEffect(loc);
        w.spawnParticle(Particle.EXPLOSION, loc, 2, 0.5, 0.2, 0.5);
        w.spawnParticle(Particle.ELECTRIC_SPARK, loc, (int) (60 * q), 3.0, 0.8, 3.0, 0.15);
        w.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.1f, 1.1f);
        for (Entity e : w.getNearbyEntities(loc, 5.5, 3.5, 5.5)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.damage(7.0, player);
                Vector knock = le.getLocation().toVector().subtract(loc.toVector()).normalize().multiply(1.1);
                knock.setY(0.5);
                le.setVelocity(knock);
            }
        }
    }

    private LivingEntity findLookTarget(Player player, double maxDist) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        LivingEntity best = null;
        double bestDist = maxDist;
        for (Entity e : player.getNearbyEntities(maxDist, maxDist, maxDist)) {
            if (!(e instanceof LivingEntity le) || e.getUniqueId().equals(player.getUniqueId())) continue;
            Vector to = le.getEyeLocation().toVector().subtract(eye.toVector());
            double dist = to.length();
            if (dist < bestDist && to.normalize().dot(dir) > 0.90) {
                best = le;
                bestDist = dist;
            }
        }
        return best;
    }

    private void drawLine(Location from, Location to, Particle particle, Color color, double q) {
        World w = from.getWorld();
        if (w == null) return;
        Vector delta = to.toVector().subtract(from.toVector());
        double len = delta.length();
        Vector step = delta.normalize().multiply(0.6);
        Location cur = from.clone();
        Particle.DustOptions dust = new Particle.DustOptions(color, (float) Math.max(0.8, 1.2 * q));
        for (double d = 0; d <= len; d += 0.6) {
            if (particle == Particle.DUST) {
                w.spawnParticle(Particle.DUST, cur, 1, 0, 0, 0, 0, dust);
            } else {
                w.spawnParticle(particle, cur, 1, 0, 0, 0, 0);
            }
            cur.add(step);
        }
    }
}
