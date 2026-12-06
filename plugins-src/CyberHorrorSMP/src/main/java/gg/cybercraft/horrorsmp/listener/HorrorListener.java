package gg.cybercraft.horrorsmp.listener;

import gg.cybercraft.horrorsmp.HorrorSmpPlugin;
import gg.cybercraft.horrorsmp.data.HorrorPlayerData;
import gg.cybercraft.horrorsmp.gui.HorrorGui;
import gg.cybercraft.horrorsmp.item.HorrorItemManager;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Creaking;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class HorrorListener implements Listener {

    private final HorrorSmpPlugin plugin;
    private final NamespacedKey spawnWatcherKey = new NamespacedKey("cyberbootstrap", "spawn_watcher");

    public HorrorListener(HorrorSmpPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getView().getTopInventory().getHolder() instanceof HorrorGui.HorrorHolder holder) {
            event.setCancelled(true);
            if (event.getClickedInventory() != null && event.getClickedInventory().equals(event.getView().getTopInventory())) {
                plugin.getHorrorGui().handleClick(player, holder, event.getRawSlot());
            }
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action act = event.getAction();
        if (act != Action.RIGHT_CLICK_AIR && act != Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) return;

        ItemStack held = player.getInventory().getItemInMainHand();
        HorrorItemManager.RelicType rt = plugin.getItemManager().getRelicType(held);
        if (rt == null) return;

        if (rt == HorrorItemManager.RelicType.SANITY_ELIXIR) {
            event.setCancelled(true);
            HorrorPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            data.addSanity(45.0);
            player.removePotionEffect(PotionEffectType.DARKNESS);
            player.removePotionEffect(PotionEffectType.BLINDNESS);
            player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_DRINK, 0.9f, 1.25f);
            player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, player.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.03);
            held.setAmount(held.getAmount() - 1);
            plugin.sendPrefixed(player, "&b+45% Sanity restored! Current Sanity: &f" + String.format("%.0f%%", data.getSanity()));
        } else if (rt == HorrorItemManager.RelicType.VOID_WHISPERS_TOME) {
            event.setCancelled(true);
            plugin.getHorrorEngine().castWhispersTome(player);
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!plugin.isEnabledWorld(victim.getWorld())) return;
        Player killer = victim.getKiller();
        if (killer == null) return;

        HorrorPlayerData data = plugin.getDataManager().getOrCreate(killer.getUniqueId());
        boolean isStalker = plugin.getHorrorEngine().isShadowStalkerMob(victim);
        boolean isPaleStalker = plugin.getHorrorEngine().isPaleStalkerMob(victim);

        if (isStalker) {
            data.setStalkersSlain(data.getStalkersSlain() + 1);
            data.addTokens(10);
            plugin.sendPrefixed(killer, "&5Shadow Stalker banished! &d+10 Cursed Tokens!");
            if (data.getQuestStage() % 3 == 1) {
                plugin.getHorrorEngine().advanceQuest(killer, data, 1);
            }
        } else if (isPaleStalker || victim instanceof Creaking) {
            data.setStalkersSlain(data.getStalkersSlain() + 1);
            data.addTokens(8);
            plugin.sendPrefixed(killer, "&4Pale Stalker banished! &d+8 Cursed Tokens!");
            if (data.getQuestStage() % 3 == 1) {
                plugin.getHorrorEngine().advanceQuest(killer, data, 1);
            }
        } else if (victim instanceof Monster || victim instanceof Player) {
            data.addTokens(victim instanceof Player ? 8 : 2);
            if (data.getQuestStage() % 3 == 0) {
                plugin.getHorrorEngine().advanceQuest(killer, data, 1);
            }
        }

        // Bloodletter Greatsword lifesteal + sanity siphon
        HorrorItemManager.RelicType weapon = plugin.getItemManager().getRelicType(killer.getInventory().getItemInMainHand());
        if (weapon == HorrorItemManager.RelicType.BLOODLETTER_BLADE) {
            data.addSanity(8.0);
            killer.setHealth(Math.min(20.0, killer.getHealth() + 4.0));
            killer.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1, 0), 18, 0.4, 0.6, 0.4, 0.08);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSpawnWatcherDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager().getPersistentDataContainer().has(spawnWatcherKey, PersistentDataType.BYTE)
                || (event.getEntity() instanceof Player p && plugin.isProtectedSpawn(p.getLocation()))) {
            event.setCancelled(true);
            return;
        }
        if (event.getEntity().getPersistentDataContainer().has(spawnWatcherKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLethalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!plugin.isEnabledWorld(player.getWorld())) return;
        if (player.getHealth() - event.getFinalDamage() > 0.0) return;

        ItemStack off = player.getInventory().getItemInOffHand();
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack totemStack = plugin.getItemManager().getRelicType(off) == HorrorItemManager.RelicType.PHANTOM_TOTEM ? off
                : (plugin.getItemManager().getRelicType(main) == HorrorItemManager.RelicType.PHANTOM_TOTEM ? main : null);
        if (totemStack != null) {
            event.setCancelled(true);
            totemStack.setAmount(totemStack.getAmount() - 1);
            player.setHealth(12.0);
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 160, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 1));
            player.playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 0.8f);
            player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, player.getLocation().add(0, 1, 0), 40, 0.9, 1.0, 0.9, 0.08);
            plugin.getDataManager().getOrCreate(player.getUniqueId()).addSanity(35.0);
            plugin.sendPrefixed(player, "&5&lPHANTOM TOTEM TRIGGERED! &7Cheated death & restored +35% Sanity!");
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) {
            plugin.getHorrorEngine().hideHud(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getHorrorEngine().hideHud(event.getPlayer());
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> plugin.getDataManager().saveSync());
    }
}
