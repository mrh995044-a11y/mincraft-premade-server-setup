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
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Random;
import java.util.UUID;

public final class ElementalBossManager {

    private final ElementalSmpPlugin plugin;
    private final NamespacedKey bossKey;
    private final Random random = new Random();
    private UUID activeBossId;
    private BossBar bossBar;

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
            if (hp != null) hp.setBaseValue(240.0);
            mob.setHealth(240.0);
            var dmg = mob.getAttribute(Attribute.ATTACK_DAMAGE);
            if (dmg != null) dmg.setBaseValue(12.0);
            mob.getEquipment().setHelmet(new ItemStack(Material.NETHERITE_HELMET));
            mob.getEquipment().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
            mob.getEquipment().setItemInMainHand(new ItemStack(Material.NETHERITE_AXE));
            mob.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 1200, 1));
            mob.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 20 * 1200, 0));
            mob.setRemoveWhenFarAway(false);
            mob.getPersistentDataContainer().set(bossKey, PersistentDataType.BYTE, (byte) 1);
        });

        this.activeBossId = boss.getUniqueId();
        this.bossBar = BossBar.bossBar(
                plugin.color("&6&l★ ELEMENTAL TITAN &8(&e" + x + ", " + y + ", " + z + "&8)"),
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
        double max = maxAttr != null ? maxAttr.getValue() : 240.0;
        bossBar.progress((float) Math.max(0.0, Math.min(1.0, boss.getHealth() / max)));
        boss.getWorld().spawnParticle(Particle.FLAME, boss.getLocation().add(0, 1.5, 0), 8, 0.6, 0.8, 0.6, 0.02);

        for (Player p : boss.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(boss.getLocation()) <= 96 * 96) p.showBossBar(bossBar);
            else p.hideBossBar(bossBar);
        }

        if (random.nextInt(10) == 0) {
            for (Entity near : boss.getNearbyEntities(12, 6, 12)) {
                if (near instanceof Player target) {
                    boss.getWorld().strikeLightningEffect(target.getLocation());
                    target.damage(5.0, boss);
                    break;
                }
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
