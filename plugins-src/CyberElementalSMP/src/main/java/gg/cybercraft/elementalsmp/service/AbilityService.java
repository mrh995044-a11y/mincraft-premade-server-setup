package gg.cybercraft.elementalsmp.service;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.manager.CooldownManager;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.manager.TemporaryBlockManager;
import gg.cybercraft.elementalsmp.model.Element;
import net.kyori.adventure.bossbar.BossBar;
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
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Zoglin;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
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
    private final NamespacedKey fireballMeteorKey;
    private final NamespacedKey iceLanceKey;
    private final NamespacedKey earthBoulderKey;
    private final NamespacedKey earthKbKey;
    private final NamespacedKey earthHpKey;
    private final NamespacedKey airAtkSpdKey;
    private final Map<UUID, Boolean> damageCheckResults = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> hudBars = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> codexCycleSlot = new ConcurrentHashMap<>();

    public AbilityService(ElementalSmpPlugin plugin, CooldownManager cooldowns, TemporaryBlockManager tempBlocks) {
        this.plugin = plugin;
        this.cooldowns = cooldowns;
        this.tempBlocks = tempBlocks;
        this.fireballDamageKey = new NamespacedKey(plugin, "fireball_damage");
        this.fireballRadiusKey = new NamespacedKey(plugin, "fireball_radius");
        this.fireballCasterKey = new NamespacedKey(plugin, "fireball_caster");
        this.fireballMeteorKey = new NamespacedKey(plugin, "fireball_meteor");
        this.iceLanceKey = new NamespacedKey(plugin, "ice_lance_caster");
        this.earthBoulderKey = new NamespacedKey(plugin, "earth_boulder_caster");
        this.earthKbKey = new NamespacedKey(plugin, "earth_kb_resist");
        this.earthHpKey = new NamespacedKey(plugin, "earth_bonus_hearts");
        this.airAtkSpdKey = new NamespacedKey(plugin, "air_attack_speed");
    }

    public NamespacedKey getFireballDamageKey() { return fireballDamageKey; }
    public NamespacedKey getFireballRadiusKey() { return fireballRadiusKey; }
    public NamespacedKey getFireballCasterKey() { return fireballCasterKey; }
    public NamespacedKey getFireballMeteorKey() { return fireballMeteorKey; }
    public NamespacedKey getIceLanceKey() { return iceLanceKey; }
    public NamespacedKey getEarthBoulderKey() { return earthBoulderKey; }
    public TemporaryBlockManager getTempBlocks() { return tempBlocks; }

    public void recordDamageResult(UUID victimId, boolean allowed) {
        if (damageCheckResults.containsKey(victimId)) {
            damageCheckResults.put(victimId, allowed);
        }
    }

    public boolean hasActiveGrace(Player player) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        return data.getRemainingGraceMillis() > 0L;
    }

    public static String formatDuration(long millis) {
        long secs = Math.max(0L, millis / 1000L);
        return (secs / 60) + "m " + String.format("%02ds", secs % 60);
    }

    public boolean canHarm(LivingEntity target, Player caster) {
        if (target.getUniqueId().equals(caster.getUniqueId())) {
            return false;
        }
        if (target instanceof Player victim) {
            if (!victim.getWorld().getPVP()
                    || victim.getGameMode() == GameMode.CREATIVE
                    || victim.getGameMode() == GameMode.SPECTATOR) {
                return false;
            }
            if (cooldowns.hasTempInvuln(victim.getUniqueId())) {
                return false;
            }
            if (hasActiveGrace(caster) || hasActiveGrace(victim)) {
                return false;
            }
            if (plugin.getClanManager().areAlliedOrSameClan(caster.getUniqueId(), victim.getUniqueId())) {
                return false;
            }
        }
        return true;
    }

    public boolean damageWithProtectionCheck(LivingEntity target, Player caster, double amount) {
        if (!canHarm(target, caster)) {
            return false;
        }
        if (amount <= 0.0) {
            return true;
        }
        double adjusted = applyOffensiveWeakness(caster, target, amount);
        UUID id = target.getUniqueId();
        damageCheckResults.put(id, Boolean.FALSE);
        try {
            target.damage(adjusted, caster);
            return Boolean.TRUE.equals(damageCheckResults.get(id));
        } finally {
            damageCheckResults.remove(id);
        }
    }

    public boolean dealTrueDamage(LivingEntity target, Player caster, double amount) {
        if (!canHarm(target, caster)) {
            return false;
        }
        // Perform a protection probe with tiny damage first, then apply true damage
        if (!damageWithProtectionCheck(target, caster, 0.5)) {
            return false;
        }
        double nextHp = Math.max(0.0, target.getHealth() - Math.max(0.0, amount - 0.5));
        target.setHealth(nextHp);
        return true;
    }

    private double applyOffensiveWeakness(Player caster, LivingEntity target, double amount) {
        PlayerData data = plugin.getDataManager().getOrCreate(caster.getUniqueId());
        Element el = data.getElement();
        if (el == null) {
            return amount;
        }
        double mult = 1.0;
        if (el == Element.FIRE && (caster.isInWater() || caster.isInRain())) {
            mult *= 0.80;
        } else if (el == Element.EARTH && !target.isOnGround()) {
            mult *= 0.85;
        } else if (el == Element.AIR && caster.getLocation().getY() < 32.0) {
            mult *= 0.85;
        } else if (el == Element.SHADOW && isBrightSunlight(caster)) {
            mult *= 0.90;
        } else if (el == Element.LIGHT && isUndead(target)) {
            mult *= 1.35;
        }
        return amount * mult;
    }

    public static boolean isUndead(LivingEntity entity) {
        return entity instanceof Zombie
                || entity instanceof AbstractSkeleton
                || entity instanceof Phantom
                || entity instanceof Wither
                || entity instanceof Zoglin;
    }

    public boolean hasTalismanOffhand(Player player) {
        return plugin.getItemManager().isCustomItem(player.getInventory().getItemInOffHand(), ItemManager.ID_TALISMAN);
    }

    public double getMaxMana(Player player, PlayerData data) {
        double base = switch (data.getLevel()) {
            case 2 -> 125.0;
            case 3 -> 150.0;
            default -> 100.0;
        };
        if (hasTalismanOffhand(player)) {
            base += 25.0;
        }
        return base;
    }

    public double getManaRegenPerSecond(Player player, PlayerData data) {
        double base = switch (data.getLevel()) {
            case 2 -> 10.0;
            case 3 -> 12.0;
            default -> 8.0;
        };
        if (hasTalismanOffhand(player)) {
            base *= 1.15;
        }
        if (data.getElement() == Element.SHADOW && isBrightSunlight(player)) {
            base *= 0.75;
        }
        return base;
    }

    public void tickHudAndMana(Player player, PlayerData data) {
        if (!plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        Element element = data.getElement();
        if (element == null) {
            player.sendActionBar(plugin.color("&eSky Temple &8» &fSelect or Roll an Element (&b/element&f) before jumping into &dThe Elemental Drop&f!"));
            return;
        }
        double maxMana = getMaxMana(player, data);
        double regenHalfSec = getManaRegenPerSecond(player, data) * 0.5;
        double current = Math.min(maxMana, data.getMana() + regenHalfSec);
        data.setMana(current);

        StringBuilder sb = new StringBuilder();
        sb.append(element.getColoredName())
                .append(" &8[&eTier ").append(data.getLevel()).append("&8] ")
                .append("&b✦ ").append((int) Math.floor(current)).append("&7/&b").append((int) maxMana);

        for (int slot = 1; slot <= 3; slot++) {
            sb.append(" &8| ");
            if (data.getLevel() < slot) {
                sb.append("&8[T").append(slot).append("]");
            } else {
                long rem = cooldowns.getRemainingMillis(player.getUniqueId(), slot);
                if (rem <= 0L) {
                    sb.append("&a[").append(slot).append(":Ready]");
                } else {
                    sb.append("&e[").append(slot).append(":").append(String.format("%.1fs", rem / 1000.0)).append("]");
                }
            }
        }
        long silenceMs = cooldowns.getSilenceRemainingMillis(player.getUniqueId());
        if (silenceMs > 0L) {
            sb.append(" &5✖SILENCED ").append((int) Math.ceil(silenceMs / 1000.0)).append("s");
        }
        long graceMs = data.getRemainingGraceMillis();
        if (graceMs > 0L) {
            sb.append(" &a🛡").append(formatDuration(graceMs));
        }
        long combatMs = cooldowns.getCombatRemainingMillis(player.getUniqueId());
        if (combatMs > 0L) {
            sb.append(" &c⚔").append((int) Math.ceil(combatMs / 1000.0)).append("s");
        }
        player.sendActionBar(plugin.color(sb.toString()));

        float progress = (float) Math.max(0.0, Math.min(1.0, maxMana > 0.0 ? current / maxMana : 1.0));
        BossBar.Color barColor = switch (element) {
            case FIRE -> BossBar.Color.RED;
            case WATER, ICE -> BossBar.Color.BLUE;
            case EARTH -> BossBar.Color.GREEN;
            case AIR -> BossBar.Color.WHITE;
            case LIGHTNING, LIGHT -> BossBar.Color.YELLOW;
            case SHADOW -> BossBar.Color.PURPLE;
        };
        String barTitle = element.getColoredName()
                + " &8[&eTier " + data.getLevel() + "&8] &8• &b✦ " + (int) Math.floor(current) + "&7/&b" + (int) maxMana
                + " &8• &7RMB / Shift+RMB / F";
        BossBar bar = hudBars.computeIfAbsent(player.getUniqueId(),
                id -> BossBar.bossBar(plugin.color(barTitle), progress, barColor, BossBar.Overlay.NOTCHED_10));
        bar.name(plugin.color(barTitle));
        bar.progress(progress);
        bar.color(barColor);
        player.showBossBar(bar);
    }

    public void activateSmartCodexSkill(Player player, PlayerData data) {
        int maxSlot = Math.max(1, Math.min(3, data.getLevel()));
        int preferred = codexCycleSlot.getOrDefault(player.getUniqueId(), 1);
        for (int offset = 0; offset < maxSlot; offset++) {
            int candidate = ((preferred - 1 + offset) % maxSlot) + 1;
            if (cooldowns.getRemainingMillis(player.getUniqueId(), candidate) <= 0L) {
                codexCycleSlot.put(player.getUniqueId(), (candidate % maxSlot) + 1);
                activateSkill(player, data, candidate);
                return;
            }
        }
        activateSkill(player, data, preferred);
    }

    public void applyPassives(Player player, PlayerData data) {
        if (!plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        Element element = data.getElement();
        if (element == null) {
            return;
        }
        syncAttributePassive(player, element);
        switch (element) {
            case FIRE -> refreshEffect(player, PotionEffectType.FIRE_RESISTANCE, 80, 0);
            case WATER -> {
                refreshEffect(player, PotionEffectType.WATER_BREATHING, 80, 0);
                if (player.isInWater() || player.isInRain()) {
                    refreshEffect(player, PotionEffectType.DOLPHINS_GRACE, 60, 0);
                    refreshEffect(player, PotionEffectType.CONDUIT_POWER, 60, 0);
                }
            }
            case EARTH -> {
                refreshEffect(player, PotionEffectType.HASTE, 80, 0); // Haste I
                if (player.isInWater()) {
                    refreshEffect(player, PotionEffectType.SLOWNESS, 50, 0);
                }
            }
            case AIR -> refreshEffect(player, PotionEffectType.SPEED, 80, 0); // Speed I
            case LIGHTNING -> refreshEffect(player, PotionEffectType.SPEED, 80, 1); // Speed II
            case ICE -> {
                player.setFreezeTicks(0);
                Block standing = player.getLocation().getBlock();
                Block below = player.getLocation().clone().add(0, -1, 0).getBlock();
                String bName = below.getType().name();
                if (bName.contains("ICE") || bName.contains("SNOW") || standing.getType() == Material.SNOW) {
                    refreshEffect(player, PotionEffectType.RESISTANCE, 60, 0);
                }
                applyFrostWalkBridge(player);
            }
            case LIGHT -> {
                refreshEffect(player, PotionEffectType.NIGHT_VISION, 260, 0);
                if (player.getLocation().getBlock().getLightLevel() >= 12) {
                    refreshEffect(player, PotionEffectType.REGENERATION, 60, 0);
                }
                player.removePotionEffect(PotionEffectType.WITHER);
                player.removePotionEffect(PotionEffectType.POISON);
                player.removePotionEffect(PotionEffectType.BLINDNESS);
            }
            case SHADOW -> {
                refreshEffect(player, PotionEffectType.NIGHT_VISION, 260, 0);
                if (player.isSneaking() && player.getLocation().getBlock().getLightLevel() <= 7) {
                    refreshEffect(player, PotionEffectType.INVISIBILITY, 45, 0);
                }
            }
        }
    }

    public void applyFrostWalkBridge(Player player) {
        if (!player.isSneaking() || player.isInWater()) {
            return;
        }
        Location base = player.getLocation().getBlock().getLocation().add(0, -1, 0);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block target = base.clone().add(dx, 0, dz).getBlock();
                if (target.getType() == Material.WATER) {
                    target.setType(Material.FROSTED_ICE, true);
                }
            }
        }
    }

    private void syncAttributePassive(Player player, Element element) {
        AttributeInstance kbAttr = player.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        if (kbAttr != null) {
            kbAttr.removeModifier(earthKbKey);
            if (element == Element.EARTH) {
                kbAttr.addTransientModifier(new AttributeModifier(earthKbKey, 0.15, AttributeModifier.Operation.ADD_NUMBER));
            }
        }
        AttributeInstance hpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.removeModifier(earthHpKey);
            if (element == Element.EARTH) {
                hpAttr.addTransientModifier(new AttributeModifier(earthHpKey, 4.0, AttributeModifier.Operation.ADD_NUMBER));
            } else if (player.getHealth() > hpAttr.getValue()) {
                player.setHealth(hpAttr.getValue());
            }
        }
        AttributeInstance spdAttr = player.getAttribute(Attribute.ATTACK_SPEED);
        if (spdAttr != null) {
            spdAttr.removeModifier(airAtkSpdKey);
            if (element == Element.AIR) {
                spdAttr.addTransientModifier(new AttributeModifier(airAtkSpdKey, 0.10, AttributeModifier.Operation.ADD_SCALAR));
            }
        }
    }

    public void clearPassives(Player player) {
        BossBar bar = hudBars.remove(player.getUniqueId());
        if (bar != null) {
            player.hideBossBar(bar);
        }
        codexCycleSlot.remove(player.getUniqueId());
        AttributeInstance kbAttr = player.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        if (kbAttr != null) kbAttr.removeModifier(earthKbKey);
        AttributeInstance hpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.removeModifier(earthHpKey);
            if (player.getHealth() > hpAttr.getValue()) {
                player.setHealth(hpAttr.getValue());
            }
        }
        AttributeInstance spdAttr = player.getAttribute(Attribute.ATTACK_SPEED);
        if (spdAttr != null) spdAttr.removeModifier(airAtkSpdKey);

        for (PotionEffectType t : List.of(
                PotionEffectType.FIRE_RESISTANCE,
                PotionEffectType.WATER_BREATHING,
                PotionEffectType.CONDUIT_POWER,
                PotionEffectType.DOLPHINS_GRACE,
                PotionEffectType.RESISTANCE,
                PotionEffectType.HASTE,
                PotionEffectType.SPEED,
                PotionEffectType.NIGHT_VISION,
                PotionEffectType.REGENERATION,
                PotionEffectType.INVISIBILITY)) {
            player.removePotionEffect(t);
        }
    }

    private static void refreshEffect(Player player, PotionEffectType type, int durationTicks, int amplifier) {
        PotionEffect existing = player.getPotionEffect(type);
        if (existing != null && existing.getAmplifier() == amplifier && existing.getDuration() > 30) {
            return;
        }
        player.addPotionEffect(new PotionEffect(type, durationTicks, amplifier, true, false, true));
    }

    public void activateSkill(Player player, PlayerData data, int slot) {
        if (!plugin.isEnabledWorld(player.getWorld())) {
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.wrong-world",
                    "&cElemental powers are only active inside &6Elemental SMP&c!"));
            return;
        }
        Element element = data.getElement();
        if (element == null) {
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.no-element",
                    "&cYou have not chosen an element yet! Opening selection menu..."));
            plugin.getElementGui().openSelectGui(player, false);
            return;
        }
        long silenceMs = cooldowns.getSilenceRemainingMillis(player.getUniqueId());
        if (silenceMs > 0L) {
            plugin.sendPrefixed(player, "&5&lVOID BANISHED! &7Elemental abilities disabled for &f"
                    + String.format("%.1fs", silenceMs / 1000.0) + "&7!");
            return;
        }
        if (data.getLevel() < slot) {
            plugin.sendPrefixed(player, "&cSkill &e[" + slot + ": " + element.getSkillName(slot)
                    + "] &cunlocks at &eTier " + slot + "&c! Consume &6Elemental Essence &cor run &f/element upgrade&c.");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            return;
        }

        long remainingMs = cooldowns.getRemainingMillis(player.getUniqueId(), slot);
        if (remainingMs > 0L) {
            double secs = Math.ceil(remainingMs / 100.0) / 10.0;
            plugin.sendPrefixed(player, "&c" + element.getSkillName(slot)
                    + " &cis on cooldown! Wait &f" + String.format("%.1fs", secs) + "&c.");
            return;
        }

        double manaCost = getSkillManaCost(element, slot);
        if (element == Element.WATER
                && (player.getWorld().getEnvironment() == World.Environment.NETHER || player.getFireTicks() > 0)) {
            manaCost *= 1.30;
        }
        if (data.getMana() < manaCost) {
            plugin.sendPrefixed(player, "&bNot enough Mana! Need &f" + (int) Math.ceil(manaCost)
                    + " &b(have &f" + (int) Math.floor(data.getMana()) + "&b).");
            return;
        }

        boolean triggered = switch (element) {
            case FIRE -> castFire(player, slot);
            case WATER -> castWater(player, slot);
            case EARTH -> castEarth(player, slot);
            case AIR -> castAir(player, slot);
            case LIGHTNING -> castLightning(player, slot);
            case ICE -> castIce(player, slot);
            case LIGHT -> castLight(player, slot);
            case SHADOW -> castShadow(player, slot);
        };

        if (triggered) {
            data.setMana(data.getMana() - manaCost);
            data.incrementQuestSkillCasts();
            double cd = getSkillCooldown(element, slot);
            if (hasTalismanOffhand(player)) {
                cd *= 0.85;
            }
            cooldowns.setCooldownSeconds(player.getUniqueId(), slot, cd);
        }
    }

    public double getSkillCooldown(Element el, int slot) {
        String path = "elements." + el.getConfigKey() + ".skills." + slot + ".cooldown";
        if (plugin.getConfig().contains(path)) {
            return plugin.getConfig().getDouble(path);
        }
        return switch (slot) {
            case 2 -> 14.0;
            case 3 -> 24.0;
            default -> 9.0;
        };
    }

    public double getSkillManaCost(Element el, int slot) {
        String path = "elements." + el.getConfigKey() + ".skills." + slot + ".mana";
        if (plugin.getConfig().contains(path)) {
            return plugin.getConfig().getDouble(path);
        }
        return switch (slot) {
            case 2 -> 35.0;
            case 3 -> 60.0;
            default -> 20.0;
        };
    }

    public double getSkillDamage(Element el, int slot) {
        String path = "elements." + el.getConfigKey() + ".skills." + slot + ".damage";
        return plugin.getConfig().getDouble(path, switch (slot) {
            case 2 -> 6.5;
            case 3 -> 11.0;
            default -> 5.5;
        });
    }

    private boolean castFire(Player p, int slot) {
        double dmg = getSkillDamage(Element.FIRE, slot);
        switch (slot) {
            case 1 -> {
                // Tier 1: Flame Burst (explosive fire ring knocking back & igniting nearby foes)
                for (Entity e : p.getNearbyEntities(5.5, 3.5, 5.5)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.setFireTicks(Math.max(t.getFireTicks(), 80));
                        Vector away = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                        if (away.lengthSquared() > 0.001) away.normalize().multiply(1.1);
                        away.setY(0.48);
                        t.setVelocity(away);
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.0f, 0.85f);
                p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1.0, 0), 55, 2.2, 0.6, 2.2, 0.12);
                return true;
            }
            case 2 -> {
                // Tier 2: Fire Dash (dash forward in a trail of flames damaging & igniting path)
                Vector dir = p.getLocation().getDirection().normalize();
                Vector boost = dir.clone().multiply(1.65);
                boost.setY(Math.max(boost.getY(), 0.28));
                p.setVelocity(boost);
                for (int step = 0; step < 6; step++) {
                    final int s = step;
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (!p.isOnline()) return;
                        p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 0.8, 0), 20, 0.5, 0.4, 0.5, 0.06);
                        for (Entity e : p.getNearbyEntities(2.8, 2.5, 2.8)) {
                            if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg * (s == 0 ? 1.0 : 0.35))) {
                                t.setFireTicks(Math.max(t.getFireTicks(), 80));
                            }
                        }
                    }, step * 2L);
                }
                p.getWorld().playSound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.0f, 1.15f);
                return true;
            }
            default -> {
                // Tier 3: Volcanic Eruption / Meteor (huge high-damage meteor fireball + molten lava droplets)
                Vector dir = p.getEyeLocation().getDirection().normalize();
                LargeFireball fb = p.launchProjectile(LargeFireball.class);
                fb.setYield(0.0f);
                fb.setIsIncendiary(false);
                fb.setDirection(dir);
                fb.setAcceleration(dir.clone().multiply(0.18));
                fb.getPersistentDataContainer().set(fireballDamageKey, PersistentDataType.DOUBLE, dmg);
                fb.getPersistentDataContainer().set(fireballRadiusKey, PersistentDataType.DOUBLE, 4.8);
                fb.getPersistentDataContainer().set(fireballCasterKey, PersistentDataType.STRING, p.getUniqueId().toString());
                fb.getPersistentDataContainer().set(fireballMeteorKey, PersistentDataType.BYTE, (byte) 1);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_SHOOT, 1.0f, 0.7f);
                p.getWorld().spawnParticle(Particle.LAVA, p.getEyeLocation().add(dir), 22, 0.3, 0.3, 0.3, 0.08);
                return true;
            }
        }
    }

    private boolean castWater(Player p, int slot) {
        double dmg = getSkillDamage(Element.WATER, slot);
        switch (slot) {
            case 1 -> {
                // Tier 1: Water Beam (18b hydro ray with heavy knockback + extinguish fires)
                p.setFireTicks(0);
                Vector dir = p.getEyeLocation().getDirection().normalize();
                for (int i = 1; i <= 18; i++) {
                    Location pt = p.getEyeLocation().add(dir.clone().multiply(i));
                    pt.getWorld().spawnParticle(Particle.SPLASH, pt, 8, 0.18, 0.18, 0.18, 0.05);
                    pt.getWorld().spawnParticle(Particle.BUBBLE_POP, pt, 3, 0.15, 0.15, 0.15, 0.02);
                    for (Entity e : pt.getWorld().getNearbyEntities(pt, 1.6, 1.6, 1.6)) {
                        if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                            t.setFireTicks(0);
                            Vector push = dir.clone().multiply(1.35).setY(0.45);
                            t.setVelocity(push);
                        }
                    }
                    if (pt.getBlock().getType().isSolid()) break;
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_DOLPHIN_SPLASH, 1.0f, 1.25f);
                return true;
            }
            case 2 -> {
                // Tier 2: Bubble Shield (Resistance III + Regeneration II for 5s!)
                p.setFireTicks(0);
                p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 100, 2));    // Resistance III (5s)
                p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));  // Regeneration II (5s)
                for (int t = 0; t < 5; t++) {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (p.isOnline()) {
                            p.getWorld().spawnParticle(Particle.BUBBLE_POP, p.getLocation().add(0, 1.0, 0), 28, 1.1, 0.9, 1.1, 0.04);
                        }
                    }, t * 18L);
                }
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_CONDUIT_ACTIVATE, 1.0f, 1.3f);
                return true;
            }
            default -> {
                // Tier 3: Tsunami / Crushing Wave (moving forward tidal wave trapping, drowning & crushing)
                Vector dir = p.getLocation().getDirection().setY(0);
                if (dir.lengthSquared() < 0.001) dir = new Vector(0, 0, 1);
                dir.normalize();
                Location origin = p.getLocation().clone();
                Vector fwd = dir.clone();
                Vector right = new Vector(-fwd.getZ(), 0, fwd.getX());
                for (int wave = 1; wave <= 5; wave++) {
                    final int dist = wave * 2;
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        Location center = origin.clone().add(fwd.clone().multiply(dist));
                        List<Location> crest = new ArrayList<>();
                        for (int w = -3; w <= 3; w++) {
                            Location cell = center.clone().add(right.clone().multiply(w));
                            crest.add(cell.getBlock().getLocation());
                            crest.add(cell.clone().add(0, 1, 0).getBlock().getLocation());
                            center.getWorld().spawnParticle(Particle.SPLASH, cell.clone().add(0, 1.1, 0), 14, 0.4, 0.6, 0.4, 0.12);
                        }
                        tempBlocks.placeTemporaryBlocks(crest, Material.WATER, 22L);
                        for (Entity e : center.getWorld().getNearbyEntities(center.clone().add(0, 1, 0), 4.2, 3.0, 4.2)) {
                            if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                                t.setRemainingAir(0);
                                t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 70, 2));
                                Vector crush = fwd.clone().multiply(1.1).setY(0.35);
                                t.setVelocity(crush);
                            }
                        }
                        center.getWorld().playSound(center, Sound.ITEM_TRIDENT_RIPTIDE_3, 0.9f, 0.85f);
                    }, (wave - 1) * 4L);
                }
                return true;
            }
        }
    }

    private boolean castEarth(Player p, int slot) {
        double dmg = getSkillDamage(Element.EARTH, slot);
        switch (slot) {
            case 1 -> {
                // Tier 1: Boulder Toss (hurls massive boulder projectile)
                Snowball boulder = p.launchProjectile(Snowball.class);
                boulder.setVelocity(p.getEyeLocation().getDirection().normalize().multiply(1.75));
                boulder.getPersistentDataContainer().set(earthBoulderKey, PersistentDataType.STRING, p.getUniqueId().toString());
                boulder.getPersistentDataContainer().set(fireballDamageKey, PersistentDataType.DOUBLE, dmg);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 0.7f);
                p.getWorld().spawnParticle(Particle.BLOCK, p.getEyeLocation(), 18, 0.35, 0.35, 0.35, 0.08, Material.COBBLESTONE.createBlockData());
                return true;
            }
            case 2 -> {
                // Tier 2: Seismic Slam (jump & slam ground -> shockwave launching & slowing enemies)
                Vector leap = p.getLocation().getDirection().setY(0).normalize().multiply(0.55).setY(0.65);
                p.setVelocity(leap);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!p.isOnline()) return;
                    Location center = p.getLocation();
                    center.getWorld().playSound(center, Sound.ITEM_MACE_SMASH_GROUND, 1.1f, 0.65f);
                    center.getWorld().spawnParticle(Particle.BLOCK, center.clone().add(0, 0.3, 0), 55, 2.5, 0.3, 2.5, 0.15, Material.STONE.createBlockData());
                    for (Entity e : center.getWorld().getNearbyEntities(center, 6.0, 3.5, 6.0)) {
                        if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 1));
                            Vector launch = t.getLocation().toVector().subtract(center.toVector()).setY(0);
                            if (launch.lengthSquared() > 0.001) launch.normalize().multiply(0.8);
                            launch.setY(0.85);
                            t.setVelocity(launch);
                        }
                    }
                }, 10L);
                return true;
            }
            default -> {
                // Tier 3: Tectonic Domain (raises obsidian/stone walls around user & traps nearby foes in a pit)
                Location c = p.getLocation().getBlock().getLocation();
                List<Location> wall = new ArrayList<>();
                for (int y = 0; y <= 2; y++) {
                    for (int d = -3; d <= 3; d++) {
                        wall.add(c.clone().add(d, y, -3));
                        wall.add(c.clone().add(d, y, 3));
                        wall.add(c.clone().add(-3, y, d));
                        wall.add(c.clone().add(3, y, d));
                    }
                }
                tempBlocks.placeTemporaryBlocks(wall, Material.OBSIDIAN, 100L);
                List<Location> pitBlocks = new ArrayList<>();
                for (Entity e : p.getNearbyEntities(7.5, 4.5, 7.5)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        Location f = t.getLocation().getBlock().getLocation();
                        for (int y = 0; y <= 2; y++) {
                            pitBlocks.add(f.clone().add(1, y, 0));
                            pitBlocks.add(f.clone().add(-1, y, 0));
                            pitBlocks.add(f.clone().add(0, y, 1));
                            pitBlocks.add(f.clone().add(0, y, -1));
                        }
                        pitBlocks.add(f.clone().add(0, 2, 0));
                        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 2));
                    }
                }
                tempBlocks.placeTemporaryBlocks(pitBlocks, Material.POLISHED_DEEPSLATE, 100L);
                p.getWorld().playSound(c, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8f, 0.65f);
                return true;
            }
        }
    }

    private boolean castAir(Player p, int slot) {
        double dmg = getSkillDamage(Element.AIR, slot);
        switch (slot) {
            case 1 -> {
                // Tier 1: Wind Gust (launches user upward or blasts enemies back)
                if (p.getLocation().getPitch() > 25.0f) {
                    Vector up = p.getLocation().getDirection().setY(0).normalize().multiply(0.75).setY(1.25);
                    p.setVelocity(up);
                } else {
                    Vector up = p.getLocation().getDirection().setY(0).normalize().multiply(0.9).setY(0.85);
                    p.setVelocity(up);
                }
                for (Entity e : p.getNearbyEntities(6.0, 3.5, 6.0)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        Vector push = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                        if (push.lengthSquared() > 0.001) push.normalize().multiply(1.45);
                        push.setY(0.65);
                        t.setVelocity(push);
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0f, 1.0f);
                p.getWorld().spawnParticle(Particle.GUST_EMITTER_LARGE, p.getLocation().add(0, 0.6, 0), 2, 0.3, 0.2, 0.3, 0.0);
                return true;
            }
            case 2 -> {
                // Tier 2: Tornado Dash (fast wind vortex granting 1.5s invuln + rapid movement)
                cooldowns.grantTempInvuln(p.getUniqueId(), 1500L);
                Vector dir = p.getLocation().getDirection().normalize().multiply(1.75);
                dir.setY(Math.max(dir.getY(), 0.32));
                p.setVelocity(dir);
                for (int t = 0; t < 6; t++) {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (!p.isOnline()) return;
                        p.getWorld().spawnParticle(Particle.GUST, p.getLocation().add(0, 1.0, 0), 16, 0.7, 0.8, 0.7, 0.08);
                        for (Entity e : p.getNearbyEntities(3.2, 2.5, 3.2)) {
                            if (e instanceof LivingEntity target) {
                                damageWithProtectionCheck(target, p, dmg * 0.45);
                            }
                        }
                    }, t * 3L);
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0f, 1.15f);
                return true;
            }
            default -> {
                // Tier 3: Suffocation Sphere (vacuum dome pulling enemies in, suffocating, then slamming them down)
                LivingEntity lock = raycastLiving(p, 16.0, 2.5);
                Location center = lock != null ? lock.getLocation().clone()
                        : p.getEyeLocation().add(p.getEyeLocation().getDirection().normalize().multiply(8.0));
                for (int pulse = 0; pulse < 4; pulse++) {
                    final int idx = pulse;
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        center.getWorld().spawnParticle(Particle.CLOUD, center.clone().add(0, 1.2, 0), 32, 2.4, 1.4, 2.4, 0.04);
                        for (Entity e : center.getWorld().getNearbyEntities(center, 6.5, 4.5, 6.5)) {
                            if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg / 4.0)) {
                                t.setRemainingAir(0);
                                if (idx < 3) {
                                    Vector pull = center.clone().add(0, 1.6, 0).toVector().subtract(t.getLocation().toVector());
                                    if (pull.lengthSquared() > 0.01) pull.normalize().multiply(0.65);
                                    t.setVelocity(pull);
                                } else {
                                    t.setVelocity(new Vector(0, -1.65, 0));
                                }
                            }
                        }
                    }, pulse * 10L);
                }
                p.getWorld().playSound(center, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0f, 0.75f);
                return true;
            }
        }
    }

    private boolean castLightning(Player p, int slot) {
        double dmg = getSkillDamage(Element.LIGHTNING, slot);
        switch (slot) {
            case 1 -> {
                LivingEntity target = raycastLiving(p, 22.0, 2.0);
                Location strikeLoc = target != null ? target.getLocation()
                        : p.getTargetBlockExact(22) != null ? p.getTargetBlockExact(22).getLocation().add(0.5, 1.0, 0.5)
                        : p.getEyeLocation().add(p.getEyeLocation().getDirection().normalize().multiply(16.0));
                strikeLoc.getWorld().strikeLightningEffect(strikeLoc);
                for (Entity e : strikeLoc.getWorld().getNearbyEntities(strikeLoc, 3.5, 3.5, 3.5)) {
                    if (e instanceof LivingEntity t) {
                        damageWithProtectionCheck(t, p, dmg);
                    }
                }
                return true;
            }
            case 2 -> {
                if (p.getLocation().getBlock().getType() == Material.COBWEB) {
                    plugin.sendPrefixed(p, "&eGrounding Earth blocks Thunder Step while trapped in cobwebs!");
                    return false;
                }
                Vector dir = p.getLocation().getDirection().normalize();
                Location dest = p.getLocation().clone();
                for (int i = 1; i <= 15; i++) {
                    Location next = p.getLocation().clone().add(dir.clone().multiply(i));
                    if (next.getBlock().getType().isSolid() || next.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                        break;
                    }
                    dest = next;
                }
                p.teleport(dest);
                dest.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, dest.clone().add(0, 1, 0), 40, 1.4, 0.6, 1.4, 0.16);
                dest.getWorld().playSound(dest, Sound.ITEM_TRIDENT_THUNDER, 1.0f, 1.4f);
                for (Entity e : dest.getWorld().getNearbyEntities(dest, 4.5, 3.5, 4.5)) {
                    if (e instanceof LivingEntity t) {
                        damageWithProtectionCheck(t, p, dmg);
                    }
                }
                return true;
            }
            default -> {
                // Tier 3: Storm Call (localized thunderstorm hitting enemies within 12b radius)
                Location center = p.getLocation().clone();
                for (int wave = 0; wave < 4; wave++) {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        center.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, center.clone().add(0, 2.5, 0), 65, 5.5, 1.5, 5.5, 0.25);
                        for (Entity e : center.getWorld().getNearbyEntities(center, 12.0, 6.0, 12.0)) {
                            if (e instanceof LivingEntity t && canHarm(t, p)) {
                                t.getWorld().strikeLightningEffect(t.getLocation());
                                damageWithProtectionCheck(t, p, dmg / 3.0);
                            }
                        }
                    }, wave * 14L);
                }
                return true;
            }
        }
    }

    private boolean castIce(Player p, int slot) {
        double dmg = getSkillDamage(Element.ICE, slot);
        switch (slot) {
            case 1 -> {
                Snowball lance = p.launchProjectile(Snowball.class);
                lance.setVelocity(p.getEyeLocation().getDirection().normalize().multiply(1.9));
                lance.getPersistentDataContainer().set(iceLanceKey, PersistentDataType.STRING, p.getUniqueId().toString());
                lance.getPersistentDataContainer().set(fireballDamageKey, PersistentDataType.DOUBLE, dmg);
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.9f, 1.4f);
                p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getEyeLocation(), 20, 0.3, 0.3, 0.3, 0.05);
                return true;
            }
            case 2 -> {
                LivingEntity target = raycastLiving(p, 12.0, 2.5);
                Location center = target != null ? target.getLocation() : p.getLocation();
                long ticks = p.getWorld().getEnvironment() == World.Environment.NETHER ? 45L : 70L;
                List<Location> dome = new ArrayList<>();
                Location b = center.getBlock().getLocation();
                for (int y = 0; y <= 2; y++) {
                    for (int d = -2; d <= 2; d++) {
                        dome.add(b.clone().add(d, y, -2));
                        dome.add(b.clone().add(d, y, 2));
                        dome.add(b.clone().add(-2, y, d));
                        dome.add(b.clone().add(2, y, d));
                    }
                }
                tempBlocks.placeTemporaryBlocks(dome, Material.PACKED_ICE, ticks);
                for (Entity e : center.getWorld().getNearbyEntities(center, 4.5, 3.5, 4.5)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.setFreezeTicks(Math.max(t.getFreezeTicks(), 120));
                        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                    }
                }
                p.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, 1.0f, 0.7f);
                return true;
            }
            default -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 100, 0));
                for (Entity e : p.getNearbyEntities(7.0, 4.5, 7.0)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.setFreezeTicks(Math.max(t.getFreezeTicks(), 160));
                        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 2));
                        t.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 80, 0));
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT_FREEZE, 1.0f, 0.9f);
                p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1.2, 0), 70, 3.0, 1.2, 3.0, 0.08);
                return true;
            }
        }
    }

    private boolean castLight(Player p, int slot) {
        double dmg = getSkillDamage(Element.LIGHT, slot);
        switch (slot) {
            case 1 -> {
                Vector dir = p.getEyeLocation().getDirection().normalize();
                for (int i = 1; i <= 18; i++) {
                    Location pt = p.getEyeLocation().add(dir.clone().multiply(i));
                    pt.getWorld().spawnParticle(Particle.END_ROD, pt, 3, 0.1, 0.1, 0.1, 0.01);
                    for (Entity e : pt.getWorld().getNearbyEntities(pt, 1.5, 1.5, 1.5)) {
                        if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                            t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0));
                        }
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.6f);
                return true;
            }
            case 2 -> {
                heal(p, 7.0);
                for (Entity e : p.getNearbyEntities(6.0, 4.0, 6.0)) {
                    if (e instanceof Player ally && plugin.getClanManager().areAlliedOrSameClan(p.getUniqueId(), ally.getUniqueId())) {
                        heal(ally, 7.0);
                    } else if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 50, 0));
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.4f);
                p.getWorld().spawnParticle(Particle.FLASH, p.getLocation().add(0, 1, 0), 1, Color.YELLOW);
                return true;
            }
            default -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 1));
                for (Entity e : p.getNearbyEntities(6.5, 4.5, 6.5)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 50, 0));
                        t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0));
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.4f);
                p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1.5, 0), 65, 2.8, 1.5, 2.8, 0.08);
                return true;
            }
        }
    }

    private boolean castShadow(Player p, int slot) {
        double dmg = getSkillDamage(Element.SHADOW, slot);
        switch (slot) {
            case 1 -> {
                // Tier 1: Shadow Step (teleport directly behind nearest enemy within 15 blocks)
                LivingEntity target = p.getNearbyEntities(15.0, 8.0, 15.0).stream()
                        .filter(e -> e instanceof LivingEntity)
                        .map(e -> (LivingEntity) e)
                        .filter(le -> canHarm(le, p))
                        .min(Comparator.comparingDouble(le -> le.getLocation().distanceSquared(p.getLocation())))
                        .orElse(null);
                if (target == null) {
                    plugin.sendPrefixed(p, "&5No enemy within 15 blocks for Shadow Step!");
                    return false;
                }
                Vector back = target.getLocation().getDirection().setY(0);
                if (back.lengthSquared() < 0.001) back = new Vector(0, 0, 1);
                back.normalize().multiply(-1.5);
                Location behind = target.getLocation().clone().add(back);
                behind.setDirection(target.getLocation().toVector().subtract(behind.toVector()));
                if (!behind.getBlock().getType().isSolid() && !behind.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                    p.teleport(behind);
                } else {
                    p.teleport(target.getLocation());
                }
                damageWithProtectionCheck(target, p, dmg);
                target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 50, 0));
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.7f);
                p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 30, 0.5, 0.7, 0.5, 0.1);
                return true;
            }
            case 2 -> {
                // Tier 2: Dark Tendrils (roots enemies in place & drains their health to heal caster)
                int drained = 0;
                for (Entity e : p.getNearbyEntities(7.5, 4.5, 7.5)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 70, 9));
                        t.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 70, 0));
                        t.getWorld().spawnParticle(Particle.SQUID_INK, t.getLocation().add(0, 1, 0), 22, 0.4, 0.6, 0.4, 0.04);
                        heal(p, 3.0);
                        drained++;
                    }
                }
                if (drained == 0) {
                    p.getWorld().spawnParticle(Particle.SQUID_INK, p.getLocation().add(0, 1, 0), 25, 2.0, 0.6, 2.0, 0.05);
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.9f, 0.85f);
                return true;
            }
            default -> {
                // Tier 3: Void Banishment (true damage shockwave + disables enemy elemental abilities for 10s!)
                for (Entity e : p.getNearbyEntities(8.5, 5.0, 8.5)) {
                    if (e instanceof LivingEntity t && dealTrueDamage(t, p, dmg)) {
                        t.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0));
                        t.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 80, 1));
                        if (t instanceof Player victim) {
                            cooldowns.silence(victim.getUniqueId(), 10);
                            plugin.sendPrefixed(victim, "&5&lVOID BANISHED! &cYour Elemental abilities are silenced for &f10s&c!");
                        }
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.8f, 0.65f);
                p.getWorld().spawnParticle(Particle.SQUID_INK, p.getLocation().add(0, 1, 0), 70, 3.5, 1.5, 3.5, 0.12);
                p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 50, 3.0, 1.2, 3.0, 0.15);
                return true;
            }
        }
    }

    private LivingEntity raycastLiving(Player caster, double range, double hitBoxRadius) {
        Location eye = caster.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        for (double d = 1.5; d <= range; d += 1.0) {
            Location pt = eye.clone().add(dir.clone().multiply(d));
            if (pt.getBlock().getType().isSolid()) {
                break;
            }
            for (Entity e : pt.getWorld().getNearbyEntities(pt, hitBoxRadius, hitBoxRadius, hitBoxRadius)) {
                if (e instanceof LivingEntity le && !le.getUniqueId().equals(caster.getUniqueId()) && canHarm(le, caster)) {
                    return le;
                }
            }
        }
        return null;
    }

    public void heal(LivingEntity entity, double amount) {
        AttributeInstance attr = entity.getAttribute(Attribute.MAX_HEALTH);
        double max = attr != null ? attr.getValue() : 20.0;
        entity.setHealth(Math.min(max, entity.getHealth() + amount));
    }

    public static boolean isBrightSunlight(Player p) {
        return p.getWorld().getEnvironment() == World.Environment.NORMAL
                && p.getWorld().getTime() < 12300L
                && p.getLocation().getBlock().getLightFromSky() >= 14;
    }
}
