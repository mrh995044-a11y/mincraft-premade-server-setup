package gg.cybercraft.horrorsmp.listener;

import gg.cybercraft.horrorsmp.HorrorSmpPlugin;
import gg.cybercraft.horrorsmp.data.HorrorPlayerData;
import gg.cybercraft.horrorsmp.gui.HorrorGui;
import gg.cybercraft.horrorsmp.item.HorrorItemManager;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Creaking;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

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
        var engine = plugin.getHorrorEngine();

        if (victim instanceof Player fallen) {
            HorrorPlayerData fallenData = plugin.getDataManager().getOrCreate(fallen.getUniqueId());
            boolean herobrineKill = fallenData.getSanity() <= 1.0;
            Entity killerEnt = null;
            if (fallen.getLastDamageCause() instanceof EntityDamageByEntityEvent edbe) {
                killerEnt = edbe.getDamager();
                if (engine.isHerobrineManifestMob(killerEnt)
                        || (killerEnt.getName() != null && killerEnt.getName().toLowerCase().contains("herobrine"))) {
                    herobrineKill = true;
                }
            }
            if (herobrineKill) {
                Location deathLoc = fallen.getLocation().clone();
                deathLoc.getWorld().playSound(deathLoc, Sound.ENTITY_WITHER_DEATH, 1.0f, 0.55f);
                deathLoc.getWorld().strikeLightningEffect(deathLoc);
                BlockDisplay spire = deathLoc.getWorld().spawn(deathLoc.clone().add(0, 1.5, 0), BlockDisplay.class, bd -> {
                    bd.setBlock(Material.SOUL_CAMPFIRE.createBlockData());
                    bd.setBrightness(new Display.Brightness(15, 15));
                    bd.setTransformation(new Transformation(
                            new Vector3f(-0.35f, -1.5f, -0.35f),
                            new AxisAngle4f(),
                            new Vector3f(0.7f, 3.2f, 0.7f),
                            new AxisAngle4f()));
                });
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (spire.isValid()) spire.remove();
                }, 120L);
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (plugin.isEnabledWorld(online.getWorld())) {
                        plugin.sendPrefixed(online, "&4&l☠ " + fallen.getName()
                                + " WAS HUNTED DOWN AND SLAIN BY HEROBRINE!");
                    }
                }
            }
            fallenData.addSanity(50.0);
        }

        Player killer = victim.getKiller();
        if (killer == null) return;

        HorrorPlayerData data = plugin.getDataManager().getOrCreate(killer.getUniqueId());

        if (engine.isHerobrineManifestMob(victim)) {
            data.setStalkersSlain(data.getStalkersSlain() + 1);
            data.addTokens(35);
            data.addSanity(40.0);
            victim.getWorld().dropItemNaturally(victim.getLocation(), new ItemStack(Material.ECHO_SHARD, 2));
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (plugin.isEnabledWorld(online.getWorld())) {
                    plugin.sendPrefixed(online, "&a&l✦ " + killer.getName()
                            + " BANISHED &4&lHEROBRINE'S VESSEL&a&l! &d(+35 Tokens & +40% Sanity)");
                }
            }
            engine.advanceQuest(killer, data, 1);
        } else if (engine.isFleshHarvesterMob(victim)) {
            data.setStalkersSlain(data.getStalkersSlain() + 1);
            data.addTokens(18);
            plugin.sendPrefixed(killer, "&4Flesh Harvester slain! &d+18 Cursed Tokens!");
            if (data.getQuestStage() % 3 == 1) engine.advanceQuest(killer, data, 1);
        } else if (engine.isWeepingShadeMob(victim)) {
            data.setStalkersSlain(data.getStalkersSlain() + 1);
            data.addTokens(12);
            plugin.sendPrefixed(killer, "&5Weeping Shade banished! &d+12 Cursed Tokens!");
            if (data.getQuestStage() % 3 == 1) engine.advanceQuest(killer, data, 1);
        } else if (engine.isSkinwalkerMob(victim)) {
            data.setStalkersSlain(data.getStalkersSlain() + 1);
            data.addTokens(10);
            plugin.sendPrefixed(killer, "&cSkinwalker slain! &d+10 Cursed Tokens!");
            if (data.getQuestStage() % 3 == 1) engine.advanceQuest(killer, data, 1);
        } else if (engine.isShadowStalkerMob(victim)) {
            data.setStalkersSlain(data.getStalkersSlain() + 1);
            data.addTokens(10);
            plugin.sendPrefixed(killer, "&5Shadow Stalker banished! &d+10 Cursed Tokens!");
            if (data.getQuestStage() % 3 == 1) engine.advanceQuest(killer, data, 1);
        } else if (engine.isPaleStalkerMob(victim) || victim instanceof Creaking) {
            data.setStalkersSlain(data.getStalkersSlain() + 1);
            data.addTokens(12);
            plugin.sendPrefixed(killer, "&4Pale Stalker Creaking shattered! &d+12 Cursed Tokens!");
            if (data.getQuestStage() % 3 == 1) engine.advanceQuest(killer, data, 1);
        } else if (victim instanceof Monster || victim instanceof Player) {
            data.addTokens(victim instanceof Player ? 8 : 2);
            if (data.getQuestStage() % 3 == 0) engine.advanceQuest(killer, data, 1);
        }

        HorrorItemManager.RelicType weapon = plugin.getItemManager().getRelicType(killer.getInventory().getItemInMainHand());
        if (weapon == HorrorItemManager.RelicType.BLOODLETTER_BLADE) {
            data.addSanity(8.0);
            killer.setHealth(Math.min(20.0, killer.getHealth() + 4.0));
            killer.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1, 0), 18, 0.4, 0.6, 0.4, 0.08);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player target
                && plugin.isEnabledWorld(target.getWorld())
                && plugin.isProtectedSpawn(target.getLocation())) {
            event.setCancelled(true);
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
            return;
        }
        // Skinwalker ambush vanish on hit
        if (plugin.getHorrorEngine().isSkinwalkerMob(event.getDamager()) && event.getEntity() instanceof Player vic) {
            vic.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0, true, false, false));
            vic.playSound(vic.getLocation(), Sound.ENTITY_WARDEN_SNIFF, 0.9f, 1.4f);
        }
    }

    /**
     * Vanilla-faithful Creaking immortality:
     * A Creaking linked to a live CREAKING_HEART cannot die to melee/arrows —
     * hitting it reveals an orange resin particle trail pointing directly to its Creaking Heart!
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onCreakingDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Creaking creaking)) return;
        if (creaking.getPersistentDataContainer().has(spawnWatcherKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.VOID || event.getCause() == EntityDamageEvent.DamageCause.KILL) {
            return;
        }
        if (creaking.getPersistentDataContainer().has(plugin.getHorrorEngine().getCreakingHeartBrokenKey(), PersistentDataType.BYTE)) {
            return;
        }

        Location heartLoc = resolveCreakingHeartLocation(creaking);
        if (heartLoc == null || heartLoc.getWorld() == null) return;
        if (heartLoc.getBlock().getType() != Material.CREAKING_HEART) return;

        event.setCancelled(true);
        drawResinTrail(creaking.getLocation().add(0, 1.35, 0), heartLoc.clone().add(0.5, 0.5, 0.5));
        heartLoc.getWorld().playSound(heartLoc, Sound.BLOCK_CREAKING_HEART_HURT, 1.0f, 0.9f);
        creaking.getWorld().playSound(creaking.getLocation(), Sound.ENTITY_CREAKING_SWAY, 1.0f, 0.8f);

        if (event instanceof EntityDamageByEntityEvent byEntity && byEntity.getDamager() instanceof Player attacker) {
            attacker.sendActionBar(plugin.color("&6&lIMMORTAL CREAKING! &7Break its &eCreaking Heart &7at &f("
                    + heartLoc.getBlockX() + ", " + heartLoc.getBlockY() + ", " + heartLoc.getBlockZ() + ")!"));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreakingHeartBreak(BlockBreakEvent event) {
        if (event.getBlock().getType() != Material.CREAKING_HEART) return;
        if (!plugin.isEnabledWorld(event.getBlock().getWorld())) return;
        shatterLinkedCreakings(event.getBlock(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreakingHeartExplode(EntityExplodeEvent event) {
        if (!plugin.isEnabledWorld(event.getEntity().getWorld())) return;
        for (Block b : event.blockList()) {
            if (b.getType() == Material.CREAKING_HEART) shatterLinkedCreakings(b, null);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreakingHeartBlockExplode(BlockExplodeEvent event) {
        if (!plugin.isEnabledWorld(event.getBlock().getWorld())) return;
        for (Block b : event.blockList()) {
            if (b.getType() == Material.CREAKING_HEART) shatterLinkedCreakings(b, null);
        }
    }

    private void shatterLinkedCreakings(Block heartBlock, Player breaker) {
        World w = heartBlock.getWorld();
        Location target = heartBlock.getLocation();
        int killed = 0;
        for (Creaking c : w.getEntitiesByClass(Creaking.class)) {
            if (c.getPersistentDataContainer().has(spawnWatcherKey, PersistentDataType.BYTE)) continue;
            Location linked = resolveCreakingHeartLocation(c);
            if (linked != null && linked.getWorld().equals(w)
                    && linked.getBlockX() == target.getBlockX()
                    && linked.getBlockY() == target.getBlockY()
                    && linked.getBlockZ() == target.getBlockZ()) {
                c.getPersistentDataContainer().set(plugin.getHorrorEngine().getCreakingHeartBrokenKey(),
                        PersistentDataType.BYTE, (byte) 1);
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, c.getLocation().add(0, 1.3, 0), 28, 0.4, 0.8, 0.4, 0.05);
                w.spawnParticle(Particle.DUST, c.getLocation().add(0, 1.3, 0), 24, 0.5, 0.7, 0.5,
                        new Particle.DustOptions(Color.fromRGB(255, 115, 25), 1.5f));
                w.playSound(c.getLocation(), Sound.ENTITY_CREAKING_DEATH, 1.0f, 0.85f);
                c.setHealth(0.0);
                killed++;
            }
        }
        w.playSound(target, Sound.BLOCK_CREAKING_HEART_BREAK, 1.1f, 0.8f);
        w.dropItemNaturally(target.clone().add(0.5, 0.5, 0.5), new ItemStack(Material.RESIN_CLUMP, 2));
        if (breaker != null && killed > 0) {
            HorrorPlayerData data = plugin.getDataManager().getOrCreate(breaker.getUniqueId());
            data.setStalkersSlain(data.getStalkersSlain() + killed);
            data.addTokens(12 * killed);
            data.addSanity(10.0);
            plugin.sendPrefixed(breaker, "&6&lCREAKING HEART DESTROYED! &a+" + (12 * killed) + " Cursed Tokens &7& &b+10% Sanity!");
            if (data.getQuestStage() % 3 == 1) {
                plugin.getHorrorEngine().advanceQuest(breaker, data, killed);
            }
        }
    }

    private Location resolveCreakingHeartLocation(Creaking c) {
        Location home = c.getHome();
        if (home != null) return home;
        String raw = c.getPersistentDataContainer().get(plugin.getHorrorEngine().getCreakingHeartLocKey(), PersistentDataType.STRING);
        if (raw == null) return null;
        String[] parts = raw.split(",");
        if (parts.length != 4) return null;
        World w = Bukkit.getWorld(parts[0]);
        if (w == null) return null;
        try {
            return new Location(w, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void drawResinTrail(Location from, Location to) {
        World w = from.getWorld();
        if (w == null || !w.equals(to.getWorld())) return;
        Vector delta = to.toVector().subtract(from.toVector());
        double len = delta.length();
        if (len < 0.2 || len > 48.0) return;
        Vector step = delta.normalize().multiply(0.55);
        Location cursor = from.clone();
        Particle.DustOptions resin = new Particle.DustOptions(Color.fromRGB(255, 115, 25), 1.3f);
        int points = (int) Math.ceil(len / 0.55);
        for (int i = 0; i <= points; i++) {
            w.spawnParticle(Particle.DUST, cursor, 2, 0.08, 0.08, 0.08, resin);
            if (i % 3 == 0) {
                w.spawnParticle(Particle.FLAME, cursor, 1, 0.02, 0.02, 0.02, 0.005);
            }
            cursor.add(step);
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
