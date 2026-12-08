package gg.cybercraft.unstablesmp.listener;

import gg.cybercraft.unstablesmp.UnstableSmpPlugin;
import gg.cybercraft.unstablesmp.gui.UnstableGui;
import gg.cybercraft.unstablesmp.item.UnstableItemManager;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.Random;

public final class UnstableListener implements Listener {

    private final UnstableSmpPlugin plugin;
    private final Random random = new Random();

    public UnstableListener(UnstableSmpPlugin plugin) {
        this.plugin = plugin;
    }

    public void rtpToRealm(Player player, String worldName) {
        World w = Bukkit.getWorld(worldName);
        if (w == null) {
            plugin.sendPrefixed(player, "&cWorld " + worldName + " is still loading!");
            return;
        }
        long banRem = plugin.getService().getRemainingBanSeconds(player.getUniqueId());
        if (banRem > 0L && !player.hasPermission("unstablesmp.deathban.bypass")) {
            plugin.sendPrefixed(player, "&cYou are temporarily eliminated from Unstable SMP (&f" + banRem + "s left&c)!");
            return;
        }
        Location target = findSafeRealmSpot(w);
        Location sky = target.clone().add(0, 14, 0);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 300, 0, true, false, true));
        player.setFallDistance(0f);
        player.teleport(sky);
        player.playSound(sky, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.8f);
        plugin.sendPrefixed(player, "&dWarped into &b" + worldName + " &7wilderness!");
    }

    private Location findSafeRealmSpot(World w) {
        for (int attempt = 0; attempt < 20; attempt++) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double dist = 250 + random.nextDouble() * 2400;
            int x = (int) Math.round(Math.cos(ang) * dist);
            int z = (int) Math.round(Math.sin(ang) * dist);
            w.getChunkAt(x >> 4, z >> 4).load(true);
            if (w.getName().equals("unstable_underworld")) {
                for (int y = 40; y <= 110; y++) {
                    if (w.getBlockAt(x, y, z).getType().isSolid()
                            && !w.getBlockAt(x, y, z).isLiquid()
                            && w.getBlockAt(x, y + 1, z).isPassable()
                            && w.getBlockAt(x, y + 2, z).isPassable()) {
                        return new Location(w, x + 0.5, y + 1.0, z + 0.5);
                    }
                }
            } else {
                int y = w.getHighestBlockYAt(x, z);
                if (y >= 48 && y <= 170 && w.getBlockAt(x, y, z).getType().isSolid()) {
                    return new Location(w, x + 0.5, y + 1.0, z + 0.5);
                }
            }
        }
        int fallbackY = w.getName().equals("unstable_underworld") ? 72 : Math.max(66, w.getHighestBlockYAt(260, 260) + 1);
        return new Location(w, 260.5, fallbackY, 260.5);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        enforceBanOnEntry(event.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player p = event.getPlayer();
        if (plugin.isEnabledWorld(p.getWorld())) {
            if (!enforceBanOnEntry(p)) {
                p.showTitle(Title.title(
                        plugin.color("&c&l⚠ UNSTABLE SMP"),
                        plugin.color("&e/unstable &7for Custom Worlds & Orbital Strike Rods!"),
                        Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(3), Duration.ofMillis(400))));
            }
        } else {
            plugin.getService().clearHud(p);
            plugin.getService().clearNick(p);
        }
    }

    private boolean enforceBanOnEntry(Player p) {
        if (!plugin.isEnabledWorld(p.getWorld())) return false;
        long rem = plugin.getService().getRemainingBanSeconds(p.getUniqueId());
        if (rem > 0L && !p.hasPermission("unstablesmp.deathban.bypass")) {
            World lobby = Bukkit.getWorld("world");
            if (lobby != null) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> p.teleport(new Location(lobby, 0.5, 66.0, 2.5)), 2L);
            }
            plugin.sendPrefixed(p, "&cYou were eliminated in Unstable SMP! Respawn timer: &f" + rem + "s &8(or /unstable revive)");
            return true;
        }
        return false;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getService().clearHud(event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onGuiClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player p) || !(event.getInventory().getHolder() instanceof UnstableGui.Holder)) {
            return;
        }
        event.setCancelled(true);
        if (!event.getClickedInventory().equals(event.getView().getTopInventory())) return;
        int slot = event.getRawSlot();
        switch (slot) {
            case 10 -> { p.closeInventory(); rtpToRealm(p, "unstable_smp"); }
            case 12 -> { p.closeInventory(); rtpToRealm(p, "unstable_great_sea"); }
            case 14 -> { p.closeInventory(); rtpToRealm(p, "unstable_farlands"); }
            case 16 -> { p.closeInventory(); rtpToRealm(p, "unstable_underworld"); }
            case 22 -> { p.closeInventory(); p.performCommand("lobby"); }
            case 28 -> buyItem(p, UnstableItemManager.ROD_NUKE, 15000);
            case 29 -> buyItem(p, UnstableItemManager.ROD_STAB, 10000);
            case 30 -> buyItem(p, UnstableItemManager.ROD_DOGS, 12000);
            case 31 -> buyItem(p, UnstableItemManager.ROD_CHUNK, 25000);
            case 32 -> buyItem(p, UnstableItemManager.ROD_STASIS, 8000);
            case 34 -> buyItem(p, UnstableItemManager.TOKEN_PROTAGONIST, 35000);
            default -> { }
        }
    }

    private void buyItem(Player p, String id, double price) {
        var econ = plugin.getEconomy();
        if (econ == null) {
            plugin.sendPrefixed(p, "&cVault economy is unavailable.");
            return;
        }
        if (econ.getBalance(p) < price) {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.7f);
            plugin.sendPrefixed(p, "&cNeed &e" + plugin.formatMoney(price) + "&c!");
            return;
        }
        econ.withdrawPlayer(p, price);
        var rem = p.getInventory().addItem(plugin.getItemManager().createItem(id));
        for (ItemStack r : rem.values()) p.getWorld().dropItemNaturally(p.getLocation(), r);
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.3f);
        plugin.sendPrefixed(p, "&aPurchased Orbital weapon for &e" + plugin.formatMoney(price) + "&a!");
    }

    @EventHandler(ignoreCancelled = true)
    public void onFishStrike(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.FISHING) return;
        Player p = event.getPlayer();
        if (!plugin.isEnabledWorld(p.getWorld())) return;

        ItemStack main = p.getInventory().getItemInMainHand();
        String id = plugin.getItemManager().getId(main);
        if (id == null) return;

        if (id.equals(UnstableItemManager.ROD_STASIS)) {
            if (p.isSneaking() || plugin.getItemManager().getStasisCoords(main) == null) {
                Location l = p.getLocation();
                plugin.getItemManager().setStasisCoords(main,
                        l.getWorld().getName() + "," + l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ());
                plugin.sendPrefixed(p, "&dBound Stasis Rod to &b" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ() + "&d!");
                event.setCancelled(true);
                return;
            }
            String raw = plugin.getItemManager().getStasisCoords(main);
            if (raw != null) {
                String[] parts = raw.split(",");
                World w = Bukkit.getWorld(parts[0]);
                if (w != null) {
                    Location dest = new Location(w, Integer.parseInt(parts[1]) + 0.5, Integer.parseInt(parts[2]), Integer.parseInt(parts[3]) + 0.5);
                    p.teleport(dest);
                    plugin.getService().spawnStasisDome(dest);
                    p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.1f);
                    plugin.sendPrefixed(p, "&dSnapped back to Stasis Anchor!");
                }
            }
            event.setCancelled(true);
            return;
        }

        event.setCancelled(true);
        consumeOne(p, main);
        Location aim = plugin.getService().findAimLocation(p, 90.0);
        switch (id) {
            case UnstableItemManager.ROD_NUKE -> plugin.getService().triggerNukeStrike(p, aim);
            case UnstableItemManager.ROD_STAB -> plugin.getService().triggerStabStrike(p, aim);
            case UnstableItemManager.ROD_DOGS -> plugin.getService().triggerWolfSwarm(p, aim);
            default -> { }
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player p = event.getPlayer();
        if (!plugin.isEnabledWorld(p.getWorld())) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        ItemStack main = p.getInventory().getItemInMainHand();
        String id = plugin.getItemManager().getId(main);
        if (UnstableItemManager.TOKEN_PROTAGONIST.equals(id)) {
            event.setCancelled(true);
            consumeOne(p, main);
            plugin.getService().grantProtagonist(p.getUniqueId());
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.2f);
            plugin.sendPrefixed(p, "&e&l★ PROTAGONIST OVERDRIVE EQUIPPED! &7Next lethal hit is prevented (5m CD)!");
        } else if (UnstableItemManager.ROD_CHUNK.equals(id) && event.getClickedBlock() != null) {
            event.setCancelled(true);
            consumeOne(p, main);
            plugin.getService().triggerChunkEater(p, event.getClickedBlock().getLocation().add(0.5, 1.0, 0.5));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlaceChunkStand(BlockPlaceEvent event) {
        if (plugin.getItemManager().getId(event.getItemInHand()) != null) {
            event.setCancelled(true);
        }
    }

    // Protagonist Overdrive lethal save
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProtagonistSave(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p) || !plugin.isEnabledWorld(p.getWorld())) return;
        if (p.getHealth() - event.getFinalDamage() > 0.0) return;

        if (plugin.getService().isProtagonist(p) && plugin.getService().canTriggerOverdrive(p.getUniqueId())) {
            event.setCancelled(true);
            plugin.getService().markOverdriveUsed(p.getUniqueId());
            p.setHealth(1.0);
            p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 200, 1));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 1));
            p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 200, 2));
            p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
            p.playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 1.2f, 0.8f);
            p.showTitle(Title.title(plugin.color("&e&l⚡ OVERDRIVE!"), plugin.color("&fRefused death! (5m CD)"),
                    Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(2), Duration.ofMillis(300))));
            plugin.getService().broadcastUnstable("&e&l★ PROTAGONIST OVERDRIVE! &f" + p.getName() + " &7refused death on 0.5❤!");
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        if (!plugin.isEnabledWorld(victim.getWorld())) return;
        Location loc = victim.getLocation();
        victim.getWorld().strikeLightningEffect(loc);
        for (Player nearby : victim.getWorld().getPlayers()) {
            if (nearby.getLocation().distanceSquared(loc) <= 350 * 350) {
                nearby.playSound(loc, Sound.ENTITY_WITHER_SPAWN, 1.2f, 0.7f);
            }
        }
        event.deathMessage(plugin.color("&c☠ " + victim.getName() + " has been eliminated in Unstable SMP! ☠"));

        int mins = plugin.getService().isHardcoreDeathban()
                ? plugin.getConfig().getInt("hardcore-deathban-minutes", 30)
                : plugin.getConfig().getInt("casual-elim-timeout-minutes", 3);
        if (mins > 0 && !victim.hasPermission("unstablesmp.deathban.bypass")) {
            plugin.getService().banPlayer(victim.getUniqueId(), mins);
            World lobby = Bukkit.getWorld("world");
            if (lobby != null) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (victim.isOnline()) {
                        victim.spigot().respawn();
                        victim.teleport(new Location(lobby, 0.5, 66.0, 2.5));
                        plugin.sendPrefixed(victim, "&cEliminated! Cooldown to re-enter Unstable SMP: &f" + mins + "m&c.");
                    }
                }, 40L);
            }
        }
    }

    private void consumeOne(Player p, ItemStack stack) {
        if (stack.getAmount() > 1) stack.setAmount(stack.getAmount() - 1);
        else p.getInventory().setItemInMainHand(null);
    }
}
