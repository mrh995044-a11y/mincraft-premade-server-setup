package gg.cybercraft.godsmp.service;

import gg.cybercraft.godsmp.GodSmpPlugin;
import gg.cybercraft.godsmp.data.GodPlayerData;
import gg.cybercraft.godsmp.model.GodPower;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class GodAbilityService {

    private final GodSmpPlugin plugin;
    private final Random random = new Random();
    private final Map<UUID, Map<GodPower, Long>> cooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> telekinesisHold = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> bossBars = new ConcurrentHashMap<>();
    private final Map<Location, BlockData> tempBlocks = new ConcurrentHashMap<>();
    private final Set<UUID> electroDivePending = ConcurrentHashMap.newKeySet();
    private final Set<UUID> tempDisplays = ConcurrentHashMap.newKeySet();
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
        return Math.max(0L, until - System.currentTimeMillis());
    }

    private void setCooldown(UUID uuid, GodPower power, double seconds) {
        cooldowns.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>())
                .put(power, System.currentTimeMillis() + (long) (seconds * 1000.0));
    }

    public void hideHud(Player player) {
        BossBar bar = bossBars.remove(player.getUniqueId());
        if (bar != null) player.hideBossBar(bar);
    }

    public void clearPlayer(Player player) {
        hideHud(player);
        player.resetPlayerTime();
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

    public void cleanupAllTempDisplays() {
        for (UUID id : tempDisplays) {
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.isValid()) e.remove();
        }
        tempDisplays.clear();
    }

    private void removeDisplayIds(List<UUID> ids) {
        if (ids == null) return;
        for (UUID id : ids) {
            tempDisplays.remove(id);
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.isValid()) e.remove();
        }
    }

    private BlockDisplay spawnTempBlockDisplay(Location loc, Material mat, Vector3f offset, Vector3f scale,
                                               float rotAngle, long lifeTicks) {
        World w = loc.getWorld();
        if (w == null) return null;
        BlockDisplay bd = w.spawn(loc, BlockDisplay.class, d -> {
            d.setBlock(mat.createBlockData());
            d.setBrightness(new Display.Brightness(15, 15));
            d.setInterpolationDuration(2);
            d.setTransformation(new Transformation(
                    offset,
                    new AxisAngle4f(rotAngle, 0.3f, 1.0f, 0.2f),
                    scale,
                    new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
        });
        tempDisplays.add(bd.getUniqueId());
        if (lifeTicks > 0L) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                tempDisplays.remove(bd.getUniqueId());
                if (bd.isValid()) bd.remove();
            }, lifeTicks);
        }
        return bd;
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
        if (electroDivePending.contains(player.getUniqueId()) && player.isOnGround() && player.getFallDistance() < 1.5f) {
            electroDivePending.remove(player.getUniqueId());
            triggerElectroDiveSlam(player, data);
        }

        if (!data.isHudEnabled()) return;

        GodPower active = data.getActivePower();
        if (active == null) active = GodPower.CELESTIAL;
        if (plugin.getGodListener().isHandRelic(player.getInventory().getItemInMainHand())) {
            switch (active) {
                case CELESTIAL -> player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 40, 0, true, false, false));
                case TIME -> player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 40, 0, true, false, false));
                case SUPER_SPEED -> player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, true, false, false));
                case VOID -> player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 240, 0, true, false, false));
                default -> { }
            }
        }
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
                + " &8| &7FX: &b" + data.getQuality().name() + " &8| &e/hog settings"));
        double maxCd = active.getCooldownSeconds() * 1000.0;
        float progress = maxCd > 0 ? (float) Math.max(0.0, Math.min(1.0, 1.0 - (cd / maxCd))) : 1.0f;
        bar.progress(progress);
        player.showBossBar(bar);
    }

    public boolean activate(Player player, GodPlayerData data, boolean secondary) {
        GodPower power = data.getActivePower();
        if (power == null) power = GodPower.CELESTIAL;

        if (player.getGameMode() != GameMode.CREATIVE && !data.isUnlocked(power)) {
            plugin.sendPrefixed(player, power.getColoredName() + " &cis locked! Open &e/god &cto unlock for &a30 XP Levels&c.");
            return false;
        }

        if (power == GodPower.TELEKINESIS && telekinesisHold.containsKey(player.getUniqueId())) {
            releaseTelekinesis(player, secondary, data.getQuality().getMultiplier());
            return true;
        }

        long rem = getCooldownRemainingMillis(player.getUniqueId(), power);
        if (rem > 0L) {
            plugin.sendPrefixed(player, power.getColoredName() + " &cis recharging: &f" + String.format("%.1fs", rem / 1000.0));
            return false;
        }

        double q = data.getQuality().getMultiplier();
        switch (power) {
            case CELESTIAL -> castCelestial(player, data, secondary, q);
            case TIME -> castTime(player, data, secondary, q);
            case REALITY -> castReality(player, data, q);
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

    // 1. CELESTIAL: 3D Giant Sun/Moon Display Orb + Sky Darken + Crater Shockwave
    private void castCelestial(Player player, GodPlayerData data, boolean lunar, double q) {
        World w = player.getWorld();
        Location start = player.getEyeLocation().clone().add(0, 2.2, 0);
        Vector dir = player.getEyeLocation().getDirection().normalize();
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.8f, lunar ? 1.45f : 0.7f);
        player.sendMessage(plugin.color(lunar
                ? "&b&l☽ MOONFALL! &7Pulling the Moon into your hand..."
                : "&6&l☀ SOLAR DROP! &7Pulling the Sun out of the sky..."));

        if (data.isCelestialSkyDarken() && plugin.getConfig().getBoolean("celestial-sky-darken", true)) {
            for (Player near : w.getPlayers()) {
                if (near.getLocation().distanceSquared(start) <= 48 * 48) {
                    GodPlayerData nd = plugin.getDataManager().getOrCreate(near.getUniqueId());
                    if (nd.isCelestialSkyDarken()) near.setPlayerTime(18000L, false);
                }
            }
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player near : Bukkit.getOnlinePlayers()) {
                    if (near.isOnline() && plugin.isEnabledWorld(near.getWorld())) near.resetPlayerTime();
                }
            }, 110L);
        }

        Material coreMat = lunar ? Material.SEA_LANTERN : Material.SHROOMLIGHT;
        Material outerMat = lunar ? Material.BLUE_ICE : Material.MAGMA_BLOCK;
        BlockDisplay orbCore = spawnTempBlockDisplay(start, coreMat, new Vector3f(-0.9f, -0.9f, -0.9f),
                new Vector3f(1.8f, 1.8f, 1.8f), 0.3f, 80L);
        BlockDisplay orbShell = spawnTempBlockDisplay(start, outerMat, new Vector3f(-1.2f, -1.2f, -1.2f),
                new Vector3f(2.4f, 2.4f, 2.4f), 0.8f, 80L);

        new BukkitRunnable() {
            int step = 0;
            Location cur = start.clone();

            @Override
            public void run() {
                if (!player.isOnline() || step > 28) {
                    if (orbCore != null && orbCore.isValid()) orbCore.remove();
                    if (orbShell != null && orbShell.isValid()) orbShell.remove();
                    explodeCelestial(player, cur, lunar, q);
                    cancel();
                    return;
                }
                if (step < 6) {
                    // Hover and grow slightly above caster's hand before launch
                    cur = player.getEyeLocation().clone().add(0, 2.4, 0);
                } else {
                    cur.add(dir.clone().multiply(1.55));
                }
                if (orbCore != null && orbCore.isValid()) {
                    orbCore.teleport(cur);
                    orbCore.setTransformation(new Transformation(
                            new Vector3f(-0.9f, -0.9f, -0.9f),
                            new AxisAngle4f(step * 0.28f, 0.4f, 1.0f, 0.2f),
                            new Vector3f(1.8f, 1.8f, 1.8f),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                }
                if (orbShell != null && orbShell.isValid()) {
                    orbShell.teleport(cur);
                    orbShell.setTransformation(new Transformation(
                            new Vector3f(-1.2f, -1.2f, -1.2f),
                            new AxisAngle4f(-step * 0.22f, 1.0f, 0.3f, 0.5f),
                            new Vector3f(2.4f, 2.4f, 2.4f),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                }

                w.spawnParticle(lunar ? Particle.SNOWFLAKE : Particle.FLAME, cur, (int) (22 * q), 0.9, 0.9, 0.9, 0.03);
                w.spawnParticle(Particle.FIREWORK, cur, (int) (4 * q), 0.3, 0.3, 0.3, 0.02);

                if (step >= 6 && (!cur.getBlock().isPassable() || hasLivingHit(cur, player))) {
                    if (orbCore != null && orbCore.isValid()) orbCore.remove();
                    if (orbShell != null && orbShell.isValid()) orbShell.remove();
                    explodeCelestial(player, cur, lunar, q);
                    cancel();
                }
                step++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private boolean hasLivingHit(Location loc, Player caster) {
        for (Entity e : loc.getWorld().getNearbyEntities(loc, 1.8, 1.8, 1.8)) {
            if (e instanceof LivingEntity && !e.getUniqueId().equals(caster.getUniqueId())) return true;
        }
        return false;
    }

    private void explodeCelestial(Player player, Location impact, boolean lunar, double q) {
        World w = impact.getWorld();
        if (w == null) return;
        w.spawnParticle(Particle.EXPLOSION_EMITTER, impact, 3, 0.8, 0.5, 0.8);
        w.spawnParticle(lunar ? Particle.SOUL_FIRE_FLAME : Particle.LAVA, impact, (int) (80 * q), 3.2, 1.6, 3.2, 0.1);
        w.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.8f, 0.55f);
        w.playSound(impact, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f, 0.8f);

        // Expanding ground shockwave ring
        for (int r = 2; r <= 7; r += 2) {
            final int radius = r;
            Bukkit.getScheduler().runTaskLater(plugin, () -> drawRing(impact.clone().add(0, 0.4, 0), radius,
                    lunar ? Particle.END_ROD : Particle.FLAME, q), r);
        }

        for (Entity e : w.getNearbyEntities(impact, 7.5, 7.5, 7.5)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.damage(12.0, player);
                Vector push = le.getLocation().toVector().subtract(impact.toVector()).normalize().multiply(1.3);
                push.setY(0.55);
                le.setVelocity(push);
                if (lunar) {
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 120, 3));
                    le.setFreezeTicks(160);
                } else {
                    le.setFireTicks(160);
                }
            }
        }
        if (!isProtectedSpawnLocation(impact)) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (dx * dx + dz * dz <= 16) {
                        Block top = w.getHighestBlockAt(impact.getBlockX() + dx, impact.getBlockZ() + dz);
                        if (top.getType().isSolid() && top.getType() != Material.BEDROCK) {
                            setTempBlock(top, lunar ? Material.PACKED_ICE : Material.MAGMA_BLOCK, 220L);
                        }
                    }
                }
            }
        }
    }

    // 2. TIME: Clockwork Acceleration + 3D Floating Anchor Marker & Rewind
    private void castTime(Player player, GodPlayerData data, boolean anchorMode, double q) {
        if (anchorMode) {
            Location existing = data.getActiveTimeAnchor();
            if (existing != null) {
                triggerAnchorRewind(player, data, existing, false);
                return;
            }
            Location here = player.getLocation().clone();
            List<UUID> markerIds = new ArrayList<>();
            ItemDisplay clock = here.getWorld().spawn(here.clone().add(0, 2.2, 0), ItemDisplay.class, id -> {
                id.setItemStack(new ItemStack(Material.CLOCK));
                id.setBillboard(Display.Billboard.CENTER);
                id.setBrightness(new Display.Brightness(15, 15));
                id.setTransformation(new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f(),
                        new Vector3f(1.25f, 1.25f, 1.25f), new AxisAngle4f()));
            });
            TextDisplay label = here.getWorld().spawn(here.clone().add(0, 3.0, 0), TextDisplay.class, td -> {
                td.text(plugin.color("&e&l⏳ TIME ANCHOR\n&7" + player.getName()));
                td.setBillboard(Display.Billboard.CENTER);
                td.setShadowed(true);
            });
            markerIds.add(clock.getUniqueId());
            markerIds.add(label.getUniqueId());
            tempDisplays.addAll(markerIds);

            data.setTimeAnchor(here, player.getHealth(), player.getFoodLevel(), 90_000L, markerIds);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (data.getActiveTimeAnchor() == null) removeDisplayIds(markerIds);
            }, 90 * 20L + 5L);

            player.playSound(here, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.5f);
            here.getWorld().spawnParticle(Particle.ENCHANT, here.clone().add(0, 1, 0), (int) (45 * q), 0.5, 1.0, 0.5, 0.4);
            plugin.sendPrefixed(player, "&e&l⏳ TIME ANCHOR SET! &7Active for 90s (auto-rewinds on lethal damage!).");
            return;
        }

        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 160, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.5f, 1.8f);
        for (Entity near : player.getNearbyEntities(10.0, 6.0, 10.0)) {
            if (near instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 3));
            }
        }
        World w = player.getWorld();
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline() || ticks >= 50) {
                    cancel();
                    return;
                }
                w.setTime(w.getTime() + 65L);
                w.spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1, 0), (int) (8 * q), 0.7, 0.8, 0.7, 0.03);
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        plugin.sendPrefixed(player, "&e&l⏳ TIME ACCELERATION! &7World time fast-forwarded & foes slowed for 8s.");
    }

    public void triggerAnchorRewind(Player player, GodPlayerData data, Location anchor, boolean deathSave) {
        List<UUID> markerIds = data.clearTimeAnchor();
        removeDisplayIds(markerIds);

        Location from = player.getLocation().clone();
        if (from.getWorld() != null && from.getWorld().equals(anchor.getWorld()) && from.distanceSquared(anchor) <= 64 * 64) {
            drawLine(from.add(0, 1, 0), anchor.clone().add(0, 1, 0), Particle.END_ROD, Color.YELLOW, 1.0);
        }

        player.teleport(anchor);
        player.setHealth(Math.min(20.0, Math.max(deathSave ? 18.0 : player.getHealth(), data.getAnchorHealth())));
        player.setFoodLevel(Math.max(player.getFoodLevel(), data.getAnchorFood()));
        player.setFireTicks(0);
        player.setFallDistance(0f);
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 200, 1));
        player.playSound(anchor, deathSave ? Sound.ITEM_TOTEM_USE : Sound.BLOCK_BELL_RESONATE, 1.1f, 1.4f);
        anchor.getWorld().spawnParticle(deathSave ? Particle.TOTEM_OF_UNDYING : Particle.PORTAL,
                anchor.clone().add(0, 1, 0), 50, 0.6, 1.0, 0.6, 0.3);
        plugin.sendPrefixed(player, deathSave
                ? "&e&l⏳ TIME ANCHOR REWIND! &aDeath prevented — time rewound to your saved state!"
                : "&e&l⏳ TIME REWOUND! &7Snapped back to your Time Anchor!");
    }

    // 3. REALITY: Expanding Wave + Live Biome Rewriting + Block Palette Shift
    private void castReality(Player player, GodPlayerData data, double q) {
        Location center = player.getLocation();
        World w = player.getWorld();
        GodPlayerData.RealityBiomeChoice choice = data.getRealityBiome();
        Biome targetBiome = choice.getBiome();

        Material[] palette = switch (choice) {
            case DEEP_DARK -> new Material[]{Material.SCULK, Material.DEEPSLATE_TILES, Material.CRYING_OBSIDIAN};
            case CRIMSON_FOREST -> new Material[]{Material.CRIMSON_NYLIUM, Material.NETHER_WART_BLOCK, Material.SHROOMLIGHT};
            case ICE_SPIKES -> new Material[]{Material.PACKED_ICE, Material.SNOW_BLOCK, Material.BLUE_ICE};
            case MUSHROOM_FIELDS -> new Material[]{Material.MYCELIUM, Material.RED_MUSHROOM_BLOCK, Material.BROWN_MUSHROOM_BLOCK};
            default -> new Material[]{Material.MOSS_BLOCK, Material.CHERRY_LEAVES, Material.AMETHYST_BLOCK};
        };

        w.playSound(center, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1.4f, 0.75f);
        int cx = center.getBlockX();
        int cy = center.getBlockY() - 1;
        int cz = center.getBlockZ();

        new BukkitRunnable() {
            int radius = 1;
            @Override
            public void run() {
                if (radius > 9 || !player.isOnline()) {
                    if (!isProtectedSpawnLocation(center)) {
                        for (int chx = (cx - 10) >> 4; chx <= (cx + 10) >> 4; chx++) {
                            for (int chz = (cz - 10) >> 4; chz <= (cz + 10) >> 4; chz++) {
                                w.refreshChunk(chx, chz);
                            }
                        }
                    }
                    cancel();
                    return;
                }
                drawRing(center.clone().add(0, 0.5, 0), radius, Particle.WITCH, q);
                if (!isProtectedSpawnLocation(center)) {
                    int rMin = (radius - 1) * (radius - 1);
                    int rMax = radius * radius;
                    int idx = 0;
                    for (int dx = -radius; dx <= radius; dx++) {
                        for (int dz = -radius; dz <= radius; dz++) {
                            int d2 = dx * dx + dz * dz;
                            if (d2 > rMax || d2 < rMin) continue;
                            for (int by = Math.max(w.getMinHeight(), cy - 4); by <= Math.min(w.getMaxHeight() - 1, cy + 8); by += 4) {
                                w.setBiome(cx + dx, by, cz + dz, targetBiome);
                            }
                            Block top = w.getHighestBlockAt(cx + dx, cz + dz);
                            if (top.getType().isSolid() && top.getType() != Material.BEDROCK) {
                                setTempBlock(top, palette[(idx++) % palette.length], 260L);
                            }
                        }
                    }
                }
                radius += 2;
            }
        }.runTaskTimer(plugin, 0L, 3L);

        for (Entity e : w.getNearbyEntities(center, 9.0, 5.0, 9.0)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 120, 1));
                le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0));
                le.damage(4.5, player);
            }
        }
        plugin.sendPrefixed(player, "&d&l◈ REALITY REWRITTEN! &7World warped to " + choice.getColoredLabel() + "&7!");
    }

    // 4. MATTER: Finger Snap Disintegration into Drifting Block Dust & Ash
    private void castMatter(Player player, double q) {
        Location center = player.getLocation();
        World w = player.getWorld();
        w.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1.2f, 1.8f);
        w.playSound(center, Sound.ENTITY_WITHER_BREAK_BLOCK, 1.0f, 0.7f);
        w.spawnParticle(Particle.ASH, center.clone().add(0, 1.2, 0), (int) (110 * q), 5.0, 1.6, 5.0, 0.05);

        BlockData dustMat = Material.GRAY_CONCRETE.createBlockData();
        int disintegrated = 0;
        for (Entity e : w.getNearbyEntities(center, 10.0, 6.0, 10.0)) {
            if (!(e instanceof LivingEntity le) || !canAffectTarget(le, player)) continue;
            Location ml = le.getLocation().add(0, 1.0, 0);
            w.spawnParticle(Particle.BLOCK, ml, (int) (35 * q), 0.45, 0.7, 0.45, 0.08, dustMat);
            w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, ml, (int) (16 * q), 0.35, 0.6, 0.35, 0.05);
            if (le instanceof Monster && !(le instanceof org.bukkit.entity.Boss)) {
                le.setHealth(0.0);
                disintegrated++;
            } else {
                le.damage(9.0, player);
                le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1));
            }
        }
        plugin.sendPrefixed(player, "&8&l💀 MATTER SNAP! &7Disintegrated &f" + disintegrated + " &7mobs into blowing dust.");
    }

    // 5. TELEKINESIS: Orbiting 3D Crimson Energy Ring + Hold / Hurl / Ground-Slam
    private void castTelekinesis(Player player, double q) {
        LivingEntity target = findLookTarget(player, 18.0);
        if (target == null || !canAffectTarget(target, player)) {
            plugin.sendPrefixed(player, "&cLook at a mob or player within 18 blocks to seize them!");
            return;
        }
        telekinesisHold.put(player.getUniqueId(), target.getUniqueId());
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.6f);
        plugin.sendPrefixed(player, "&c&l◉ TELEKINESIS! &7RMB = Hurl &8| &7Shift+RMB = Ground Slam!");

        BlockDisplay cage = spawnTempBlockDisplay(target.getLocation().add(0, 1.0, 0),
                Material.RED_STAINED_GLASS, new Vector3f(-0.75f, -0.75f, -0.75f),
                new Vector3f(1.5f, 1.5f, 1.5f), 0f, 80L);

        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline() || target.isDead() || ticks > 70
                        || !target.getUniqueId().equals(telekinesisHold.get(player.getUniqueId()))) {
                    if (cage != null && cage.isValid()) cage.remove();
                    cancel();
                    return;
                }
                Location anchor = player.getEyeLocation().clone().add(player.getEyeLocation().getDirection().multiply(4.5));
                Vector pull = anchor.toVector().subtract(target.getLocation().toVector()).multiply(0.45);
                target.setVelocity(pull);
                target.setFallDistance(0.0f);
                if (cage != null && cage.isValid()) {
                    cage.teleport(target.getLocation().add(0, 1.0, 0));
                    cage.setTransformation(new Transformation(
                            new Vector3f(-0.75f, -0.75f, -0.75f),
                            new AxisAngle4f(ticks * 0.25f, 0.2f, 1.0f, 0.3f),
                            new Vector3f(1.5f, 1.5f, 1.5f),
                            new AxisAngle4f()
                    ));
                }
                drawLine(player.getEyeLocation(), target.getLocation().add(0, 1.0, 0), Particle.DUST, Color.RED, q);
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    private void releaseTelekinesis(Player player, boolean slam, double q) {
        UUID targetId = telekinesisHold.remove(player.getUniqueId());
        if (targetId == null) return;
        Entity e = Bukkit.getEntity(targetId);
        if (e instanceof LivingEntity target && target.isValid()) {
            if (slam) {
                target.setVelocity(new Vector(0, -2.5, 0));
                target.damage(9.0, player);
                target.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, target.getLocation(), 1);
                drawRing(target.getLocation().add(0, 0.4, 0), 4, Particle.FLAME, q);
                player.playSound(target.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.7f);
                plugin.sendPrefixed(player, "&c&l◉ TELEKINESIS SLAM!");
            } else {
                Vector launch = player.getEyeLocation().getDirection().normalize().multiply(2.5);
                launch.setY(Math.max(0.6, launch.getY() + 0.35));
                target.setVelocity(launch);
                target.damage(6.0, player);
                player.playSound(player.getLocation(), Sound.ENTITY_BREEZE_SHOOT, 1.0f, 0.7f);
                target.getWorld().spawnParticle(Particle.EXPLOSION, target.getLocation(), 1);
                plugin.sendPrefixed(player, "&c&l◉ HURLED!");
            }
        }
    }

    // 6. SUPER SPEED: World Slow-Mo + 3D Luminous Afterimage Shards
    private void castSuperSpeed(Player player, double q) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 4));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 160, 3));
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 160, 1));
        player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1.0f, 1.8f);
        for (Entity e : player.getNearbyEntities(12.0, 6.0, 12.0)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 130, 4));
                le.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 130, 2));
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
                Location trailLoc = player.getLocation().add(0, 0.6, 0);
                player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, trailLoc, (int) (8 * q), 0.25, 0.5, 0.25, 0.02);
                player.getWorld().spawnParticle(Particle.END_ROD, trailLoc, (int) (3 * q), 0.2, 0.4, 0.2, 0.01);
                if (q >= 0.9 && ticks % 8 == 0) {
                    spawnTempBlockDisplay(trailLoc, Material.LIGHT_BLUE_STAINED_GLASS,
                            new Vector3f(-0.25f, -0.55f, -0.25f), new Vector3f(0.5f, 1.4f, 0.5f),
                            ticks * 0.2f, 12L);
                }
                ticks += 4;
            }
        }.runTaskTimer(plugin, 0L, 4L);
        plugin.sendPrefixed(player, "&b&l⚡ SUPER SPEED! &7World slowed around you — afterimage overdrive for 8s.");
    }

    // 7. HEAT VISION: Twin Left/Right Eye Lasers + Tree/Sand Cutting
    private void castHeatVision(Player player, double q) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Vector right = new Vector(-dir.getZ(), 0, dir.getX()).normalize().multiply(0.18);
        Location leftEye = eye.clone().subtract(right);
        Location rightEye = eye.clone().add(right);

        World w = player.getWorld();
        player.playSound(eye, Sound.ENTITY_GUARDIAN_ATTACK, 1.1f, 0.65f);
        drawLine(leftEye, leftEye.clone().add(dir.clone().multiply(28.0)), Particle.DUST, Color.fromRGB(255, 30, 30), q);
        drawLine(rightEye, rightEye.clone().add(dir.clone().multiply(28.0)), Particle.DUST, Color.fromRGB(255, 130, 30), q);

        for (double d = 1.5; d <= 28.0; d += 0.9) {
            Location pt = eye.clone().add(dir.clone().multiply(d));
            Block b = pt.getBlock();
            if (!isProtectedSpawnLocation(pt)) {
                String matName = b.getType().name();
                if (matName.contains("LEAVES") || matName.contains("VINE")) {
                    b.breakNaturally();
                } else if (b.getType() == Material.SAND || b.getType() == Material.RED_SAND) {
                    setTempBlock(b, Material.GLASS, 200L);
                } else if (b.getType().isSolid() && !matName.contains("GLASS")) {
                    w.spawnParticle(Particle.LAVA, pt, (int) (10 * q), 0.2, 0.2, 0.2, 0.04);
                    break;
                }
            } else if (b.getType().isSolid()) {
                break;
            }
            for (Entity e : w.getNearbyEntities(pt, 1.5, 1.5, 1.5)) {
                if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                    le.damage(9.0, player);
                    le.setFireTicks(120);
                }
            }
        }
    }

    // 8. VOID: Darkness Cone + Wall/Floor Shadow Silhouette Burn Imprints
    private void castVoid(Player player, double q) {
        Location origin = player.getEyeLocation();
        Vector dir = origin.getDirection().normalize();
        World w = player.getWorld();
        w.playSound(origin, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.9f, 0.5f);

        for (double d = 2.0; d <= 14.0; d += 1.4) {
            Location pt = origin.clone().add(dir.clone().multiply(d));
            w.spawnParticle(Particle.SQUID_INK, pt, (int) (20 * q), 1.1, 0.8, 1.1, 0.02);
            if (!isProtectedSpawnLocation(pt)) {
                Block below = w.getHighestBlockAt(pt);
                if (below.getType().isSolid() && below.getType() != Material.BEDROCK) {
                    setTempBlock(below, Material.BLACK_CONCRETE, 160L);
                }
            }
            for (Entity e : w.getNearbyEntities(pt, 2.3, 2.3, 2.3)) {
                if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                    Location mobLoc = le.getLocation().clone();
                    le.damage(9.5, player);
                    le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 110, 1));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 70, 0));
                    // Burn flat black shadow silhouette onto the ground/wall behind hit target!
                    spawnTempBlockDisplay(mobLoc.clone().add(0, 0.06, 0), Material.BLACK_CONCRETE,
                            new Vector3f(-0.45f, 0.0f, -0.8f), new Vector3f(0.9f, 0.05f, 1.6f), 0f, 160L);
                }
            }
        }
        plugin.sendPrefixed(player, "&5&l🌑 VOID ERASURE! &7Shadows burned onto the battlefield.");
    }

    // 9. ELECTROKINESIS: Jagged Chain Lightning + Sky Launch + Thunder-Dive Shockwave
    private void castElectrokinesis(Player player, double q) {
        Location loc = player.getLocation();
        World w = player.getWorld();
        w.playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f, 1.2f);
        w.spawnParticle(Particle.ELECTRIC_SPARK, loc.clone().add(0, 1, 0), (int) (55 * q), 1.5, 1.0, 1.5, 0.25);

        Vector launch = player.getLocation().getDirection().multiply(1.0);
        launch.setY(1.22);
        player.setVelocity(launch);
        player.setFallDistance(0.0f);
        electroDivePending.add(player.getUniqueId());

        int hits = 0;
        Location prevAnchor = loc.clone().add(0, 1.2, 0);
        for (Entity e : w.getNearbyEntities(loc, 12.0, 7.0, 12.0)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player) && hits < 6) {
                drawJaggedLightning(prevAnchor, le.getLocation().add(0, 1.0, 0), q);
                w.strikeLightningEffect(le.getLocation());
                le.damage(7.0, player);
                prevAnchor = le.getLocation().add(0, 1.0, 0);
                hits++;
            }
        }
    }

    private void triggerElectroDiveSlam(Player player, GodPlayerData data) {
        Location loc = player.getLocation();
        World w = player.getWorld();
        double q = data.getQuality().getMultiplier();
        w.strikeLightningEffect(loc);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, loc, 1);
        w.spawnParticle(Particle.ELECTRIC_SPARK, loc, (int) (80 * q), 3.2, 0.8, 3.2, 0.2);
        drawRing(loc.clone().add(0, 0.35, 0), 5, Particle.ELECTRIC_SPARK, q);
        w.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1.15f);
        for (Entity e : w.getNearbyEntities(loc, 6.0, 4.0, 6.0)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.damage(8.0, player);
                Vector knock = le.getLocation().toVector().subtract(loc.toVector()).normalize().multiply(1.2);
                knock.setY(0.55);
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
            if (dist < bestDist && to.normalize().dot(dir) > 0.88) {
                best = le;
                bestDist = dist;
            }
        }
        return best;
    }

    private void drawRing(Location center, double radius, Particle particle, double q) {
        World w = center.getWorld();
        if (w == null) return;
        int pts = Math.max(12, (int) (radius * 8 * q));
        for (int i = 0; i < pts; i++) {
            double ang = (Math.PI * 2.0 * i) / pts;
            Location pt = center.clone().add(Math.cos(ang) * radius, 0, Math.sin(ang) * radius);
            w.spawnParticle(particle, pt, 1, 0, 0, 0, 0.01);
        }
    }

    private void drawJaggedLightning(Location from, Location to, double q) {
        World w = from.getWorld();
        if (w == null) return;
        Vector delta = to.toVector().subtract(from.toVector());
        int segments = 6;
        Location prev = from.clone();
        for (int i = 1; i <= segments; i++) {
            double frac = i / (double) segments;
            Location next = from.clone().add(delta.clone().multiply(frac));
            if (i < segments) {
                next.add((random.nextDouble() - 0.5) * 1.1, (random.nextDouble() - 0.5) * 0.9, (random.nextDouble() - 0.5) * 1.1);
            }
            drawLine(prev, next, Particle.ELECTRIC_SPARK, Color.AQUA, q);
            prev = next;
        }
    }

    private void drawLine(Location from, Location to, Particle particle, Color color, double q) {
        World w = from.getWorld();
        if (w == null) return;
        Vector delta = to.toVector().subtract(from.toVector());
        double len = delta.length();
        if (len < 0.05) return;
        Vector step = delta.normalize().multiply(0.55);
        Location cur = from.clone();
        Particle.DustOptions dust = new Particle.DustOptions(color, (float) Math.max(0.85, 1.35 * q));
        for (double d = 0; d <= len; d += 0.55) {
            if (particle == Particle.DUST) {
                w.spawnParticle(Particle.DUST, cur, 1, 0, 0, 0, 0, dust);
            } else {
                w.spawnParticle(particle, cur, 1, 0, 0, 0, 0);
            }
            cur.add(step);
        }
    }
}
