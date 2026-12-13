package gg.cybercraft.unstablesmp.service;

import gg.cybercraft.unstablesmp.UnstableSmpPlugin;
import gg.cybercraft.unstablesmp.item.UnstableItemManager;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.WitherSkull;
import org.bukkit.entity.Wolf;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class UnstableService {

    public enum Anomaly {
        NONE("Calm Rift", "&aStable Reality", BossBar.Color.GREEN),
        BLOOD_MOON("Blood Moon", "&c&l☠ BLOOD MOON (Strength + Mob Surge)", BossBar.Color.RED),
        LOW_GRAVITY("Zero-G Rift", "&b&l☁ LOW GRAVITY (Jump Boost + Slow Fall)", BossBar.Color.BLUE),
        METEOR_SHOWER("Meteor Storm", "&6&l☄ METEOR SHOWER", BossBar.Color.YELLOW),
        VOID_SURGE("Void Surge", "&5&l🌑 VOID SURGE (Speed + Rift Energy)", BossBar.Color.PURPLE);

        private final String name;
        private final String banner;
        private final BossBar.Color color;

        Anomaly(String name, String banner, BossBar.Color color) {
            this.name = name;
            this.banner = banner;
            this.color = color;
        }
        public String getName() { return name; }
        public String getBanner() { return banner; }
        public BossBar.Color getColor() { return color; }
    }

    private final UnstableSmpPlugin plugin;
    private final Random random = new Random();
    private final Map<UUID, Long> overdriveCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> orbitalCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cannonCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> deathBans = new ConcurrentHashMap<>();
    private final Map<UUID, String> eliminatedPlayers = new ConcurrentHashMap<>();
    private final java.io.File eliminatedFile;
    private final Set<UUID> protagonists = ConcurrentHashMap.newKeySet();
    private final Map<UUID, String> randomNicks = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> hudBars = new ConcurrentHashMap<>();
    private final Set<UUID> tempDisplays = ConcurrentHashMap.newKeySet();

    private boolean hardcorePermanent;
    private boolean hardcoreDeathban = false;
    private Anomaly currentAnomaly = Anomaly.NONE;
    private int anomalySecondsLeft = 0;

    public UnstableService(UnstableSmpPlugin plugin) {
        this.plugin = plugin;
        this.eliminatedFile = new java.io.File(plugin.getDataFolder(), "eliminated.yml");
        this.hardcorePermanent = plugin.getConfig().getBoolean("rules.hardcore-permanent", true);
        loadEliminated();
    }

    public boolean isHardcorePermanent() { return hardcorePermanent; }
    public void setHardcorePermanent(boolean val) { this.hardcorePermanent = val; }
    public boolean isHardcoreDeathban() { return hardcoreDeathban; }
    public void setHardcoreDeathban(boolean val) { this.hardcoreDeathban = val; }
    public Anomaly getCurrentAnomaly() { return currentAnomaly; }

    public void grantProtagonist(UUID uuid) { protagonists.add(uuid); }
    public boolean isProtagonist(Player p) {
        return protagonists.contains(p.getUniqueId()) || p.hasPermission("unstablesmp.protagonist");
    }

    public boolean canTriggerOverdrive(UUID uuid) {
        Long until = overdriveCooldowns.get(uuid);
        return until == null || System.currentTimeMillis() >= until;
    }

    public void markOverdriveUsed(UUID uuid) {
        overdriveCooldowns.put(uuid, System.currentTimeMillis() + 300_000L);
    }

    public void eliminatePlayer(Player victim, String reason) {
        String info = victim.getName() + " | " + reason + " | " + java.time.Instant.now();
        eliminatedPlayers.put(victim.getUniqueId(), info);
        saveEliminated();
    }

    public boolean isEliminated(UUID uuid) {
        if (hardcorePermanent && eliminatedPlayers.containsKey(uuid)) {
            return true;
        }
        return getRemainingBanSeconds(uuid) > 0L;
    }

    public String getEliminationDetails(UUID uuid) {
        return eliminatedPlayers.get(uuid);
    }

    public int getEliminatedCount() {
        return eliminatedPlayers.size();
    }

    public void banPlayer(UUID uuid, int minutes) {
        deathBans.put(uuid, System.currentTimeMillis() + (minutes * 60_000L));
    }

    public long getRemainingBanSeconds(UUID uuid) {
        Long until = deathBans.get(uuid);
        if (until == null) return 0L;
        long rem = until - System.currentTimeMillis();
        if (rem <= 0L) {
            deathBans.remove(uuid);
            return 0L;
        }
        return rem / 1000L;
    }

    public void pardon(UUID uuid) {
        deathBans.remove(uuid);
        if (eliminatedPlayers.remove(uuid) != null) {
            saveEliminated();
        }
    }

    public void pardonAll() {
        deathBans.clear();
        eliminatedPlayers.clear();
        saveEliminated();
    }

    public void loadEliminated() {
        eliminatedPlayers.clear();
        if (!eliminatedFile.exists()) return;
        org.bukkit.configuration.file.YamlConfiguration cfg =
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(eliminatedFile);
        var sec = cfg.getConfigurationSection("eliminated");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                eliminatedPlayers.put(UUID.fromString(key), sec.getString(key, "Eliminated"));
            } catch (IllegalArgumentException ignored) { }
        }
    }

    public void saveEliminated() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        org.bukkit.configuration.file.YamlConfiguration cfg = new org.bukkit.configuration.file.YamlConfiguration();
        for (Map.Entry<UUID, String> entry : eliminatedPlayers.entrySet()) {
            cfg.set("eliminated." + entry.getKey(), entry.getValue());
        }
        try {
            cfg.save(eliminatedFile);
        } catch (java.io.IOException ex) {
            plugin.getLogger().warning("Failed to save eliminated.yml: " + ex.getMessage());
        }
    }

    public void assignRandomNick(Player player) {
        String code = "Subject-" + (1000 + random.nextInt(8999));
        randomNicks.put(player.getUniqueId(), code);
        player.displayName(plugin.color("&7[&c?&7] &f" + code));
        player.playerListName(plugin.color("&7[&c?&7] &f" + code));
    }

    public void clearNick(Player player) {
        randomNicks.remove(player.getUniqueId());
        player.displayName(null);
        player.playerListName(null);
    }

    public boolean isProtectedLocation(Location loc) {
        World w = loc.getWorld();
        if (w == null) return true;
        if (!plugin.isEnabledWorld(w)) return true;
        return Math.abs(loc.getX()) <= 42.0 && Math.abs(loc.getZ()) <= 42.0 && loc.getY() >= 175.0;
    }

    public void clearHud(Player p) {
        BossBar bar = hudBars.remove(p.getUniqueId());
        if (bar != null) p.hideBossBar(bar);
    }

    public void cleanupAllTempDisplays() {
        for (UUID id : tempDisplays) {
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.isValid()) e.remove();
        }
        tempDisplays.clear();
    }

    private void spawnOrbitalBeam(Location target, Material glassMat, float width, long lifeTicks) {
        World w = target.getWorld();
        if (w == null) return;
        BlockDisplay beam = w.spawn(target.clone(), BlockDisplay.class, bd -> {
            bd.setBlock(glassMat.createBlockData());
            bd.setBrightness(new Display.Brightness(15, 15));
            bd.setTransformation(new Transformation(
                    new Vector3f(-width * 0.5f, 0f, -width * 0.5f),
                    new AxisAngle4f(),
                    new Vector3f(width, 64.0f, width),
                    new AxisAngle4f()
            ));
        });
        tempDisplays.add(beam.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            tempDisplays.remove(beam.getUniqueId());
            if (beam.isValid()) beam.remove();
        }, lifeTicks);
    }

    private void spawnOrbitalReticle(Location center, Material mat, float radius, long lifeTicks) {
        World w = center.getWorld();
        if (w == null) return;
        float armLen = radius * 2.0f;
        BlockDisplay armX = w.spawn(center.clone(), BlockDisplay.class, bd -> {
            bd.setBlock(mat.createBlockData());
            bd.setBrightness(new Display.Brightness(15, 15));
            bd.setTransformation(new Transformation(
                    new Vector3f(-radius, 0.08f, -0.15f),
                    new AxisAngle4f(),
                    new Vector3f(armLen, 0.14f, 0.3f),
                    new AxisAngle4f()
            ));
        });
        BlockDisplay armZ = w.spawn(center.clone(), BlockDisplay.class, bd -> {
            bd.setBlock(mat.createBlockData());
            bd.setBrightness(new Display.Brightness(15, 15));
            bd.setTransformation(new Transformation(
                    new Vector3f(-0.15f, 0.08f, -radius),
                    new AxisAngle4f(),
                    new Vector3f(0.3f, 0.14f, armLen),
                    new AxisAngle4f()
            ));
        });
        tempDisplays.add(armX.getUniqueId());
        tempDisplays.add(armZ.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            tempDisplays.remove(armX.getUniqueId());
            tempDisplays.remove(armZ.getUniqueId());
            if (armX.isValid()) armX.remove();
            if (armZ.isValid()) armZ.remove();
        }, lifeTicks);
    }

    public void spawnStasisDome(Location center) {
        World w = center.getWorld();
        if (w == null) return;
        BlockDisplay dome = w.spawn(center.clone(), BlockDisplay.class, bd -> {
            bd.setBlock(Material.CYAN_STAINED_GLASS.createBlockData());
            bd.setBrightness(new Display.Brightness(15, 15));
            bd.setTransformation(new Transformation(
                    new Vector3f(-1.2f, 0.0f, -1.2f),
                    new AxisAngle4f(0.35f, 0f, 1f, 0f),
                    new Vector3f(2.4f, 2.8f, 2.4f),
                    new AxisAngle4f()
            ));
        });
        tempDisplays.add(dome.getUniqueId());
        w.spawnParticle(Particle.PORTAL, center.clone().add(0, 1.2, 0), 45, 0.8, 0.8, 0.8, 0.25);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            tempDisplays.remove(dome.getUniqueId());
            if (dome.isValid()) dome.remove();
        }, 35L);
    }

    public void tickSecond() {
        if (anomalySecondsLeft > 0) {
            anomalySecondsLeft--;
            if (anomalySecondsLeft == 0) {
                currentAnomaly = Anomaly.NONE;
                broadcastUnstable("&aThe Unstable World Anomaly has stabilized.");
            }
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.isEnabledWorld(p.getWorld())) continue;

            if (currentAnomaly == Anomaly.LOW_GRAVITY) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 45, 2, true, false, false));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 45, 0, true, false, false));
            } else if (currentAnomaly == Anomaly.BLOOD_MOON) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 45, 0, true, false, false));
            } else if (currentAnomaly == Anomaly.VOID_SURGE) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 45, 1, true, false, false));
            } else if (currentAnomaly == Anomaly.METEOR_SHOWER && random.nextInt(14) == 0 && !isProtectedLocation(p.getLocation())) {
                Location sky = p.getLocation().clone().add(random.nextInt(24) - 12, 24, random.nextInt(24) - 12);
                TNTPrimed tnt = p.getWorld().spawn(sky, TNTPrimed.class);
                tnt.setFuseTicks(45);
                tnt.setYield(2.5f);
            }

            BossBar bar = hudBars.computeIfAbsent(p.getUniqueId(),
                    id -> BossBar.bossBar(plugin.color("&c&lUNSTABLE SMP"), 1.0f, BossBar.Color.RED, BossBar.Overlay.PROGRESS));
            String realmName = switch (p.getWorld().getName()) {
                case "unstable_great_sea" -> "&bGreat Sea";
                case "unstable_farlands" -> "&dFar Lands";
                case "unstable_underworld" -> "&4Underworld";
                default -> "&cShattered Overworld";
            };
            bar.name(plugin.color("&c&lUNSTABLE HARDCORE &8[" + realmName + "&8] &8| " + currentAnomaly.getBanner()
                    + (anomalySecondsLeft > 0 ? " &7(" + anomalySecondsLeft + "s)" : "")));
            bar.color(currentAnomaly.getColor());
            bar.progress(anomalySecondsLeft > 0 ? Math.max(0.0f, Math.min(1.0f, anomalySecondsLeft / 120.0f)) : 1.0f);
            p.showBossBar(bar);
        }
    }

    public void startAnomaly(Anomaly anomaly, int seconds) {
        this.currentAnomaly = anomaly;
        this.anomalySecondsLeft = seconds;
        broadcastUnstable("&c&l⚠ UNSTABLE ANOMALY: " + anomaly.getBanner() + " &7(" + seconds + "s)!");
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (plugin.isEnabledWorld(p.getWorld())) {
                p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.7f, 0.9f);
                p.showTitle(Title.title(plugin.color(anomaly.getBanner()),
                        plugin.color("&7Survive the anomaly in Unstable SMP!"),
                        Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(2), Duration.ofMillis(400))));
            }
        }
        spawnAnomalySupplyDrop();
    }

    private void spawnAnomalySupplyDrop() {
        World w = Bukkit.getWorld("unstable_smp");
        if (w == null || w.getPlayers().isEmpty()) return;
        double ang = random.nextDouble() * Math.PI * 2.0;
        double dist = 120 + random.nextDouble() * 480;
        int x = (int) Math.round(Math.cos(ang) * dist);
        int z = (int) Math.round(Math.sin(ang) * dist);
        w.getChunkAt(x >> 4, z >> 4).load(true);
        int y = Math.max(66, w.getHighestBlockYAt(x, z) + 1);
        Location spot = new Location(w, x + 0.5, y, z + 0.5);
        if (isProtectedLocation(spot)) return;

        Block chestBlock = spot.getBlock();
        chestBlock.setType(Material.CHEST, true);
        if (chestBlock.getState() instanceof Chest chest) {
            var inv = chest.getBlockInventory();
            inv.addItem(new ItemStack(Material.DIAMOND, 4 + random.nextInt(5)));
            inv.addItem(new ItemStack(Material.GOLDEN_APPLE, 3));
            inv.addItem(new ItemStack(Material.NETHERITE_SCRAP, 1 + random.nextInt(2)));
            String[] rods = {UnstableItemManager.ROD_NUKE, UnstableItemManager.ROD_STAB,
                    UnstableItemManager.ROD_DOGS, UnstableItemManager.ROD_STASIS, UnstableItemManager.ORBITAL_CANNON};
            inv.addItem(plugin.getItemManager().createItem(rods[random.nextInt(rods.length)]));
        }
        spawnOrbitalBeam(spot, Material.MAGENTA_STAINED_GLASS, 0.65f, 20L * 75L);
        broadcastUnstable("&d&l✦ RIFT SUPPLY CRATE DROPPED! &fCoordinates: &e" + x + ", " + y + ", " + z
                + " &7in &cShattered Overworld&7!");
    }

    public boolean checkOrbitalCooldown(Player p, String type) {
        Long until = orbitalCooldowns.get(p.getUniqueId());
        if (until != null && System.currentTimeMillis() < until) {
            long rem = (until - System.currentTimeMillis()) / 1000L;
            plugin.sendPrefixed(p, "&cOrbital (" + type + ") recharging: &f" + rem + "s");
            return false;
        }
        orbitalCooldowns.put(p.getUniqueId(), System.currentTimeMillis() + 30_000L);
        return true;
    }

    public void fireQuickOrbital(Player p, String type) {
        if ("cannon".equalsIgnoreCase(type)) {
            fireOrbitalStickCannon(p, p.isSneaking());
            return;
        }
        if (!checkOrbitalCooldown(p, type)) return;
        Location target = findAimLocation(p, 65.0);
        if (isProtectedLocation(target)) {
            plugin.sendPrefixed(p, "&cCannot fire orbital strikes inside protected Spawn!");
            return;
        }
        switch (type) {
            case "wolf" -> {
                Wolf wolf = p.getWorld().spawn(target.clone().add(0, 1, 0), Wolf.class, w -> {
                    w.setTamed(true);
                    w.setOwner(p);
                    w.setAngry(true);
                    w.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 300, 2));
                    w.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 300, 1));
                    w.customName(plugin.color("&c&lOrbital Hound"));
                });
                Bukkit.getScheduler().runTaskLater(plugin, wolf::remove, 300L);
                plugin.sendPrefixed(p, "&cSpawned an &fOrbital Hound&c!");
            }
            case "wither" -> {
                Vector dir = p.getEyeLocation().getDirection().normalize().multiply(1.8);
                WitherSkull skull = p.launchProjectile(WitherSkull.class, dir);
                skull.setCharged(true);
                plugin.sendPrefixed(p, "&5Fired an &fOrbital Wither Skull&5!");
            }
            default -> {
                spawnOrbitalBeam(target, Material.RED_STAINED_GLASS, 0.45f, 45L);
                TNTPrimed tnt = p.getWorld().spawn(target.clone().add(0, 14, 0), TNTPrimed.class);
                tnt.setFuseTicks(40);
                tnt.setYield(4.0f);
                plugin.sendPrefixed(p, "&cOrbital TNT incoming!");
            }
        }
    }

    public void triggerNukeStrike(Player p, Location target) {
        if (isProtectedLocation(target)) {
            plugin.sendPrefixed(p, "&cProtected spawn cannot be nuked!");
            return;
        }
        plugin.sendPrefixed(p, "&c&l☢ ORBITAL NUKE LOCKED! &7Laser lock established — impact imminent!");
        spawnOrbitalBeam(target, Material.RED_STAINED_GLASS, 0.9f, 75L);
        spawnOrbitalBeam(target, Material.ORANGE_STAINED_GLASS, 0.4f, 75L);
        spawnOrbitalReticle(target, Material.RED_STAINED_GLASS, 6.0f, 75L);
        target.getWorld().playSound(target, Sound.ENTITY_WITHER_SPAWN, 1.4f, 0.7f);
        new BukkitRunnable() {
            int wave = 0;
            @Override
            public void run() {
                if (wave >= 5) { cancel(); return; }
                target.getWorld().playSound(target, Sound.BLOCK_NOTE_BLOCK_PLING, 1.4f, 1.0f + wave * 0.2f);
                int radius = 2 + wave * 2;
                for (int i = 0; i < 6; i++) {
                    double angle = (Math.PI * 2.0 * i) / 6.0;
                    Location drop = target.clone().add(Math.cos(angle) * radius, 26 + wave * 4, Math.sin(angle) * radius);
                    if (!isProtectedLocation(drop)) {
                        TNTPrimed tnt = target.getWorld().spawn(drop, TNTPrimed.class);
                        tnt.setFuseTicks(50);
                        tnt.setYield(3.5f);
                        target.getWorld().spawnParticle(Particle.FLAME, drop, 8, 0.3, 0.3, 0.3, 0.04);
                    }
                }
                wave++;
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    public void fireOrbitalStickCannon(Player p, boolean barrage) {
        if (isProtectedLocation(p.getLocation())) {
            plugin.sendPrefixed(p, "&cCannot fire the Orbital Stick Cannon inside Spawn Citadel!");
            return;
        }
        long now = System.currentTimeMillis();
        Long until = cannonCooldowns.get(p.getUniqueId());
        if (until != null && now < until) {
            plugin.sendPrefixed(p, "&c⚡ Orbital Stick Cannon recharging: &f"
                    + String.format("%.1fs", (until - now) / 1000.0));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.7f);
            return;
        }
        cannonCooldowns.put(p.getUniqueId(), now + (barrage ? 12_000L : 5_000L));

        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Location impact = null;
        for (double d = 1.5; d <= 55.0; d += 0.8) {
            Location step = eye.clone().add(dir.clone().multiply(d));
            w.spawnParticle(Particle.END_ROD, step, 1, 0.02, 0.02, 0.02, 0.0);
            w.spawnParticle(Particle.FLAME, step, 1, 0.03, 0.03, 0.03, 0.005);
            if (!step.getBlock().isPassable()) {
                impact = step;
                break;
            }
            for (Entity hit : w.getNearbyEntities(step, 1.35, 1.35, 1.35)) {
                if (hit instanceof LivingEntity le && !le.getUniqueId().equals(p.getUniqueId())
                        && !hit.hasMetadata("NPC")) {
                    impact = step;
                    break;
                }
            }
            if (impact != null) break;
        }
        if (impact == null) {
            impact = eye.clone().add(dir.clone().multiply(42.0));
        }
        if (isProtectedLocation(impact)) {
            plugin.sendPrefixed(p, "&cOrbital beam blocked by Safezone shield!");
            return;
        }

        spawnOrbitalBeam(impact, barrage ? Material.RED_STAINED_GLASS : Material.ORANGE_STAINED_GLASS, barrage ? 0.9f : 0.55f, 36L);
        spawnOrbitalReticle(impact, Material.RED_STAINED_GLASS, barrage ? 4.5f : 2.6f, 36L);
        w.playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 0.9f, 1.35f);
        w.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.15f, 0.85f);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, impact, 1);
        w.spawnParticle(Particle.SOUL_FIRE_FLAME, impact, 30, 1.8, 1.0, 1.8, 0.08);

        int hits = 0;
        for (Entity e : w.getNearbyEntities(impact, 4.2, 4.2, 4.2)) {
            if (e instanceof LivingEntity le && !le.getUniqueId().equals(p.getUniqueId())
                    && !e.hasMetadata("NPC") && !isProtectedLocation(le.getLocation())) {
                if (le instanceof Player vic && (vic.getGameMode() == org.bukkit.GameMode.CREATIVE
                        || vic.getGameMode() == org.bukkit.GameMode.SPECTATOR || !w.getPVP())) {
                    continue;
                }
                le.setNoDamageTicks(0);
                le.damage(12.0, p);
                Vector kb = le.getLocation().toVector().subtract(impact.toVector()).setY(0);
                if (kb.lengthSquared() < 0.01) kb = dir.clone().setY(0);
                kb.normalize().multiply(1.25).setY(0.65);
                le.setVelocity(kb);
                hits++;
            }
        }

        if (barrage) {
            Location center = impact.clone();
            for (int i = 0; i < 3; i++) {
                double ang = (Math.PI * 2.0 * i) / 3.0;
                Location drop = center.clone().add(Math.cos(ang) * 3.0, 22 + i * 4, Math.sin(ang) * 3.0);
                if (!isProtectedLocation(drop)) {
                    TNTPrimed tnt = w.spawn(drop, TNTPrimed.class);
                    tnt.setFuseTicks(32 + i * 5);
                    tnt.setYield(3.2f);
                }
            }
            plugin.sendPrefixed(p, "&4&l⚡ ORBITAL BARRAGE FIRED! &73 Sky TNT + Laser hit &f" + hits + " &7targets!");
        } else {
            plugin.sendPrefixed(p, "&c&l⚡ ORBITAL LANCE FIRED! &7Hit &f" + hits + " &7targets!");
        }
    }

    public void triggerStabStrike(Player p, Location target) {
        if (isProtectedLocation(target)) {
            plugin.sendPrefixed(p, "&cProtected spawn cannot be drilled!");
            return;
        }
        plugin.sendPrefixed(p, "&6&l⚡ STAB SHOT ACTIVATED! &7Vertical orbital beam drilling toward Bedrock!");
        spawnOrbitalBeam(target, Material.YELLOW_STAINED_GLASS, 0.7f, 65L);
        spawnOrbitalReticle(target, Material.YELLOW_STAINED_GLASS, 3.5f, 65L);
        int minSafeY = target.getWorld().getMinHeight() + 6;
        new BukkitRunnable() {
            int depth = 0;
            @Override
            public void run() {
                if (depth >= 8) { cancel(); return; }
                Location drop = target.clone().add(0, -depth * 6.0, 0);
                if (drop.getY() > minSafeY && !isProtectedLocation(drop)) {
                    // Carve a 1x2 cavity so deep rock doesn't completely swallow the explosion
                    Block c1 = drop.getBlock();
                    Block c2 = drop.clone().add(0, 1, 0).getBlock();
                    if (c1.getType() != Material.BEDROCK && !c1.getType().isAir()) c1.setType(Material.AIR);
                    if (c2.getType() != Material.BEDROCK && !c2.getType().isAir()) c2.setType(Material.AIR);
                    TNTPrimed tnt = target.getWorld().spawn(drop.clone().add(0, 0.4, 0), TNTPrimed.class);
                    tnt.setFuseTicks(8);
                    tnt.setYield(4.2f);
                }
                depth++;
            }
        }.runTaskTimer(plugin, 0L, 6L);
    }

    public void triggerWolfSwarm(Player p, Location target) {
        if (isProtectedLocation(target)) {
            plugin.sendPrefixed(p, "&cCannot unleash orbital wolves inside Spawn!");
            return;
        }
        LivingEntity preferredTarget = null;
        double bestDist2 = 625.0;
        for (Entity near : target.getWorld().getNearbyEntities(target, 26, 12, 26)) {
            if (near.getUniqueId().equals(p.getUniqueId()) || near.hasMetadata("NPC")) continue;
            if (near instanceof Player rival
                    && rival.getGameMode() != org.bukkit.GameMode.CREATIVE
                    && rival.getGameMode() != org.bukkit.GameMode.SPECTATOR
                    && !isProtectedLocation(rival.getLocation())) {
                double d2 = rival.getLocation().distanceSquared(target);
                if (d2 < bestDist2) {
                    bestDist2 = d2;
                    preferredTarget = rival;
                }
            }
        }
        if (preferredTarget == null) {
            for (Entity near : target.getWorld().getNearbyEntities(target, 26, 12, 26)) {
                if (near instanceof org.bukkit.entity.Monster mon && !isProtectedLocation(mon.getLocation())) {
                    preferredTarget = mon;
                    break;
                }
            }
        }
        for (int i = 0; i < 18; i++) {
            Location spawn = target.clone().add((random.nextDouble() - 0.5) * 6, 1, (random.nextDouble() - 0.5) * 6);
            if (isProtectedLocation(spawn)) continue;
            LivingEntity lock = preferredTarget;
            Wolf w = target.getWorld().spawn(spawn, Wolf.class, wolf -> {
                wolf.setTamed(true);
                wolf.setOwner(p);
                wolf.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 1200, 1));
                wolf.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 1200, 1));
                wolf.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 1200, 0));
                if (lock != null) wolf.setTarget(lock);
            });
            Bukkit.getScheduler().runTaskLater(plugin, w::remove, 1800L);
        }
        plugin.sendPrefixed(p, "&b&l🐺 UNLEASHED 18 ARMORED ORBITAL WOLVES!");
    }

    public void triggerChunkEater(Player p, Location center) {
        if (isProtectedLocation(center)) {
            plugin.sendPrefixed(p, "&cProtected spawn cannot be chunk-eaten!");
            return;
        }
        plugin.sendPrefixed(p, "&4&l💥 CHUNK EATER ARMED! &7Detonating heavy orbital laser barrage...");
        spawnOrbitalBeam(center, Material.PURPLE_STAINED_GLASS, 1.3f, 80L);
        spawnOrbitalReticle(center, Material.MAGENTA_STAINED_GLASS, 8.0f, 80L);
        center.getWorld().playSound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.5f, 0.6f);
        for (int i = 0; i < 18; i++) {
            Location drop = center.clone().add((random.nextDouble() - 0.5) * 14, 18 + (i % 5) * 4, (random.nextDouble() - 0.5) * 14);
            if (!isProtectedLocation(drop)) {
                TNTPrimed tnt = center.getWorld().spawn(drop, TNTPrimed.class);
                tnt.setFuseTicks(45 + i * 2);
                tnt.setYield(4.5f);
            }
        }
    }

    public Location findAimLocation(Player p, double maxRange) {
        Block target = p.getTargetBlockExact((int) maxRange);
        if (target != null) return target.getLocation().add(0.5, 1.0, 0.5);
        return p.getLocation().add(p.getLocation().getDirection().multiply(24.0));
    }

    public void broadcastUnstable(String msg) {
        var comp = plugin.color(plugin.getConfig().getString("prefix", "&c&lUNSTABLE &8» ") + msg);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (plugin.isEnabledWorld(p.getWorld()) || p.hasPermission("cybercraft.staff")) p.sendMessage(comp);
        }
    }
}
