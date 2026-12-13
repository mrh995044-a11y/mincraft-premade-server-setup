package gg.cybercraft.elementalsmp.service;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.manager.CooldownManager;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.manager.TemporaryBlockManager;
import gg.cybercraft.elementalsmp.model.Element;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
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
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AbilityService {

    private final ElementalSmpPlugin plugin;
    private final CooldownManager cooldowns;
    private final TemporaryBlockManager tempBlocks;
    private final NamespacedKey fireballDamageKey;
    private final NamespacedKey fireballRadiusKey;
    private final NamespacedKey fireballCasterKey;
    private final NamespacedKey earthHpKey;
    private final Map<UUID, Boolean> damageCheckResults = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> hudBars = new ConcurrentHashMap<>();
    private final Set<UUID> tempDisplays = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> overchargeUntil = new ConcurrentHashMap<>();
    private final Map<UUID, Long> tier1BurstCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> aegisCooldowns = new ConcurrentHashMap<>();

    public boolean hasOvercharge(UUID id) {
        Long until = overchargeUntil.get(id);
        return until != null && System.currentTimeMillis() < until;
    }

    public void armOvercharge(Player player) {
        overchargeUntil.put(player.getUniqueId(), System.currentTimeMillis() + 5000L);
    }

    public boolean consumeOverchargeStrike(Player caster, LivingEntity victim, Element el) {
        Long until = overchargeUntil.remove(caster.getUniqueId());
        if (until == null || System.currentTimeMillis() >= until || el == null) {
            return false;
        }
        Location vLoc = victim.getLocation().add(0, 1.0, 0);
        Material burstMat = switch (el) {
            case FIRE -> Material.MAGMA_BLOCK;
            case WATER -> Material.PRISMARINE_BRICKS;
            case EARTH -> Material.EMERALD_BLOCK;
            case AIR -> Material.QUARTZ_BLOCK;
            case LIGHTNING -> Material.GOLD_BLOCK;
            case ICE -> Material.BLUE_ICE;
            case NATURE -> Material.FLOWERING_AZALEA_LEAVES;
            case SHADOW -> Material.CRYING_OBSIDIAN;
        };
        spawnExpandingRing3D(vLoc, burstMat, 0.7, 3.0, 6, 14L);
        vLoc.getWorld().spawnParticle(Particle.END_ROD, vLoc, 18, 0.45, 0.45, 0.45, 0.08);
        vLoc.getWorld().playSound(vLoc, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.1f, 1.3f);
        switch (el) {
            case FIRE -> victim.setFireTicks(Math.max(victim.getFireTicks(), 100));
            case WATER, ICE -> {
                victim.setFreezeTicks(Math.max(victim.getFreezeTicks(), 120));
                victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
            }
            case LIGHTNING -> vLoc.getWorld().strikeLightningEffect(victim.getLocation());
            case NATURE -> victim.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 80, 1));
            case SHADOW -> {
                victim.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 1));
                heal(caster, 2.5);
            }
            case EARTH, AIR -> {
                Vector push = victim.getLocation().toVector().subtract(caster.getLocation().toVector()).setY(0);
                if (push.lengthSquared() < 0.01) push = caster.getLocation().getDirection();
                victim.setVelocity(push.normalize().multiply(0.9).setY(0.45));
            }
        }
        plugin.sendPrefixed(caster, el.getColoredName() + " &e&l⚡ RESONANCE OVERCHARGE STRIKE! &7(+3.5 Elemental Burst)");
        return true;
    }

    public boolean activateTier1QuickBurst(Player player, PlayerData data) {
        if (!plugin.isEnabledWorld(player.getWorld())) return false;
        Element el = data.getElement();
        if (el == null) return false;
        if (el == Element.WATER) {
            activateRiptideDash(player, data);
            return true;
        }
        if (el == Element.SHADOW) {
            activateSkill(player, data, 1);
            return true;
        }
        long now = System.currentTimeMillis();
        Long readyAt = tier1BurstCooldowns.get(player.getUniqueId());
        if (readyAt != null && now < readyAt) {
            long rem = Math.max(1L, (readyAt - now) / 1000L);
            plugin.sendPrefixed(player, el.getColoredName() + " &eTier 1 Surge recharging: &f" + rem + "s");
            return false;
        }
        tier1BurstCooldowns.put(player.getUniqueId(), now + 6000L);
        Location c = player.getLocation();
        Vector dir = player.getEyeLocation().getDirection().normalize();
        switch (el) {
            case FIRE -> {
                player.setVelocity(dir.clone().multiply(0.95).setY(0.32));
                spawnExpandingRing3D(c.clone().add(0, 0.8, 0), Material.ORANGE_STAINED_GLASS, 0.7, 2.8, 6, 14L);
                for (Entity near : c.getWorld().getNearbyEntities(c.clone().add(dir.clone().multiply(2.0)), 3.0, 2.5, 3.0)) {
                    if (near instanceof LivingEntity le && damageWithProtectionCheck(le, player, 3.5)) {
                        le.setFireTicks(80);
                    }
                }
                c.getWorld().playSound(c, Sound.ITEM_FIRECHARGE_USE, 1.0f, 1.1f);
                plugin.sendPrefixed(player, "&c&l🔥 Ember Dash!");
            }
            case EARTH -> {
                spawnTempPillar(c.clone().add(dir.clone().multiply(2.4)), Material.DEEPSLATE, 0.9f, 1.9f, 16L);
                for (Entity near : c.getWorld().getNearbyEntities(c.clone().add(dir.clone().multiply(2.2)), 3.2, 2.5, 3.2)) {
                    if (near instanceof LivingEntity le && damageWithProtectionCheck(le, player, 3.5)) {
                        le.setVelocity(new Vector(0, 0.55, 0));
                    }
                }
                c.getWorld().playSound(c, Sound.BLOCK_STONE_BREAK, 1.2f, 0.7f);
                plugin.sendPrefixed(player, "&a&l🪨 Tectonic Spike!");
            }
            case AIR -> {
                Vector leap = dir.clone().multiply(1.1);
                leap.setY(0.75);
                player.setVelocity(leap);
                spawnExpandingRing3D(c.clone().add(0, 0.3, 0), Material.WHITE_STAINED_GLASS, 0.8, 2.6, 6, 14L);
                c.getWorld().playSound(c, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0f, 1.3f);
                plugin.sendPrefixed(player, "&f&l☁ Gale Vault!");
            }
            case LIGHTNING -> {
                Location hit = c.clone().add(dir.clone().multiply(10.0));
                spawnBeamDisplay(player.getEyeLocation(), hit, Material.YELLOW_STAINED_GLASS, 0.16f, 12L);
                for (double d = 1.5; d <= 11.0; d += 1.0) {
                    Location pt = player.getEyeLocation().add(dir.clone().multiply(d));
                    for (Entity near : pt.getWorld().getNearbyEntities(pt, 1.4, 1.4, 1.4)) {
                        if (near instanceof LivingEntity le && damageWithProtectionCheck(le, player, 4.0)) {
                            le.getWorld().strikeLightningEffect(le.getLocation());
                        }
                    }
                }
                c.getWorld().playSound(c, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.9f, 1.6f);
                plugin.sendPrefixed(player, "&e&l⚡ Static Snap!");
            }
            case ICE -> {
                spawnBeamDisplay(player.getEyeLocation(), player.getEyeLocation().add(dir.clone().multiply(10.0)),
                        Material.BLUE_ICE, 0.18f, 12L);
                for (double d = 1.5; d <= 10.5; d += 1.0) {
                    Location pt = player.getEyeLocation().add(dir.clone().multiply(d));
                    for (Entity near : pt.getWorld().getNearbyEntities(pt, 1.4, 1.4, 1.4)) {
                        if (near instanceof LivingEntity le && damageWithProtectionCheck(le, player, 3.5)) {
                            le.setFreezeTicks(100);
                            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 1));
                        }
                    }
                }
                c.getWorld().playSound(c, Sound.BLOCK_GLASS_BREAK, 1.0f, 1.5f);
                plugin.sendPrefixed(player, "&3&l❄ Frost Lance!");
            }
            case NATURE -> {
                spawnExpandingRing3D(c.clone().add(0, 0.9, 0), Material.FLOWERING_AZALEA_LEAVES, 0.8, 3.2, 6, 16L);
                heal(player, 3.0);
                for (Entity near : c.getWorld().getNearbyEntities(c, 3.8, 2.5, 3.8)) {
                    if (near instanceof LivingEntity le && damageWithProtectionCheck(le, player, 3.0)) {
                        le.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 0));
                    }
                }
                c.getWorld().playSound(c, Sound.BLOCK_AZALEA_LEAVES_BREAK, 1.1f, 1.2f);
                plugin.sendPrefixed(player, "&2&l🌿 Thorn Lash!");
            }
            default -> {}
        }
        armOvercharge(player);
        data.incrementQuestSkillCasts();
        return true;
    }

    public void cleanupAllTempDisplays() {
        for (UUID id : tempDisplays) {
            Entity entity = Bukkit.getEntity(id);
            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }
        tempDisplays.clear();
    }

    public AbilityService(ElementalSmpPlugin plugin, CooldownManager cooldowns, TemporaryBlockManager tempBlocks) {
        this.plugin = plugin;
        this.cooldowns = cooldowns;
        this.tempBlocks = tempBlocks;
        this.fireballDamageKey = new NamespacedKey(plugin, "fireball_damage");
        this.fireballRadiusKey = new NamespacedKey(plugin, "fireball_radius");
        this.fireballCasterKey = new NamespacedKey(plugin, "fireball_caster");
        this.earthHpKey = new NamespacedKey(plugin, "earth_bonus_hearts");
    }

    public NamespacedKey getFireballDamageKey() { return fireballDamageKey; }
    public NamespacedKey getFireballRadiusKey() { return fireballRadiusKey; }
    public NamespacedKey getFireballCasterKey() { return fireballCasterKey; }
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
        long hours = secs / 3600L;
        long mins = (secs % 3600L) / 60L;
        long remSecs = secs % 60L;
        if (hours > 0) {
            return hours + "h " + String.format("%02dm", mins);
        }
        return mins + "m " + String.format("%02ds", remSecs);
    }

    public static boolean isSkyTempleSafezone(Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        if (!"elemental_smp".equals(loc.getWorld().getName())) return false;
        return Math.abs(loc.getX()) <= 44.0
                && Math.abs(loc.getZ()) <= 44.0
                && loc.getY() >= 175.0
                && loc.getY() <= 246.0;
    }

    public boolean canHarm(LivingEntity target, Player caster) {
        if (target.getUniqueId().equals(caster.getUniqueId())) {
            return false;
        }
        if (target.hasMetadata("NPC")) {
            return false;
        }
        if (isSkyTempleSafezone(caster.getLocation()) || isSkyTempleSafezone(target.getLocation())) {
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
        double adjusted = applyOffensiveModifier(caster, amount);
        UUID id = target.getUniqueId();
        damageCheckResults.put(id, Boolean.FALSE);
        try {
            target.damage(adjusted, caster);
            return Boolean.TRUE.equals(damageCheckResults.get(id));
        } finally {
            damageCheckResults.remove(id);
        }
    }

    public boolean dealArmorPiercingDamage(LivingEntity target, Player caster, double amount) {
        if (!canHarm(target, caster)) {
            return false;
        }
        // Protection probe ensures WorldGuard / GriefPrevention safezones block damage cleanly
        if (!damageWithProtectionCheck(target, caster, 0.01)) {
            return false;
        }
        target.setNoDamageTicks(0);
        double remaining = Math.max(0.0, amount - 0.01);
        double hp = target.getHealth();
        if (hp <= remaining) {
            target.setHealth(Math.min(hp, 0.5));
            target.damage(100.0, caster);
        } else {
            target.setHealth(Math.max(0.5, hp - remaining));
            target.playHurtAnimation(0.0f);
        }
        return true;
    }

    private double applyOffensiveModifier(Player caster, double amount) {
        PlayerData data = plugin.getDataManager().getOrCreate(caster.getUniqueId());
        double scaled = amount * (1.0 + data.getAscensionPower() * 0.04);
        if (data.getElement() == Element.AIR && caster.getLocation().getY() < 16.0) {
            return scaled * 0.90;
        }
        return scaled;
    }

    public boolean hasTalisman(Player player) {
        if (plugin.getItemManager().isCustomItem(player.getInventory().getItemInOffHand(), ItemManager.ID_TALISMAN)) {
            return true;
        }
        for (int i = 0; i < 9; i++) {
            if (plugin.getItemManager().isCustomItem(player.getInventory().getItem(i), ItemManager.ID_TALISMAN)) {
                return true;
            }
        }
        return false;
    }

    public double getMaxMana(Player player, PlayerData data) {
        double base = switch (data.getLevel()) {
            case 2 -> 125.0;
            case 3 -> 150.0;
            default -> 100.0;
        };
        if (hasTalisman(player)) {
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
        base *= (1.0 + data.getAscensionPower() * 0.10);
        if (hasTalisman(player)) {
            base *= 1.15;
        }
        return base;
    }

    public void tickHudAndMana(Player player, PlayerData data) {
        if (!plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        Element element = data.getElement();
        if (element == null) {
            player.sendActionBar(plugin.color("&6⚡ &eChoose your Starter Element in &b/element select"));
            return;
        }
        double maxMana = getMaxMana(player, data);
        double regenHalfSec = getManaRegenPerSecond(player, data) * 0.5;
        double current = Math.min(maxMana, data.getMana() + regenHalfSec);
        data.setMana(current);

        StringBuilder sb = new StringBuilder();
        sb.append(element.getColoredName())
                .append(" &8[&eT").append(data.getLevel()).append(" &d⚡P").append(data.getAscensionPower()).append("&8] ");

        if (element == Element.SHADOW) {
            appendSlotStatus(sb, player, data, 1);
            sb.append(" &8| ");
        } else if (element == Element.AIR) {
            long dj = cooldowns.getDoubleJumpRemainingMillis(player.getUniqueId());
            sb.append(dj <= 0L ? "&a[DJ:Ready]" : "&e[DJ:" + String.format("%.1fs", dj / 1000.0) + "]").append(" &8| ");
        } else if (element == Element.WATER) {
            long rip = cooldowns.getRiptideDashRemainingMillis(player.getUniqueId());
            sb.append(rip <= 0L ? "&a[Dash:Ready]" : "&e[Dash:" + String.format("%.1fs", rip / 1000.0) + "]").append(" &8| ");
        }

        appendSlotStatus(sb, player, data, 2);
        sb.append(" &8| ");
        appendSlotStatus(sb, player, data, 3);
        if (data.isPhaseTwoAwakened()) {
            long fusMs = cooldowns.getRemainingMillis(player.getUniqueId(), 4);
            sb.append(" &8| ").append(fusMs <= 0L ? "&d[Fusion:Ready]" : "&e[Fus:" + String.format("%.0fs", fusMs / 1000.0) + "]");
        }
        if (hasOvercharge(player.getUniqueId())) {
            sb.append(" &e&l⚡OVERCHARGE!");
        }

        // Ascension P2+ Emergency Elemental Aegis below 4 hearts (45s internal CD)
        if (data.getAscensionPower() >= 2
                && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)
                && player.getHealth() > 0.0 && player.getHealth() <= 8.0) {
            long now = System.currentTimeMillis();
            Long ready = aegisCooldowns.get(player.getUniqueId());
            if (ready == null || now >= ready) {
                aegisCooldowns.put(player.getUniqueId(), now + 45_000L);
                player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 1));
                spawnRotatingHalo3D(player, Material.AMETHYST_BLOCK, Material.SEA_LANTERN, 1.7, 1.1, 6, 36L);
                player.getWorld().playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 0.7f, 1.5f);
                plugin.sendPrefixed(player, "&d&l🛡 ASCENSION AEGIS! &fLow-HP barrier activated (+4 Absorption Hearts)!");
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
            case WATER -> BossBar.Color.BLUE;
            case EARTH, NATURE -> BossBar.Color.GREEN;
            case AIR, ICE -> BossBar.Color.WHITE;
            case LIGHTNING -> BossBar.Color.YELLOW;
            case SHADOW -> BossBar.Color.PURPLE;
        };
        Particle aura = switch (element) {
            case FIRE -> Particle.FLAME;
            case WATER -> Particle.SPLASH;
            case EARTH -> Particle.HAPPY_VILLAGER;
            case AIR -> Particle.CLOUD;
            case LIGHTNING -> Particle.ELECTRIC_SPARK;
            case ICE -> Particle.SNOWFLAKE;
            case NATURE -> Particle.SPORE_BLOSSOM_AIR;
            case SHADOW -> Particle.PORTAL;
        };
        player.getWorld().spawnParticle(aura, player.getLocation().add(0, 0.35, 0), 3, 0.35, 0.25, 0.35, 0.01);
        String barTitle = element.getColoredName()
                + " &8[&eT" + data.getLevel() + " &d⚡P" + data.getAscensionPower() + "&8] &8• &b✦ "
                + (int) Math.floor(current) + "&7/&b" + (int) maxMana
                + (data.isPhaseTwoAwakened() ? " &8• &d/element fusion" : " &8• &7RMB: T2 &8| &7Shift+RMB: T3");
        BossBar bar = hudBars.computeIfAbsent(player.getUniqueId(),
                id -> BossBar.bossBar(plugin.color(barTitle), progress, barColor, BossBar.Overlay.NOTCHED_10));
        bar.name(plugin.color(barTitle));
        bar.progress(progress);
        bar.color(barColor);
        player.showBossBar(bar);
    }

    private void appendSlotStatus(StringBuilder sb, Player player, PlayerData data, int slot) {
        if (data.getLevel() < slot) {
            sb.append("&8[T").append(slot).append(" Locked]");
            return;
        }
        long rem = cooldowns.getRemainingMillis(player.getUniqueId(), slot);
        if (rem <= 0L) {
            sb.append("&a[T").append(slot).append(":Ready]");
        } else {
            sb.append("&e[T").append(slot).append(":").append(String.format("%.1fs", rem / 1000.0)).append("]");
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
        syncAttributePassive(player, element);

        // Air Tier 1 Double Jump readiness while in Survival / Adventure
        if (element == Element.AIR
                && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)) {
            if (player.isOnGround() && cooldowns.getDoubleJumpRemainingMillis(player.getUniqueId()) <= 0L) {
                player.setAllowFlight(true);
            }
        } else if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
            if (player.getAllowFlight() && !player.hasPermission("essentials.fly")) {
                player.setAllowFlight(false);
                player.setFlying(false);
            }
        }

        switch (element) {
            case FIRE -> refreshEffect(player, PotionEffectType.FIRE_RESISTANCE, 80, 0);
            case WATER -> {
                refreshEffect(player, PotionEffectType.WATER_BREATHING, 80, 0);
                refreshEffect(player, PotionEffectType.DOLPHINS_GRACE, 80, 0);
            }
            case EARTH -> {
                // Haste I underground (Y <= 62 or enclosed cave)
                boolean underground = player.getLocation().getY() <= 62.0
                        || player.getLocation().getBlock().getLightFromSky() <= 4;
                if (underground) {
                    refreshEffect(player, PotionEffectType.HASTE, 80, 0);
                }
            }
            case AIR -> refreshEffect(player, PotionEffectType.SPEED, 80, 0);
            case LIGHTNING -> refreshEffect(player, PotionEffectType.SPEED, 80, 1);
            case ICE -> player.setFreezeTicks(0);
            case NATURE -> {
                refreshEffect(player, PotionEffectType.REGENERATION, 80, 0);
                player.removePotionEffect(PotionEffectType.POISON);
            }
            case SHADOW -> {
                refreshEffect(player, PotionEffectType.SPEED, 80, 0);
                refreshEffect(player, PotionEffectType.NIGHT_VISION, 260, 0);
            }
        }
    }

    private void syncAttributePassive(Player player, Element element) {
        AttributeInstance hpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.removeModifier(earthHpKey);
            if (element == Element.EARTH) {
                hpAttr.addTransientModifier(new AttributeModifier(earthHpKey, 4.0, AttributeModifier.Operation.ADD_NUMBER));
            } else if (player.getHealth() > hpAttr.getValue()) {
                player.setHealth(hpAttr.getValue());
            }
        }
    }

    public void clearPassives(Player player) {
        BossBar bar = hudBars.remove(player.getUniqueId());
        if (bar != null) {
            player.hideBossBar(bar);
        }
        AttributeInstance hpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.removeModifier(earthHpKey);
            if (player.getHealth() > hpAttr.getValue()) {
                player.setHealth(hpAttr.getValue());
            }
        }
        if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
        for (PotionEffectType t : List.of(
                PotionEffectType.FIRE_RESISTANCE,
                PotionEffectType.WATER_BREATHING,
                PotionEffectType.DOLPHINS_GRACE,
                PotionEffectType.HASTE,
                PotionEffectType.SPEED,
                PotionEffectType.NIGHT_VISION,
                PotionEffectType.INVISIBILITY,
                PotionEffectType.RESISTANCE)) {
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

    public void activateRiptideDash(Player player, PlayerData data) {
        if (!plugin.isEnabledWorld(player.getWorld()) || data.getElement() != Element.WATER) {
            return;
        }
        if (!player.isInWater() && !player.isInRain()) {
            plugin.sendPrefixed(player, "&bRiptide Surge &7only triggers while in &fWater or Rain&7!");
            return;
        }
        long rem = cooldowns.getRiptideDashRemainingMillis(player.getUniqueId());
        if (rem > 0L) {
            plugin.sendPrefixed(player, "&bRiptide Surge &cis on cooldown (&f" + String.format("%.1fs", rem / 1000.0) + "&c).");
            return;
        }
        Vector dash = player.getLocation().getDirection().normalize().multiply(1.85);
        dash.setY(Math.max(dash.getY(), 0.35));
        player.setVelocity(dash);
        player.getWorld().spawnParticle(Particle.BUBBLE_POP, player.getLocation().add(0, 1.0, 0), 28, 0.5, 0.5, 0.5, 0.12);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1.0f, 1.15f);
        double cd = getDoubleConfig("elements.water.skills.1.cooldown", 6.0);
        cooldowns.setRiptideDashCooldown(player.getUniqueId(), cd);
        data.incrementQuestSkillCasts();
    }

    public void activateSkill(Player player, PlayerData data, int slot) {
        if (!plugin.isEnabledWorld(player.getWorld())) {
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.wrong-world",
                    "&cElemental powers are only active inside &6Elemental SMP&c!"));
            return;
        }
        Element element = data.getElement();
        if (element == null) {
            plugin.sendPrefixed(player, "&6Choose your Starter Element in the Sanctuary menu first!");
            plugin.getElementGui().openSelectGui(player, false);
            return;
        }
        if (slot == 1) {
            if (element == Element.WATER) {
                activateRiptideDash(player, data);
                return;
            }
            if (element != Element.SHADOW) {
                plugin.sendPrefixed(player, element.getColoredName() + " &eTier 1 &8» &f" + element.getSkillDesc(1));
                return;
            }
        }

        long silenceMs = cooldowns.getSilenceRemainingMillis(player.getUniqueId());
        if (silenceMs > 0L) {
            plugin.sendPrefixed(player, "&5&lVOID BANISHED! &7Abilities disabled for &f"
                    + String.format("%.1fs", silenceMs / 1000.0) + "&7!");
            return;
        }
        if (data.getLevel() < slot) {
            plugin.sendPrefixed(player, "&c" + element.getSkillName(slot) + " &cunlocks at &eTier " + slot
                    + " &8(" + slot + " Cores)! Kill players for &6Elemental Cores&c.");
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
        if (element == Element.WATER && player.getWorld().getEnvironment() == World.Environment.NETHER) {
            manaCost *= 1.20;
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
            case NATURE -> castNature(player, slot);
            case SHADOW -> castShadow(player, slot);
        };

        if (triggered) {
            data.setMana(data.getMana() - manaCost);
            data.incrementQuestSkillCasts();
            armOvercharge(player);
            double cd = getSkillCooldown(element, slot);
            if (hasTalisman(player)) {
                cd *= 0.85;
            }
            cooldowns.setCooldownSeconds(player.getUniqueId(), slot, cd);
        }
    }

    private boolean castFire(Player player, int slot) {
        double dmg = getSkillDamage(Element.FIRE, slot);
        if (slot == 2) {
            // Tier 2: Fireball Blast + 3D Solar Ring (15s CD)
            Location eye = player.getEyeLocation();
            Vector dir = eye.getDirection().normalize();
            LargeFireball fb = player.launchProjectile(LargeFireball.class, dir.multiply(1.45));
            fb.setYield(0.0f);
            fb.setIsIncendiary(false);
            fb.getPersistentDataContainer().set(fireballDamageKey, PersistentDataType.DOUBLE, dmg);
            fb.getPersistentDataContainer().set(fireballRadiusKey, PersistentDataType.DOUBLE, 4.2);
            fb.getPersistentDataContainer().set(fireballCasterKey, PersistentDataType.STRING, player.getUniqueId().toString());
            player.getWorld().spawnParticle(Particle.FLAME, eye.clone().add(dir.clone().multiply(1.1)), 22, 0.3, 0.3, 0.3, 0.06);
            spawnTempPillar(eye.clone().add(dir.clone().multiply(1.6)), Material.ORANGE_STAINED_GLASS, 0.65f, 0.65f, 12L);
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.0f, 0.95f);
            plugin.sendPrefixed(player, "&c&lFireball Blast!");
            return true;
        }
        // Tier 3: Inferno Dash (3D Flame Vortex Rings along dash)
        Vector dir = player.getLocation().getDirection().normalize().multiply(1.65);
        dir.setY(Math.max(dir.getY(), 0.28));
        player.setVelocity(dir);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0f, 0.8f);
        spawnExpandingRing3D(player.getLocation(), Material.MAGMA_BLOCK, 1.2, 4.5, 6, 18L);
        spawnRotatingHalo3D(player, Material.MAGMA_BLOCK, Material.ORANGE_STAINED_GLASS, 1.8, 1.0, 6, 22L);
        Set<UUID> hit = new HashSet<>();
        for (int t = 0; t <= 8; t += 2) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                Location c = player.getLocation().add(0, 0.9, 0);
                c.getWorld().spawnParticle(Particle.FLAME, c, 28, 0.65, 0.5, 0.65, 0.08);
                c.getWorld().spawnParticle(Particle.LAVA, c, 6, 0.4, 0.3, 0.4, 0.05);
                spawnTempPillar(c.clone().subtract(0, 0.5, 0), Material.ORANGE_STAINED_GLASS, 0.7f, 1.5f, 14L);
                for (Entity e : c.getWorld().getNearbyEntities(c, 3.0, 2.5, 3.0)) {
                    if (e instanceof LivingEntity le && hit.add(le.getUniqueId())) {
                        if (damageWithProtectionCheck(le, player, dmg)) {
                            le.setFireTicks(Math.max(le.getFireTicks(), 100));
                        }
                    }
                }
            }, t);
        }
        plugin.sendPrefixed(player, "&c&lInferno Dash!");
        return true;
    }

    private boolean castWater(Player player, int slot) {
        double dmg = getSkillDamage(Element.WATER, slot);
        if (slot == 2) {
            // Tier 2: Tidal Wave (Expanding 3D Prismarine Surge + heal allies, 20s CD)
            Location center = player.getLocation();
            center.getWorld().spawnParticle(Particle.SPLASH, center.clone().add(0, 0.8, 0), 80, 3.5, 0.7, 3.5, 0.25);
            center.getWorld().spawnParticle(Particle.BUBBLE_POP, center.clone().add(0, 0.8, 0), 40, 3.0, 0.6, 3.0, 0.1);
            center.getWorld().playSound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.1f, 0.85f);
            spawnExpandingRing3D(center, Material.PRISMARINE_BRICKS, 1.4, 5.2, 10, 22L);
            spawnExpandingRing3D(center.clone().add(0, 0.8, 0), Material.LIGHT_BLUE_STAINED_GLASS, 1.2, 4.8, 8, 22L);

            heal(player, 6.0);
            player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0, 2.0, 0), 5, 0.4, 0.3, 0.4);

            for (Entity near : center.getWorld().getNearbyEntities(center, 5.0, 4.0, 5.0)) {
                if (!(near instanceof LivingEntity target) || target.getUniqueId().equals(player.getUniqueId())) {
                    continue;
                }
                if (target instanceof Player other
                        && plugin.getClanManager().areAlliedOrSameClan(player.getUniqueId(), other.getUniqueId())) {
                    heal(other, 6.0);
                    other.getWorld().spawnParticle(Particle.HEART, other.getLocation().add(0, 2.0, 0), 5, 0.4, 0.3, 0.4);
                    continue;
                }
                if (canHarm(target, player)) {
                    if (dmg > 0) {
                        damageWithProtectionCheck(target, player, dmg);
                    }
                    Vector away = target.getLocation().toVector().subtract(center.toVector()).setY(0);
                    if (away.lengthSquared() < 0.01) away = new Vector(1, 0, 0);
                    target.setVelocity(away.normalize().multiply(1.65).setY(0.55));
                }
            }
            plugin.sendPrefixed(player, "&b&lTidal Wave!");
            return true;
        }

        // Tier 3: Prison of Ice (3s temporary packed-ice trap)
        LivingEntity target = findNearestTargetInFront(player, 14.0);
        Location trapCenter = target != null
                ? target.getLocation().getBlock().getLocation()
                : player.getLocation().add(player.getLocation().getDirection().normalize().multiply(5.0)).getBlock().getLocation();
        List<Location> shell = new ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 0; dy <= 3; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2 || dy == 3) {
                        shell.add(trapCenter.clone().add(dx, dy, dz));
                    }
                }
            }
        }
        tempBlocks.placeTemporaryBlocks(shell, Material.PACKED_ICE, 60L); // 3 seconds = 60 ticks
        spawnTempPillar(trapCenter.clone().add(0.5, 3.5, 0.5), Material.SEA_LANTERN, 1.8f, 0.55f, 56L);
        for (int i = 0; i < 4; i++) {
            double ang = Math.PI * 0.5 * i;
            spawnTempPillar(trapCenter.clone().add(0.5 + Math.cos(ang) * 2.5, 0, 0.5 + Math.sin(ang) * 2.5),
                    Material.BLUE_ICE, 0.65f, 3.8f, 56L);
        }
        if (target != null && canHarm(target, player)) {
            target.teleport(trapCenter.clone().add(0.5, 0.1, 0.5));
            target.setFreezeTicks(Math.max(target.getFreezeTicks(), 100));
            if (dmg > 0) damageWithProtectionCheck(target, player, dmg);
        }
        trapCenter.getWorld().spawnParticle(Particle.SNOWFLAKE, trapCenter.clone().add(0.5, 1.5, 0.5), 45, 1.5, 1.2, 1.5, 0.05);
        trapCenter.getWorld().playSound(trapCenter, Sound.BLOCK_GLASS_BREAK, 1.0f, 0.7f);
        plugin.sendPrefixed(player, "&b&lPrison of Ice! &7(3s Packed Ice trap)");
        return true;
    }

    private boolean castEarth(Player player, int slot) {
        if (slot == 2) {
            // Tier 2: Seismic Slam (launch nearby entities + 6 armor-piercing damage, 18s CD)
            double dmg = getSkillDamage(Element.EARTH, 2);
            Location center = player.getLocation();
            center.getWorld().spawnParticle(Particle.EXPLOSION, center.clone().add(0, 0.5, 0), 4, 1.2, 0.3, 1.2);
            center.getWorld().spawnParticle(Particle.BLOCK, center, 45, 2.5, 0.3, 2.5, Material.STONE.createBlockData());
            center.getWorld().playSound(center, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.2f, 0.6f);
            spawnTempPillar(center.clone().add(0, 0.1, 0), Material.DEEPSLATE_BRICKS, 1.8f, 2.8f, 24L);
            for (int i = 0; i < 8; i++) {
                double ang = (Math.PI * 2.0 * i) / 8.0;
                spawnTempPillar(center.clone().add(Math.cos(ang) * 3.2, 0.0, Math.sin(ang) * 3.2),
                        Material.BASALT, 0.55f, 2.2f, 26L);
            }

            for (Entity near : center.getWorld().getNearbyEntities(center, 6.0, 3.5, 6.0)) {
                if (near instanceof LivingEntity target && dealArmorPiercingDamage(target, player, dmg)) {
                    Vector up = target.getLocation().toVector().subtract(center.toVector()).setY(0);
                    if (up.lengthSquared() < 0.01) up = new Vector(0.5, 0, 0.5);
                    target.setVelocity(up.normalize().multiply(0.9).setY(0.95));
                }
            }
            plugin.sendPrefixed(player, "&a&lSeismic Slam! &7(" + (int) dmg + " armor-piercing damage)");
            return true;
        }

        // Tier 3: Bedrock Skin (Resistance II + 3D Orbiting Obsidian Shield Plates for 6s = 120 ticks, 30s CD)
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 120, 1, false, true, true));
        player.getWorld().spawnParticle(Particle.BLOCK, player.getLocation().add(0, 1.0, 0), 30, 0.6, 0.9, 0.6,
                Material.BEDROCK.createBlockData());
        spawnRotatingHalo3D(player, Material.OBSIDIAN, Material.EMERALD_BLOCK, 1.8, 1.0, 6, 80L);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.8f, 0.75f);
        plugin.sendPrefixed(player, "&a&lBedrock Skin! &7(Resistance II + 3D Obsidian Aegis for 6s)");
        return true;
    }

    private boolean castAir(Player player, int slot) {
        if (slot == 2) {
            // Tier 2: Wind Gust (propel user upward if looking up/sneaking or blast enemies back, 12s CD)
            Location center = player.getLocation();
            boolean hitEnemies = false;
            double dmg = getSkillDamage(Element.AIR, 2);
            for (Entity near : center.getWorld().getNearbyEntities(center, 5.5, 3.5, 5.5)) {
                if (near instanceof LivingEntity target && canHarm(target, player)) {
                    hitEnemies = true;
                    if (dmg > 0) damageWithProtectionCheck(target, player, dmg);
                    Vector away = target.getLocation().toVector().subtract(center.toVector()).setY(0);
                    if (away.lengthSquared() < 0.01) away = player.getLocation().getDirection().setY(0);
                    target.setVelocity(away.normalize().multiply(1.85).setY(0.75));
                }
            }
            if (!hitEnemies || player.getLocation().getPitch() < -35.0f || player.isSneaking()) {
                Vector vel = player.getLocation().getDirection().multiply(0.65);
                vel.setY(1.25);
                player.setVelocity(vel);
            }
            center.getWorld().spawnParticle(Particle.CLOUD, center.clone().add(0, 1.0, 0), 40, 1.4, 0.7, 1.4, 0.12);
            spawnExpandingRing3D(center.clone().add(0, 0.7, 0), Material.WHITE_STAINED_GLASS, 1.2, 5.2, 10, 18L);
            center.getWorld().playSound(center, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.1f, 1.1f);
            plugin.sendPrefixed(player, "&f&lWind Gust!");
            return true;
        }

        // Tier 3: Suffocate (Levitation + Blindness on target 3s = 60 ticks, 25s CD)
        LivingEntity target = findNearestTargetInFront(player, 16.0);
        if (target == null || !canHarm(target, player)) {
            plugin.sendPrefixed(player, "&fNo valid target within 16 blocks for &bSuffocate&f!");
            return false;
        }
        double dmg = getSkillDamage(Element.AIR, 3);
        if (dmg > 0) {
            damageWithProtectionCheck(target, player, dmg);
        }
        target.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 60, 1));
        target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0));
        target.getWorld().spawnParticle(Particle.CLOUD, target.getLocation().add(0, 1.0, 0), 35, 0.6, 0.9, 0.6, 0.06);
        spawnExpandingRing3D(target.getLocation().add(0, 1.3, 0), Material.QUARTZ_BLOCK, 1.8, 0.9, 8, 45L);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PHANTOM_BITE, 1.0f, 0.7f);
        plugin.sendPrefixed(player, "&f&lSuffocate! &7(" + target.getName() + " levitated & blinded for 3s)");
        return true;
    }

    private boolean castLightning(Player player, int slot) {
        double dmg = getSkillDamage(Element.LIGHTNING, slot);
        if (slot == 2) {
            Location eye = player.getEyeLocation();
            Vector dir = eye.getDirection().normalize();
            Location impact = eye.clone().add(dir.clone().multiply(16.0));
            LivingEntity hitTarget = null;
            for (double d = 2.0; d <= 24.0; d += 1.2) {
                Location pt = eye.clone().add(dir.clone().multiply(d));
                pt.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, pt, 8, 0.25, 0.25, 0.25, 0.06);
                for (Entity e : pt.getWorld().getNearbyEntities(pt, 1.5, 1.5, 1.5)) {
                    if (e instanceof LivingEntity le && canHarm(le, player)) {
                        hitTarget = le;
                        impact = le.getLocation();
                        break;
                    }
                }
                if (hitTarget != null || pt.getBlock().getType().isSolid()) {
                    impact = pt;
                    break;
                }
            }
            impact.getWorld().strikeLightningEffect(impact);
            spawnBeamDisplay(eye.clone().add(dir.clone().multiply(0.9)), impact.clone().add(0, 0.9, 0),
                    Material.YELLOW_STAINED_GLASS, 0.24f, 16L);
            spawnBeamDisplay(eye.clone().add(dir.clone().multiply(0.9)), impact.clone().add(0, 0.9, 0),
                    Material.SEA_LANTERN, 0.11f, 16L);
            for (Entity near : impact.getWorld().getNearbyEntities(impact, 3.5, 3.5, 3.5)) {
                if (near instanceof LivingEntity le) damageWithProtectionCheck(le, player, dmg);
            }
            plugin.sendPrefixed(player, "&e&l⚡ Thunderbolt!");
            return true;
        }
        Location c = player.getLocation();
        c.getWorld().playSound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.1f, 1.1f);
        spawnTempPillar(c.clone().add(0, 0.2, 0), Material.YELLOW_STAINED_GLASS, 0.65f, 22.0f, 24L);
        spawnExpandingRing3D(c.clone().add(0, 0.5, 0), Material.SEA_LANTERN, 1.5, 7.5, 10, 22L);
        spawnRotatingHalo3D(player, Material.YELLOW_STAINED_GLASS, Material.SEA_LANTERN, 2.2, 1.6, 6, 36L);
        for (int t = 0; t <= 12; t += 3) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                Location p = player.getLocation().add(0, 1.4, 0);
                p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p, 24, 2.4, 1.2, 2.4, 0.12);
            }, t);
        }
        int struck = 0;
        for (Entity near : c.getWorld().getNearbyEntities(c, 9.0, 5.0, 9.0)) {
            if (near instanceof LivingEntity le && damageWithProtectionCheck(le, player, dmg)) {
                le.getWorld().strikeLightningEffect(le.getLocation());
                spawnBeamDisplay(c.clone().add(0, 18.0, 0), le.getLocation().add(0, 0.8, 0),
                        Material.LIGHT_BLUE_STAINED_GLASS, 0.28f, 18L);
                le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 80, 0));
                struck++;
                if (struck >= 5) break;
            }
        }
        plugin.sendPrefixed(player, "&e&l⚡ Tempest Judgment! &7Struck " + struck + " targets!");
        return true;
    }

    private boolean castIce(Player player, int slot) {
        double dmg = getSkillDamage(Element.ICE, slot);
        if (slot == 2) {
            Location eye = player.getEyeLocation();
            Vector dir = eye.getDirection().normalize();
            player.playSound(eye, Sound.BLOCK_GLASS_BREAK, 1.0f, 1.4f);
            Location endPt = eye.clone().add(dir.clone().multiply(18.0));
            spawnBeamDisplay(eye.clone().add(dir.clone().multiply(1.0)), endPt, Material.BLUE_ICE, 0.24f, 16L);
            spawnBeamDisplay(eye.clone().add(dir.clone().multiply(1.0)), endPt, Material.WHITE_STAINED_GLASS, 0.36f, 14L);
            for (double d = 1.8; d <= 18.0; d += 1.0) {
                Location pt = eye.clone().add(dir.clone().multiply(d));
                pt.getWorld().spawnParticle(Particle.SNOWFLAKE, pt, 10, 0.3, 0.3, 0.3, 0.04);
                for (Entity e : pt.getWorld().getNearbyEntities(pt, 1.5, 1.5, 1.5)) {
                    if (e instanceof LivingEntity le && damageWithProtectionCheck(le, player, dmg)) {
                        le.setFreezeTicks(140);
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 1));
                    }
                }
            }
            plugin.sendPrefixed(player, "&3&l❄ Glacial Volley!");
            return true;
        }
        Location c = player.getLocation();
        c.getWorld().spawnParticle(Particle.SNOWFLAKE, c.clone().add(0, 1.2, 0), 80, 4.0, 1.5, 4.0, 0.08);
        c.getWorld().playSound(c, Sound.ENTITY_PLAYER_HURT_FREEZE, 1.2f, 0.7f);
        spawnTempPillar(c.clone().add(0, 0.2, 0), Material.BLUE_ICE, 2.2f, 3.6f, 26L);
        spawnRotatingHalo3D(player, Material.BLUE_ICE, Material.WHITE_STAINED_GLASS, 3.2, 1.3, 8, 40L);
        for (int t = 0; t <= 16; t += 4) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                c.getWorld().spawnParticle(Particle.SNOWFLAKE, c.clone().add(0, 1.8, 0), 35, 3.5, 1.2, 3.5, 0.05);
            }, t);
        }
        for (int i = 0; i < 6; i++) {
            double ang = (Math.PI * 2.0 * i) / 6.0;
            spawnTempPillar(c.clone().add(Math.cos(ang) * 4.2, 0.0, Math.sin(ang) * 4.2),
                    Material.PACKED_ICE, 0.55f, 3.4f, 32L);
        }
        for (Entity near : c.getWorld().getNearbyEntities(c, 6.5, 4.0, 6.5)) {
            if (near instanceof LivingEntity le && damageWithProtectionCheck(le, player, dmg)) {
                le.setFreezeTicks(180);
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 2));
            }
        }
        plugin.sendPrefixed(player, "&3&l❄ Blizzard Domain!");
        return true;
    }

    private boolean castNature(Player player, int slot) {
        double dmg = getSkillDamage(Element.NATURE, slot);
        if (slot == 2) {
            LivingEntity target = findNearestTargetInFront(player, 14.0);
            Location center = target != null ? target.getLocation().getBlock().getLocation()
                    : player.getLocation().add(player.getLocation().getDirection().normalize().multiply(4));
            List<Location> ring = new ArrayList<>();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        ring.add(center.clone().add(dx, 0, dz));
                        ring.add(center.clone().add(dx, 1, dz));
                    }
                }
            }
            tempBlocks.placeTemporaryBlocks(ring, Material.MOSS_BLOCK, 80L);
            spawnTempPillar(center.clone().add(0.5, 0, 0.5), Material.OAK_LOG, 0.65f, 2.8f, 32L);
            spawnExpandingRing3D(center.clone().add(0.5, 1.2, 0.5), Material.FLOWERING_AZALEA_LEAVES, 1.2, 3.6, 8, 30L);
            for (Entity near : center.getWorld().getNearbyEntities(center, 4.0, 3.0, 4.0)) {
                if (near instanceof LivingEntity le && damageWithProtectionCheck(le, player, dmg)) {
                    le.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 1));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 1));
                }
            }
            center.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, center.clone().add(0, 1, 0), 40, 1.5, 1.0, 1.5);
            plugin.sendPrefixed(player, "&2&l🌿 Briar Snare!");
            return true;
        }
        heal(player, 10.0);
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 120, 1));
        Location c = player.getLocation();
        c.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, c.clone().add(0, 1.0, 0), 50, 3.0, 1.0, 3.0);
        c.getWorld().playSound(c, Sound.BLOCK_AZALEA_LEAVES_BREAK, 1.2f, 0.9f);
        spawnExpandingRing3D(c.clone().add(0, 0.8, 0), Material.FLOWERING_AZALEA_LEAVES, 1.3, 5.2, 10, 26L);
        spawnRotatingHalo3D(player, Material.FLOWERING_AZALEA_LEAVES, Material.AMETHYST_BLOCK, 2.2, 1.2, 6, 36L);
        spawnTempPillar(c.clone().add(0, 0.2, 0), Material.AMETHYST_BLOCK, 0.55f, 3.2f, 24L);
        for (Entity near : c.getWorld().getNearbyEntities(c, 5.5, 3.5, 5.5)) {
            if (near instanceof LivingEntity le && !le.getUniqueId().equals(player.getUniqueId())) {
                if (le instanceof Player ally && plugin.getClanManager().areAlliedOrSameClan(player.getUniqueId(), ally.getUniqueId())) {
                    heal(ally, 8.0);
                } else if (canHarm(le, player)) {
                    damageWithProtectionCheck(le, player, dmg);
                    Vector away = le.getLocation().toVector().subtract(c.toVector()).setY(0);
                    if (away.lengthSquared() < 0.01) away = new Vector(1, 0, 0);
                    le.setVelocity(away.normalize().multiply(1.4).setY(0.45));
                }
            }
        }
        plugin.sendPrefixed(player, "&2&l🌿 Overgrowth Burst!");
        return true;
    }

    private boolean castShadow(Player player, int slot) {
        if (slot == 1) {
            // Tier 1: Shadow Step (teleport + brief Invisibility)
            LivingEntity target = findNearestTarget(player, 16.0);
            Location dest;
            if (target != null && canHarm(target, player)) {
                Vector back = target.getLocation().getDirection().setY(0).normalize().multiply(-1.8);
                dest = target.getLocation().add(back);
                dest.setDirection(target.getLocation().toVector().subtract(dest.toVector()));
            } else {
                Block b = player.getTargetBlockExact(12);
                dest = (b != null) ? b.getLocation().add(0.5, 1.1, 0.5)
                        : player.getLocation().add(player.getLocation().getDirection().normalize().multiply(10.0));
                dest.setYaw(player.getLocation().getYaw());
                dest.setPitch(player.getLocation().getPitch());
            }
            if (isSkyTempleSafezone(dest) && !isSkyTempleSafezone(player.getLocation())) {
                dest = player.getLocation().clone();
            }
            if (!dest.getBlock().isPassable() || !dest.clone().add(0, 1, 0).getBlock().isPassable()) {
                dest.add(0, 1.0, 0);
            }
            if (!dest.getBlock().isPassable() || !dest.clone().add(0, 1, 0).getBlock().isPassable()) {
                dest = player.getLocation().clone();
            }
            player.getWorld().spawnParticle(Particle.SMOKE, player.getLocation().add(0, 1, 0), 25, 0.4, 0.7, 0.4, 0.06);
            player.teleport(dest);
            player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 60, 0, true, false, true)); // 3s
            player.getWorld().spawnParticle(Particle.PORTAL, dest.clone().add(0, 1, 0), 30, 0.5, 0.8, 0.5, 0.1);
            player.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.7f);
            plugin.sendPrefixed(player, "&5&lShadow Step!");
            return true;
        }
        if (slot == 2) {
            // Tier 2: Void Pulse (3D Spinning Singularity Ring)
            double dmg = getSkillDamage(Element.SHADOW, 2);
            Location c = player.getLocation();
            c.getWorld().spawnParticle(Particle.SQUID_INK, c.clone().add(0, 1.0, 0), 40, 2.5, 0.8, 2.5, 0.08);
            c.getWorld().playSound(c, Sound.ENTITY_WITHER_SHOOT, 0.9f, 0.75f);
            spawnExpandingRing3D(c.clone().add(0, 0.8, 0), Material.PURPLE_STAINED_GLASS, 1.2, 5.5, 10, 22L);
            for (Entity near : c.getWorld().getNearbyEntities(c, 6.0, 3.5, 6.0)) {
                if (near instanceof LivingEntity target && damageWithProtectionCheck(target, player, dmg)) {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0));
                    target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0));
                    heal(player, 2.0);
                }
            }
            plugin.sendPrefixed(player, "&5&lVoid Pulse!");
            return true;
        }
        // Tier 3: Abyssal Banish (Colossal 3D Void Eclipse Halo + Shadow Pillars)
        double dmg = getSkillDamage(Element.SHADOW, 3);
        Location c = player.getLocation();
        c.getWorld().spawnParticle(Particle.PORTAL, c.clone().add(0, 1.2, 0), 75, 3.2, 1.2, 3.2, 0.25);
        c.getWorld().playSound(c, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.85f, 0.75f);
        spawnExpandingRing3D(c.clone().add(0, 1.2, 0), Material.CRYING_OBSIDIAN, 1.4, 6.5, 12, 28L);
        spawnRotatingHalo3D(player, Material.CRYING_OBSIDIAN, Material.PURPLE_STAINED_GLASS, 2.4, 1.4, 8, 40L);
        for (int i = 0; i < 4; i++) {
            double ang = (Math.PI * 0.5) * i;
            spawnTempPillar(c.clone().add(Math.cos(ang) * 4.5, 0, Math.sin(ang) * 4.5), Material.CRYING_OBSIDIAN, 0.65f, 4.2f, 28L);
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 80, 0, true, false, true));
        for (Entity near : c.getWorld().getNearbyEntities(c, 7.0, 4.0, 7.0)) {
            if (near instanceof LivingEntity target && dealArmorPiercingDamage(target, player, dmg)) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 80, 0));
                if (target instanceof Player victim) {
                    cooldowns.silence(victim.getUniqueId(), 6);
                }
            }
        }
        plugin.sendPrefixed(player, "&5&lAbyssal Banish!");
        return true;
    }

    private LivingEntity findNearestTarget(Player caster, double radius) {
        return caster.getWorld().getNearbyEntities(caster.getLocation(), radius, radius, radius).stream()
                .filter(e -> e instanceof LivingEntity)
                .map(e -> (LivingEntity) e)
                .filter(le -> !le.getUniqueId().equals(caster.getUniqueId()))
                .min(Comparator.comparingDouble(le -> le.getLocation().distanceSquared(caster.getLocation())))
                .orElse(null);
    }

    private LivingEntity findNearestTargetInFront(Player caster, double range) {
        Location eye = caster.getEyeLocation();
        Vector look = eye.getDirection().normalize();
        return caster.getWorld().getNearbyEntities(eye, range, range, range).stream()
                .filter(e -> e instanceof LivingEntity)
                .map(e -> (LivingEntity) e)
                .filter(le -> !le.getUniqueId().equals(caster.getUniqueId()))
                .filter(le -> {
                    Vector to = le.getEyeLocation().toVector().subtract(eye.toVector());
                    return to.lengthSquared() <= range * range && to.normalize().dot(look) > 0.65;
                })
                .min(Comparator.comparingDouble(le -> le.getLocation().distanceSquared(caster.getLocation())))
                .orElse(null);
    }

    public void heal(LivingEntity target, double amount) {
        AttributeInstance maxHp = target.getAttribute(Attribute.MAX_HEALTH);
        double cap = maxHp != null ? maxHp.getValue() : 20.0;
        target.setHealth(Math.min(cap, target.getHealth() + amount));
    }

    public double getSkillCooldown(Element el, int slot) {
        return getDoubleConfig("elements." + el.getConfigKey() + ".skills." + slot + ".cooldown",
                switch (el) {
                    case FIRE -> slot == 2 ? 15.0 : 22.0;
                    case WATER -> slot == 1 ? 6.0 : (slot == 2 ? 20.0 : 28.0);
                    case EARTH -> slot == 2 ? 18.0 : 30.0;
                    case AIR -> slot == 1 ? 3.0 : (slot == 2 ? 12.0 : 25.0);
                    case LIGHTNING -> slot == 2 ? 14.0 : 26.0;
                    case ICE -> slot == 2 ? 14.0 : 28.0;
                    case NATURE -> slot == 2 ? 16.0 : 26.0;
                    case SHADOW -> slot == 1 ? 12.0 : (slot == 2 ? 18.0 : 28.0);
                });
    }

    public double getSkillDamage(Element el, int slot) {
        return getDoubleConfig("elements." + el.getConfigKey() + ".skills." + slot + ".damage",
                switch (el) {
                    case FIRE -> slot == 2 ? 8.0 : 7.0;
                    case WATER -> slot == 2 ? 3.0 : 4.0;
                    case EARTH -> slot == 2 ? 6.0 : 0.0;
                    case AIR -> slot == 2 ? 4.0 : 2.0;
                    case LIGHTNING -> slot == 2 ? 7.0 : 6.0;
                    case ICE -> slot == 2 ? 6.0 : 6.0;
                    case NATURE -> slot == 2 ? 4.0 : 5.0;
                    case SHADOW -> slot == 2 ? 6.0 : 9.0;
                });
    }

    public double getSkillManaCost(Element el, int slot) {
        return getDoubleConfig("elements." + el.getConfigKey() + ".skills." + slot + ".mana",
                slot == 3 ? 45.0 : (slot == 2 ? 25.0 : 15.0));
    }

    private double getDoubleConfig(String path, double def) {
        return plugin.getConfig().getDouble(path, def);
    }

    private void spawnTempPillar(Location loc, Material mat, float width, float height, long lifeTicks) {
        World w = loc.getWorld();
        if (w == null) return;
        BlockDisplay bd = w.spawn(loc, BlockDisplay.class, d -> {
            d.setBlock(mat.createBlockData());
            d.setBrightness(new Display.Brightness(15, 15));
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(Math.min(6, (int) lifeTicks / 3));
            d.setTransformation(new Transformation(
                    new Vector3f(-width * 0.5f, 0f, -width * 0.5f),
                    new AxisAngle4f(0.4f, 0f, 1f, 0f),
                    new Vector3f(width, 0.1f, width),
                    new AxisAngle4f()
            ));
        });
        tempDisplays.add(bd.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!bd.isValid()) return;
            bd.setInterpolationDelay(0);
            bd.setInterpolationDuration(Math.min(8, (int) Math.max(2, lifeTicks / 3)));
            bd.setTransformation(new Transformation(
                    new Vector3f(-width * 0.5f, 0f, -width * 0.5f),
                    new AxisAngle4f(0.8f, 0f, 1f, 0f),
                    new Vector3f(width, height, width),
                    new AxisAngle4f()
            ));
        }, 1L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (bd.isValid()) bd.remove();
            tempDisplays.remove(bd.getUniqueId());
        }, lifeTicks);
    }

    private void spawnBeamDisplay(Location from, Location to, Material mat, float thickness, long lifeTicks) {
        World w = from.getWorld();
        if (w == null || to.getWorld() == null || !w.equals(to.getWorld())) return;
        Vector3f delta = new Vector3f(
                (float) (to.getX() - from.getX()),
                (float) (to.getY() - from.getY()),
                (float) (to.getZ() - from.getZ())
        );
        float len = delta.length();
        if (len < 0.15f) return;
        Quaternionf rot = new Quaternionf().rotationTo(new Vector3f(0f, 1f, 0f), delta.normalize());
        Vector3f trans = new Vector3f(-thickness * 0.5f, 0f, -thickness * 0.5f);
        rot.transform(trans);
        BlockDisplay bd = w.spawn(from, BlockDisplay.class, d -> {
            d.setBlock(mat.createBlockData());
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(
                    trans,
                    rot,
                    new Vector3f(thickness, len, thickness),
                    new Quaternionf()
            ));
        });
        tempDisplays.add(bd.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (bd.isValid()) bd.remove();
            tempDisplays.remove(bd.getUniqueId());
        }, lifeTicks);
    }

    private void spawnExpandingRing3D(Location center, Material mat, double startRadius, double endRadius, int count, long lifeTicks) {
        World w = center.getWorld();
        if (w == null) return;
        List<BlockDisplay> nodes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0 * i) / count;
            Location spawnLoc = center.clone().add(Math.cos(ang) * startRadius, 0.0, Math.sin(ang) * startRadius);
            BlockDisplay bd = w.spawn(spawnLoc, BlockDisplay.class, d -> {
                d.setBlock(mat.createBlockData());
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTransformation(new Transformation(
                        new Vector3f(-0.32f, -0.32f, -0.32f),
                        new AxisAngle4f((float) ang, 0f, 1f, 0f),
                        new Vector3f(0.64f, 0.64f, 0.64f),
                        new AxisAngle4f()
                ));
            });
            tempDisplays.add(bd.getUniqueId());
            nodes.add(bd);
        }
        int steps = Math.max(2, (int) Math.min(8, lifeTicks / 2));
        for (int s = 1; s <= steps; s++) {
            final int step = s;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                double frac = (double) step / steps;
                double r = startRadius + (endRadius - startRadius) * frac;
                for (int i = 0; i < nodes.size(); i++) {
                    BlockDisplay bd = nodes.get(i);
                    if (!bd.isValid()) continue;
                    double ang = ((Math.PI * 2.0 * i) / nodes.size()) + frac * Math.PI * 0.65;
                    Location nextLoc = center.clone().add(Math.cos(ang) * r, 0.15 * Math.sin(frac * Math.PI), Math.sin(ang) * r);
                    bd.teleport(nextLoc);
                    bd.setInterpolationDelay(0);
                    bd.setInterpolationDuration(2);
                    float scale = (float) (0.72 * (1.0 - 0.35 * frac));
                    bd.setTransformation(new Transformation(
                            new Vector3f(-scale * 0.5f, -scale * 0.5f, -scale * 0.5f),
                            new AxisAngle4f((float) (ang * 2.0), 0f, 1f, 0.4f),
                            new Vector3f(scale, scale, scale),
                            new AxisAngle4f()
                    ));
                }
            }, (long) step * 2L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (BlockDisplay bd : nodes) {
                if (bd.isValid()) bd.remove();
                tempDisplays.remove(bd.getUniqueId());
            }
        }, lifeTicks + 2L);
    }

    public void spawnElementBondVfx(Location center, Element el) {
        if (center.getWorld() == null) return;
        Material ringMat = switch (el) {
            case FIRE -> Material.MAGMA_BLOCK;
            case WATER -> Material.PRISMARINE_BRICKS;
            case EARTH -> Material.EMERALD_BLOCK;
            case AIR -> Material.QUARTZ_BLOCK;
            case LIGHTNING -> Material.GOLD_BLOCK;
            case ICE -> Material.BLUE_ICE;
            case NATURE -> Material.FLOWERING_AZALEA_LEAVES;
            case SHADOW -> Material.CRYING_OBSIDIAN;
        };
        spawnExpandingRing3D(center.clone().add(0, 0.8, 0), ringMat, 0.8, 4.2, 10, 26L);
        spawnExpandingRing3D(center.clone().add(0, 1.9, 0), Material.AMETHYST_BLOCK, 1.8, 0.6, 8, 22L);
        spawnTempPillar(center.clone().add(0, 0.1, 0), ringMat, 0.55f, 4.2f, 24L);
        center.getWorld().spawnParticle(Particle.END_ROD, center.clone().add(0, 1.2, 0), 36, 0.8, 1.1, 0.8, 0.12);
    }

    private void spawnRotatingHalo3D(Player anchor, Material primary, Material secondary,
                                     double radius, double yOffset, int count, long lifeTicks) {
        World w = anchor.getWorld();
        Location base = anchor.getLocation().add(0, yOffset, 0);
        List<BlockDisplay> nodes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0 * i) / count;
            Material mat = (i % 2 == 0) ? primary : secondary;
            Location p = base.clone().add(Math.cos(ang) * radius, 0, Math.sin(ang) * radius);
            BlockDisplay bd = w.spawn(p, BlockDisplay.class, d -> {
                d.setBlock(mat.createBlockData());
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTransformation(new Transformation(
                        new Vector3f(-0.26f, -0.35f, -0.26f),
                        new AxisAngle4f((float) ang, 0f, 1f, 0f),
                        new Vector3f(0.52f, 0.70f, 0.52f),
                        new AxisAngle4f()
                ));
            });
            tempDisplays.add(bd.getUniqueId());
            nodes.add(bd);
        }
        int steps = (int) Math.max(2, lifeTicks / 2);
        for (int s = 1; s <= steps; s++) {
            final int step = s;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!anchor.isOnline() || !anchor.getWorld().equals(w)) return;
                Location c = anchor.getLocation().add(0, yOffset, 0);
                double spin = step * 0.24;
                for (int i = 0; i < nodes.size(); i++) {
                    BlockDisplay bd = nodes.get(i);
                    if (!bd.isValid()) continue;
                    double ang = ((Math.PI * 2.0 * i) / nodes.size()) + spin;
                    double bob = Math.sin(spin * 1.5 + i) * 0.22;
                    bd.teleport(c.clone().add(Math.cos(ang) * radius, bob, Math.sin(ang) * radius));
                    bd.setInterpolationDelay(0);
                    bd.setInterpolationDuration(2);
                    bd.setTransformation(new Transformation(
                            new Vector3f(-0.26f, -0.35f, -0.26f),
                            new AxisAngle4f((float) (ang + Math.PI * 0.5), 0f, 1f, 0f),
                            new Vector3f(0.52f, 0.70f, 0.52f),
                            new AxisAngle4f()
                    ));
                }
            }, (long) step * 2L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (BlockDisplay bd : nodes) {
                if (bd.isValid()) bd.remove();
                tempDisplays.remove(bd.getUniqueId());
            }
        }, lifeTicks + 2L);
    }

    public void spawnScrollRitualVfx(Location center) {
        if (center.getWorld() == null) return;
        spawnExpandingRing3D(center.clone().add(0, 1.1, 0), Material.AMETHYST_BLOCK, 1.0, 2.8, 8, 28L);
        spawnTempPillar(center.clone().add(0, 0.2, 0), Material.BEACON, 0.45f, 3.0f, 24L);
        center.getWorld().playSound(center, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.1f, 1.35f);
        center.getWorld().spawnParticle(Particle.ENCHANT, center.clone().add(0, 1.5, 0), 40, 0.8, 0.8, 0.8, 0.6);
    }

    public boolean activateFusionUltimate(Player player, PlayerData data) {
        if (!plugin.isEnabledWorld(player.getWorld())) {
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.wrong-world",
                    "&cElemental powers are only active inside &6Elemental SMP&c!"));
            return false;
        }
        Element element = data.getElement();
        if (element == null) {
            plugin.sendPrefixed(player, "&cSelect an Element first!");
            return false;
        }
        if (!data.isPhaseTwoAwakened()) {
            plugin.sendPrefixed(player, "&dElemental Fusion &cunlocks at &eTier 3 Core &cor &dAscension Power 3+&c!");
            return false;
        }
        long silMs = cooldowns.getSilenceRemainingMillis(player.getUniqueId());
        if (silMs > 0L) {
            plugin.sendPrefixed(player, "&5&lSILENCED! &7Cannot cast Fusion for &f" + String.format("%.1fs", silMs / 1000.0));
            return false;
        }
        long cdMs = cooldowns.getRemainingMillis(player.getUniqueId(), 4);
        if (cdMs > 0L) {
            plugin.sendPrefixed(player, "&dElemental Fusion &crecharging (&f" + String.format("%.1fs", cdMs / 1000.0) + "&c).");
            return false;
        }
        double cost = 60.0;
        if (data.getMana() < cost) {
            plugin.sendPrefixed(player, "&bNot enough Mana for Fusion! Need &f60 &b(have &f" + (int) Math.floor(data.getMana()) + "&b).");
            return false;
        }
        data.setMana(data.getMana() - cost);
        cooldowns.setCooldownSeconds(player.getUniqueId(), 4, hasTalisman(player) ? 38.0 : 45.0);
        data.incrementQuestSkillCasts();

        Location c = player.getLocation();
        Material outerMat = switch (element) {
            case FIRE -> Material.MAGMA_BLOCK;
            case WATER -> Material.SEA_LANTERN;
            case EARTH -> Material.EMERALD_BLOCK;
            case AIR -> Material.QUARTZ_BLOCK;
            case LIGHTNING -> Material.GOLD_BLOCK;
            case ICE -> Material.BLUE_ICE;
            case NATURE -> Material.FLOWERING_AZALEA_LEAVES;
            case SHADOW -> Material.CRYING_OBSIDIAN;
        };
        spawnExpandingRing3D(c.clone().add(0, 1.0, 0), outerMat, 1.4, 7.5, 12, 34L);
        spawnExpandingRing3D(c.clone().add(0, 2.2, 0), Material.AMETHYST_BLOCK, 1.2, 6.2, 8, 30L);
        spawnRotatingHalo3D(player, outerMat, Material.AMETHYST_BLOCK, 2.5, 1.6, 8, 44L);
        spawnTempPillar(c.clone().add(0, 0.2, 0), Material.BEACON, 0.85f, 16.0f, 30L);
        c.getWorld().playSound(c, Sound.ENTITY_WITHER_SPAWN, 0.85f, 1.25f);
        c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c.clone().add(0, 1.5, 0), 2, 0.6, 0.4, 0.6);
        for (int t = 2; t <= 16; t += 2) {
            final int tick = t;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!c.getWorld().equals(player.getWorld())) return;
                double ang = tick * 0.7;
                double r = 1.5 + tick * 0.28;
                Location p = c.clone().add(Math.cos(ang) * r, 0.6 + tick * 0.14, Math.sin(ang) * r);
                c.getWorld().spawnParticle(Particle.END_ROD, p, 8, 0.15, 0.15, 0.15, 0.02);
            }, t);
        }

        double dmg = 10.0 + data.getAscensionPower() * 1.2;
        int hit = 0;
        for (Entity near : c.getWorld().getNearbyEntities(c, 8.0, 4.5, 8.0)) {
            if (near instanceof LivingEntity target && dealArmorPiercingDamage(target, player, dmg)) {
                hit++;
                switch (element) {
                    case FIRE -> target.setFireTicks(140);
                    case WATER, ICE -> target.setFreezeTicks(140);
                    case LIGHTNING -> target.getWorld().strikeLightningEffect(target.getLocation());
                    case NATURE -> target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 120, 1));
                    case SHADOW -> {
                        target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 100, 1));
                        if (target instanceof Player v) cooldowns.silence(v.getUniqueId(), 4);
                    }
                    case EARTH, AIR -> target.setVelocity(new Vector(0, 1.15, 0));
                }
            }
        }
        heal(player, 6.0);
        plugin.sendPrefixed(player, "&d&l★ ELEMENTAL FUSION CONVERGENCE! &f(" + element.getColoredName()
                + " &8· &fHit " + hit + " targets!)");
        return true;
    }

    public boolean activateMythicWeaponSkill(Player player, String weaponId) {
        if (!plugin.isEnabledWorld(player.getWorld())) return false;
        long silRem = cooldowns.getSilenceRemainingMillis(player.getUniqueId());
        if (silRem > 0L) {
            plugin.sendPrefixed(player, "&5&lSILENCED! &7Cannot cast Mythic skill for &f"
                    + String.format("%.1fs", silRem / 1000.0));
            return false;
        }
        long cd = cooldowns.getWeaponSkillRemainingMillis(player.getUniqueId());
        if (cd > 0L) {
            plugin.sendPrefixed(player, "&eMythic Weapon Skill recharging: &f"
                    + String.format("%.1fs", cd / 1000.0));
            return false;
        }

        Location loc = player.getLocation();
        Vector dir = player.getEyeLocation().getDirection().normalize();
        switch (weaponId) {
            case ItemManager.ID_WEAPON_INFERNO -> {
                player.getWorld().playSound(loc, Sound.ENTITY_BLAZE_SHOOT, 1.1f, 0.85f);
                player.getWorld().spawnParticle(Particle.FLAME, loc.clone().add(0, 1.1, 0), 45, 1.4, 0.6, 1.4, 0.12);
                spawnExpandingRing3D(loc.clone().add(0, 0.9, 0), Material.MAGMA_BLOCK, 1.2, 4.6, 8, 20L);
                spawnRotatingHalo3D(player, Material.MAGMA_BLOCK, Material.ORANGE_STAINED_GLASS, 2.0, 1.1, 6, 26L);
                for (int i = -1; i <= 1; i++) {
                    Vector arc = dir.clone().rotateAroundY(i * 0.35).multiply(3.5);
                    spawnTempPillar(loc.clone().add(arc).add(0, 0.2, 0), Material.MAGMA_BLOCK, 0.55f, 1.8f, 22L);
                }
                for (Entity near : player.getWorld().getNearbyEntities(loc.clone().add(dir.clone().multiply(3.0)), 4.2, 3.0, 4.2)) {
                    if (near instanceof LivingEntity target && damageWithProtectionCheck(target, player, 7.0)) {
                        target.setFireTicks(Math.max(target.getFireTicks(), 120));
                    }
                }
                plugin.sendPrefixed(player, "&c&l🔥 SOLAR FLARE CLEAVE!");
            }
            case ItemManager.ID_WEAPON_TIDAL -> {
                Vector surge = dir.clone().multiply(1.45);
                surge.setY(Math.max(0.35, surge.getY() + 0.2));
                player.setVelocity(surge);
                player.getWorld().playSound(loc, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.1f, 1.1f);
                player.getWorld().spawnParticle(Particle.SPLASH, loc.clone().add(0, 1.0, 0), 50, 1.5, 0.8, 1.5, 0.2);
                spawnExpandingRing3D(loc.clone().add(0, 0.8, 0), Material.PRISMARINE_BRICKS, 1.1, 4.8, 8, 22L);
                spawnRotatingHalo3D(player, Material.PRISMARINE_BRICKS, Material.SEA_LANTERN, 2.0, 1.0, 6, 28L);
                spawnTempPillar(loc.clone().add(dir.clone().multiply(2.0)), Material.SEA_LANTERN, 1.4f, 0.6f, 25L);
                for (Entity near : player.getWorld().getNearbyEntities(loc, 5.5, 3.5, 5.5)) {
                    if (near instanceof LivingEntity target && damageWithProtectionCheck(target, player, 6.0)) {
                        target.setVelocity(target.getLocation().toVector().subtract(loc.toVector()).normalize().multiply(0.95).setY(0.45));
                    }
                }
                plugin.sendPrefixed(player, "&b&l🌊 MAELSTROM VORTEX!");
            }
            case ItemManager.ID_WEAPON_TECTONIC -> {
                player.getWorld().playSound(loc, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.2f, 0.65f);
                player.getWorld().spawnParticle(Particle.BLOCK, loc, 60, 2.5, 0.4, 2.5, Material.MOSS_BLOCK.createBlockData());
                spawnExpandingRing3D(loc.clone().add(0, 0.4, 0), Material.MOSS_BLOCK, 1.3, 5.6, 8, 24L);
                spawnTempPillar(loc.clone().add(0, 0.1, 0), Material.DEEPSLATE_BRICKS, 1.6f, 2.6f, 24L);
                for (int i = 0; i < 6; i++) {
                    double ang = (Math.PI * 2.0 * i) / 6.0;
                    spawnTempPillar(loc.clone().add(Math.cos(ang) * 2.8, 0, Math.sin(ang) * 2.8),
                            Material.COBBLESTONE, 0.6f, 2.2f, 28L);
                }
                for (Entity near : player.getWorld().getNearbyEntities(loc, 6.0, 3.5, 6.0)) {
                    if (near instanceof LivingEntity target && damageWithProtectionCheck(target, player, 7.5)) {
                        target.setVelocity(new Vector(0, 0.85, 0));
                        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                    }
                }
                plugin.sendPrefixed(player, "&a&l🪨 EARTHSHAKER SLAM!");
            }
            case ItemManager.ID_WEAPON_STORM -> {
                player.getWorld().playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8f, 1.5f);
                spawnRotatingHalo3D(player, Material.YELLOW_STAINED_GLASS, Material.SEA_LANTERN, 1.9, 1.4, 6, 22L);
                NamespacedKey arrowKey = new NamespacedKey(plugin, "storm_arrow");
                for (int i = -1; i <= 1; i++) {
                    Vector spread = dir.clone().rotateAroundY(i * 0.14).multiply(2.4);
                    spawnBeamDisplay(player.getEyeLocation(), player.getEyeLocation().add(spread.clone().multiply(5.0)),
                            Material.YELLOW_STAINED_GLASS, 0.12f, 10L);
                    Arrow arrow = player.launchProjectile(Arrow.class, spread);
                    arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                    arrow.setCritical(true);
                    arrow.getPersistentDataContainer().set(arrowKey, PersistentDataType.BYTE, (byte) 1);
                }
                plugin.sendPrefixed(player, "&e&l⚡ SKYFALL ARROW FAN!");
            }
            case ItemManager.ID_WEAPON_VOID -> {
                Location dest = loc.clone().add(dir.clone().multiply(7.5));
                dest.setYaw(loc.getYaw());
                dest.setPitch(loc.getPitch());
                if (isSkyTempleSafezone(dest) && !isSkyTempleSafezone(loc)) {
                    dest = loc.clone();
                }
                if (!dest.getBlock().isPassable() || !dest.clone().add(0, 1, 0).getBlock().isPassable()) {
                    dest.add(0, 1.0, 0);
                }
                if (!dest.getBlock().isPassable() || !dest.clone().add(0, 1, 0).getBlock().isPassable()) {
                    dest = loc.clone();
                }
                player.getWorld().spawnParticle(Particle.PORTAL, loc.clone().add(0, 1.0, 0), 40, 0.6, 0.8, 0.6, 0.15);
                spawnBeamDisplay(loc.clone().add(0, 1.0, 0), dest.clone().add(0, 1.0, 0), Material.PURPLE_STAINED_GLASS, 0.25f, 16L);
                player.teleport(dest);
                player.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.7f);
                spawnTempPillar(dest.clone(), Material.CRYING_OBSIDIAN, 0.75f, 2.4f, 22L);
                spawnExpandingRing3D(dest.clone().add(0, 0.8, 0), Material.CRYING_OBSIDIAN, 1.0, 4.4, 8, 22L);
                spawnRotatingHalo3D(player, Material.OBSIDIAN, Material.AMETHYST_BLOCK, 1.9, 1.1, 6, 26L);
                for (Entity near : dest.getWorld().getNearbyEntities(dest, 4.5, 3.0, 4.5)) {
                    if (near instanceof LivingEntity target && damageWithProtectionCheck(target, player, 6.5)) {
                        target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 80, 1));
                        if (target instanceof Player victim) cooldowns.silence(victim.getUniqueId(), 3);
                        heal(player, 3.0);
                    }
                }
                plugin.sendPrefixed(player, "&5&l🌑 VOID CRESCENT DASH!");
            }
            default -> {
                return false;
            }
        }
        cooldowns.setWeaponSkillCooldown(player.getUniqueId(), 12.0);
        return true;
    }
}
