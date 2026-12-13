package gg.cybercraft.horrorsmp.service;

import gg.cybercraft.horrorsmp.HorrorSmpPlugin;
import gg.cybercraft.horrorsmp.data.HorrorPlayerData;
import gg.cybercraft.horrorsmp.item.HorrorItemManager;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Axis;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Orientable;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Creaking;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HorrorEngine {

    private static final String[] WHISPERS = {
            "&8&o...did you hear footsteps behind you?",
            "&4&o...do not turn around.",
            "&8&o...the lantern is going out.",
            "&c&o...something is standing just past your torchlight.",
            "&8&o...it knows your name, %player%.",
            "&4&o...keep moving. It hates when you stand still.",
            "&4&o...every Pale Oak heart remembers your scent."
    };

    private static final String[] MYSTIC_EVENTS = {
            "WHISPER", "DOOR_CREAK", "HEARTBEAT", "STATIC", "CHILD_LAUGH", "SCREAMER"
    };

    private static final String[] HEROBRINE_APPARITIONS = {
            "stare", "weeping", "flash", "chase", "sky", "stalk", "circle", "hostile"
    };

    private static final String[] JUMPSCARE_TITLES = {
            "&4&lIT SEES YOU",
            "&4&k||&r &4&lBEHIND YOU &4&k||",
            "&4&lDON'T BLINK",
            "&c&lRUN INTO THE LIGHT",
            "&4&lHEROBRINE FOUND YOU"
    };

    private final HorrorSmpPlugin plugin;
    private final Random random = new Random();
    private final Map<UUID, BossBar> sanityBars = new ConcurrentHashMap<>();
    private final Map<UUID, Long> tomeCooldowns = new ConcurrentHashMap<>();
    private final Set<UUID> tempDisplays = ConcurrentHashMap.newKeySet();

    private final NamespacedKey stalkerMobKey;
    private final NamespacedKey paleStalkerKey;
    private final NamespacedKey skinwalkerKey;
    private final NamespacedKey weepingShadeKey;
    private final NamespacedKey fleshHarvesterKey;
    private final NamespacedKey herobrineManifestKey;
    private final NamespacedKey creakingHeartLocKey;
    private final NamespacedKey creakingHeartBrokenKey;

    private boolean bloodMoonActive = false;
    private boolean nightmareNightActive = false;
    private long bloodMoonEndsAt = 0L;
    private long nightmareNightEndsAt = 0L;
    private long nextAutoBloodMoonAt = System.currentTimeMillis() + 300_000L;

    public HorrorEngine(HorrorSmpPlugin plugin) {
        this.plugin = plugin;
        this.stalkerMobKey = new NamespacedKey(plugin, "shadow_stalker_mob");
        this.paleStalkerKey = new NamespacedKey(plugin, "pale_stalker_mob");
        this.skinwalkerKey = new NamespacedKey(plugin, "skinwalker_mob");
        this.weepingShadeKey = new NamespacedKey(plugin, "weeping_shade_mob");
        this.fleshHarvesterKey = new NamespacedKey(plugin, "flesh_harvester_mob");
        this.herobrineManifestKey = new NamespacedKey(plugin, "herobrine_manifest_mob");
        this.creakingHeartLocKey = new NamespacedKey(plugin, "creaking_heart_loc");
        this.creakingHeartBrokenKey = new NamespacedKey(plugin, "creaking_heart_broken");
    }

    public boolean isBloodMoonActive() {
        return bloodMoonActive && System.currentTimeMillis() < bloodMoonEndsAt;
    }

    public boolean isNightmareNightActive() {
        return nightmareNightActive && System.currentTimeMillis() < nightmareNightEndsAt;
    }

    public boolean isShadowStalkerMob(Entity e) {
        return e != null && e.getPersistentDataContainer().has(stalkerMobKey, PersistentDataType.BYTE);
    }

    public boolean isPaleStalkerMob(Entity e) {
        return e != null && e.getPersistentDataContainer().has(paleStalkerKey, PersistentDataType.BYTE);
    }

    public boolean isSkinwalkerMob(Entity e) {
        return e != null && e.getPersistentDataContainer().has(skinwalkerKey, PersistentDataType.BYTE);
    }

    public boolean isWeepingShadeMob(Entity e) {
        return e != null && e.getPersistentDataContainer().has(weepingShadeKey, PersistentDataType.BYTE);
    }

    public boolean isFleshHarvesterMob(Entity e) {
        return e != null && e.getPersistentDataContainer().has(fleshHarvesterKey, PersistentDataType.BYTE);
    }

    public boolean isHerobrineManifestMob(Entity e) {
        return e != null && e.getPersistentDataContainer().has(herobrineManifestKey, PersistentDataType.BYTE);
    }

    public NamespacedKey getCreakingHeartLocKey() {
        return creakingHeartLocKey;
    }

    public NamespacedKey getCreakingHeartBrokenKey() {
        return creakingHeartBrokenKey;
    }

    public void hideHud(Player p) {
        BossBar bar = sanityBars.remove(p.getUniqueId());
        if (bar != null) p.hideBossBar(bar);
        p.removePotionEffect(PotionEffectType.DARKNESS);
    }

    public void cleanupAllTempDisplays() {
        for (UUID id : tempDisplays) {
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.isValid()) e.remove();
        }
        tempDisplays.clear();
    }

    public void tickSecond() {
        long now = System.currentTimeMillis();
        if (bloodMoonActive && now >= bloodMoonEndsAt) {
            endBloodMoon();
        }
        if (nightmareNightActive && now >= nightmareNightEndsAt) {
            endNightmareNight();
        }
        if (!bloodMoonActive && !nightmareNightActive && now >= nextAutoBloodMoonAt) {
            boolean anyInHorror = Bukkit.getOnlinePlayers().stream()
                    .anyMatch(p -> plugin.isEnabledWorld(p.getWorld()) && !plugin.isProtectedSpawn(p.getLocation()));
            if (anyInHorror) {
                int dur = plugin.getConfig().getInt("blood-moon-duration-seconds", 120);
                int pick = random.nextInt(3);
                if (pick == 0) startBloodMoon(dur);
                else if (pick == 1) startNightmareNight(dur);
                else triggerSuddenNight();
            } else {
                nextAutoBloodMoonAt = now + 180_000L;
            }
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!plugin.isEnabledWorld(player.getWorld())) {
                hideHud(player);
                continue;
            }
            HorrorPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            processPlayerHorror(player, data);
        }
    }

    private void processPlayerHorror(Player player, HorrorPlayerData data) {
        Location loc = player.getLocation();
        boolean inSpawn = plugin.isProtectedSpawn(loc);
        HorrorItemManager.RelicType main = plugin.getItemManager().getRelicType(player.getInventory().getItemInMainHand());
        HorrorItemManager.RelicType off = plugin.getItemManager().getRelicType(player.getInventory().getItemInOffHand());
        HorrorItemManager.RelicType helm = plugin.getItemManager().getRelicType(player.getInventory().getHelmet());
        boolean holdingLantern = main == HorrorItemManager.RelicType.CURSED_LANTERN || off == HorrorItemManager.RelicType.CURSED_LANTERN;
        boolean wearingMask = helm == HorrorItemManager.RelicType.NIGHTMARE_CROWN;

        if (wearingMask) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 260, 0, true, false, false));
        }

        data.recordMovement(loc.getX(), loc.getY(), loc.getZ());

        if (inSpawn) {
            data.addSanity(+3.0);
            if ("horror_smp".equals(loc.getWorld().getName())) {
                if (random.nextInt(3) == 0) {
                    loc.getWorld().spawnParticle(Particle.PALE_OAK_LEAVES, loc.clone().add(0, 3.8, 0), 5, 5.5, 1.5, 5.5, 0.01);
                }
                if (random.nextInt(14) == 0) {
                    player.playSound(loc, Sound.BLOCK_CREAKING_HEART_IDLE, 0.55f, 0.65f);
                }
            }
        } else if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
            double delta = 0.0;
            int light = loc.getBlock().getLightLevel();
            if (light <= 5) delta -= 1.45;
            else if (light >= 11) delta += 0.9;

            if (loc.getY() < 42.0) delta -= 0.7;
            if (isBloodMoonActive()) delta -= 1.1;
            if (isNightmareNightActive()) delta -= 1.5;
            if (data.getIdleMillis() > 14_000L) delta -= 1.2;
            if (holdingLantern) delta += 2.1;
            if (wearingMask) delta += 0.7;

            data.addSanity(delta);

            if ("horror_smp".equals(loc.getWorld().getName()) && random.nextInt(3) == 0) {
                loc.getWorld().spawnParticle(Particle.PALE_OAK_LEAVES, loc.clone().add(0, 2.8, 0), 4, 4.0, 1.5, 4.0, 0.01);
                if (data.getSanity() < 60.0) {
                    loc.getWorld().spawnParticle(Particle.SCULK_SOUL, loc.clone().add(0, 0.6, 0), 2, 2.5, 0.6, 2.5, 0.01);
                }
            }

            double san = data.getSanity();
            if (san >= 15.0 && data.getLastZeroSanitySummonAt() > 0L && (System.currentTimeMillis() - data.getLastZeroSanitySummonAt()) > 12_000L) {
                // Allow a fresh dramatic re-summon next time sanity crashes back to 0
                data.setLastZeroSanitySummonAt(0L);
            }

            // SANITY ZERO -> AUTO SUMMON HEROBRINE + MEGA JUMPSCARE
            if (san <= 0.0) {
                long now = System.currentTimeMillis();
                if (now - data.getLastZeroSanitySummonAt() >= 60_000L) {
                    data.setLastZeroSanitySummonAt(now);
                    summonHerobrineAtZeroSanity(player);
                }
            }

            if (isBloodMoonActive() || isNightmareNightActive()) {
                Color dustCol = isNightmareNightActive() ? Color.fromRGB(70, 0, 110) : Color.fromRGB(160, 10, 25);
                player.getWorld().spawnParticle(Particle.DUST, loc.clone().add(0, 1.4, 0), 10, 4.0, 2.0, 4.0,
                        new Particle.DustOptions(dustCol, 1.4f));
                if (isNightmareNightActive() && random.nextInt(14) == 0) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 45, 0, true, false, false));
                    player.playSound(loc, Sound.AMBIENT_CAVE, 0.9f, 0.5f);
                }
                if (random.nextInt(15) == 0) {
                    spawnRandomHorrorMob(loc);
                }
            }

            if (san < 75.0 && random.nextInt(20) == 0) {
                triggerPsychologicalCue(player, san);
            }
            if (san < 55.0 && random.nextInt(26) == 0) {
                spawnRandomHorrorMob(loc);
            }
            if (san < 45.0 && random.nextInt(22) == 0) {
                if (random.nextBoolean()) {
                    spawn3DWatcherApparition(player);
                } else {
                    spawnWatchingEyesRing(player);
                }
            }
            if (san < 35.0 && random.nextInt(28) == 0 && Bukkit.getPluginManager().isPluginEnabled("Herobrine")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb presence " + player.getName() + " add 15");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb phase " + player.getName() + " 4");
                String ambush = san < 18.0 ? "hostile" : (random.nextBoolean() ? "chase" : "weeping");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb spawn " + ambush + " " + player.getName());
            }
            if (san < 25.0) {
                if (random.nextInt(10) == 0) {
                    player.playSound(loc, Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.85f);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 75, 0, true, false, false));
                }
                if (random.nextInt(22) == 0) {
                    triggerJumpscare(player);
                }
            }
        }

        updateSanityHud(player, data);
    }

    public Location findHorrorFloorNear(Location near, double minRadius, double maxRadius) {
        World w = near.getWorld();
        if (w == null) return null;
        boolean nether = w.getEnvironment() == World.Environment.NETHER;
        for (int attempt = 0; attempt < 18; attempt++) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double dist = minRadius + random.nextDouble() * Math.max(0.5, maxRadius - minRadius);
            int bx = (int) Math.floor(near.getX() + Math.cos(ang) * dist);
            int bz = (int) Math.floor(near.getZ() + Math.sin(ang) * dist);
            if (nether) {
                int startY = Math.min(118, Math.max(near.getBlockY() + 18, 86));
                for (int y = startY; y >= 24; y--) {
                    Block floor = w.getBlockAt(bx, y, bz);
                    Block b1 = w.getBlockAt(bx, y + 1, bz);
                    Block b2 = w.getBlockAt(bx, y + 2, bz);
                    if (floor.getType().isSolid() && !floor.isLiquid()
                            && floor.getType() != Material.MAGMA_BLOCK
                            && floor.getType() != Material.BEDROCK
                            && b1.isPassable() && !b1.isLiquid() && b1.getType() != Material.FIRE
                            && b2.isPassable() && !b2.isLiquid()) {
                        Location cand = new Location(w, bx + 0.5, y + 1.0, bz + 0.5);
                        if (!plugin.isProtectedSpawn(cand)) return cand;
                    }
                }
            } else {
                int y = w.getHighestBlockYAt(bx, bz);
                if (y <= w.getMinHeight() + 2) continue;
                Block floor = w.getBlockAt(bx, y, bz);
                Block b1 = w.getBlockAt(bx, y + 1, bz);
                Block b2 = w.getBlockAt(bx, y + 2, bz);
                if (floor.getType().isSolid() && !floor.isLiquid() && b1.isPassable() && b2.isPassable()) {
                    Location cand = new Location(w, bx + 0.5, y + 1.0, bz + 0.5);
                    if (!plugin.isProtectedSpawn(cand)) return cand;
                }
            }
        }
        return null;
    }

    public void summonHerobrineAtZeroSanity(Player player) {
        triggerHerobrineHunt(player, true);
    }

    public void triggerHerobrineHunt(Player player, boolean zeroSanity) {
        World w = player.getWorld();
        Location loc = player.getLocation();
        if (plugin.isProtectedSpawn(loc)) return;

        // 1. Force Herobrine plugin presence=95, phase=4, summon world, and unleash Hostile + Boss + Circle
        if (Bukkit.getPluginManager().isPluginEnabled("Herobrine")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb world summon " + w.getName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb presence " + player.getName() + " set 95");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb phase " + player.getName() + " 4");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb spawn " + (zeroSanity ? "boss" : "hostile") + " " + player.getName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb spawn hostile " + player.getName());
            if (zeroSanity) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb spawn circle " + player.getName());
            }
        }

        // 2. Always manifest our lethal Shadow-Blinking White-Eyed Herobrine Assassin + Screaming Ambush!
        spawnHerobrineManifestation(loc, player);
        w.strikeLightningEffect(loc.clone().add(3.5, 0, 3.5));
        w.playSound(loc, Sound.ENTITY_WITHER_SPAWN, 1.15f, 0.55f);
        w.playSound(loc, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 0.65f);
        triggerMegaJumpscare(player, true);

        String announcement = zeroSanity
                ? "&4&l☠ " + player.getName() + "'s SANITY REACHED 0% — HEROBRINE HAS BEEN SUMMONED!"
                : "&4&l☠ HEROBRINE HAS LOCKED ONTO " + player.getName() + "!";
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (plugin.isEnabledWorld(p.getWorld())) {
                plugin.sendPrefixed(p, announcement);
            }
        }
    }

    private void spawnHerobrineManifestation(Location near, Player initialTarget) {
        World w = near.getWorld();
        if (w == null) return;
        Location spot = findHorrorFloorNear(near, 6.0, 11.0);
        if (spot == null) return;

        WitherSkeleton vessel = w.spawn(spot, WitherSkeleton.class, ws -> {
            ws.customName(plugin.color("&4&l☠ HEROBRINE'S VESSEL"));
            ws.setCustomNameVisible(true);
            ws.getPersistentDataContainer().set(herobrineManifestKey, PersistentDataType.BYTE, (byte) 1);
            var hp = ws.getAttribute(Attribute.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(160.0);
            ws.setHealth(160.0);
            var atk = ws.getAttribute(Attribute.ATTACK_DAMAGE);
            if (atk != null) atk.setBaseValue(14.0);
            var spd = ws.getAttribute(Attribute.MOVEMENT_SPEED);
            if (spd != null) spd.setBaseValue(0.36);
            EntityEquipment eq = ws.getEquipment();
            if (eq != null) {
                eq.setHelmet(new ItemStack(Material.SEA_LANTERN));
                eq.setChestplate(dyedLeather(Material.LEATHER_CHESTPLATE, Color.fromRGB(0, 145, 165)));
                eq.setLeggings(dyedLeather(Material.LEATHER_LEGGINGS, Color.fromRGB(35, 35, 115)));
                eq.setBoots(dyedLeather(Material.LEATHER_BOOTS, Color.fromRGB(35, 35, 35)));
                eq.setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD));
                eq.setHelmetDropChance(0f);
                eq.setChestplateDropChance(0f);
                eq.setLeggingsDropChance(0f);
                eq.setBootsDropChance(0f);
                eq.setItemInMainHandDropChance(0f);
            }
            ws.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 2400, 1, false, false));
            ws.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 2400, 1, false, false));
            ws.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 2400, 0, false, false));
            if (initialTarget != null && initialTarget.isOnline()) {
                ws.setTarget(initialTarget);
            }
        });

        // Lethal Assassin Hunter AI: tracks target across terrain, Shadow-Blinks behind runners, inflicts Dread Aura!
        new BukkitRunnable() {
            int cycle = 0;
            @Override
            public void run() {
                if (!vessel.isValid() || vessel.isDead() || cycle >= 110) {
                    if (vessel.isValid() && !vessel.isDead()) {
                        w.spawnParticle(Particle.LARGE_SMOKE, vessel.getLocation().add(0, 1, 0), 30, 0.5, 0.9, 0.5, 0.05);
                        vessel.remove();
                    }
                    cancel();
                    return;
                }

                Player target = null;
                double bestDist2 = 2500.0;
                for (Player p : w.getPlayers()) {
                    if (!p.isOnline() || p.isDead()) continue;
                    if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) continue;
                    if (plugin.isProtectedSpawn(p.getLocation())) continue;
                    double d2 = p.getLocation().distanceSquared(vessel.getLocation());
                    if (d2 < bestDist2) {
                        bestDist2 = d2;
                        target = p;
                    }
                }

                if (target != null) {
                    vessel.setTarget(target);
                    double dist = Math.sqrt(bestDist2);
                    if (dist <= 12.0) {
                        target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 45, 0, true, false, false));
                        w.spawnParticle(Particle.SOUL_FIRE_FLAME, vessel.getLocation().add(0, 1.3, 0), 8, 0.4, 0.6, 0.4, 0.02);
                    }
                    if (dist <= 4.8) {
                        target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 45, 0, true, false, false));
                        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 35, 0, true, false, false));
                        if (cycle % 4 == 0) {
                            target.playSound(target.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.8f);
                            target.sendMessage(plugin.color("&4&o...you cannot outrun Herobrine."));
                        }
                    }
                    // Shadow Blink ambush behind fleeing or pillaring targets
                    if (cycle > 0 && cycle % 6 == 0 && (dist > 9.0 || target.getLocation().getY() > vessel.getLocation().getY() + 2.8)) {
                        Vector back = target.getLocation().getDirection().setY(0);
                        if (back.lengthSquared() < 0.01) back = new Vector(0, 0, 1);
                        Location behind = target.getLocation().clone().subtract(back.normalize().multiply(2.4));
                        if (!plugin.isProtectedSpawn(behind) && behind.getBlock().isPassable()
                                && behind.clone().add(0, 1, 0).getBlock().isPassable()) {
                            w.spawnParticle(Particle.LARGE_SMOKE, vessel.getLocation().add(0, 1, 0), 22, 0.4, 0.8, 0.4, 0.04);
                            vessel.teleport(behind);
                            w.playSound(behind, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.55f);
                            w.playSound(behind, Sound.ENTITY_WARDEN_ROAR, 0.9f, 0.7f);
                            w.spawnParticle(Particle.CRIMSON_SPORE, behind.clone().add(0, 1.2, 0), 28, 0.6, 0.8, 0.6, 0.06);
                            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 25, 0, true, false, false));
                        }
                    }
                }
                cycle++;
            }
        }.runTaskTimer(plugin, 15L, 15L);
    }

    public void spawnRandomHorrorMob(Location near) {
        int roll = random.nextInt(5);
        switch (roll) {
            case 0 -> spawnWildCreaking(near);
            case 1 -> spawnShadowStalkerMob(near);
            case 2 -> spawnSkinwalkerMob(near);
            case 3 -> spawnWeepingShadeMob(near);
            default -> spawnFleshHarvesterMob(near);
        }
    }

    private void updateSanityHud(Player player, HorrorPlayerData data) {
        double san = data.getSanity();
        BossBar.Color color = san >= 65.0 ? BossBar.Color.GREEN
                : (san >= 35.0 ? BossBar.Color.YELLOW : BossBar.Color.RED);
        if (isBloodMoonActive() || isNightmareNightActive() || san <= 0.0) color = BossBar.Color.PURPLE;

        BossBar bar = sanityBars.computeIfAbsent(player.getUniqueId(),
                id -> BossBar.bossBar(plugin.color("&4&l☠ HORROR SMP"), 1.0f, BossBar.Color.RED, BossBar.Overlay.PROGRESS));
        String status = san <= 0.0 ? "&4&lZERO SANITY (HEROBRINE!)"
                : (isNightmareNightActive() ? "&5&lNIGHTMARE NIGHT"
                : (isBloodMoonActive() ? "&4&lBLOOD MOON"
                : (san >= 65.0 ? "&aLUCID" : (san >= 35.0 ? "&eUNEASY" : "&c&lTERRIFIED"))));
        bar.name(plugin.color("&4&l☠ SANITY: &f" + String.format("%.0f%%", san)
                + " &8[" + status + "&8] &8| &5Tokens: &d" + data.getCursedTokens()
                + " &8| &7/horror"));
        bar.color(color);
        bar.progress((float) Math.max(0.0, Math.min(1.0, san / 100.0)));
        player.showBossBar(bar);

        player.sendActionBar(plugin.color("&4&l☠ &cSanity: &f" + String.format("%.0f%%", san)
                + (san <= 15.0 ? " &4[0%=HEROBRINE!]" : "")
                + " &8| &5Tokens: &d" + data.getCursedTokens()
                + " &8| &7Quest: &e" + data.getQuestProgress() + "/" + data.getQuestTarget()
                + " &8| &b/horror"));
    }

    private void triggerPsychologicalCue(Player player, double sanity) {
        int roll = random.nextInt(8);
        Location behind = player.getLocation().clone()
                .subtract(player.getLocation().getDirection().setY(0).normalize().multiply(2.8));
        if (roll == 0) {
            String msg = WHISPERS[random.nextInt(WHISPERS.length)].replace("%player%", player.getName());
            player.sendMessage(plugin.color(msg));
            player.playSound(behind, Sound.BLOCK_CREAKING_HEART_IDLE, 0.9f, 0.65f);
        } else if (roll == 1) {
            player.playSound(behind, Sound.ENTITY_CREAKING_TWITCH, 0.95f, 0.7f);
            player.playSound(behind, Sound.BLOCK_EYEBLOSSOM_OPEN_LONG, 0.8f, 0.75f);
        } else if (roll == 2) {
            if (Bukkit.getPluginManager().isPluginEnabled("MysticHorror")) {
                String ev = MYSTIC_EVENTS[random.nextInt(MYSTIC_EVENTS.length)];
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mh trigger local " + player.getName() + " " + ev);
            } else {
                player.playSound(behind, Sound.ENTITY_PHANTOM_SWOOP, 0.8f, 0.6f);
            }
        } else if (roll == 3 && Bukkit.getPluginManager().isPluginEnabled("Herobrine")
                && !plugin.isProtectedSpawn(player.getLocation())) {
            triggerHerobrineEncounter(player, null);
        } else if (roll == 4) {
            triggerFakeFootstepAmbush(player, sanity < 40.0);
        } else if (roll == 5) {
            triggerFakeCreeperAmbush(player);
        } else if (roll == 6) {
            spawnWatchingEyesRing(player);
        } else if (sanity < 50.0) {
            player.playSound(behind, Sound.ENTITY_WARDEN_ROAR, 0.7f, 0.6f);
            player.sendMessage(plugin.color(random.nextBoolean()
                    ? "&eHerobrine joined the game"
                    : "&4<Herobrine> &7&oI can hear your heartbeat, " + player.getName() + "."));
        }
    }

    private void triggerFakeCreeperAmbush(Player player) {
        Location behind = player.getLocation().clone()
                .subtract(player.getLocation().getDirection().setY(0).normalize().multiply(1.4));
        player.playSound(behind, Sound.ENTITY_CREEPER_PRIMED, 1.0f, 0.95f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || !plugin.isEnabledWorld(player.getWorld())) return;
            Location ear = player.getLocation().clone()
                    .subtract(player.getLocation().getDirection().setY(0).normalize().multiply(1.1));
            player.playSound(ear, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.85f);
            player.playSound(ear, Sound.ENTITY_ENDERMAN_SCREAM, 0.7f, 0.6f);
            player.getWorld().spawnParticle(Particle.EXPLOSION, ear, 2, 0.2, 0.2, 0.2, 0.0);
            player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 35, 0, true, false, false));
        }, 22L);
    }

    public void spawnWatchingEyesRing(Player player) {
        World w = player.getWorld();
        Location center = player.getLocation();
        if (plugin.isProtectedSpawn(center)) return;

        List<BlockDisplay> eyes = new java.util.ArrayList<>();
        int pairs = 4 + random.nextInt(3);
        double baseAng = random.nextDouble() * Math.PI * 2.0;
        for (int i = 0; i < pairs; i++) {
            double ang = baseAng + (i * (Math.PI * 2.0 / pairs));
            double r = 9.0 + random.nextDouble() * 4.0;
            Location eyeSpot = center.clone().add(Math.cos(ang) * r, 1.65 + (random.nextDouble() * 0.6), Math.sin(ang) * r);
            float yawRad = (float) Math.atan2(center.getZ() - eyeSpot.getZ(), center.getX() - eyeSpot.getX());
            eyes.add(spawnPart(eyeSpot, Material.REDSTONE_BLOCK,
                    new Vector3f(-0.22f, -0.06f, -0.06f), new Vector3f(0.14f, 0.10f, 0.08f), yawRad));
            eyes.add(spawnPart(eyeSpot, Material.REDSTONE_BLOCK,
                    new Vector3f(0.08f, -0.06f, -0.06f), new Vector3f(0.14f, 0.10f, 0.08f), yawRad));
        }
        player.playSound(center, Sound.ENTITY_ENDERMAN_STARE, 0.7f, 0.55f);
        player.sendMessage(plugin.color("&4&o...dozens of eyes opened in the dark around you."));

        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline() || !plugin.isEnabledWorld(player.getWorld()) || ticks >= 80) {
                    for (BlockDisplay d : eyes) {
                        tempDisplays.remove(d.getUniqueId());
                        if (d.isValid()) d.remove();
                    }
                    cancel();
                    return;
                }
                ticks += 10;
            }
        }.runTaskTimer(plugin, 10L, 10L);
    }

    private void triggerFakeFootstepAmbush(Player player, boolean heartAttack) {
        new BukkitRunnable() {
            int step = 0;
            @Override
            public void run() {
                if (!player.isOnline() || !plugin.isEnabledWorld(player.getWorld()) || step >= 7) {
                    if (player.isOnline() && plugin.isEnabledWorld(player.getWorld())) {
                        Location ear = player.getLocation().clone().subtract(player.getLocation().getDirection().setY(0).normalize().multiply(0.9));
                        player.playSound(ear, Sound.ENTITY_WARDEN_SNIFF, 0.95f, 0.75f);
                        if (heartAttack && player.getHealth() > 5.0 && !plugin.isProtectedSpawn(player.getLocation())) {
                            player.playSound(ear, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 0.9f, 0.75f);
                            player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 45, 0, true, false, false));
                            player.damage(2.0);
                            player.sendMessage(plugin.color("&4&l☠ SOMETHING GRABBED YOU FROM BEHIND!"));
                        } else {
                            player.sendMessage(plugin.color("&4&o...something just breathed down your neck."));
                        }
                    }
                    cancel();
                    return;
                }
                double dist = 7.5 - step * 1.0;
                Vector back = player.getLocation().getDirection().setY(0).normalize().multiply(-dist);
                Location at = player.getLocation().clone().add(back);
                player.playSound(at, Sound.BLOCK_DEEPSLATE_STEP, 0.95f, 0.8f);
                step++;
            }
        }.runTaskTimer(plugin, 0L, 4L);
    }

    public boolean triggerHerobrineEncounter(Player player, String preferredMode) {
        if (!Bukkit.getPluginManager().isPluginEnabled("Herobrine")) {
            spawn3DWatcherApparition(player);
            return false;
        }
        String mode = (preferredMode != null && !preferredMode.isBlank())
                ? preferredMode
                : HEROBRINE_APPARITIONS[random.nextInt(HEROBRINE_APPARITIONS.length)];
        return Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "hb spawn " + mode + " " + player.getName());
    }

    /**
     * Spawns a true vanilla-faithful Creaking anchored to a newly constructed Pale Oak Heart Pillar
     * so players MUST trace the glowing orange resin trail and destroy its Creaking Heart to kill it!
     */
    public LivingEntity spawnWildCreaking(Location near) {
        World w = near.getWorld();
        if (w == null) return null;
        Location spot = findHorrorFloorNear(near, 9.0, 14.0);
        if (spot == null) return null;

        int hx = spot.getBlockX();
        int hy = spot.getBlockY();
        int hz = spot.getBlockZ();

        // Build an authentic Pale Oak Trunk enclosing an AWAKE Creaking Heart block (only when headroom exists)
        Block baseBlock = w.getBlockAt(hx, hy - 1, hz);
        if (baseBlock.isLiquid() || !w.getBlockAt(hx, hy + 2, hz).isPassable()) return null;

        Block logLow = w.getBlockAt(hx, hy, hz);
        Block heartBlock = w.getBlockAt(hx, hy + 1, hz);
        Block logHigh = w.getBlockAt(hx, hy + 2, hz);

        setPaleLogY(logLow);
        heartBlock.setType(Material.CREAKING_HEART, false);
        if (heartBlock.getBlockData() instanceof org.bukkit.block.data.type.CreakingHeart chData) {
            chData.setAxis(Axis.Y);
            chData.setCreakingHeartState(org.bukkit.block.data.type.CreakingHeart.State.AWAKE);
            chData.setNatural(true);
            heartBlock.setBlockData(chData, false);
        }
        setPaleLogY(logHigh);

        // Pale oak leaf cap so the Pale Oak Heart Shrine stands out unmistakably in the dark
        for (int lx = -1; lx <= 1; lx++) {
            for (int lz = -1; lz <= 1; lz++) {
                Block leaf = w.getBlockAt(hx + lx, hy + 3, hz + lz);
                if (leaf.getType().isAir()) {
                    leaf.setType(Material.PALE_OAK_LEAVES, false);
                }
            }
        }

        Location mobLoc = new Location(w, hx + 1.8, hy + 0.1, hz + 1.8);
        if (!mobLoc.getBlock().isPassable()) {
            mobLoc = spot.clone().add(2.0, 0.1, 0.0);
        }
        Creaking creaking = w.spawn(mobLoc, Creaking.class);
        if (creaking != null) {
            creaking.customName(plugin.color("&4&l☠ PALE STALKER"));
            creaking.setCustomNameVisible(true);
            creaking.getPersistentDataContainer().set(paleStalkerKey, PersistentDataType.BYTE, (byte) 1);
            creaking.getPersistentDataContainer().set(creakingHeartLocKey, PersistentDataType.STRING,
                    w.getName() + "," + hx + "," + (hy + 1) + "," + hz);
            creaking.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 2400, 0, false, false));
        }

        w.playSound(spot, Sound.ENTITY_CREAKING_SPAWN, 1.0f, 0.65f);
        w.spawnParticle(Particle.PALE_OAK_LEAVES, spot.clone().add(0.5, 2.0, 0.5), 24, 0.8, 1.0, 0.8, 0.04);
        return creaking;
    }

    private void setPaleLogY(Block block) {
        block.setType(Material.PALE_OAK_LOG, false);
        if (block.getBlockData() instanceof Orientable ori) {
            ori.setAxis(Axis.Y);
            block.setBlockData(ori, false);
        }
    }

    public LivingEntity spawnSkinwalkerMob(Location near) {
        World w = near.getWorld();
        if (w == null) return null;
        Location spot = findHorrorFloorNear(near, 9.0, 15.0);
        if (spot == null) return null;

        Husk mob = w.spawn(spot, Husk.class, h -> {
            h.customName(plugin.color("&c&l☠ THE SKINWALKER"));
            h.setCustomNameVisible(true);
            h.getPersistentDataContainer().set(skinwalkerKey, PersistentDataType.BYTE, (byte) 1);
            var hp = h.getAttribute(Attribute.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(55.0);
            h.setHealth(55.0);
            var atk = h.getAttribute(Attribute.ATTACK_DAMAGE);
            if (atk != null) atk.setBaseValue(8.0);
            EntityEquipment eq = h.getEquipment();
            if (eq != null) {
                eq.setHelmet(new ItemStack(Material.SKELETON_SKULL));
                eq.setChestplate(dyedLeather(Material.LEATHER_CHESTPLATE, Color.fromRGB(55, 18, 22)));
                eq.setLeggings(dyedLeather(Material.LEATHER_LEGGINGS, Color.fromRGB(30, 15, 18)));
                eq.setBoots(dyedLeather(Material.LEATHER_BOOTS, Color.fromRGB(20, 10, 12)));
                eq.setItemInMainHand(new ItemStack(Material.IRON_AXE));
                eq.setHelmetDropChance(0f);
                eq.setItemInMainHandDropChance(0f);
            }
            h.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 2400, 1, false, false));
        });
        w.playSound(spot, Sound.ENTITY_WARDEN_AMBIENT, 0.85f, 1.35f);
        return mob;
    }

    public LivingEntity spawnWeepingShadeMob(Location near) {
        World w = near.getWorld();
        if (w == null) return null;
        Location spot = findHorrorFloorNear(near, 10.0, 16.0);
        if (spot == null) return null;

        Skeleton shade = w.spawn(spot, Skeleton.class, sk -> {
            sk.customName(plugin.color("&5&l☠ WEEPING SHADE"));
            sk.setCustomNameVisible(true);
            sk.getPersistentDataContainer().set(weepingShadeKey, PersistentDataType.BYTE, (byte) 1);
            var hp = sk.getAttribute(Attribute.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(50.0);
            sk.setHealth(50.0);
            EntityEquipment eq = sk.getEquipment();
            if (eq != null) {
                eq.setHelmet(new ItemStack(Material.WITHER_SKELETON_SKULL));
                eq.setChestplate(dyedLeather(Material.LEATHER_CHESTPLATE, Color.fromRGB(10, 10, 14)));
                eq.setLeggings(dyedLeather(Material.LEATHER_LEGGINGS, Color.fromRGB(10, 10, 14)));
                eq.setBoots(dyedLeather(Material.LEATHER_BOOTS, Color.fromRGB(10, 10, 14)));
                eq.setItemInMainHand(new ItemStack(Material.STONE_SWORD));
                eq.setHelmetDropChance(0f);
                eq.setItemInMainHandDropChance(0f);
            }
        });

        // Weeping-Angel Freeze AI: freezes with crimson eyes when watched, surges terrifyingly fast when unseen!
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!shade.isValid() || shade.isDead() || ticks >= 900) {
                    cancel();
                    return;
                }
                Player target = null;
                double bestD2 = 900.0;
                for (Player p : w.getPlayers()) {
                    if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) continue;
                    double d2 = p.getLocation().distanceSquared(shade.getLocation());
                    if (d2 < bestD2) {
                        bestD2 = d2;
                        target = p;
                    }
                }
                if (target != null && !plugin.isProtectedSpawn(target.getLocation())) {
                    Vector toMob = shade.getEyeLocation().toVector().subtract(target.getEyeLocation().toVector()).normalize();
                    double dot = toMob.dot(target.getEyeLocation().getDirection().normalize());
                    if (dot > 0.65) {
                        shade.setAI(false);
                        w.spawnParticle(Particle.SMOKE, shade.getLocation().add(0, 1.5, 0), 2, 0.25, 0.4, 0.25, 0.01);
                    } else {
                        shade.setAI(true);
                        shade.setTarget(target);
                        shade.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 15, 2, false, false));
                    }
                }
                ticks += 4;
            }
        }.runTaskTimer(plugin, 4L, 4L);

        w.playSound(spot, Sound.ENTITY_ENDERMAN_STARE, 0.9f, 0.6f);
        return shade;
    }

    public LivingEntity spawnFleshHarvesterMob(Location near) {
        World w = near.getWorld();
        if (w == null) return null;
        Location spot = findHorrorFloorNear(near, 10.0, 16.0);
        if (spot == null) return null;

        WitherSkeleton harvester = w.spawn(spot, WitherSkeleton.class, ws -> {
            ws.customName(plugin.color("&4&l☠ FLESH HARVESTER"));
            ws.setCustomNameVisible(true);
            ws.getPersistentDataContainer().set(fleshHarvesterKey, PersistentDataType.BYTE, (byte) 1);
            var hp = ws.getAttribute(Attribute.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(85.0);
            ws.setHealth(85.0);
            var atk = ws.getAttribute(Attribute.ATTACK_DAMAGE);
            if (atk != null) atk.setBaseValue(10.0);
            var scale = ws.getAttribute(Attribute.SCALE);
            if (scale != null) scale.setBaseValue(1.32);
            EntityEquipment eq = ws.getEquipment();
            if (eq != null) {
                eq.setHelmet(new ItemStack(Material.CARVED_PUMPKIN));
                eq.setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
                eq.setItemInMainHand(new ItemStack(Material.NETHERITE_AXE));
                eq.setHelmetDropChance(0f);
                eq.setChestplateDropChance(0f);
                eq.setItemInMainHandDropChance(0f);
            }
            ws.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 2400, 0, false, false));
        });
        w.playSound(spot, Sound.ENTITY_WARDEN_ROAR, 0.95f, 0.7f);
        w.spawnParticle(Particle.CRIMSON_SPORE, spot.clone().add(0, 1.5, 0), 30, 0.8, 1.0, 0.8, 0.05);
        return harvester;
    }

    private ItemStack dyedLeather(Material mat, Color color) {
        ItemStack stack = new ItemStack(mat);
        if (stack.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(color);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public void triggerJumpscare(Player player) {
        triggerMegaJumpscare(player, false);
    }

    public void triggerMegaJumpscare(Player player, boolean zeroSanityBoss) {
        World w = player.getWorld();
        Location eye = player.getEyeLocation();
        Location front = eye.clone().add(eye.getDirection().multiply(1.35));

        player.playSound(player.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.25f, 0.5f);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_SCREAM, 1.25f, 0.55f);
        player.playSound(player.getLocation(), Sound.ENTITY_CREAKING_ACTIVATE, 1.2f, 0.65f);
        if (zeroSanityBoss) {
            player.playSound(player.getLocation(), Sound.ENTITY_WARDEN_ROAR, 1.15f, 0.6f);
        }
        w.spawnParticle(Particle.ELDER_GUARDIAN, front, 1);
        w.spawnParticle(Particle.DUST, front, 28, 0.55, 0.55, 0.55, new Particle.DustOptions(Color.fromRGB(185, 0, 15), 1.8f));

        String titleText = zeroSanityBoss ? "&4&lHEROBRINE IS HERE" : JUMPSCARE_TITLES[random.nextInt(JUMPSCARE_TITLES.length)];
        String subText = zeroSanityBoss ? "&c&oYour sanity hit 0%... nowhere left to hide!" : "&8&oGet back into the light!";
        player.showTitle(Title.title(
                plugin.color(titleText),
                plugin.color(subText),
                Title.Times.times(Duration.ofMillis(40), Duration.ofMillis(1100), Duration.ofMillis(350))
        ));

        // 3D Face-in-Your-Camera Nightmare Skull + Glowing Eyes that shakes directly in front of player!
        BlockDisplay faceMask = spawnPart(front, zeroSanityBoss ? Material.SEA_LANTERN : Material.CREAKING_HEART,
                new Vector3f(-0.42f, -0.42f, -0.42f), new Vector3f(0.84f, 0.84f, 0.84f), 0f);
        BlockDisplay leftEye = spawnPart(front, Material.REDSTONE_BLOCK,
                new Vector3f(-0.28f, 0.08f, -0.46f), new Vector3f(0.18f, 0.14f, 0.12f), 0f);
        BlockDisplay rightEye = spawnPart(front, Material.REDSTONE_BLOCK,
                new Vector3f(0.10f, 0.08f, -0.46f), new Vector3f(0.18f, 0.14f, 0.12f), 0f);

        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (!player.isOnline() || !plugin.isEnabledWorld(player.getWorld()) || tick >= (zeroSanityBoss ? 26 : 18)) {
                    for (BlockDisplay d : List.of(faceMask, leftEye, rightEye)) {
                        tempDisplays.remove(d.getUniqueId());
                        if (d.isValid()) d.remove();
                    }
                    cancel();
                    return;
                }
                if (tick % 5 == 0) {
                    player.addPotionEffect(new PotionEffect(
                            (tick % 10 == 0) ? PotionEffectType.BLINDNESS : PotionEffectType.DARKNESS,
                            18, 0, true, false, false));
                }
                Location curEye = player.getEyeLocation();
                double jitter = (tick % 2 == 0 ? 0.06 : -0.06);
                Location pinned = curEye.clone().add(curEye.getDirection().multiply(1.12)).add(jitter, jitter * 0.5, -jitter);
                float yaw = (float) Math.toRadians(-curEye.getYaw());
                float pulse = 0.85f + 0.35f * (float) Math.sin(tick * 0.7);
                if (faceMask.isValid()) {
                    faceMask.teleport(pinned);
                    faceMask.setTransformation(new Transformation(
                            new Vector3f(-0.42f * pulse, -0.42f * pulse, -0.42f * pulse),
                            new AxisAngle4f(yaw, 0f, 1f, 0f),
                            new Vector3f(0.84f * pulse, 0.84f * pulse, 0.84f * pulse),
                            new AxisAngle4f()
                    ));
                }
                if (leftEye.isValid()) {
                    leftEye.teleport(pinned);
                    leftEye.setTransformation(new Transformation(
                            new Vector3f(-0.28f * pulse, 0.06f, -0.45f * pulse),
                            new AxisAngle4f(yaw, 0f, 1f, 0f),
                            new Vector3f(0.18f * pulse, 0.14f * pulse, 0.12f),
                            new AxisAngle4f()
                    ));
                }
                if (rightEye.isValid()) {
                    rightEye.teleport(pinned);
                    rightEye.setTransformation(new Transformation(
                            new Vector3f(0.10f * pulse, 0.06f, -0.45f * pulse),
                            new AxisAngle4f(yaw, 0f, 1f, 0f),
                            new Vector3f(0.18f * pulse, 0.14f * pulse, 0.12f),
                            new AxisAngle4f()
                    ));
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /**
     * Spawns a tall 3D Shadow Stalker BlockDisplay apparition behind the player
     * with glowing crimson eyes that shrieks and dissolves into smoke when looked at!
     */
    public void spawn3DWatcherApparition(Player victim) {
        Vector flatDir = victim.getLocation().getDirection().setY(0);
        if (flatDir.lengthSquared() < 0.01) flatDir = new Vector(0, 0, 1);
        flatDir.normalize();
        Location spawnLoc = victim.getLocation().clone().subtract(flatDir.multiply(7.5));
        World w = victim.getWorld();
        if (w.getEnvironment() == World.Environment.NETHER) {
            spawnLoc.setY(victim.getLocation().getY());
        } else {
            int groundY = w.getHighestBlockYAt(spawnLoc);
            if (Math.abs(groundY - victim.getLocation().getBlockY()) <= 5) {
                spawnLoc.setY(groundY + 1.0);
            } else {
                spawnLoc.setY(victim.getLocation().getY());
            }
        }
        if (plugin.isProtectedSpawn(spawnLoc)) return;

        float yawRad = (float) Math.toRadians(-victim.getLocation().getYaw());
        BlockDisplay body = spawnPart(spawnLoc.clone().add(0, 1.05, 0), Material.BLACK_CONCRETE,
                new Vector3f(-0.35f, -1.05f, -0.22f), new Vector3f(0.7f, 2.1f, 0.44f), yawRad);
        BlockDisplay head = spawnPart(spawnLoc.clone().add(0, 2.38, 0), Material.OBSIDIAN,
                new Vector3f(-0.28f, -0.28f, -0.28f), new Vector3f(0.56f, 0.56f, 0.56f), yawRad);
        BlockDisplay eyes = spawnPart(spawnLoc.clone().add(0, 2.42, 0), Material.REDSTONE_BLOCK,
                new Vector3f(-0.22f, -0.06f, 0.25f), new Vector3f(0.44f, 0.11f, 0.08f), yawRad);

        victim.playSound(spawnLoc, Sound.ENTITY_ENDERMAN_STARE, 0.85f, 0.55f);

        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!victim.isOnline() || !plugin.isEnabledWorld(victim.getWorld()) || ticks >= 100) {
                    despawn();
                    cancel();
                    return;
                }
                Vector toApparition = spawnLoc.clone().add(0, 2.2, 0).toVector()
                        .subtract(victim.getEyeLocation().toVector());
                double dist = toApparition.length();
                double dot = dist > 0.1 ? toApparition.normalize().dot(victim.getEyeLocation().getDirection()) : 1.0;

                if (ticks > 8 && dot > 0.86) {
                    victim.playSound(spawnLoc, Sound.ENTITY_ENDERMAN_SCREAM, 1.05f, 0.6f);
                    w.spawnParticle(Particle.LARGE_SMOKE, spawnLoc.clone().add(0, 1.5, 0), 30, 0.4, 0.9, 0.4, 0.05);
                    w.spawnParticle(Particle.SOUL, spawnLoc.clone().add(0, 1.5, 0), 18, 0.3, 0.8, 0.3, 0.05);
                    victim.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 45, 0, true, false, false));
                    despawn();
                    cancel();
                    return;
                }
                w.spawnParticle(Particle.SMOKE, spawnLoc.clone().add(0, 1.2, 0), 3, 0.3, 0.6, 0.3, 0.01);
                ticks += 4;
            }

            private void despawn() {
                for (BlockDisplay d : List.of(body, head, eyes)) {
                    tempDisplays.remove(d.getUniqueId());
                    if (d.isValid()) d.remove();
                }
            }
        }.runTaskTimer(plugin, 2L, 4L);
    }

    private BlockDisplay spawnPart(Location loc, Material mat, Vector3f offset, Vector3f scale, float yawRad) {
        BlockDisplay bd = loc.getWorld().spawn(new Location(loc.getWorld(), loc.getX(), loc.getY(), loc.getZ(), 0f, 0f),
                BlockDisplay.class, d -> {
                    d.setBlock(mat.createBlockData());
                    d.setBrightness(new Display.Brightness(15, 15));
                    d.setTransformation(new Transformation(offset, new AxisAngle4f(yawRad, 0f, 1f, 0f), scale, new AxisAngle4f()));
                });
        tempDisplays.add(bd.getUniqueId());
        return bd;
    }

    public LivingEntity spawnShadowStalkerMob(Location near) {
        World w = near.getWorld();
        if (w == null) return null;
        Location spot = findHorrorFloorNear(near, 10.0, 16.0);
        if (spot == null) return null;

        Enderman stalker = w.spawn(spot, Enderman.class, em -> {
            em.customName(plugin.color("&4&l☠ SHADOW STALKER"));
            em.setCustomNameVisible(true);
            em.getPersistentDataContainer().set(stalkerMobKey, PersistentDataType.BYTE, (byte) 1);
            em.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 1200, 1, false, false));
            em.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 1200, 0, false, false));
        });
        if (random.nextBoolean()) {
            w.spawn(spot.clone().add(0, 6, 0), Phantom.class, ph -> {
                ph.customName(plugin.color("&c&lNIGHTMARE SCREAMER"));
                ph.setCustomNameVisible(true);
            });
        }
        return stalker;
    }

    public void startBloodMoon(int seconds) {
        bloodMoonActive = true;
        bloodMoonEndsAt = System.currentTimeMillis() + (seconds * 1000L);
        nextAutoBloodMoonAt = bloodMoonEndsAt + (plugin.getConfig().getLong("blood-moon-interval-seconds", 480L) * 1000L);

        World horror = Bukkit.getWorld("horror_smp");
        if (horror != null) {
            horror.setTime(18000L);
            horror.setStorm(true);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.isEnabledWorld(p.getWorld())) continue;
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.85f, 0.6f);
            p.showTitle(Title.title(
                    plugin.color("&4&l☠ BLOOD MOON RISING ☠"),
                    plugin.color("&cShadow Stalkers, Skinwalkers & Creakings hunt in the dark!"),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2600), Duration.ofMillis(700))
            ));
        }
    }

    private void endBloodMoon() {
        bloodMoonActive = false;
        World horror = Bukkit.getWorld("horror_smp");
        if (horror != null) horror.setStorm(false);

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.isEnabledWorld(p.getWorld())) continue;
            HorrorPlayerData d = plugin.getDataManager().getOrCreate(p.getUniqueId());
            d.setBloodMoonsSurvived(d.getBloodMoonsSurvived() + 1);
            d.addTokens(20);
            if (d.getQuestStage() % 3 == 2) {
                advanceQuest(p, d, 1);
            }
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.0f);
            plugin.sendPrefixed(p, "&aThe Blood Moon fades... &d+20 Cursed Tokens &7awarded for surviving!");
        }
    }

    public void triggerSuddenNight() {
        nextAutoBloodMoonAt = System.currentTimeMillis() + (plugin.getConfig().getLong("blood-moon-interval-seconds", 480L) * 1000L);
        World horror = Bukkit.getWorld("horror_smp");
        if (horror != null) {
            horror.setTime(18000L);
            horror.setStorm(true);
            horror.setThundering(true);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.isEnabledWorld(p.getWorld())) continue;
            p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.9f, 0.55f);
            p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, true, false, false));
            p.showTitle(Title.title(
                    plugin.color("&5&l☾ SUDDEN NIGHT ☽"),
                    plugin.color("&7Darkness swallowed the world... stay near light!"),
                    Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(2400), Duration.ofMillis(600))
            ));
            if (!plugin.isProtectedSpawn(p.getLocation())) {
                spawnRandomHorrorMob(p.getLocation());
            }
        }
    }

    public void startNightmareNight(int seconds) {
        nightmareNightActive = true;
        nightmareNightEndsAt = System.currentTimeMillis() + (seconds * 1000L);
        nextAutoBloodMoonAt = nightmareNightEndsAt + (plugin.getConfig().getLong("blood-moon-interval-seconds", 480L) * 1000L);

        World horror = Bukkit.getWorld("horror_smp");
        if (horror != null) {
            horror.setTime(18000L);
            horror.setStorm(true);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.isEnabledWorld(p.getWorld())) continue;
            p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 0.85f, 0.55f);
            p.showTitle(Title.title(
                    plugin.color("&5&l☠ NIGHTMARE NIGHT ☠"),
                    plugin.color("&dPitch-black terror descends — survive for bonus Tokens!"),
                    Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(2600), Duration.ofMillis(650))
            ));
        }
    }

    private void endNightmareNight() {
        nightmareNightActive = false;
        World horror = Bukkit.getWorld("horror_smp");
        if (horror != null) {
            horror.setStorm(false);
            horror.setThundering(false);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.isEnabledWorld(p.getWorld())) continue;
            HorrorPlayerData d = plugin.getDataManager().getOrCreate(p.getUniqueId());
            d.addTokens(25);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.05f);
            plugin.sendPrefixed(p, "&dThe Nightmare recedes... &f+25 Cursed Tokens &7awarded!");
        }
    }

    public void advanceQuest(Player player, HorrorPlayerData data, int amount) {
        data.setQuestProgress(data.getQuestProgress() + amount);
        if (data.getQuestProgress() >= data.getQuestTarget()) {
            int reward = data.getQuestReward();
            data.addTokens(reward);
            data.setQuestStage(data.getQuestStage() + 1);
            data.setQuestProgress(0);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.15f);
            plugin.sendPrefixed(player, "&a&lHORROR QUEST COMPLETE! &d+" + reward + " Cursed Tokens!");
        }
    }

    public boolean castWhispersTome(Player player) {
        long now = System.currentTimeMillis();
        long until = tomeCooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (now < until) {
            plugin.sendPrefixed(player, "&5Tome of Whispers &crecharging: &f" + String.format("%.1fs", (until - now) / 1000.0));
            return false;
        }
        tomeCooldowns.put(player.getUniqueId(), now + 16_000L);
        Location center = player.getLocation().clone();
        World w = player.getWorld();
        w.playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.95f, 0.65f);

        BlockDisplay vortex = spawnPart(center.clone().add(0, 1.4, 0), Material.CRYING_OBSIDIAN,
                new Vector3f(-1.2f, -0.1f, -1.2f), new Vector3f(2.4f, 0.2f, 2.4f), 0f);
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks >= 24 || !player.isOnline()) {
                    tempDisplays.remove(vortex.getUniqueId());
                    if (vortex.isValid()) vortex.remove();
                    cancel();
                    return;
                }
                if (vortex.isValid()) {
                    vortex.setTransformation(new Transformation(
                            new Vector3f(-1.2f, -0.1f, -1.2f),
                            new AxisAngle4f(ticks * 0.4f, 0f, 1f, 0f),
                            new Vector3f(2.4f, 0.2f, 2.4f),
                            new AxisAngle4f()
                    ));
                }
                w.spawnParticle(Particle.SOUL, center.clone().add(0, 1.0, 0), 16, 2.2, 0.8, 2.2, 0.04);
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);

        int hits = 0;
        for (Entity e : w.getNearbyEntities(center, 7.5, 4.5, 7.5)) {
            if (e instanceof LivingEntity le && !le.getUniqueId().equals(player.getUniqueId())) {
                if (le instanceof Player vic && !w.getPVP()) continue;
                le.damage(7.0, player);
                le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 100, 1));
                le.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0));
                Vector push = le.getLocation().toVector().subtract(center.toVector()).normalize().multiply(1.1);
                push.setY(0.45);
                le.setVelocity(push);
                hits++;
            }
        }
        plugin.sendPrefixed(player, "&5&lTOME OF WHISPERS! &7Screaming shadow pulse struck &f" + hits + " &7enemies!");
        return true;
    }

    public boolean buildHauntedObelisk(Player player) {
        Location base = player.getLocation().getBlock().getLocation();
        if (plugin.isProtectedSpawn(base)) {
            plugin.sendPrefixed(player, "&cCannot raise a Haunted Obelisk inside Safe Sanctum!");
            return false;
        }
        HorrorPlayerData d = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (d.getCursedTokens() < 25) {
            plugin.sendPrefixed(player, "&cYou need &d25 Cursed Tokens &cto summon a Haunted Obelisk!");
            return false;
        }
        d.addTokens(-25);
        Location anchor = findHorrorFloorNear(base, 2.5, 4.5);
        if (anchor == null) anchor = base.clone().add(3, 0, 0);
        World w = anchor.getWorld();
        int y = anchor.getBlockY();
        int ax = anchor.getBlockX(), az = anchor.getBlockZ();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                w.getBlockAt(ax + dx, y - 1, az + dz).setType(Material.POLISHED_BLACKSTONE_BRICKS);
            }
        }
        for (int dy = 0; dy < 5; dy++) {
            w.getBlockAt(ax, y + dy, az).setType(dy % 2 == 0 ? Material.CRYING_OBSIDIAN : Material.OBSIDIAN);
        }
        w.getBlockAt(ax, y + 5, az).setType(Material.SOUL_LANTERN);
        Block chestBlock = w.getBlockAt(ax + 1, y, az);
        chestBlock.setType(Material.CHEST);
        if (chestBlock.getState() instanceof Chest chest) {
            chest.getInventory().addItem(plugin.getItemManager().createRelic(HorrorItemManager.RelicType.SANITY_ELIXIR));
            chest.getInventory().addItem(new ItemStack(Material.DIAMOND, 3));
            chest.getInventory().addItem(new ItemStack(Material.GOLDEN_APPLE, 2));
        }
        w.strikeLightningEffect(new Location(w, ax + 0.5, y + 5, az + 0.5));
        w.playSound(anchor, Sound.ENTITY_WITHER_SPAWN, 0.9f, 0.7f);
        spawnRandomHorrorMob(anchor);
        plugin.sendPrefixed(player, "&4&l☠ HAUNTED OBELISK RAISED! &7Loot the cursed chest & defend against the horrors!");
        return true;
    }
}
