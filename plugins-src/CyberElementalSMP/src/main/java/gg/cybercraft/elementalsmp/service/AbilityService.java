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
    private final NamespacedKey iceLanceKey;
    private final NamespacedKey earthKbKey;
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
        this.iceLanceKey = new NamespacedKey(plugin, "ice_lance_caster");
        this.earthKbKey = new NamespacedKey(plugin, "earth_kb_resist");
        this.airAtkSpdKey = new NamespacedKey(plugin, "air_attack_speed");
    }

    public NamespacedKey getFireballDamageKey() { return fireballDamageKey; }
    public NamespacedKey getFireballRadiusKey() { return fireballRadiusKey; }
    public NamespacedKey getFireballCasterKey() { return fireballCasterKey; }
    public NamespacedKey getIceLanceKey() { return iceLanceKey; }

    public void recordDamageResult(UUID victimId, boolean allowed) {
        if (damageCheckResults.containsKey(victimId)) {
            damageCheckResults.put(victimId, allowed);
        }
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
            mult *= 1.35; // Radiant Smite (Smite II)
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
            return;
        }
        double maxMana = getMaxMana(player, data);
        double regenHalfSec = getManaRegenPerSecond(player, data) * 0.5;
        double current = Math.min(maxMana, data.getMana() + regenHalfSec);
        data.setMana(current);

        StringBuilder sb = new StringBuilder();
        sb.append(element.getColoredName())
                .append(" &8[&eLv.").append(data.getLevel()).append("&8] ")
                .append("&b✦ ").append((int) Math.floor(current)).append("&7/&b").append((int) maxMana);

        for (int slot = 1; slot <= 3; slot++) {
            sb.append(" &8| ");
            if (data.getLevel() < slot) {
                sb.append("&8[").append(slot).append(":Lv.").append(slot).append("]");
            } else {
                long rem = cooldowns.getRemainingMillis(player.getUniqueId(), slot);
                if (rem <= 0L) {
                    sb.append("&a[").append(slot).append(":Ready]");
                } else {
                    sb.append("&e[").append(slot).append(":").append(String.format("%.1fs", rem / 1000.0)).append("]");
                }
            }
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
                + " &8[&eLv." + data.getLevel() + "&8] &8• &b✦ " + (int) Math.floor(current) + "&7/&b" + (int) maxMana
                + " &8• &7RMB/Shift+RMB/F";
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
                    refreshEffect(player, PotionEffectType.CONDUIT_POWER, 60, 0);
                    refreshEffect(player, PotionEffectType.DOLPHINS_GRACE, 60, 0);
                    refreshEffect(player, PotionEffectType.REGENERATION, 60, 0);
                }
            }
            case EARTH -> {
                refreshEffect(player, PotionEffectType.RESISTANCE, 80, 0);
                Material main = player.getInventory().getItemInMainHand().getType();
                boolean holdingTool = main.name().endsWith("_PICKAXE") || main.name().endsWith("_SHOVEL");
                if (player.getLocation().getY() < 56.0 || holdingTool) {
                    refreshEffect(player, PotionEffectType.HASTE, 60, 1); // Haste II
                }
                if (player.isInWater()) {
                    refreshEffect(player, PotionEffectType.SLOWNESS, 50, 0);
                }
            }
            case AIR -> refreshEffect(player, PotionEffectType.SPEED, 80, 0);
            case LIGHTNING -> {
                int amp = (player.getWorld().hasStorm() || player.isInRain()) ? 1 : 0;
                refreshEffect(player, PotionEffectType.SPEED, 60, amp);
            }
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
                    refreshEffect(player, PotionEffectType.SPEED, 45, 0);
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
                kbAttr.addTransientModifier(new AttributeModifier(earthKbKey, 0.50, AttributeModifier.Operation.ADD_NUMBER));
            }
        }
        AttributeInstance spdAttr = player.getAttribute(Attribute.ATTACK_SPEED);
        if (spdAttr != null) {
            spdAttr.removeModifier(airAtkSpdKey);
            if (element == Element.AIR) {
                spdAttr.addTransientModifier(new AttributeModifier(airAtkSpdKey, 0.15, AttributeModifier.Operation.ADD_SCALAR));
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
        if (kbAttr != null) {
            kbAttr.removeModifier(earthKbKey);
        }
        AttributeInstance spdAttr = player.getAttribute(Attribute.ATTACK_SPEED);
        if (spdAttr != null) {
            spdAttr.removeModifier(airAtkSpdKey);
        }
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
        if (data.getLevel() < slot) {
            plugin.sendPrefixed(player, "&cSkill &e[" + slot + ": " + element.getSkillName(slot)
                    + "] &cunlocks at &eLevel " + slot + "&c! Use &f/element upgrade&c.");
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
            manaCost *= 1.30; // Desiccation weakness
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
            case 2 -> 16.0;
            case 3 -> 28.0;
            default -> 11.0;
        };
    }

    public double getSkillManaCost(Element el, int slot) {
        String path = "elements." + el.getConfigKey() + ".skills." + slot + ".mana";
        if (plugin.getConfig().contains(path)) {
            return plugin.getConfig().getDouble(path);
        }
        return switch (slot) {
            case 2 -> 40.0;
            case 3 -> 65.0;
            default -> 25.0;
        };
    }

    public double getSkillDamage(Element el, int slot) {
        String path = "elements." + el.getConfigKey() + ".skills." + slot + ".damage";
        return plugin.getConfig().getDouble(path, switch (slot) {
            case 2 -> 6.0;
            case 3 -> 10.5;
            default -> 5.5;
        });
    }

    private boolean castFire(Player p, int slot) {
        double dmg = getSkillDamage(Element.FIRE, slot);
        switch (slot) {
            case 1 -> {
                Vector dir = p.getEyeLocation().getDirection().normalize();
                LargeFireball fb = p.launchProjectile(LargeFireball.class);
                fb.setYield(0.0f);
                fb.setIsIncendiary(false);
                fb.setDirection(dir);
                fb.setAcceleration(dir.clone().multiply(0.14));
                fb.getPersistentDataContainer().set(fireballDamageKey, PersistentDataType.DOUBLE, dmg);
                fb.getPersistentDataContainer().set(fireballRadiusKey, PersistentDataType.DOUBLE, 3.5);
                fb.getPersistentDataContainer().set(fireballCasterKey, PersistentDataType.STRING, p.getUniqueId().toString());
                p.getWorld().playSound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.0f, 1.0f);
                p.getWorld().spawnParticle(Particle.FLAME, p.getEyeLocation().add(dir), 18, 0.25, 0.25, 0.25, 0.05);
                return true;
            }
            case 2 -> {
                Vector boost = p.getLocation().getDirection().normalize().multiply(1.45);
                boost.setY(Math.max(boost.getY(), 0.28));
                p.setVelocity(boost);
                for (Entity e : p.getNearbyEntities(4.5, 3.0, 4.5)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.setFireTicks(Math.max(t.getFireTicks(), 60));
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.0f, 1.1f);
                p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 32, 0.6, 0.4, 0.6, 0.08);
                return true;
            }
            default -> {
                for (Entity e : p.getNearbyEntities(6.0, 4.0, 6.0)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.setFireTicks(Math.max(t.getFireTicks(), 100));
                        Vector away = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                        if (away.lengthSquared() > 0.001) away.normalize().multiply(1.1);
                        away.setY(0.55);
                        t.setVelocity(away);
                    }
                }
                p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 120, 0));
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.9f);
                p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 65, 2.5, 0.8, 2.5, 0.12);
                p.getWorld().spawnParticle(Particle.LAVA, p.getLocation().add(0, 0.6, 0), 25, 2.0, 0.4, 2.0, 0.05);
                return true;
            }
        }
    }

    private boolean castWater(Player p, int slot) {
        double dmg = getSkillDamage(Element.WATER, slot);
        switch (slot) {
            case 1 -> {
                Vector boost = p.getLocation().getDirection().normalize().multiply(1.55);
                boost.setY(Math.max(boost.getY(), 0.25));
                p.setVelocity(boost);
                heal(p, 6.0);
                for (Entity e : p.getNearbyEntities(3.5, 2.5, 3.5)) {
                    if (e instanceof LivingEntity t) {
                        damageWithProtectionCheck(t, p, dmg);
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_DOLPHIN_SPLASH, 1.0f, 1.1f);
                p.getWorld().spawnParticle(Particle.SPLASH, p.getLocation().add(0, 1, 0), 35, 0.6, 0.5, 0.6, 0.15);
                return true;
            }
            case 2 -> {
                for (Entity e : p.getNearbyEntities(6.0, 4.0, 6.0)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        Vector pull = p.getLocation().toVector().subtract(t.getLocation().toVector());
                        if (pull.lengthSquared() > 0.001) pull.normalize().multiply(0.9);
                        pull.setY(0.35);
                        t.setVelocity(pull);
                        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1.0f, 1.0f);
                p.getWorld().spawnParticle(Particle.BUBBLE_POP, p.getLocation().add(0, 1, 0), 40, 2.2, 0.8, 2.2, 0.1);
                return true;
            }
            default -> {
                heal(p, 8.0);
                p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
                for (Entity e : p.getNearbyEntities(5.5, 4.0, 5.5)) {
                    if (e instanceof Player ally && plugin.getClanManager().areAlliedOrSameClan(p.getUniqueId(), ally.getUniqueId())) {
                        heal(ally, 6.0);
                        ally.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
                    } else if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        Vector push = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                        if (push.lengthSquared() > 0.001) push.normalize().multiply(1.1);
                        push.setY(0.5);
                        t.setVelocity(push);
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.2f);
                p.getWorld().spawnParticle(Particle.FALLING_WATER, p.getLocation().add(0, 1.5, 0), 50, 2.5, 1.0, 2.5, 0.1);
                return true;
            }
        }
    }

    private boolean castEarth(Player p, int slot) {
        double dmg = getSkillDamage(Element.EARTH, slot);
        switch (slot) {
            case 1 -> {
                List<LivingEntity> hits = new ArrayList<>();
                for (Entity e : p.getNearbyEntities(5.5, 3.5, 5.5)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        hits.add(t);
                        Vector away = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                        if (away.lengthSquared() > 0.001) away.normalize().multiply(0.45);
                        away.setY(0.92);
                        t.setVelocity(away);
                    }
                }
                if (!hits.isEmpty()) {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        List<Location> webs = new ArrayList<>();
                        List<Location> base = new ArrayList<>();
                        for (LivingEntity target : hits) {
                            if (!target.isValid() || target.isDead()) continue;
                            Location f = target.getLocation().getBlock().getLocation();
                            webs.add(f);
                            base.add(f.clone().add(1, 0, 0));
                            base.add(f.clone().add(-1, 0, 0));
                            base.add(f.clone().add(0, 0, 1));
                            base.add(f.clone().add(0, 0, -1));
                        }
                        tempBlocks.placeTemporaryBlocks(base, Material.DIRT, 60L);
                        tempBlocks.placeTemporaryBlocks(webs, Material.COBWEB, 60L);
                    }, 6L);
                }
                p.getWorld().playSound(p.getLocation(), Sound.ITEM_MACE_SMASH_GROUND, 1.0f, 0.85f);
                p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation().add(0, 0.3, 0), 40, 1.8, 0.25, 1.8, 0.1, Material.DIRT.createBlockData());
                return true;
            }
            case 2 -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 100, 1)); // Absorption II = 8 HP
                Location c = p.getLocation().getBlock().getLocation();
                List<Location> wall = new ArrayList<>();
                for (int y = 0; y <= 2; y++) {
                    for (int d = -2; d <= 2; d++) {
                        wall.add(c.clone().add(d, y, -2));
                        wall.add(c.clone().add(d, y, 2));
                        wall.add(c.clone().add(-2, y, d));
                        wall.add(c.clone().add(2, y, d));
                    }
                }
                tempBlocks.placeTemporaryBlocks(wall, Material.POLISHED_BASALT, 80L);
                for (Entity e : p.getNearbyEntities(4.5, 3.0, 4.5)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        Vector push = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                        if (push.lengthSquared() > 0.001) push.normalize().multiply(0.95);
                        push.setY(0.45);
                        t.setVelocity(push);
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ITEM_MACE_SMASH_GROUND, 1.0f, 0.65f);
                return true;
            }
            default -> {
                Vector dir = p.getLocation().getDirection().setY(0);
                if (dir.lengthSquared() < 0.001) dir = new Vector(0, 0, 1);
                dir.normalize();
                Location cursor = p.getLocation().clone().add(0, 0.5, 0);
                List<Location> spikes = new ArrayList<>();
                for (int step = 2; step <= 12; step++) {
                    Location pt = cursor.clone().add(dir.clone().multiply(step));
                    spikes.add(pt.getBlock().getLocation());
                    p.getWorld().spawnParticle(Particle.BLOCK, pt, 10, 0.4, 0.4, 0.4, 0.05, Material.POLISHED_DEEPSLATE.createBlockData());
                    for (Entity e : pt.getWorld().getNearbyEntities(pt, 2.2, 2.5, 2.2)) {
                        if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 2));
                            t.setVelocity(new Vector(0, 0.7, 0));
                        }
                    }
                }
                tempBlocks.placeTemporaryBlocks(spikes, Material.DRIPSTONE_BLOCK, 50L);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 0.7f);
                return true;
            }
        }
    }

    private boolean castAir(Player p, int slot) {
        double dmg = getSkillDamage(Element.AIR, slot);
        switch (slot) {
            case 1 -> {
                Vector dir = p.getLocation().getDirection().setY(0);
                if (dir.lengthSquared() > 0.001) dir.normalize().multiply(1.0);
                dir.setY(1.15);
                p.setVelocity(dir);
                for (Entity e : p.getNearbyEntities(4.0, 3.0, 4.0)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        Vector knock = t.getLocation().toVector().subtract(p.getLocation().toVector());
                        if (knock.lengthSquared() > 0.001) knock.normalize().multiply(0.85);
                        knock.setY(0.55);
                        t.setVelocity(knock);
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0f, 1.0f);
                p.getWorld().spawnParticle(Particle.GUST_EMITTER_LARGE, p.getLocation().add(0, 0.5, 0), 2, 0.3, 0.2, 0.3, 0.0);
                return true;
            }
            case 2 -> {
                Location targetLoc = p.getEyeLocation().add(p.getEyeLocation().getDirection().normalize().multiply(7.5));
                for (Entity e : targetLoc.getWorld().getNearbyEntities(targetLoc, 4.5, 4.5, 4.5)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.setVelocity(new Vector(0, 0.95, 0));
                    }
                }
                p.getWorld().spawnParticle(Particle.GUST, targetLoc, 28, 1.5, 1.0, 1.5, 0.08);
                p.getWorld().playSound(targetLoc, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0f, 1.3f);
                return true;
            }
            default -> {
                Location center = p.getLocation().clone();
                for (int wave = 0; wave < 4; wave++) {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        center.getWorld().spawnParticle(Particle.GUST, center.clone().add(0, 1.2, 0), 30, 3.0, 1.5, 3.0, 0.08);
                        for (Entity e : center.getWorld().getNearbyEntities(center, 7.5, 5.0, 7.5)) {
                            if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg / 4.0)) {
                                Vector spin = t.getLocation().toVector().subtract(center.toVector()).setY(0);
                                if (spin.lengthSquared() > 0.001) spin.normalize().multiply(0.55);
                                spin.setY(0.52);
                                t.setVelocity(spin);
                            }
                        }
                    }, wave * 20L);
                }
                p.getWorld().playSound(center, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.1f, 0.8f);
                return true;
            }
        }
    }

    private boolean castLightning(Player p, int slot) {
        double dmg = getSkillDamage(Element.LIGHTNING, slot);
        switch (slot) {
            case 1 -> {
                LivingEntity target = raycastLiving(p, 18.0, 1.8);
                Location strikeLoc = target != null ? target.getLocation()
                        : p.getEyeLocation().add(p.getEyeLocation().getDirection().normalize().multiply(12.0));
                strikeLoc.getWorld().strikeLightningEffect(strikeLoc);
                for (Entity e : strikeLoc.getWorld().getNearbyEntities(strikeLoc, 3.0, 3.0, 3.0)) {
                    if (e instanceof LivingEntity t) {
                        damageWithProtectionCheck(t, p, dmg);
                    }
                }
                return true;
            }
            case 2 -> {
                if (p.getLocation().getBlock().getType() == Material.COBWEB) {
                    plugin.sendPrefixed(p, "&eGrounding Earth blocks your Flash Step while trapped in cobwebs!");
                    return false;
                }
                Vector dir = p.getLocation().getDirection().normalize();
                Location dest = p.getLocation().clone();
                for (int i = 1; i <= 10; i++) {
                    Location next = p.getLocation().clone().add(dir.clone().multiply(i));
                    if (next.getBlock().getType().isSolid() || next.clone().add(0, 1, 0).getBlock().getType().isSolid()) {
                        break;
                    }
                    dest = next;
                }
                p.teleport(dest);
                dest.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, dest.clone().add(0, 1, 0), 35, 1.2, 0.6, 1.2, 0.15);
                dest.getWorld().playSound(dest, Sound.ITEM_TRIDENT_THUNDER, 0.9f, 1.4f);
                for (Entity e : dest.getWorld().getNearbyEntities(dest, 4.0, 3.0, 4.0)) {
                    if (e instanceof LivingEntity t) {
                        damageWithProtectionCheck(t, p, dmg);
                    }
                }
                return true;
            }
            default -> {
                Location center = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(6.0));
                for (int wave = 0; wave < 3; wave++) {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        center.getWorld().strikeLightningEffect(center);
                        center.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, center.clone().add(0, 1, 0), 40, 2.5, 1.0, 2.5, 0.2);
                        for (Entity e : center.getWorld().getNearbyEntities(center, 6.5, 4.0, 6.5)) {
                            if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg / 3.0)) {
                                t.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 0));
                            }
                        }
                    }, wave * 12L);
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
                LivingEntity target = raycastLiving(p, 16.0, 2.0);
                Vector dir = p.getEyeLocation().getDirection().normalize();
                for (int i = 1; i <= 15; i++) {
                    Location pt = p.getEyeLocation().add(dir.clone().multiply(i));
                    pt.getWorld().spawnParticle(Particle.SQUID_INK, pt, 3, 0.12, 0.12, 0.12, 0.01);
                }
                if (target != null && damageWithProtectionCheck(target, p, dmg)) {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0));
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.8f, 1.2f);
                return true;
            }
            case 2 -> {
                LivingEntity target = raycastLiving(p, 12.0, 2.6);
                if (target != null && canHarm(target, p)) {
                    Vector back = target.getLocation().getDirection().setY(0).normalize().multiply(-1.6);
                    Location behind = target.getLocation().clone().add(back);
                    behind.setDirection(target.getLocation().toVector().subtract(behind.toVector()));
                    if (!behind.getBlock().getType().isSolid()) {
                        p.teleport(behind);
                    }
                    if (damageWithProtectionCheck(target, p, dmg)) {
                        target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 50, 0));
                    }
                } else {
                    Vector fwd = p.getLocation().getDirection().normalize();
                    Location next = p.getLocation().clone().add(fwd.multiply(7.0));
                    if (!next.getBlock().getType().isSolid()) {
                        p.teleport(next);
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.8f);
                p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 30, 0.6, 0.8, 0.6, 0.1);
                return true;
            }
            default -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 80, 0));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 1));
                for (Entity e : p.getNearbyEntities(8.0, 4.5, 8.0)) {
                    if (e instanceof LivingEntity t && damageWithProtectionCheck(t, p, dmg)) {
                        t.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 80, 0));
                        t.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 80, 1));
                    }
                }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 1.0f, 0.65f);
                p.getWorld().spawnParticle(Particle.SQUID_INK, p.getLocation().add(0, 1, 0), 60, 3.0, 1.2, 3.0, 0.08);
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
