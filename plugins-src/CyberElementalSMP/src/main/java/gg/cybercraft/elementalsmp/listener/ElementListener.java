package gg.cybercraft.elementalsmp.listener;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.model.Element;
import org.bukkit.Bukkit;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.UUID;

public final class ElementListener implements Listener {

    private final ElementalSmpPlugin plugin;

    public ElementListener(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (plugin.isEnabledWorld(player.getWorld())) {
            handleEnabledWorldEntry(player, data);
        } else if (!plugin.getConfig().getBoolean("prompt-only-in-enabled-worlds", true) && !data.hasElement()) {
            promptSelectionLater(player);
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (plugin.isEnabledWorld(player.getWorld())) {
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            handleEnabledWorldEntry(player, data);
        } else {
            plugin.getAbilityService().clearPassives(player);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && plugin.isEnabledWorld(player.getWorld())) {
                PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                plugin.getAbilityService().applyPassives(player, data);
            }
        }, 5L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getDataManager().saveAsync();
    }

    private void handleEnabledWorldEntry(Player player, PlayerData data) {
        if (!data.hasElement()) {
            promptSelectionLater(player);
        } else {
            plugin.getAbilityService().applyPassives(player, data);
        }
    }

    private void promptSelectionLater(Player player) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            if (!data.hasElement() && player.getOpenInventory().getTopInventory().getType() == InventoryType.CRAFTING) {
                plugin.getElementGui().openSelectGui(player, false);
            }
        }, 12L);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) {
            return;
        }

        ItemStack mainHand = player.getInventory().getItemInMainHand();

        // Allow right-clicking a physical Reroll Token anytime
        if (plugin.getElementGui().isRerollToken(mainHand)) {
            event.setCancelled(true);
            plugin.getElementGui().openSelectGui(player, true);
            return;
        }

        // Ability trigger: right-click with an empty hand (skip interactable blocks like chests/doors)
        if (!mainHand.getType().isAir()) {
            return;
        }
        if (action == Action.RIGHT_CLICK_BLOCK) {
            Block clicked = event.getClickedBlock();
            if (clicked != null && clicked.getType().isInteractable()) {
                return;
            }
        }
        if (plugin.getConfig().getBoolean("abilities.require-sneak", false) && !player.isSneaking()) {
            return;
        }
        if (!player.hasPermission("elementalsmp.use")) {
            return;
        }

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        plugin.getAbilityService().activateAbility(player, data);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFallDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) {
            return;
        }
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (data.getElement() == Element.AIR) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onEntityDamageMonitor(EntityDamageByEntityEvent event) {
        plugin.getAbilityService().recordDamageResult(event.getEntity().getUniqueId(), !event.isCancelled());
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplosionPrime(ExplosionPrimeEvent event) {
        if (event.getEntity() instanceof LargeFireball fireball
                && fireball.getPersistentDataContainer().has(plugin.getAbilityService().getFireballDamageKey(), PersistentDataType.DOUBLE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onFireballHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof LargeFireball fireball)) {
            return;
        }
        PersistentDataContainer pdc = fireball.getPersistentDataContainer();
        Double damage = pdc.get(plugin.getAbilityService().getFireballDamageKey(), PersistentDataType.DOUBLE);
        if (damage == null) {
            return;
        }
        double radius = pdc.getOrDefault(plugin.getAbilityService().getFireballRadiusKey(), PersistentDataType.DOUBLE, 3.5);
        String casterRaw = pdc.get(plugin.getAbilityService().getFireballCasterKey(), PersistentDataType.STRING);
        Player caster = casterRaw != null ? Bukkit.getPlayer(UUID.fromString(casterRaw)) : null;

        fireball.getWorld().spawnParticle(Particle.FLAME, fireball.getLocation(), 35, 0.8, 0.8, 0.8, 0.08);
        fireball.getWorld().spawnParticle(Particle.CLOUD, fireball.getLocation(), 12, 0.6, 0.4, 0.6, 0.05);
        fireball.getWorld().playSound(fireball.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 1.1F);

        int fireTicks = plugin.getConfig().getInt("elements.fire.burn-ticks", 60);
        for (Entity nearby : fireball.getNearbyEntities(radius, radius, radius)) {
            if (!(nearby instanceof LivingEntity target)) {
                continue;
            }
            if (caster != null) {
                if (plugin.getAbilityService().damageWithProtectionCheck(target, caster, damage) && fireTicks > 0) {
                    target.setFireTicks(Math.max(target.getFireTicks(), fireTicks));
                }
            } else {
                target.damage(damage);
            }
        }
        fireball.remove();
    }

    @EventHandler(ignoreCancelled = true)
    public void onTempBlockBreak(BlockBreakEvent event) {
        if (plugin.getTempBlockManager().isTemporaryBlock(event.getBlock().getLocation())) {
            event.setDropItems(false);
            plugin.getTempBlockManager().restoreBlock(event.getBlock().getLocation());
            event.setCancelled(true);
        }
    }
}
