package gg.cybercraft.horrorsmp.service;

import gg.cybercraft.horrorsmp.HorrorSmpPlugin;
import gg.cybercraft.horrorsmp.data.HorrorPlayerData;
import gg.cybercraft.horrorsmp.item.HorrorItemManager;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Creaking;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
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
            "&4&o...keep moving. It hates when you stand still."
    };

    private static final String[] MYSTIC_EVENTS = {
            "WHISPER", "DOOR_CREAK", "HEARTBEAT", "STATIC", "CHILD_LAUGH", "SCREAMER"
    };

    private static final String[] HEROBRINE_APPARITIONS = {
            "stare", "weeping", "flash", "chase", "sky", "stalk"
    };

    private final HorrorSmpPlugin plugin;
    private final Random random = new Random();
    private final Map<UUID, BossBar> sanityBars = new ConcurrentHashMap<>();
    private final Map<UUID, Long> tomeCooldowns = new ConcurrentHashMap<>();
    private final Set<UUID> tempDisplays = ConcurrentHashMap.newKeySet();
    private final NamespacedKey stalkerMobKey;
    private final NamespacedKey paleStalkerKey;

    private boolean bloodMoonActive = false;
    private boolean nightmareNightActive = false;
    private long bloodMoonEndsAt = 0L;
    private long nightmareNightEndsAt = 0L;
    private long nextAutoBloodMoonAt = System.currentTimeMillis() + 360_000L;

    public HorrorEngine(HorrorSmpPlugin plugin) {
        this.plugin = plugin;
        this.stalkerMobKey = new NamespacedKey(plugin, "shadow_stalker_mob");
        this.paleStalkerKey = new NamespacedKey(plugin, "pale_stalker_mob");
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
            if ("horror_smp".equals(loc.getWorld().getName()) && random.nextInt(4) == 0) {
                loc.getWorld().spawnParticle(Particle.PALE_OAK_LEAVES, loc.clone().add(0, 3.2, 0), 3, 4.5, 1.4, 4.5, 0.01);
            }
        } else if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
            double delta = 0.0;
            int light = loc.getBlock().getLightLevel();
            if (light <= 5) delta -= 1.3;
            else if (light >= 11) delta += 0.9;

            if (loc.getY() < 42.0) delta -= 0.6;
            if (isBloodMoonActive()) delta -= 1.0;
            if (isNightmareNightActive()) delta -= 1.4;
            if (data.getIdleMillis() > 14_000L) delta -= 1.1; // stillness dread
            if (holdingLantern) delta += 2.1;
            if (wearingMask) delta += 0.7;

            data.addSanity(delta);

            // Pale Oak Garden ambient particles & Creaking whispers in the dark
            if ("horror_smp".equals(loc.getWorld().getName()) && random.nextInt(3) == 0) {
                loc.getWorld().spawnParticle(Particle.PALE_OAK_LEAVES, loc.clone().add(0, 2.8, 0), 4, 4.0, 1.5, 4.0, 0.01);
                if (data.getSanity() < 60.0) {
                    loc.getWorld().spawnParticle(Particle.SCULK_SOUL, loc.clone().add(0, 0.6, 0), 2, 2.5, 0.6, 2.5, 0.01);
                }
            }

            // Dynamic atmospheric horrors based on Sanity level
            double san = data.getSanity();
            if (isBloodMoonActive() || isNightmareNightActive()) {
                Color dustCol = isNightmareNightActive() ? Color.fromRGB(70, 0, 110) : Color.fromRGB(160, 10, 25);
                player.getWorld().spawnParticle(Particle.DUST, loc.clone().add(0, 1.4, 0), 10, 4.0, 2.0, 4.0,
                        new Particle.DustOptions(dustCol, 1.4f));
                if (isNightmareNightActive() && random.nextInt(14) == 0) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 45, 0, true, false, false));
                    player.playSound(loc, Sound.AMBIENT_CAVE, 0.9f, 0.5f);
                }
                if (random.nextInt(18) == 0) {
                    if (random.nextBoolean()) {
                        spawnWildCreaking(loc);
                    } else {
                        spawnShadowStalkerMob(loc);
                    }
                }
            }

            if (san < 70.0 && random.nextInt(26) == 0) {
                triggerPsychologicalCue(player, san);
            }
            if (san < 50.0 && random.nextInt(34) == 0) {
                spawnWildCreaking(loc);
            }
            if (san < 45.0 && random.nextInt(28) == 0) {
                spawn3DWatcherApparition(player);
            }
            if (san < 25.0) {
                if (random.nextInt(12) == 0) {
                    player.playSound(loc, Sound.ENTITY_WARDEN_HEARTBEAT, 0.9f, 0.9f);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 65, 0, true, false, false));
                }
                if (random.nextInt(32) == 0) {
                    triggerJumpscare(player);
                }
            }
        }

        updateSanityHud(player, data);
    }

    private void updateSanityHud(Player player, HorrorPlayerData data) {
        double san = data.getSanity();
        BossBar.Color color = san >= 65.0 ? BossBar.Color.GREEN
                : (san >= 35.0 ? BossBar.Color.YELLOW : BossBar.Color.RED);
        if (isBloodMoonActive() || isNightmareNightActive()) color = BossBar.Color.PURPLE;

        BossBar bar = sanityBars.computeIfAbsent(player.getUniqueId(),
                id -> BossBar.bossBar(plugin.color("&4&l☠ HORROR SMP"), 1.0f, BossBar.Color.RED, BossBar.Overlay.PROGRESS));
        String status = isNightmareNightActive() ? "&5&lNIGHTMARE NIGHT"
                : (isBloodMoonActive() ? "&4&lBLOOD MOON"
                : (san >= 65.0 ? "&aLUCID" : (san >= 35.0 ? "&eUNEASY" : "&c&lTERRIFIED")));
        bar.name(plugin.color("&4&l☠ SANITY: &f" + String.format("%.0f%%", san)
                + " &8[" + status + "&8] &8| &5Tokens: &d" + data.getCursedTokens()
                + " &8| &7/horror"));
        bar.color(color);
        bar.progress((float) Math.max(0.0, Math.min(1.0, san / 100.0)));
        player.showBossBar(bar);

        player.sendActionBar(plugin.color("&4&l☠ &cSanity: &f" + String.format("%.0f%%", san)
                + " &8| &5Cursed Tokens: &d" + data.getCursedTokens()
                + " &8| &7Quest: &e" + data.getQuestProgress() + "/" + data.getQuestTarget()
                + " &8| &b/horror"));
    }

    private void triggerPsychologicalCue(Player player, double sanity) {
        int roll = random.nextInt(5);
        Location behind = player.getLocation().clone()
                .subtract(player.getLocation().getDirection().setY(0).normalize().multiply(2.8));
        if (roll == 0) {
            String msg = WHISPERS[random.nextInt(WHISPERS.length)].replace("%player%", player.getName());
            player.sendMessage(plugin.color(msg));
            player.playSound(behind, Sound.BLOCK_CREAKING_HEART_IDLE, 0.85f, 0.65f);
        } else if (roll == 1) {
            player.playSound(behind, Sound.ENTITY_CREAKING_TWITCH, 0.9f, 0.7f);
            player.playSound(behind, Sound.BLOCK_EYEBLOSSOM_OPEN_LONG, 0.75f, 0.75f);
        } else if (roll == 2) {
            if (Bukkit.getPluginManager().isPluginEnabled("MysticHorror")) {
                String ev = MYSTIC_EVENTS[random.nextInt(MYSTIC_EVENTS.length)];
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mh trigger local " + player.getName() + " " + ev);
            } else {
                player.playSound(behind, Sound.ENTITY_PHANTOM_SWOOP, 0.7f, 0.6f);
            }
        } else if (roll == 3 && Bukkit.getPluginManager().isPluginEnabled("Herobrine")
                && !plugin.isProtectedSpawn(player.getLocation())) {
            triggerHerobrineEncounter(player, null);
        } else if (sanity < 50.0) {
            player.playSound(behind, Sound.ENTITY_WARDEN_ROAR, 0.45f, 0.65f);
        }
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

    public LivingEntity spawnWildCreaking(Location near) {
        World w = near.getWorld();
        if (w == null) return null;
        double ang = random.nextDouble() * Math.PI * 2.0;
        Location spot = near.clone().add(Math.cos(ang) * 14.0, 0, Math.sin(ang) * 14.0);
        spot.setY(w.getHighestBlockYAt(spot) + 1.0);
        if (plugin.isProtectedSpawn(spot)) return null;

        Creaking creaking = w.spawn(spot, Creaking.class, c -> {
            c.customName(plugin.color("&4&l☠ PALE STALKER"));
            c.setCustomNameVisible(true);
            c.getPersistentDataContainer().set(paleStalkerKey, PersistentDataType.BYTE, (byte) 1);
            c.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 1200, 0, false, false));
        });
        w.playSound(spot, Sound.ENTITY_CREAKING_SPAWN, 0.9f, 0.7f);
        w.spawnParticle(Particle.PALE_OAK_LEAVES, spot.clone().add(0, 1.5, 0), 20, 0.6, 0.8, 0.6, 0.04);
        return creaking;
    }

    public void triggerJumpscare(Player player) {
        Location front = player.getEyeLocation().clone().add(player.getEyeLocation().getDirection().multiply(1.8));
        player.playSound(player.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.9f, 0.55f);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_SCREAM, 0.8f, 0.6f);
        player.getWorld().spawnParticle(Particle.ELDER_GUARDIAN, front, 1);
        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0, true, false, false));
        player.showTitle(Title.title(
                plugin.color("&4&lIT SEES YOU"),
                plugin.color("&8&oRun into the light..."),
                Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(900), Duration.ofMillis(350))
        ));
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
        int groundY = w.getHighestBlockYAt(spawnLoc);
        if (Math.abs(groundY - victim.getLocation().getBlockY()) <= 5) {
            spawnLoc.setY(groundY + 1.0);
        } else {
            spawnLoc.setY(victim.getLocation().getY());
        }
        if (plugin.isProtectedSpawn(spawnLoc)) return;

        float yawRad = (float) Math.toRadians(-victim.getLocation().getYaw());
        BlockDisplay body = spawnPart(spawnLoc.clone().add(0, 1.05, 0), Material.BLACK_CONCRETE,
                new Vector3f(-0.35f, -1.05f, -0.22f), new Vector3f(0.7f, 2.1f, 0.44f), yawRad);
        BlockDisplay head = spawnPart(spawnLoc.clone().add(0, 2.38, 0), Material.OBSIDIAN,
                new Vector3f(-0.28f, -0.28f, -0.28f), new Vector3f(0.56f, 0.56f, 0.56f), yawRad);
        BlockDisplay eyes = spawnPart(spawnLoc.clone().add(0, 2.42, 0), Material.REDSTONE_BLOCK,
                new Vector3f(-0.22f, -0.06f, 0.25f), new Vector3f(0.44f, 0.11f, 0.08f), yawRad);

        victim.playSound(spawnLoc, Sound.ENTITY_ENDERMAN_STARE, 0.7f, 0.55f);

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
                    // Player spotted the apparition — shriek + dissolve!
                    victim.playSound(spawnLoc, Sound.ENTITY_ENDERMAN_SCREAM, 0.9f, 0.6f);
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
        double ang = random.nextDouble() * Math.PI * 2.0;
        Location spot = near.clone().add(Math.cos(ang) * 14.0, 0, Math.sin(ang) * 14.0);
        spot.setY(w.getHighestBlockYAt(spot) + 1.0);
        if (plugin.isProtectedSpawn(spot)) return null;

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
                    plugin.color("&cShadow Stalkers & Phantoms hunt in the dark!"),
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
                    plugin.color("&7Darkness swallowed the sun... stay near light!"),
                    Title.Times.times(Duration.ofMillis(250), Duration.ofMillis(2400), Duration.ofMillis(600))
            ));
            if (!plugin.isProtectedSpawn(p.getLocation())) {
                spawnShadowStalkerMob(p.getLocation());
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
        Location anchor = base.clone().add(3, 0, 0);
        World w = anchor.getWorld();
        int y = w.getHighestBlockYAt(anchor) + 1;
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
        spawnShadowStalkerMob(anchor);
        plugin.sendPrefixed(player, "&4&l☠ HAUNTED OBELISK RAISED! &7Loot the cursed chest & defend against the Stalker!");
        return true;
    }
}
