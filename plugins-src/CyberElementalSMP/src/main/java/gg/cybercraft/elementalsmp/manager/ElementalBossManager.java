package gg.cybercraft.elementalsmp.manager;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Drowned;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Random;
import java.util.UUID;

public final class ElementalBossManager {

    public enum BossType {
        TITAN("&6&l★ ELEMENTAL TITAN ★", "&6&l★ ELEMENTAL TITAN", BossBar.Color.YELLOW, 280.0),
        LEVIATHAN("&b&l★ ABYSSAL LEVIATHAN ★", "&b&l★ ABYSSAL LEVIATHAN", BossBar.Color.BLUE, 300.0);

        private final String entityName;
        private final String barPrefix;
        private final BossBar.Color barColor;
        private final double maxHealth;

        BossType(String entityName, String barPrefix, BossBar.Color barColor, double maxHealth) {
            this.entityName = entityName;
            this.barPrefix = barPrefix;
            this.barColor = barColor;
            this.maxHealth = maxHealth;
        }

        public String getEntityName() { return entityName; }
        public String getBarPrefix() { return barPrefix; }
        public BossBar.Color getBarColor() { return barColor; }
        public double getMaxHealth() { return maxHealth; }
    }

    private final ElementalSmpPlugin plugin;
    private final NamespacedKey bossKey;
    private final Random random = new Random();
    private UUID activeBossId;
    private BossType activeBossType = BossType.TITAN;
    private BossBar bossBar;
    private int lastPhase = 1;
    private int spawnCounter = 0;

    public ElementalBossManager(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
        this.bossKey = new NamespacedKey(plugin, "elemental_titan_boss");
    }

    public boolean isElementalBoss(Entity e) {
        return e.getPersistentDataContainer().has(bossKey, PersistentDataType.BYTE);
    }

    public String getActiveBossTitle() {
        return activeBossType != null ? activeBossType.getEntityName() : BossType.TITAN.getEntityName();
    }

    public void startScheduler() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickBoss, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            World smp = Bukkit.getWorld("elemental_smp");
            if (smp != null && !smp.getPlayers().isEmpty() && getActiveBoss() == null) {
                spawnWildernessBoss();
            }
        }, 20L * 900L, 20L * 1500L);
    }

    public LivingEntity getActiveBoss() {
        if (activeBossId == null) return null;
        Entity e = Bukkit.getEntity(activeBossId);
        if (e instanceof LivingEntity le && !le.isDead() && le.isValid()) return le;
        clearBar();
        activeBossId = null;
        return null;
    }

    public Location spawnWildernessBoss() {
        BossType type = (spawnCounter++ % 2 == 0) ? BossType.TITAN : BossType.LEVIATHAN;
        return spawnBossType(type);
    }

    public Location spawnBossType(BossType type) {
        World smp = Bukkit.getWorld("elemental_smp");
        if (smp == null) return null;
        double angle = random.nextDouble() * Math.PI * 2.0;
        double dist = 280 + random.nextDouble() * 900;
        int x = (int) Math.round(Math.cos(angle) * dist);
        int z = (int) Math.round(Math.sin(angle) * dist);
        smp.getChunkAt(x >> 4, z >> 4).load(true);
        int y = Math.max(66, smp.getHighestBlockYAt(x, z) + 1);
        Location loc = new Location(smp, x + 0.5, y, z + 0.5);

        LivingEntity boss;
        if (type == BossType.LEVIATHAN) {
            boss = smp.spawn(loc, Drowned.class, mob -> {
                mob.customName(plugin.color(type.getEntityName()));
                mob.setCustomNameVisible(true);
                var hp = mob.getAttribute(Attribute.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(type.getMaxHealth());
                mob.setHealth(type.getMaxHealth());
                var dmg = mob.getAttribute(Attribute.ATTACK_DAMAGE);
                if (dmg != null) dmg.setBaseValue(13.5);
                mob.getEquipment().setHelmet(new ItemStack(Material.SEA_LANTERN));
                mob.getEquipment().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
                mob.getEquipment().setItemInMainHand(new ItemStack(Material.TRIDENT));
                mob.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 1200, 1));
                mob.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 20 * 1200, 0));
                mob.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 20 * 1200, 0));
                mob.setRemoveWhenFarAway(false);
                mob.getPersistentDataContainer().set(bossKey, PersistentDataType.BYTE, (byte) 1);
            });
        } else {
            boss = smp.spawn(loc, WitherSkeleton.class, mob -> {
                mob.customName(plugin.color(type.getEntityName()));
                mob.setCustomNameVisible(true);
                var hp = mob.getAttribute(Attribute.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(type.getMaxHealth());
                mob.setHealth(type.getMaxHealth());
                var dmg = mob.getAttribute(Attribute.ATTACK_DAMAGE);
                if (dmg != null) dmg.setBaseValue(13.0);
                mob.getEquipment().setHelmet(new ItemStack(Material.NETHERITE_HELMET));
                mob.getEquipment().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
                mob.getEquipment().setItemInMainHand(new ItemStack(Material.NETHERITE_AXE));
                mob.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 1200, 1));
                mob.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 20 * 1200, 0));
                mob.setRemoveWhenFarAway(false);
                mob.getPersistentDataContainer().set(bossKey, PersistentDataType.BYTE, (byte) 1);
            });
        }

        this.activeBossId = boss.getUniqueId();
        this.activeBossType = type;
        this.lastPhase = 1;
        this.bossBar = BossBar.bossBar(
                plugin.color(type.getBarPrefix() + " &8[Phase 1] (&e" + x + ", " + y + ", " + z + "&8)"),
                1.0f, type.getBarColor(), BossBar.Overlay.NOTCHED_12);

        var msg = plugin.color(type.getEntityName() + " &fspawned at &e"
                + x + ", " + y + ", " + z + " &fin Elemental SMP! Drops &62x Cores + Awakening Core + Mythic Weapon&f!");
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (plugin.isEnabledWorld(p.getWorld()) || p.hasPermission("cybercraft.staff")) p.sendMessage(msg);
        }
        return loc;
    }

    private void tickBoss() {
        LivingEntity boss = getActiveBoss();
        if (boss == null || bossBar == null) return;
        BossType type = activeBossType != null ? activeBossType : BossType.TITAN;
        var maxAttr = boss.getAttribute(Attribute.MAX_HEALTH);
        double max = maxAttr != null ? maxAttr.getValue() : type.getMaxHealth();
        double frac = Math.max(0.0, Math.min(1.0, boss.getHealth() / max));
        int phase = frac > 0.66 ? 1 : (frac > 0.33 ? 2 : 3);
        if (phase != lastPhase) {
            lastPhase = phase;
            bossBar.color(phase == 3 ? BossBar.Color.RED : type.getBarColor());
            boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.4f, 0.8f);
            boss.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, boss.getLocation().add(0, 1, 0), 1);
            if (phase == 2) {
                for (int i = 0; i < 2; i++) {
                    Location mLoc = boss.getLocation().clone().add(i == 0 ? 3.5 : -3.5, 0.5, 0);
                    if (type == BossType.LEVIATHAN) {
                        boss.getWorld().spawn(mLoc, org.bukkit.entity.Guardian.class, g -> {
                            g.customName(plugin.color("&bAbyssal Herald"));
                            g.setCustomNameVisible(true);
                        });
                    } else {
                        boss.getWorld().spawn(mLoc, org.bukkit.entity.Blaze.class, b -> {
                            b.customName(plugin.color("&6Titan Ember Herald"));
                            b.setCustomNameVisible(true);
                        });
                    }
                }
            }
            if (phase == 3) {
                boss.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 1200, 1));
                boss.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 1200, 2));
            }
            for (Player near : boss.getWorld().getPlayers()) {
                if (near.getLocation().distanceSquared(boss.getLocation()) <= 64 * 64) {
                    near.sendMessage(plugin.color(type.getBarPrefix() + " &8» &cEntered Phase " + phase
                            + (type == BossType.LEVIATHAN
                            ? (phase == 3 ? " — ABYSSAL MAELSTROM!" : " — PERMAFROST SURGE (+2 Heralds)!")
                            : (phase == 3 ? " — ENRAGED TEMPEST!" : " — TECTONIC AWAKENING (+2 Heralds)!"))));
                }
            }
        }

        Location bl = boss.getLocation();
        bossBar.name(plugin.color(type.getBarPrefix() + " &8[Phase " + phase + "] (&e"
                + bl.getBlockX() + ", " + bl.getBlockY() + ", " + bl.getBlockZ() + "&8)"));
        bossBar.progress((float) frac);
        Particle aura = type == BossType.LEVIATHAN
                ? (phase == 3 ? Particle.ELECTRIC_SPARK : Particle.SNOWFLAKE)
                : (phase == 3 ? Particle.SOUL_FIRE_FLAME : Particle.FLAME);
        bl.getWorld().spawnParticle(aura, bl.clone().add(0, 1.6, 0), 14, 0.7, 0.9, 0.7, 0.03);
        double ringAng = (System.currentTimeMillis() % 4000L) / 4000.0 * Math.PI * 2.0;
        for (int i = 0; i < 6; i++) {
            double a = ringAng + (Math.PI * 2.0 * i) / 6.0;
            bl.getWorld().spawnParticle(Particle.END_ROD, bl.clone().add(Math.cos(a) * 1.9, 2.4, Math.sin(a) * 1.9), 1, 0, 0, 0, 0);
        }

        for (Player p : bl.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(bl) <= 96 * 96) p.showBossBar(bossBar);
            else p.hideBossBar(bossBar);
        }

        if (random.nextInt(phase == 3 ? 4 : 7) == 0) {
            for (Entity near : boss.getNearbyEntities(14, 7, 14)) {
                if (!(near instanceof Player target)) continue;
                if (type == BossType.LEVIATHAN) {
                    if (phase == 1) {
                        Vector dir = target.getEyeLocation().toVector().subtract(boss.getEyeLocation().toVector()).normalize().multiply(1.5);
                        boss.launchProjectile(Trident.class, dir);
                        bl.getWorld().playSound(bl, Sound.ITEM_TRIDENT_THROW, 1.2f, 0.9f);
                    } else if (phase == 2) {
                        bl.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 40, 1.4, 1.0, 1.4, 0.08);
                        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 2));
                        target.setFreezeTicks(140);
                        target.damage(5.5, boss);
                    } else {
                        bl.getWorld().strikeLightningEffect(target.getLocation());
                        bl.getWorld().spawnParticle(Particle.SPLASH, target.getLocation(), 40, 1.5, 0.8, 1.5, 0.2);
                        target.setVelocity(target.getLocation().toVector().subtract(bl.toVector()).normalize().multiply(1.3).setY(0.7));
                        target.damage(7.0, boss);
                    }
                } else {
                    if (phase == 1) {
                        bl.getWorld().strikeLightningEffect(target.getLocation());
                        target.damage(5.0, boss);
                    } else if (phase == 2) {
                        bl.getWorld().spawnParticle(Particle.BLOCK, bl, 45, 3.0, 0.4, 3.0, Material.DEEPSLATE.createBlockData());
                        bl.getWorld().playSound(bl, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.3f, 0.6f);
                        target.setVelocity(target.getLocation().toVector().subtract(bl.toVector()).normalize().multiply(1.25).setY(0.75));
                        target.damage(6.0, boss);
                    } else {
                        Vector dir = target.getEyeLocation().toVector().subtract(boss.getEyeLocation().toVector()).normalize().multiply(1.1);
                        Fireball fb = boss.launchProjectile(Fireball.class, dir);
                        fb.setYield(1.0f);
                        fb.setIsIncendiary(false);
                    }
                }
                break;
            }
        }
    }

    public void onBossDefeated(Player killer, Location loc) {
        BossType defeated = activeBossType != null ? activeBossType : BossType.TITAN;
        clearBar();
        activeBossId = null;

        List<String> weaponPool = defeated == BossType.LEVIATHAN
                ? List.of(ItemManager.ID_WEAPON_TIDAL, ItemManager.ID_WEAPON_STORM, ItemManager.ID_WEAPON_VOID)
                : List.of(ItemManager.ID_WEAPON_INFERNO, ItemManager.ID_WEAPON_TECTONIC, ItemManager.ID_WEAPON_STORM, ItemManager.ID_WEAPON_VOID);
        String chosenWeapon = weaponPool.get(random.nextInt(weaponPool.size()));
        String awakeningCore = defeated == BossType.LEVIATHAN
                ? (random.nextBoolean() ? ItemManager.ID_FROST_CORE : ItemManager.ID_STORM_CORE)
                : (random.nextBoolean() ? ItemManager.ID_NATURE_CORE : ItemManager.ID_STORM_CORE);

        loc.getWorld().dropItemNaturally(loc, plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 2));
        loc.getWorld().dropItemNaturally(loc, plugin.getItemManager().createItem(ItemManager.ID_REROLL, 1));
        loc.getWorld().dropItemNaturally(loc, plugin.getItemManager().createItem(awakeningCore, 1));
        loc.getWorld().dropItemNaturally(loc, plugin.getItemManager().createItem(chosenWeapon, 1));
        loc.getWorld().playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.4f, 1.0f);

        String who = killer != null ? killer.getName() : "Heroes";
        if (killer != null) {
            var kData = plugin.getDataManager().getOrCreate(killer.getUniqueId());
            if (kData.getAscensionPower() < 5) {
                kData.addAscensionPower(1);
                plugin.getDataManager().saveAsync();
                plugin.sendPrefixed(killer, "&d⚡ &lBOSS ASCENSION! &fPower increased to &d" + kData.getAscensionPower() + "&f/5!");
            }
        }
        Bukkit.broadcast(plugin.color(defeated.getBarPrefix() + " SLAIN! &e" + who
                + " &fdefeated the World Boss and won &62x Elemental Cores, Awakening Core & a Mythic Weapon&f!"));
    }

    public void clearBar() {
        if (bossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bossBar);
            bossBar = null;
        }
    }
}
