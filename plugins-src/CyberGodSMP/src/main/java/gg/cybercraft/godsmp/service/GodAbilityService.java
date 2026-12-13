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
import org.joml.Quaternionf;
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
        if (target.hasMetadata("NPC") || isProtectedSpawnLocation(target.getLocation())) return false;
        if (target instanceof Player victim) {
            if (!victim.getWorld().getPVP()
                    || victim.getGameMode() == GameMode.CREATIVE
                    || victim.getGameMode() == GameMode.SPECTATOR) {
                return false;
            }
        }
        int prevNoDmg = target.getNoDamageTicks();
        damageCheckResults.put(target.getUniqueId(), Boolean.FALSE);
        try {
            target.damage(0.01, caster);
            boolean ok = Boolean.TRUE.equals(damageCheckResults.get(target.getUniqueId()));
            // Reset probe invulnerability ticks so the real God power hit lands at full strength!
            target.setNoDamageTicks(Math.min(prevNoDmg, 0));
            return ok;
        } finally {
            damageCheckResults.remove(target.getUniqueId());
        }
    }

    public boolean isProtectedSpawnLocation(Location loc) {
        World w = loc.getWorld();
        if (w == null) return true;
        return w.getName().equals("god_smp")
                && Math.abs(loc.getX()) <= 42.0
                && Math.abs(loc.getZ()) <= 42.0
                && loc.getY() >= 175.0;
    }

    private final Map<UUID, Long> awakenedUntil = new ConcurrentHashMap<>();
    private final Map<UUID, Long> awakenCooldownUntil = new ConcurrentHashMap<>();
    private UUID activeBossId;
    private BossBar godBossBar;
    private int godBossPhase = 1;

    public boolean isAwakened(UUID id) {
        Long until = awakenedUntil.get(id);
        return until != null && System.currentTimeMillis() < until;
    }

    public boolean isOlympusTitan(Entity e) {
        return activeBossId != null && activeBossId.equals(e.getUniqueId());
    }

    public boolean activateDivineAwakening(Player player, GodPlayerData data) {
        int unlocked = data.isOpAllUnlocked() ? GodPower.values().length : data.getUnlockedPowers().size();
        if (player.getGameMode() != GameMode.CREATIVE && unlocked < 3) {
            plugin.sendPrefixed(player, "&6⚡ DIVINE AWAKENING &crequires &e3+ Unlocked God Powers &8(&f" + unlocked + "/3&8)!");
            return false;
        }
        long now = System.currentTimeMillis();
        Long cdUntil = awakenCooldownUntil.get(player.getUniqueId());
        if (cdUntil != null && now < cdUntil) {
            plugin.sendPrefixed(player, "&6⚡ Divine Awakening recharging: &f" + ((cdUntil - now) / 1000L) + "s");
            return false;
        }
        awakenedUntil.put(player.getUniqueId(), now + 12_000L);
        awakenCooldownUntil.put(player.getUniqueId(), now + 45_000L);

        player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 240, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 240, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 240, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 240, 0));
        player.getWorld().strikeLightningEffect(player.getLocation());
        player.getWorld().playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f, 1.15f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.7f, 1.45f);

        // 3D Orbiting Golden Pantheon Crown Halo
        World w = player.getWorld();
        List<BlockDisplay> crownNodes = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Material mat = (i % 2 == 0) ? Material.GOLD_BLOCK : Material.SEA_LANTERN;
            BlockDisplay bd = spawnTempBlockDisplay(player.getLocation().add(0, 1.8, 0), mat,
                    new Vector3f(-0.22f, -0.22f, -0.22f), new Vector3f(0.44f, 0.44f, 0.44f), i, 250L);
            if (bd != null) crownNodes.add(bd);
        }
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline() || ticks >= 240 || !plugin.isEnabledWorld(player.getWorld())) {
                    for (BlockDisplay bd : crownNodes) {
                        tempDisplays.remove(bd.getUniqueId());
                        if (bd.isValid()) bd.remove();
                    }
                    cancel();
                    return;
                }
                Location base = player.getLocation().add(0, 1.9, 0);
                for (int i = 0; i < crownNodes.size(); i++) {
                    BlockDisplay bd = crownNodes.get(i);
                    if (!bd.isValid()) continue;
                    double ang = (ticks * 0.16) + (i * Math.PI * 2.0 / crownNodes.size());
                    bd.teleport(base.clone().add(Math.cos(ang) * 1.9, Math.sin(ticks * 0.12 + i) * 0.25, Math.sin(ang) * 1.9));
                }
                w.spawnParticle(Particle.END_ROD, base, 5, 1.0, 0.5, 1.0, 0.02);
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);

        plugin.sendPrefixed(player, "&6&l⚡ DIVINE AWAKENING UNLEASHED! &f(-40% Cooldowns + Titan Buffs for 12s!)");
        return true;
    }

    public Location spawnOlympusTitan(boolean forceReplace) {
        World w = Bukkit.getWorld("god_smp");
        if (w == null) return null;
        if (activeBossId != null) {
            Entity existing = Bukkit.getEntity(activeBossId);
            if (existing instanceof LivingEntity le && !le.isDead() && le.isValid()) {
                if (!forceReplace) return null;
                le.remove();
            }
            activeBossId = null;
        }
        double ang = random.nextDouble() * Math.PI * 2.0;
        double dist = 240 + random.nextDouble() * 420;
        int x = (int) Math.round(Math.cos(ang) * dist);
        int z = (int) Math.round(Math.sin(ang) * dist);
        w.getChunkAt(x >> 4, z >> 4).load(true);
        int y = Math.max(66, w.getHighestBlockYAt(x, z) + 1);
        Location loc = new Location(w, x + 0.5, y, z + 0.5);

        org.bukkit.entity.WitherSkeleton boss = w.spawn(loc, org.bukkit.entity.WitherSkeleton.class, mob -> {
            mob.customName(plugin.color("&6&l⚡ OLYMPUS TITAN ⚡"));
            mob.setCustomNameVisible(true);
            var hp = mob.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(320.0);
            mob.setHealth(320.0);
            var dmg = mob.getAttribute(org.bukkit.attribute.Attribute.ATTACK_DAMAGE);
            if (dmg != null) dmg.setBaseValue(14.0);
            var scale = mob.getAttribute(org.bukkit.attribute.Attribute.SCALE);
            if (scale != null) scale.setBaseValue(1.55);
            mob.getEquipment().setHelmet(new ItemStack(Material.GOLDEN_HELMET));
            mob.getEquipment().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
            mob.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_AXE));
            mob.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 1200, 1));
            mob.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 20 * 1200, 0));
            mob.setRemoveWhenFarAway(false);
        });

        this.activeBossId = boss.getUniqueId();
        this.godBossPhase = 1;
        this.godBossBar = BossBar.bossBar(
                plugin.color("&6&l⚡ OLYMPUS TITAN &8[Phase 1] (&e" + x + ", " + y + ", " + z + "&8)"),
                1.0f, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_10);

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (plugin.isEnabledWorld(p.getWorld()) || p.hasPermission("cybercraft.staff")) {
                plugin.sendPrefixed(p, "&6&l⚡ OLYMPUS TITAN &fdescended at &e" + x + ", " + y + ", " + z
                        + " &fin God SMP! Drops &a35+ XP Levels + Golden Apples + Netherite!");
            }
        }
        return loc;
    }

    public void tickGodBoss() {
        if (activeBossId == null) return;
        Entity e = Bukkit.getEntity(activeBossId);
        if (!(e instanceof LivingEntity boss) || boss.isDead() || !boss.isValid()) {
            if (godBossBar != null) {
                for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(godBossBar);
                godBossBar = null;
            }
            activeBossId = null;
            return;
        }
        var maxAttr = boss.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        double max = maxAttr != null ? maxAttr.getValue() : 320.0;
        double frac = Math.max(0.0, Math.min(1.0, boss.getHealth() / max));
        int phase = frac > 0.6 ? 1 : (frac > 0.3 ? 2 : 3);
        if (phase != godBossPhase) {
            godBossPhase = phase;
            godBossBar.color(phase == 3 ? BossBar.Color.RED : BossBar.Color.YELLOW);
            boss.getWorld().strikeLightningEffect(boss.getLocation());
            boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.2f, 1.0f);
            if (phase == 3) {
                boss.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 1200, 1));
                boss.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 1200, 2));
            }
        }
        Location bl = boss.getLocation();
        godBossBar.name(plugin.color("&6&l⚡ OLYMPUS TITAN &8[Phase " + phase + "] (&e"
                + bl.getBlockX() + ", " + bl.getBlockY() + ", " + bl.getBlockZ() + "&8)"));
        godBossBar.progress((float) frac);
        for (Player p : bl.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(bl) <= 96 * 96) p.showBossBar(godBossBar);
            else p.hideBossBar(godBossBar);
        }
        bl.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, bl.clone().add(0, 2.0, 0), 10, 0.8, 0.8, 0.8, 0.04);
        if (random.nextInt(5) == 0) {
            for (Entity near : boss.getNearbyEntities(12, 6, 12)) {
                if (near instanceof Player target
                        && (target.getGameMode() == GameMode.SURVIVAL || target.getGameMode() == GameMode.ADVENTURE)
                        && !isProtectedSpawnLocation(target.getLocation())) {
                    bl.getWorld().strikeLightningEffect(target.getLocation());
                    target.damage(5.5, boss);
                    break;
                }
            }
        }
    }

    public void onOlympusTitanDefeated(Player killer, Location loc) {
        if (godBossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(godBossBar);
            godBossBar = null;
        }
        activeBossId = null;
        loc.getWorld().spawn(loc, org.bukkit.entity.ExperienceOrb.class, orb -> orb.setExperience(2500));
        loc.getWorld().dropItemNaturally(loc, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 2));
        loc.getWorld().dropItemNaturally(loc, new ItemStack(Material.NETHERITE_INGOT, 2));
        loc.getWorld().dropItemNaturally(loc, new ItemStack(Material.DIAMOND, 12));
        loc.getWorld().playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.5f, 1.0f);
        String who = killer != null ? killer.getName() : "Olympus Champions";
        if (killer != null) {
            killer.setLevel(killer.getLevel() + 30);
            plugin.sendPrefixed(killer, "&6&l⚡ +30 XP LEVELS AWARDED! &7Unlock another Divine Power in &e/god&7!");
        }
        Bukkit.broadcast(plugin.color("&6&l⚡ OLYMPUS TITAN SLAIN! &e" + who
                + " &fconquered the Titan and claimed &a+30 XP Levels + Enchanted Golden Apples + Netherite&f!"));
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
        if (godBossBar != null) player.hideBossBar(godBossBar);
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
        Location clean = new Location(w, loc.getX(), loc.getY(), loc.getZ(), 0f, 0f);
        BlockDisplay bd = w.spawn(clean, BlockDisplay.class, d -> {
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

    private BlockDisplay spawnBeamDisplay(Location from, Location to, Material mat, float thickness, long lifeTicks) {
        World w = from.getWorld();
        if (w == null || to.getWorld() == null || !w.equals(to.getWorld())) return null;
        Vector delta = to.toVector().subtract(from.toVector());
        double len = delta.length();
        if (len < 0.08) return null;
        Vector dir = delta.clone().normalize();
        Quaternionf rot = new Quaternionf().rotationTo(
                new Vector3f(0f, 0f, 1f),
                new Vector3f((float) dir.getX(), (float) dir.getY(), (float) dir.getZ())
        );
        Vector3f trans = rot.transform(new Vector3f(-thickness * 0.5f, -thickness * 0.5f, 0f));
        Location origin = new Location(w, from.getX(), from.getY(), from.getZ(), 0f, 0f);
        BlockDisplay beam = w.spawn(origin, BlockDisplay.class, d -> {
            d.setBlock(mat.createBlockData());
            d.setBrightness(new Display.Brightness(15, 15));
            d.setInterpolationDuration(2);
            d.setTransformation(new Transformation(
                    trans,
                    rot,
                    new Vector3f(thickness, thickness, (float) len),
                    new Quaternionf()
            ));
        });
        tempDisplays.add(beam.getUniqueId());
        if (lifeTicks > 0L) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                tempDisplays.remove(beam.getUniqueId());
                if (beam.isValid()) beam.remove();
            }, lifeTicks);
        }
        return beam;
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
                        + unlocked + "/9" + (isAwakened(player.getUniqueId()) ? " &6&l⚡AWAKENED!" : " &8| &b/god")));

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

        double cdScale = isAwakened(player.getUniqueId()) ? 0.60 : 1.0;
        setCooldown(player.getUniqueId(), power, power.getCooldownSeconds() * cdScale);
        return true;
    }

    // 1. CELESTIAL: Sky Pull Beam -> 3-Layer Rotating Sun/Moon Orb + 8 Equatorial Satellites -> Crater Debris
    private void castCelestial(Player player, GodPlayerData data, boolean lunar, double q) {
        World w = player.getWorld();
        Location start = player.getEyeLocation().clone().add(0, 2.5, 0);
        Vector dir = player.getEyeLocation().getDirection().normalize();
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.85f, lunar ? 1.45f : 0.7f);
        player.sendMessage(plugin.color(lunar
                ? "&b&l☽ MOONFALL! &7Pulling the Moon out of orbit..."
                : "&6&l☀ SOLAR DROP! &7Pulling the Sun out of the heavens..."));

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
            }, 115L);
        }

        Material coreMat = lunar ? Material.SEA_LANTERN : Material.SHROOMLIGHT;
        Material outerMat = lunar ? Material.BLUE_ICE : Material.MAGMA_BLOCK;
        Material ringMat = lunar ? Material.LIGHT_BLUE_STAINED_GLASS : Material.GOLD_BLOCK;

        // Vertical celestial tether beam descending from sky into caster's orb during chargeup
        spawnBeamDisplay(start.clone().add(0, 24.0, 0), start, ringMat, 0.35f, 10L);

        BlockDisplay orbCore = spawnTempBlockDisplay(start, coreMat, new Vector3f(-0.95f, -0.95f, -0.95f),
                new Vector3f(1.9f, 1.9f, 1.9f), 0.3f, 80L);
        BlockDisplay orbShell = spawnTempBlockDisplay(start, outerMat, new Vector3f(-1.25f, -1.25f, -1.25f),
                new Vector3f(2.5f, 2.5f, 2.5f), 0.8f, 80L);

        int ringCount = q >= 0.9 ? 6 : 3;
        List<BlockDisplay> ringNodes = new ArrayList<>();
        for (int i = 0; i < ringCount; i++) {
            BlockDisplay node = spawnTempBlockDisplay(start, ringMat, new Vector3f(-0.22f, -0.1f, -0.22f),
                    new Vector3f(0.44f, 0.2f, 0.44f), 0f, 80L);
            if (node != null) ringNodes.add(node);
        }

        new BukkitRunnable() {
            int step = 0;
            Location cur = start.clone();

            @Override
            public void run() {
                if (!player.isOnline() || step > 30) {
                    cleanupOrbDisplays();
                    explodeCelestial(player, cur, lunar, q);
                    cancel();
                    return;
                }
                if (step < 8) {
                    cur = player.getEyeLocation().clone().add(0, 2.6, 0);
                } else {
                    cur.add(dir.clone().multiply(1.65));
                }
                float chargeScale = step < 8 ? (0.55f + 0.06f * step) : 1.05f;
                if (orbCore != null && orbCore.isValid()) {
                    orbCore.teleport(cur);
                    orbCore.setTransformation(new Transformation(
                            new Vector3f(-0.95f * chargeScale, -0.95f * chargeScale, -0.95f * chargeScale),
                            new AxisAngle4f(step * 0.28f, 0.4f, 1.0f, 0.2f),
                            new Vector3f(1.9f * chargeScale, 1.9f * chargeScale, 1.9f * chargeScale),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                }
                if (orbShell != null && orbShell.isValid()) {
                    orbShell.teleport(cur);
                    orbShell.setTransformation(new Transformation(
                            new Vector3f(-1.25f * chargeScale, -1.25f * chargeScale, -1.25f * chargeScale),
                            new AxisAngle4f(-step * 0.22f, 1.0f, 0.3f, 0.5f),
                            new Vector3f(2.5f * chargeScale, 2.5f * chargeScale, 2.5f * chargeScale),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                }
                for (int i = 0; i < ringNodes.size(); i++) {
                    BlockDisplay node = ringNodes.get(i);
                    if (node == null || !node.isValid()) continue;
                    double ang = step * 0.35 + (i * Math.PI * 2.0 / ringNodes.size());
                    double rad = 2.2 * chargeScale;
                    Location nLoc = cur.clone().add(Math.cos(ang) * rad, Math.sin(ang * 2.0) * 0.45, Math.sin(ang) * rad);
                    node.teleport(nLoc);
                }

                w.spawnParticle(lunar ? Particle.SNOWFLAKE : Particle.FLAME, cur, (int) (24 * q), 1.0, 1.0, 1.0, 0.03);
                w.spawnParticle(Particle.FIREWORK, cur, (int) (5 * q), 0.35, 0.35, 0.35, 0.02);

                if (step >= 8 && (!cur.getBlock().isPassable() || hasLivingHit(cur, player))) {
                    cleanupOrbDisplays();
                    explodeCelestial(player, cur, lunar, q);
                    cancel();
                }
                step++;
            }

            private void cleanupOrbDisplays() {
                if (orbCore != null && orbCore.isValid()) orbCore.remove();
                if (orbShell != null && orbShell.isValid()) orbShell.remove();
                for (BlockDisplay node : ringNodes) {
                    if (node != null && node.isValid()) node.remove();
                }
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
        w.spawnParticle(Particle.EXPLOSION_EMITTER, impact, 4, 1.0, 0.6, 1.0);
        w.spawnParticle(lunar ? Particle.SOUL_FIRE_FLAME : Particle.LAVA, impact, (int) (95 * q), 3.5, 1.8, 3.5, 0.12);
        w.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.55f);
        w.playSound(impact, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.3f, 0.8f);

        // 3D Shockwave Ring expanding outward smoothly
        BlockDisplay shockRing = spawnTempBlockDisplay(impact.clone().add(0, 0.4, 0),
                lunar ? Material.LIGHT_BLUE_STAINED_GLASS : Material.ORANGE_STAINED_GLASS,
                new Vector3f(-0.5f, -0.08f, -0.5f), new Vector3f(1.0f, 0.16f, 1.0f), 0f, 14L);
        if (shockRing != null) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (shockRing.isValid()) {
                    shockRing.setInterpolationDuration(10);
                    shockRing.setInterpolationDelay(0);
                    shockRing.setTransformation(new Transformation(
                            new Vector3f(-5.5f, -0.05f, -5.5f),
                            new AxisAngle4f(0.8f, 0f, 1f, 0f),
                            new Vector3f(11.0f, 0.12f, 11.0f),
                            new AxisAngle4f()
                    ));
                }
            }, 1L);
        }

        // Launching 3D Crater Boulders arcing outward
        int boulders = q >= 0.9 ? 6 : 3;
        Material bMat = lunar ? Material.PACKED_ICE : Material.MAGMA_BLOCK;
        for (int i = 0; i < boulders; i++) {
            double ang = (Math.PI * 2.0 * i) / boulders + random.nextDouble() * 0.4;
            Vector vel = new Vector(Math.cos(ang) * 0.65, 0.72 + random.nextDouble() * 0.35, Math.sin(ang) * 0.65);
            BlockDisplay boulder = spawnTempBlockDisplay(impact, bMat,
                    new Vector3f(-0.35f, -0.35f, -0.35f), new Vector3f(0.7f, 0.7f, 0.7f), (float) ang, 24L);
            if (boulder != null) {
                new BukkitRunnable() {
                    int t = 0;
                    Location bLoc = impact.clone();
                    Vector v = vel.clone();
                    @Override
                    public void run() {
                        if (!boulder.isValid() || t++ > 20) {
                            cancel();
                            return;
                        }
                        v.setY(v.getY() - 0.08);
                        bLoc.add(v);
                        boulder.teleport(bLoc);
                        w.spawnParticle(lunar ? Particle.SNOWFLAKE : Particle.FLAME, bLoc, 2, 0.1, 0.1, 0.1, 0.01);
                    }
                }.runTaskTimer(plugin, 1L, 1L);
            }
        }

        for (int r = 2; r <= 8; r += 2) {
            final int radius = r;
            Bukkit.getScheduler().runTaskLater(plugin, () -> drawRing(impact.clone().add(0, 0.4, 0), radius,
                    lunar ? Particle.END_ROD : Particle.FLAME, q), r);
        }

        for (Entity e : w.getNearbyEntities(impact, 8.0, 8.0, 8.0)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.damage(12.5, player);
                Vector push = le.getLocation().toVector().subtract(impact.toVector()).normalize().multiply(1.35);
                push.setY(0.6);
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

    // 2. TIME: 3D Rotating Clockwork Mandala + 3D Floating Anchor Shrine & Auto-Rewind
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
                        new Vector3f(1.35f, 1.35f, 1.35f), new AxisAngle4f()));
            });
            BlockDisplay halo = spawnTempBlockDisplay(here.clone().add(0, 0.25, 0), Material.GOLD_BLOCK,
                    new Vector3f(-0.9f, -0.05f, -0.9f), new Vector3f(1.8f, 0.1f, 1.8f), 0f, 0L);
            TextDisplay label = here.getWorld().spawn(here.clone().add(0, 3.15, 0), TextDisplay.class, td -> {
                td.text(plugin.color("&e&l⏳ TIME ANCHOR\n&7" + player.getName()));
                td.setBillboard(Display.Billboard.CENTER);
                td.setShadowed(true);
            });
            markerIds.add(clock.getUniqueId());
            if (halo != null) markerIds.add(halo.getUniqueId());
            markerIds.add(label.getUniqueId());
            tempDisplays.addAll(markerIds);

            data.setTimeAnchor(here, player.getHealth(), player.getFoodLevel(), 90_000L, markerIds);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (data.getActiveTimeAnchor() == null) removeDisplayIds(markerIds);
            }, 90 * 20L + 5L);

            player.playSound(here, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.5f);
            here.getWorld().spawnParticle(Particle.ENCHANT, here.clone().add(0, 1, 0), (int) (55 * q), 0.5, 1.0, 0.5, 0.4);
            plugin.sendPrefixed(player, "&e&l⏳ TIME ANCHOR SET! &7Active for 90s (auto-rewinds on lethal damage!).");
            return;
        }

        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 160, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.55f, 1.8f);
        for (Entity near : player.getNearbyEntities(10.0, 6.0, 10.0)) {
            if (near instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 3));
            }
        }
        World w = player.getWorld();
        int orbitCount = q >= 0.9 ? 6 : 3;
        List<ItemDisplay> clockRing = new ArrayList<>();
        for (int i = 0; i < orbitCount; i++) {
            ItemDisplay cd = w.spawn(player.getLocation().add(0, 1.5, 0), ItemDisplay.class, id -> {
                id.setItemStack(new ItemStack(Material.CLOCK));
                id.setBillboard(Display.Billboard.CENTER);
                id.setBrightness(new Display.Brightness(15, 15));
                id.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                        new Vector3f(0.55f, 0.55f, 0.55f), new AxisAngle4f()));
            });
            tempDisplays.add(cd.getUniqueId());
            clockRing.add(cd);
        }

        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline() || ticks >= 54) {
                    for (ItemDisplay cd : clockRing) {
                        tempDisplays.remove(cd.getUniqueId());
                        if (cd.isValid()) cd.remove();
                    }
                    cancel();
                    return;
                }
                w.setTime(w.getTime() + 70L);
                Location base = player.getLocation().add(0, 1.35, 0);
                for (int i = 0; i < clockRing.size(); i++) {
                    ItemDisplay cd = clockRing.get(i);
                    if (!cd.isValid()) continue;
                    double ang = (ticks * 0.25) + (i * Math.PI * 2.0 / clockRing.size());
                    cd.teleport(base.clone().add(Math.cos(ang) * 2.1, Math.sin(ticks * 0.2 + i) * 0.3, Math.sin(ang) * 2.1));
                }
                w.spawnParticle(Particle.END_ROD, base, (int) (10 * q), 0.9, 0.8, 0.9, 0.03);
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        plugin.sendPrefixed(player, "&e&l⏳ TIME ACCELERATION! &7World clock fast-forwarded & foes slowed for 8s.");
    }

    public void triggerAnchorRewind(Player player, GodPlayerData data, Location anchor, boolean deathSave) {
        List<UUID> markerIds = data.clearTimeAnchor();
        removeDisplayIds(markerIds);

        Location from = player.getLocation().clone();
        if (from.getWorld() != null && from.getWorld().equals(anchor.getWorld()) && from.distanceSquared(anchor) <= 64 * 64) {
            spawnBeamDisplay(from.clone().add(0, 1.0, 0), anchor.clone().add(0, 1.0, 0), Material.GOLD_BLOCK, 0.16f, 16L);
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
                anchor.clone().add(0, 1, 0), 60, 0.7, 1.0, 0.7, 0.3);
        plugin.sendPrefixed(player, deathSave
                ? "&e&l⏳ TIME ANCHOR REWIND! &aDeath prevented — time rewound to your saved state!"
                : "&e&l⏳ TIME REWOUND! &7Snapped back to your Time Anchor!");
    }

    // 3. REALITY: Rising 3D Crystal/Sculk Monolith Spike Wave + Live Biome Rewriting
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
            int radius = 2;
            @Override
            public void run() {
                if (radius > 10 || !player.isOnline()) {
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
                // 3D Crystal Monolith Spikes surging up along expanding wave front
                int spikes = q >= 0.9 ? 6 : 3;
                for (int i = 0; i < spikes; i++) {
                    double ang = (Math.PI * 2.0 * i) / spikes + radius * 0.35;
                    Location spLoc = center.clone().add(Math.cos(ang) * radius, 0.0, Math.sin(ang) * radius);
                    Material spikeMat = palette[i % palette.length];
                    BlockDisplay spike = spawnTempBlockDisplay(spLoc, spikeMat,
                            new Vector3f(-0.28f, -0.8f, -0.28f), new Vector3f(0.56f, 0.4f, 0.56f), (float) ang, 16L);
                    if (spike != null) {
                        Bukkit.getScheduler().runTaskLater(plugin, () -> {
                            if (spike.isValid()) {
                                spike.setInterpolationDuration(4);
                                spike.setInterpolationDelay(0);
                                spike.setTransformation(new Transformation(
                                        new Vector3f(-0.28f, 0.0f, -0.28f),
                                        new AxisAngle4f((float) ang + 0.4f, 0f, 1f, 0f),
                                        new Vector3f(0.56f, 2.2f, 0.56f),
                                        new AxisAngle4f()
                                ));
                            }
                        }, 1L);
                    }
                }
                if (!isProtectedSpawnLocation(center)) {
                    int rMin = Math.max(0, (radius - 2) * (radius - 2));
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

        for (Entity e : w.getNearbyEntities(center, 9.5, 5.0, 9.5)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 120, 1));
                le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0));
                le.damage(4.5, player);
            }
        }
        plugin.sendPrefixed(player, "&d&l◈ REALITY REWRITTEN! &7World warped to " + choice.getColoredLabel() + "&7!");
    }

    // 4. MATTER: Expanding White-Gold Snap Halo + Drifting 3D Ash Disintegration Cubes
    private void castMatter(Player player, double q) {
        Location center = player.getLocation();
        World w = player.getWorld();
        w.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1.2f, 1.8f);
        w.playSound(center, Sound.ENTITY_WITHER_BREAK_BLOCK, 1.0f, 0.7f);
        w.spawnParticle(Particle.ASH, center.clone().add(0, 1.2, 0), (int) (130 * q), 5.5, 1.8, 5.5, 0.05);

        BlockDisplay snapHalo = spawnTempBlockDisplay(center.clone().add(0, 1.1, 0), Material.WHITE_STAINED_GLASS,
                new Vector3f(-0.5f, -0.05f, -0.5f), new Vector3f(1.0f, 0.1f, 1.0f), 0f, 14L);
        if (snapHalo != null) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (snapHalo.isValid()) {
                    snapHalo.setInterpolationDuration(9);
                    snapHalo.setInterpolationDelay(0);
                    snapHalo.setTransformation(new Transformation(
                            new Vector3f(-7.5f, -0.04f, -7.5f),
                            new AxisAngle4f(1.2f, 0f, 1f, 0f),
                            new Vector3f(15.0f, 0.08f, 15.0f),
                            new AxisAngle4f()
                    ));
                }
            }, 1L);
        }

        BlockData dustMat = Material.GRAY_CONCRETE.createBlockData();
        int disintegrated = 0;
        for (Entity e : w.getNearbyEntities(center, 10.5, 6.0, 10.5)) {
            if (!(e instanceof LivingEntity le) || !canAffectTarget(le, player)) continue;
            Location ml = le.getLocation().add(0, 1.0, 0);
            w.spawnParticle(Particle.BLOCK, ml, (int) (40 * q), 0.45, 0.7, 0.45, 0.08, dustMat);
            w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, ml, (int) (18 * q), 0.35, 0.6, 0.35, 0.05);
            // Spawn 3D drifting ash shards rising and blowing away
            int shards = q >= 0.9 ? 4 : 2;
            for (int s = 0; s < shards; s++) {
                Location ashLoc = ml.clone().add((random.nextDouble() - 0.5) * 0.6, random.nextDouble() * 0.6, (random.nextDouble() - 0.5) * 0.6);
                BlockDisplay ash = spawnTempBlockDisplay(ashLoc, s % 2 == 0 ? Material.GRAY_CONCRETE : Material.LIGHT_GRAY_CONCRETE,
                        new Vector3f(-0.15f, -0.15f, -0.15f), new Vector3f(0.3f, 0.3f, 0.3f), s * 0.7f, 22L);
                if (ash != null) {
                    Vector wind = new Vector(0.18 + random.nextDouble() * 0.1, 0.14, (random.nextDouble() - 0.5) * 0.16);
                    new BukkitRunnable() {
                        int t = 0;
                        Location cur = ashLoc.clone();
                        @Override
                        public void run() {
                            if (!ash.isValid() || t++ > 18) {
                                cancel();
                                return;
                            }
                            cur.add(wind);
                            ash.teleport(cur);
                        }
                    }.runTaskTimer(plugin, 1L, 1L);
                }
            }
            if (le instanceof Monster && !(le instanceof org.bukkit.entity.Boss) && !isOlympusTitan(le)) {
                le.damage(999.0, player);
                disintegrated++;
            } else {
                le.damage(9.5, player);
                le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1));
            }
        }
        plugin.sendPrefixed(player, "&8&l💀 MATTER SNAP! &7Disintegrated &f" + disintegrated + " &7mobs into blowing dust.");
    }

    // 5. TELEKINESIS: Twin Intersecting 3D Crimson Energy Rings + Beam Tether + Slam
    private void castTelekinesis(Player player, double q) {
        LivingEntity target = findLookTarget(player, 18.0);
        if (target == null || !canAffectTarget(target, player)) {
            plugin.sendPrefixed(player, "&cLook at a mob or player within 18 blocks to seize them!");
            return;
        }
        telekinesisHold.put(player.getUniqueId(), target.getUniqueId());
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.6f);
        plugin.sendPrefixed(player, "&c&l◉ TELEKINESIS! &7RMB = Hurl &8| &7Shift+RMB = Ground Slam!");

        BlockDisplay cageA = spawnTempBlockDisplay(target.getLocation().add(0, 1.0, 0),
                Material.RED_STAINED_GLASS, new Vector3f(-0.85f, -0.12f, -0.85f),
                new Vector3f(1.7f, 0.24f, 1.7f), 0f, 80L);
        BlockDisplay cageB = spawnTempBlockDisplay(target.getLocation().add(0, 1.0, 0),
                Material.REDSTONE_BLOCK, new Vector3f(-0.12f, -0.85f, -0.85f),
                new Vector3f(0.24f, 1.7f, 1.7f), 0.7f, 80L);

        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline() || target.isDead() || ticks > 70
                        || !target.getUniqueId().equals(telekinesisHold.get(player.getUniqueId()))) {
                    if (cageA != null && cageA.isValid()) cageA.remove();
                    if (cageB != null && cageB.isValid()) cageB.remove();
                    cancel();
                    return;
                }
                Location anchor = player.getEyeLocation().clone().add(player.getEyeLocation().getDirection().multiply(4.5));
                Vector pull = anchor.toVector().subtract(target.getLocation().toVector()).multiply(0.45);
                target.setVelocity(pull);
                target.setFallDistance(0.0f);
                Location center = target.getLocation().add(0, 1.0, 0);
                if (cageA != null && cageA.isValid()) {
                    cageA.teleport(center);
                    cageA.setTransformation(new Transformation(
                            new Vector3f(-0.85f, -0.12f, -0.85f),
                            new AxisAngle4f(ticks * 0.28f, 0.25f, 1.0f, 0.35f),
                            new Vector3f(1.7f, 0.24f, 1.7f),
                            new AxisAngle4f()
                    ));
                }
                if (cageB != null && cageB.isValid()) {
                    cageB.teleport(center);
                    cageB.setTransformation(new Transformation(
                            new Vector3f(-0.12f, -0.85f, -0.85f),
                            new AxisAngle4f(-ticks * 0.24f, 1.0f, 0.3f, 0.2f),
                            new Vector3f(0.24f, 1.7f, 1.7f),
                            new AxisAngle4f()
                    ));
                }
                drawLine(player.getEyeLocation(), center, Particle.DUST, Color.RED, q);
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
                target.damage(9.5, player);
                Location hit = target.getLocation();
                target.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, hit, 1);
                drawRing(hit.clone().add(0, 0.4, 0), 4.5, Particle.FLAME, q);
                spawnTempBlockDisplay(hit.clone().add(0, 0.2, 0), Material.RED_STAINED_GLASS,
                        new Vector3f(-2.5f, -0.05f, -2.5f), new Vector3f(5.0f, 0.1f, 5.0f), 0f, 10L);
                player.playSound(hit, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.7f);
                plugin.sendPrefixed(player, "&c&l◉ TELEKINESIS SLAM!");
            } else {
                Vector launch = player.getEyeLocation().getDirection().normalize().multiply(2.6);
                launch.setY(Math.max(0.6, launch.getY() + 0.35));
                target.setVelocity(launch);
                target.damage(6.5, player);
                player.playSound(player.getLocation(), Sound.ENTITY_BREEZE_SHOOT, 1.0f, 0.7f);
                target.getWorld().spawnParticle(Particle.EXPLOSION, target.getLocation(), 1);
                plugin.sendPrefixed(player, "&c&l◉ HURLED!");
            }
        }
    }

    // 6. SUPER SPEED: Sonic Boom Ring + 3D Cyan Holographic Humanoid Afterimages
    private void castSuperSpeed(Player player, double q) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 4));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 160, 3));
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 160, 1));
        player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1.0f, 1.8f);
        player.getWorld().spawnParticle(Particle.SONIC_BOOM, player.getLocation().add(0, 1.0, 0), 1);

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
                Location base = player.getLocation().clone();
                player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, base.clone().add(0, 0.8, 0), (int) (10 * q), 0.3, 0.5, 0.3, 0.02);
                player.getWorld().spawnParticle(Particle.END_ROD, base.clone().add(0, 0.8, 0), (int) (4 * q), 0.25, 0.4, 0.25, 0.01);
                if (q >= 0.9 && ticks % 6 == 0) {
                    float yawRad = (float) Math.toRadians(-base.getYaw());
                    // Multi-part cyan crystal player afterimage silhouette (legs/torso + head)
                    BlockDisplay body = spawnTempBlockDisplay(base.clone().add(0, 0.7, 0),
                            Material.LIGHT_BLUE_STAINED_GLASS, new Vector3f(-0.26f, -0.7f, -0.14f),
                            new Vector3f(0.52f, 1.35f, 0.28f), 0f, 14L);
                    if (body != null) {
                        body.setTransformation(new Transformation(
                                new Vector3f(-0.26f, -0.7f, -0.14f),
                                new AxisAngle4f(yawRad, 0f, 1f, 0f),
                                new Vector3f(0.52f, 1.35f, 0.28f),
                                new AxisAngle4f()
                        ));
                    }
                    BlockDisplay head = spawnTempBlockDisplay(base.clone().add(0, 1.65, 0),
                            Material.CYAN_STAINED_GLASS, new Vector3f(-0.22f, -0.22f, -0.22f),
                            new Vector3f(0.44f, 0.44f, 0.44f), 0f, 14L);
                    if (head != null) {
                        head.setTransformation(new Transformation(
                                new Vector3f(-0.22f, -0.22f, -0.22f),
                                new AxisAngle4f(yawRad, 0f, 1f, 0f),
                                new Vector3f(0.44f, 0.44f, 0.44f),
                                new AxisAngle4f()
                        ));
                    }
                }
                ticks += 3;
            }
        }.runTaskTimer(plugin, 0L, 3L);
        plugin.sendPrefixed(player, "&b&l⚡ SUPER SPEED! &7World slowed around you — sonic afterimage overdrive for 8s.");
    }

    // 7. HEAT VISION: Twin Thick 3D Plasma Laser Eye Beams + Tree/Sand Cutting & Molten Scorch
    private void castHeatVision(Player player, double q) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Vector right = new Vector(-dir.getZ(), 0, dir.getX());
        if (right.lengthSquared() < 0.0001) right = new Vector(1, 0, 0);
        right.normalize().multiply(0.18);
        Location leftEye = eye.clone().subtract(right);
        Location rightEye = eye.clone().add(right);

        World w = player.getWorld();
        player.playSound(eye, Sound.ENTITY_GUARDIAN_ATTACK, 1.15f, 0.65f);

        double hitDist = 28.0;
        Location impactPt = eye.clone().add(dir.clone().multiply(hitDist));
        for (double d = 1.5; d <= 28.0; d += 0.85) {
            Location pt = eye.clone().add(dir.clone().multiply(d));
            Block b = pt.getBlock();
            if (!isProtectedSpawnLocation(pt)) {
                String matName = b.getType().name();
                if (matName.contains("LEAVES") || matName.contains("VINE")) {
                    b.breakNaturally();
                } else if (b.getType() == Material.SAND || b.getType() == Material.RED_SAND) {
                    setTempBlock(b, Material.GLASS, 200L);
                } else if (b.getType().isSolid() && !matName.contains("GLASS")) {
                    w.spawnParticle(Particle.LAVA, pt, (int) (14 * q), 0.25, 0.25, 0.25, 0.05);
                    hitDist = d;
                    impactPt = pt;
                    break;
                }
            } else if (b.getType().isSolid()) {
                hitDist = d;
                impactPt = pt;
                break;
            }
            for (Entity e : w.getNearbyEntities(pt, 1.6, 1.6, 1.6)) {
                if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                    le.damage(9.5, player);
                    le.setFireTicks(120);
                }
            }
        }

        // True continuous 3D laser beams from both eyes to impact point!
        Location leftEnd = leftEye.clone().add(dir.clone().multiply(hitDist));
        Location rightEnd = rightEye.clone().add(dir.clone().multiply(hitDist));
        spawnBeamDisplay(leftEye, leftEnd, Material.RED_CONCRETE, 0.09f, 10L);
        spawnBeamDisplay(rightEye, rightEnd, Material.RED_CONCRETE, 0.09f, 10L);
        if (q >= 0.9) {
            spawnBeamDisplay(leftEye, leftEnd, Material.ORANGE_STAINED_GLASS, 0.16f, 10L);
            spawnBeamDisplay(rightEye, rightEnd, Material.ORANGE_STAINED_GLASS, 0.16f, 10L);
        }
        drawLine(leftEye, leftEnd, Particle.DUST, Color.fromRGB(255, 30, 30), q);
        drawLine(rightEye, rightEnd, Particle.DUST, Color.fromRGB(255, 130, 30), q);
        spawnTempBlockDisplay(impactPt, Material.MAGMA_BLOCK, new Vector3f(-0.4f, -0.06f, -0.4f),
                new Vector3f(0.8f, 0.12f, 0.8f), 0f, 18L);
    }

    // 8. VOID: Spinning 3D Black Hole Singularity + Inward Pull + Multi-Part Burned Shadow Silhouettes
    private void castVoid(Player player, double q) {
        Location origin = player.getEyeLocation();
        Vector dir = origin.getDirection().normalize();
        World w = player.getWorld();
        w.playSound(origin, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.95f, 0.5f);

        Location holeCenter = origin.clone().add(dir.clone().multiply(8.0));
        BlockDisplay singularity = spawnTempBlockDisplay(holeCenter, Material.BLACK_CONCRETE,
                new Vector3f(-0.8f, -0.8f, -0.8f), new Vector3f(1.6f, 1.6f, 1.6f), 0.5f, 32L);
        BlockDisplay accretion = spawnTempBlockDisplay(holeCenter, Material.PURPLE_STAINED_GLASS,
                new Vector3f(-1.8f, -0.1f, -1.8f), new Vector3f(3.6f, 0.2f, 3.6f), 0f, 32L);

        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (t > 24 || !player.isOnline()) {
                    if (singularity != null && singularity.isValid()) singularity.remove();
                    if (accretion != null && accretion.isValid()) accretion.remove();
                    cancel();
                    return;
                }
                if (singularity != null && singularity.isValid()) {
                    singularity.setTransformation(new Transformation(
                            new Vector3f(-0.8f, -0.8f, -0.8f),
                            new AxisAngle4f(t * 0.35f, 0.4f, 1.0f, 0.3f),
                            new Vector3f(1.6f, 1.6f, 1.6f),
                            new AxisAngle4f()
                    ));
                }
                if (accretion != null && accretion.isValid()) {
                    accretion.setTransformation(new Transformation(
                            new Vector3f(-1.8f, -0.1f, -1.8f),
                            new AxisAngle4f(-t * 0.45f, 0.15f, 1.0f, 0.25f),
                            new Vector3f(3.6f, 0.2f, 3.6f),
                            new AxisAngle4f()
                    ));
                }
                w.spawnParticle(Particle.SQUID_INK, holeCenter, (int) (18 * q), 1.4, 1.0, 1.4, 0.04);
                for (Entity e : w.getNearbyEntities(holeCenter, 7.0, 5.0, 7.0)) {
                    if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                        Vector pull = holeCenter.toVector().subtract(le.getLocation().toVector()).multiply(0.18);
                        le.setVelocity(pull);
                    }
                }
                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);

        for (double d = 2.0; d <= 14.0; d += 1.4) {
            Location pt = origin.clone().add(dir.clone().multiply(d));
            w.spawnParticle(Particle.SQUID_INK, pt, (int) (20 * q), 1.1, 0.8, 1.1, 0.02);
            if (!isProtectedSpawnLocation(pt)) {
                Block below = w.getHighestBlockAt(pt);
                if (below.getType().isSolid() && below.getType() != Material.BEDROCK) {
                    setTempBlock(below, Material.BLACK_CONCRETE, 160L);
                }
            }
            for (Entity e : w.getNearbyEntities(pt, 2.4, 2.4, 2.4)) {
                if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                    Location mobLoc = le.getLocation().clone();
                    le.damage(9.5, player);
                    le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 110, 1));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 70, 0));
                    // Multi-part burned shadow silhouette (head + torso + arms + legs) flattened on ground!
                    float yawRad = (float) Math.toRadians(-mobLoc.getYaw());
                    BlockDisplay torso = spawnTempBlockDisplay(mobLoc.clone().add(0, 0.05, 0), Material.BLACK_CONCRETE,
                            new Vector3f(-0.28f, 0.0f, -0.55f), new Vector3f(0.56f, 0.04f, 0.85f), 0f, 180L);
                    if (torso != null) {
                        torso.setTransformation(new Transformation(new Vector3f(-0.28f, 0f, -0.55f),
                                new AxisAngle4f(yawRad, 0f, 1f, 0f), new Vector3f(0.56f, 0.04f, 0.85f), new AxisAngle4f()));
                    }
                    BlockDisplay head = spawnTempBlockDisplay(mobLoc.clone().add(0, 0.055, 0), Material.BLACK_CONCRETE,
                            new Vector3f(-0.22f, 0.0f, -1.0f), new Vector3f(0.44f, 0.04f, 0.44f), 0f, 180L);
                    if (head != null) {
                        head.setTransformation(new Transformation(new Vector3f(-0.22f, 0f, -1.0f),
                                new AxisAngle4f(yawRad, 0f, 1f, 0f), new Vector3f(0.44f, 0.04f, 0.44f), new AxisAngle4f()));
                    }
                    BlockDisplay arms = spawnTempBlockDisplay(mobLoc.clone().add(0, 0.05, 0), Material.BLACK_CONCRETE,
                            new Vector3f(-0.62f, 0.0f, -0.45f), new Vector3f(1.24f, 0.04f, 0.24f), 0f, 180L);
                    if (arms != null) {
                        arms.setTransformation(new Transformation(new Vector3f(-0.62f, 0f, -0.45f),
                                new AxisAngle4f(yawRad, 0f, 1f, 0f), new Vector3f(1.24f, 0.04f, 0.24f), new AxisAngle4f()));
                    }
                }
            }
        }
        plugin.sendPrefixed(player, "&5&l🌑 VOID ERASURE! &7Singularity collapsed & shadows burned into terrain.");
    }

    // 9. ELECTROKINESIS: 3D Jagged Chain Lightning Bolts + Tesla Orbitals + Sky-Splitting Dive Pillar
    private void castElectrokinesis(Player player, double q) {
        Location loc = player.getLocation();
        World w = player.getWorld();
        w.playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.25f, 1.2f);
        w.spawnParticle(Particle.ELECTRIC_SPARK, loc.clone().add(0, 1, 0), (int) (60 * q), 1.6, 1.0, 1.6, 0.25);

        Vector launch = player.getLocation().getDirection().multiply(1.05);
        launch.setY(1.24);
        player.setVelocity(launch);
        player.setFallDistance(0.0f);
        electroDivePending.add(player.getUniqueId());

        // Tesla ring while soaring
        spawnTempBlockDisplay(loc.clone().add(0, 1.0, 0), Material.LIGHT_BLUE_STAINED_GLASS,
                new Vector3f(-1.2f, -0.06f, -1.2f), new Vector3f(2.4f, 0.12f, 2.4f), 0.4f, 18L);

        int hits = 0;
        Location prevAnchor = loc.clone().add(0, 1.2, 0);
        for (Entity e : w.getNearbyEntities(loc, 13.0, 7.0, 13.0)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player) && hits < 6) {
                drawJaggedLightning(prevAnchor, le.getLocation().add(0, 1.0, 0), q);
                w.strikeLightningEffect(le.getLocation());
                le.damage(7.5, player);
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
        // Colossal 26-block 3D Sky-Splitting Lightning Pillar + Shockwave Ring
        spawnBeamDisplay(loc.clone().add(0, 26.0, 0), loc, Material.LIGHT_BLUE_CONCRETE, 0.42f, 14L);
        spawnBeamDisplay(loc.clone().add(0, 26.0, 0), loc, Material.YELLOW_STAINED_GLASS, 0.65f, 14L);
        spawnTempBlockDisplay(loc.clone().add(0, 0.25, 0), Material.CYAN_STAINED_GLASS,
                new Vector3f(-3.2f, -0.06f, -3.2f), new Vector3f(6.4f, 0.12f, 6.4f), 0f, 14L);

        w.spawnParticle(Particle.EXPLOSION_EMITTER, loc, 1);
        w.spawnParticle(Particle.ELECTRIC_SPARK, loc, (int) (90 * q), 3.4, 0.8, 3.4, 0.22);
        drawRing(loc.clone().add(0, 0.35, 0), 5.5, Particle.ELECTRIC_SPARK, q);
        w.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.3f, 1.15f);
        for (Entity e : w.getNearbyEntities(loc, 6.5, 4.0, 6.5)) {
            if (e instanceof LivingEntity le && canAffectTarget(le, player)) {
                le.damage(8.5, player);
                Vector knock = le.getLocation().toVector().subtract(loc.toVector()).normalize().multiply(1.25);
                knock.setY(0.58);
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
        int segments = 5;
        Location prev = from.clone();
        for (int i = 1; i <= segments; i++) {
            double frac = i / (double) segments;
            Location next = from.clone().add(delta.clone().multiply(frac));
            if (i < segments) {
                next.add((random.nextDouble() - 0.5) * 1.1, (random.nextDouble() - 0.5) * 0.9, (random.nextDouble() - 0.5) * 1.1);
            }
            if (q >= 0.9) {
                spawnBeamDisplay(prev, next, (i % 2 == 0) ? Material.CYAN_CONCRETE : Material.YELLOW_CONCRETE, 0.11f, 10L);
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
