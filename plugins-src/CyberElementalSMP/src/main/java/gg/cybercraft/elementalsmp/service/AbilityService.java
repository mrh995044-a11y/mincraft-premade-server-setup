package gg.cybercraft.elementalsmp.service;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.manager.CooldownManager;
import gg.cybercraft.elementalsmp.manager.TemporaryBlockManager;
import gg.cybercraft.elementalsmp.model.Element;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AbilityService {

    private final ElementalSmpPlugin plugin;
    private final CooldownManager cooldowns;
    private final TemporaryBlockManager tempBlocks;
    private final NamespacedKey fireballDamageKey;
    private final NamespacedKey fireballRadiusKey;
    private final NamespacedKey fireballCasterKey;
    private final Map<UUID, Boolean> damageCheckResults = new ConcurrentHashMap<>();

    public AbilityService(ElementalSmpPlugin plugin, CooldownManager cooldowns, TemporaryBlockManager tempBlocks) {
        this.plugin = plugin;
        this.cooldowns = cooldowns;
        this.tempBlocks = tempBlocks;
        this.fireballDamageKey = new NamespacedKey(plugin, "fireball_damage");
        this.fireballRadiusKey = new NamespacedKey(plugin, "fireball_radius");
        this.fireballCasterKey = new NamespacedKey(plugin, "fireball_caster");
    }

    public NamespacedKey getFireballDamageKey() {
        return fireballDamageKey;
    }

    public NamespacedKey getFireballRadiusKey() {
        return fireballRadiusKey;
    }

    public NamespacedKey getFireballCasterKey() {
        return fireballCasterKey;
    }

    public void recordDamageResult(UUID victimId, boolean allowed) {
        if (damageCheckResults.containsKey(victimId)) {
            damageCheckResults.put(victimId, allowed);
        }
    }

    public boolean damageWithProtectionCheck(LivingEntity target, Player caster, double amount) {
        if (target.getUniqueId().equals(caster.getUniqueId())) {
            return false;
        }
        if (target instanceof Player victim) {
            if (!victim.getWorld().getPVP()
                    || victim.getGameMode() == GameMode.CREATIVE
                    || victim.getGameMode() == GameMode.SPECTATOR) {
                return false;
            }
        }
        if (amount <= 0.0) {
            return true;
        }
        UUID id = target.getUniqueId();
        damageCheckResults.put(id, Boolean.FALSE);
        try {
            target.damage(amount, caster);
            return Boolean.TRUE.equals(damageCheckResults.get(id));
        } finally {
            damageCheckResults.remove(id);
        }
    }

    public void applyPassives(Player player, PlayerData data) {
        if (!plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        Element element = data.getElement();
        if (element == null) {
            return;
        }
        switch (element) {
            case FIRE -> refreshEffect(player, PotionEffectType.FIRE_RESISTANCE, 80, 0);
            case WATER -> {
                if (player.isInWater() || player.isInRain()) {
                    refreshEffect(player, PotionEffectType.CONDUIT_POWER, 60, 0);
                    refreshEffect(player, PotionEffectType.DOLPHINS_GRACE, 60, 0);
                }
            }
            case EARTH -> refreshEffect(player, PotionEffectType.RESISTANCE, 80, 0);
            case AIR -> refreshEffect(player, PotionEffectType.SPEED, 80, 0);
        }
    }

    public void clearPassives(Player player) {
        player.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
        player.removePotionEffect(PotionEffectType.CONDUIT_POWER);
        player.removePotionEffect(PotionEffectType.DOLPHINS_GRACE);
        player.removePotionEffect(PotionEffectType.RESISTANCE);
        player.removePotionEffect(PotionEffectType.SPEED);
    }

    private static void refreshEffect(Player player, PotionEffectType type, int durationTicks, int amplifier) {
        PotionEffect existing = player.getPotionEffect(type);
        if (existing != null && existing.getAmplifier() == amplifier && existing.getDuration() > 30) {
            return;
        }
        player.addPotionEffect(new PotionEffect(type, durationTicks, amplifier, true, false, true));
    }

    public void activateAbility(Player player, PlayerData data) {
        Element element = data.getElement();
        if (element == null) {
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.no-element",
                    "&cYou have not chosen an element yet! Opening selection menu..."));
            plugin.getElementGui().openSelectGui(player, false);
            return;
        }

        long remainingMs = cooldowns.getRemainingMillis(player.getUniqueId());
        if (remainingMs > 0L) {
            double secs = Math.ceil(remainingMs / 100.0) / 10.0;
            String msg = plugin.getConfig().getString("messages.on-cooldown",
                    "&cAbility on cooldown! Wait &f%time%s&c.")
                    .replace("%time%", String.format("%.1f", secs));
            plugin.sendPrefixed(player, msg);
            return;
        }

        int level = data.getLevel();
        boolean triggered = switch (element) {
            case FIRE -> castFire(player, level);
            case WATER -> castWater(player, level);
            case EARTH -> castEarth(player, level);
            case AIR -> castAir(player, level);
        };

        if (triggered) {
            double cd = plugin.getAbilityCooldown(element, level);
            cooldowns.setCooldownSeconds(player.getUniqueId(), cd);
        }
    }

    private boolean castFire(Player player, int level) {
        double damage = plugin.getAbilityDamage(Element.FIRE, level);
        double speed = plugin.getConfig().getDouble("elements.fire.projectile-speed", 0.12);
        double radius = plugin.getConfig().getDouble("elements.fire.explosion-radius", 3.5);

        Vector dir = player.getEyeLocation().getDirection().normalize();
        LargeFireball fireball = player.launchProjectile(LargeFireball.class);
        fireball.setYield(0.0F);
        fireball.setIsIncendiary(false);
        fireball.setDirection(dir);
        fireball.setAcceleration(dir.clone().multiply(speed));
        fireball.getPersistentDataContainer().set(fireballDamageKey, PersistentDataType.DOUBLE, damage);
        fireball.getPersistentDataContainer().set(fireballRadiusKey, PersistentDataType.DOUBLE, radius);
        fireball.getPersistentDataContainer().set(fireballCasterKey, PersistentDataType.STRING, player.getUniqueId().toString());

        player.getWorld().playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.0F, 1.0F);
        player.getWorld().spawnParticle(Particle.FLAME, player.getEyeLocation().add(dir), 16, 0.25, 0.25, 0.25, 0.05);
        return true;
    }

    private boolean castWater(Player player, int level) {
        if (!player.isInWater() && !player.isInRain()) {
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.water-requires-moisture",
                    "&bYou must be in &fwater or rain &bto cast Tidal Dash!"));
            return false;
        }

        double dashVelocity = plugin.getConfig().getDouble("elements.water.dash-velocity", 1.65) + (level - 1) * 0.20;
        double healAmount = plugin.getConfig().getDouble("elements.water.heal-health", 8.0) + (level - 1) * 1.0;
        double surgeDamage = plugin.getAbilityDamage(Element.WATER, level);

        Vector boost = player.getLocation().getDirection().normalize().multiply(dashVelocity);
        boost.setY(Math.max(boost.getY(), 0.25));
        player.setVelocity(boost);

        AttributeInstance maxAttr = player.getAttribute(Attribute.MAX_HEALTH);
        double maxHealth = maxAttr != null ? maxAttr.getValue() : 20.0;
        player.setHealth(Math.min(maxHealth, player.getHealth() + healAmount));

        if (surgeDamage > 0.0) {
            for (Entity nearby : player.getNearbyEntities(3.5, 2.5, 3.5)) {
                if (nearby instanceof LivingEntity target && !target.getUniqueId().equals(player.getUniqueId())) {
                    damageWithProtectionCheck(target, player, surgeDamage);
                }
            }
        }

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_DOLPHIN_SPLASH, 1.0F, 1.1F);
        player.getWorld().spawnParticle(Particle.SPLASH, player.getLocation().add(0, 1, 0), 35, 0.6, 0.5, 0.6, 0.15);
        return true;
    }

    private boolean castEarth(Player player, int level) {
        double radius = plugin.getConfig().getDouble("elements.earth.radius", 5.5);
        double damage = plugin.getAbilityDamage(Element.EARTH, level);
        double launchY = plugin.getConfig().getDouble("elements.earth.launch-velocity-y", 0.95);
        int durationSeconds = plugin.getConfig().getInt("elements.earth.trap-duration-seconds", 3) + (level - 1);
        long durationTicks = Math.max(20L, durationSeconds * 20L);

        Material trapMat = Material.matchMaterial(
                plugin.getConfig().getString("elements.earth.trap-material", "COBWEB"));
        if (trapMat == null || !trapMat.isBlock()) {
            trapMat = Material.COBWEB;
        }
        Material baseMat = Material.matchMaterial(
                plugin.getConfig().getString("elements.earth.base-material", "DIRT"));
        if (baseMat == null || !baseMat.isBlock()) {
            baseMat = Material.DIRT;
        }

        List<LivingEntity> hitTargets = new ArrayList<>();

        for (Entity nearby : player.getNearbyEntities(radius, 3.5, radius)) {
            if (!(nearby instanceof LivingEntity target) || target.getUniqueId().equals(player.getUniqueId())) {
                continue;
            }
            if (!damageWithProtectionCheck(target, player, damage)) {
                continue;
            }
            hitTargets.add(target);

            Vector away = target.getLocation().toVector().subtract(player.getLocation().toVector());
            away.setY(0);
            if (away.lengthSquared() > 0.001) {
                away.normalize().multiply(0.45);
            }
            away.setY(launchY);
            target.setVelocity(away);
        }

        if (!hitTargets.isEmpty()) {
            final Material finalTrapMat = trapMat;
            final Material finalBaseMat = baseMat;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                List<Location> cobwebs = new ArrayList<>();
                List<Location> dirtRing = new ArrayList<>();
                for (LivingEntity target : hitTargets) {
                    if (!target.isValid() || target.isDead()) {
                        continue;
                    }
                    Location feet = target.getLocation().getBlock().getLocation();
                    cobwebs.add(feet.clone());
                    dirtRing.add(feet.clone().add(1, 0, 0));
                    dirtRing.add(feet.clone().add(-1, 0, 0));
                    dirtRing.add(feet.clone().add(0, 0, 1));
                    dirtRing.add(feet.clone().add(0, 0, -1));
                }
                tempBlocks.placeTemporaryBlocks(dirtRing, finalBaseMat, durationTicks);
                tempBlocks.placeTemporaryBlocks(cobwebs, finalTrapMat, durationTicks);
            }, 6L);
        }

        player.getWorld().playSound(player.getLocation(), Sound.ITEM_MACE_SMASH_GROUND, 1.0F, 0.85F);
        player.getWorld().spawnParticle(
                Particle.BLOCK,
                player.getLocation().add(0, 0.3, 0),
                40,
                1.8,
                0.25,
                1.8,
                0.1,
                Material.DIRT.createBlockData());

        if (hitTargets.isEmpty()) {
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.earth-no-targets",
                    "&aSeismic Slam triggered, but no nearby enemies were hit."));
        }
        return true;
    }

    private boolean castAir(Player player, int level) {
        double boostForward = plugin.getConfig().getDouble("elements.air.leap-forward", 0.95) + (level - 1) * 0.15;
        double boostUp = plugin.getConfig().getDouble("elements.air.leap-up", 1.15) + (level - 1) * 0.12;
        double damage = plugin.getAbilityDamage(Element.AIR, level);

        Vector dir = player.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() > 0.001) {
            dir.normalize().multiply(boostForward);
        }
        dir.setY(boostUp);
        player.setVelocity(dir);

        if (damage > 0.0) {
            for (Entity nearby : player.getNearbyEntities(4.0, 3.0, 4.0)) {
                if (nearby instanceof LivingEntity target && !target.getUniqueId().equals(player.getUniqueId())) {
                    if (damageWithProtectionCheck(target, player, damage)) {
                        Vector knock = target.getLocation().toVector().subtract(player.getLocation().toVector());
                        if (knock.lengthSquared() > 0.001) {
                            knock.normalize().multiply(0.8);
                        }
                        knock.setY(0.55);
                        target.setVelocity(knock);
                    }
                }
            }
        }

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0F, 1.0F);
        player.getWorld().spawnParticle(Particle.GUST_EMITTER_LARGE, player.getLocation().add(0, 0.5, 0), 2, 0.3, 0.2, 0.3, 0.0);
        player.getWorld().spawnParticle(Particle.GUST, player.getLocation().add(0, 0.6, 0), 18, 0.8, 0.4, 0.8, 0.05);
        return true;
    }
}
