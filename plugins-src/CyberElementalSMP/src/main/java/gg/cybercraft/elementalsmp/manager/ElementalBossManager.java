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
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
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

    private final ElementalSmpPlugin plugin;
    private final NamespacedKey bossKey;
    private final Random random = new Random();
    private UUID activeBossId;
    private BossBar bossBar;
    private int lastPhase = 1;

    public ElementalBossManager(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
        this.bossKey = new NamespacedKey(plugin, "elemental_titan_boss");
    }

    public boolean isElementalBoss(Entity e) {
        return e.getPersistentDataContainer().has(bossKey, PersistentDataType.BYTE);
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
        World smp = Bukkit.getWorld("elemental_smp");
        if (smp == null) return null;
        double angle = random.nextDouble() * Math.PI * 2.0;
        double dist = 280 + random.nextDouble() * 900;
        int x = (int) Math.round(Math.cos(angle) * dist);
        int z = (int) Math.round(Math.sin(angle) * dist);
        smp.getChunkAt(x >> 4, z >> 4).load(true);
        int y = Math.max(66, smp.getHighestBlockYAt(x, z) + 1);
        Location loc = new Location(smp, x + 0.5, y, z + 0.5);

        WitherSkeleton boss = smp.spawn(loc, WitherSkeleton.class, mob -> {
            mob.customName(plugin.color("&6&l★ ELEMENTAL TITAN ★"));
            mob.setCustomNameVisible(true);
            var hp = mob.getAttribute(Attribute.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(280.0);
            mob.setHealth(280.0);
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

        this.activeBossId = boss.getUniqueId();
        this.lastPhase = 1;
        this.bossBar = BossBar.bossBar(
                plugin.color("&6&l★ ELEMENTAL TITAN &8[Phase 1] (&e" + x + ", " + y + ", " + z + "&8)"),
                1.0f, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_12);

        var msg = plugin.color("&6&l★ WORLD BOSS! &fThe &6Elemental Titan &fspawned at &e"
                + x + ", " + y + ", " + z + " &fin Elemental SMP! Drops &62x Cores + Mythic Weapon&f!");
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (plugin.isEnabledWorld(p.getWorld()) || p.hasPermission("cybercraft.staff")) p.sendMessage(msg);
        }
        return loc;
    }

    private void tickBoss() {
        LivingEntity boss = getActiveBoss();
        if (boss == null || bossBar == null) return;
        var maxAttr = boss.getAttribute(Attribute.MAX_HEALTH);
        double max = maxAttr != null ? maxAttr.getValue() : 280.0;
        double frac = Math.max(0.0, Math.min(1.0, boss.getHealth() / max));
        int phase = frac > 0.66 ? 1 : (frac > 0.33 ? 2 : 3);
        if (phase != lastPhase) {
            lastPhase = phase;
            bossBar.color(phase == 3 ? BossBar.Color.RED : BossBar.Color.YELLOW);
            boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.4f, 0.8f);
            boss.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, boss.getLocation().add(0, 1, 0), 1);
            if (phase == 3) {
                boss.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 1200, 1));
                boss.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 1200, 2));
            }
            for (Player near : boss.getWorld().getPlayers()) {
                if (near.getLocation().distanceSquared(boss.getLocation()) <= 64 * 64) {
                    near.sendMessage(plugin.color("&6&l★ ELEMENTAL TITAN &8» &cEntered Phase " + phase
                            + (phase == 3 ? " — ENRAGED TEMPEST!" : " — TECTONIC AWAKENING!")));
                }
            }
        }

        Location bl = boss.getLocation();
        bossBar.name(plugin.color("&6&l★ ELEMENTAL TITAN &8[Phase " + phase + "] (&e"
                + bl.getBlockX() + ", " + bl.getBlockY() + ", " + bl.getBlockZ() + "&8)"));
        bossBar.progress((float) frac);
        bl.getWorld().spawnParticle(phase == 3 ? Particle.SOUL_FIRE_FLAME : Particle.FLAME,
                bl.clone().add(0, 1.6, 0), 12, 0.7, 0.9, 0.7, 0.03);

        for (Player p : bl.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(bl) <= 96 * 96) p.showBossBar(bossBar);
            else p.hideBossBar(bossBar);
        }

        if (random.nextInt(phase == 3 ? 4 : 7) == 0) {
            for (Entity near : boss.getNearbyEntities(14, 7, 14)) {
                if (!(near instanceof Player target)) continue;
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
                break;
            }
        }
    }

    public void onBossDefeated(Player killer, Location loc) {
        clearBar();
        activeBossId = null;

        List<String> weaponPool = List.of(
                ItemManager.ID_WEAPON_INFERNO,
                ItemManager.ID_WEAPON_TIDAL,
                ItemManager.ID_WEAPON_TECTONIC,
                ItemManager.ID_WEAPON_STORM,
                ItemManager.ID_WEAPON_VOID
        );
        String chosenWeapon = weaponPool.get(random.nextInt(weaponPool.size()));
        loc.getWorld().dropItemNaturally(loc, plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 2));
        loc.getWorld().dropItemNaturally(loc, plugin.getItemManager().createItem(ItemManager.ID_REROLL, 1));
        loc.getWorld().dropItemNaturally(loc, plugin.getItemManager().createItem(chosenWeapon, 1));
        loc.getWorld().playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.4f, 1.0f);

        String who = killer != null ? killer.getName() : "Heroes";
        Bukkit.broadcast(plugin.color("&6&l★ ELEMENTAL TITAN SLAIN! &e" + who
                + " &fdefeated the Titan and won &62x Elemental Cores, Reroll Scroll & a Mythic Elemental Weapon&f!"));
    }

    public void clearBar() {
        if (bossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bossBar);
            bossBar = null;
        }
    }
}
