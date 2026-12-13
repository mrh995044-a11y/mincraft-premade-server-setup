package gg.cybercraft.godsmp.listener;

import gg.cybercraft.godsmp.GodSmpPlugin;
import gg.cybercraft.godsmp.data.GodPlayerData;
import gg.cybercraft.godsmp.gui.GodGui;
import gg.cybercraft.godsmp.model.GodPower;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.List;
import java.util.Random;

public final class GodListener implements Listener {

    private final GodSmpPlugin plugin;
    private final NamespacedKey handKey;
    private final Random random = new Random();

    public GodListener(GodSmpPlugin plugin) {
        this.plugin = plugin;
        this.handKey = new NamespacedKey(plugin, "hand_of_god_relic");
    }

    public boolean isHandRelic(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return false;
        return stack.getItemMeta().getPersistentDataContainer().has(handKey, PersistentDataType.BYTE);
    }

    public ItemStack createHandRelic(GodPlayerData data) {
        ItemStack stack = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = stack.getItemMeta();
        GodPower active = data.getActivePower() != null ? data.getActivePower() : GodPower.CELESTIAL;
        meta.displayName(plugin.color("&6&l✋ HAND OF GOD &8[" + active.getColoredName() + "&8]"));
        meta.lore(List.of(
                plugin.color("&79 Divine Powers (Hand of God SMP)"),
                plugin.color(""),
                plugin.color("&eLeft-Click &8» &fOpen Powers Menu (/god)"),
                plugin.color("&aRight-Click &8» &fCast " + active.getColoredName()),
                plugin.color("&dShift + RMB &8» &fSecondary (Moonfall / Anchor / Slam)"),
                plugin.color("&bSettings &8» &f/hog settings"),
                plugin.color(""),
                plugin.color("&8Soulbound to God SMP")
        ));
        meta.setEnchantmentGlintOverride(true);
        meta.setCustomModelData(1001 + active.ordinal());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(handKey, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }

    public void syncHandRelic(Player player) {
        if (!plugin.isEnabledWorld(player.getWorld())) return;
        GodPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (data.getActivePower() == null) {
            data.setActivePower(GodPower.CELESTIAL);
        }
        ItemStack fresh = createHandRelic(data);
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            if (isHandRelic(player.getInventory().getItem(i))) {
                player.getInventory().setItem(i, fresh);
                return;
            }
        }
        ItemStack slot8 = player.getInventory().getItem(8);
        if (slot8 == null || slot8.getType().isAir()) {
            player.getInventory().setItem(8, fresh);
        } else {
            var left = player.getInventory().addItem(fresh);
            for (ItemStack rem : left.values()) player.getWorld().dropItemNaturally(player.getLocation(), rem);
        }
    }

    public void stripHandRelic(Player player) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            if (isHandRelic(player.getInventory().getItem(i))) {
                player.getInventory().setItem(i, null);
            }
        }
    }

    public void launchWildernessRtp(Player player) {
        World w = Bukkit.getWorld("god_smp");
        if (w == null) {
            plugin.sendPrefixed(player, "&cGod SMP world is not loaded.");
            return;
        }
        Location safe = findSafeSpot(w);
        Location drop = safe.clone().add(0, 18, 0);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 300, 0, true, false, true));
        player.setFallDistance(0f);
        player.teleport(drop);
        player.playSound(drop, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.4f);
        player.showTitle(Title.title(
                plugin.color("&6&lGOD SMP WILDERNESS"),
                plugin.color("&7Earn 30 XP Levels per power or wield the Hand of God!"),
                Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(2), Duration.ofMillis(400))));
    }

    private Location findSafeSpot(World w) {
        for (int attempt = 0; attempt < 18; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double dist = 300 + random.nextDouble() * 3200;
            int x = (int) Math.round(Math.cos(angle) * dist);
            int z = (int) Math.round(Math.sin(angle) * dist);
            w.getChunkAt(x >> 4, z >> 4).load(true);
            int y = w.getHighestBlockYAt(x, z);
            if (y < 60 || y > 160) continue;
            Block ground = w.getBlockAt(x, y, z);
            if (!ground.getType().isSolid() || ground.isLiquid()) continue;
            return new Location(w, x + 0.5, y + 1.0, z + 0.5);
        }
        int fy = Math.max(66, w.getHighestBlockYAt(350, 350) + 1);
        return new Location(w, 350.5, fy, 350.5);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (plugin.isEnabledWorld(p.getWorld())) {
            syncHandRelic(p);
        } else {
            stripHandRelic(p);
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player p = event.getPlayer();
        if (plugin.isEnabledWorld(p.getWorld())) {
            GodPlayerData data = plugin.getDataManager().getOrCreate(p.getUniqueId());
            if (data.getActivePower() == null) {
                data.setActivePower(GodPower.CELESTIAL);
            }
            syncHandRelic(p);
            p.showTitle(Title.title(
                    plugin.color("&6&l✋ HAND OF GOD SMP"),
                    plugin.color("&e/god &7Powers Menu &8• &fRight-Click Relic to Unleash"),
                    Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(3), Duration.ofMillis(400))));
            plugin.sendPrefixed(p, "&7Entered &6God SMP&7! Use &e/god &7to unlock all 9 divine powers (30 XP levels each), &d/hog settings&7, or &b/god rtp&7!");
        } else {
            stripHandRelic(p);
            plugin.getAbilityService().clearPlayer(p);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player p = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && plugin.isEnabledWorld(p.getWorld())) {
                syncHandRelic(p);
            }
        }, 4L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getAbilityService().clearPlayer(event.getPlayer());
        plugin.getDataManager().saveAsync();
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (isHandRelic(event.getItemDrop().getItemStack())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (isHandRelic(event.getItemInHand())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        if (event.getInventory().getHolder() instanceof GodGui.Holder holder) {
            event.setCancelled(true);
            if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) return;
            int slot = event.getRawSlot();
            GodPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());

            if (holder.getPage() == GodGui.Page.SETTINGS) {
                switch (slot) {
                    case 10 -> {
                        GodPlayerData.Quality[] qs = GodPlayerData.Quality.values();
                        data.setQuality(qs[(data.getQuality().ordinal() + 1) % qs.length]);
                    }
                    case 12 -> data.setRealityBiome(data.getRealityBiome().next());
                    case 14 -> data.setCelestialSkyDarken(!data.isCelestialSkyDarken());
                    case 16 -> {
                        data.setHudEnabled(!data.isHudEnabled());
                        if (!data.isHudEnabled()) plugin.getAbilityService().hideHud(player);
                    }
                    case 22 -> {
                        plugin.getGodGui().openPowersMenu(player);
                        return;
                    }
                    default -> { return; }
                }
                plugin.getDataManager().saveAsync();
                plugin.getGodGui().openSettingsMenu(player);
                return;
            }

            if (slot == 27) {
                player.closeInventory();
                player.performCommand("lobby");
                return;
            }
            if (slot == 28) {
                GodPlayerData.Quality[] qs = GodPlayerData.Quality.values();
                data.setQuality(qs[(data.getQuality().ordinal() + 1) % qs.length]);
                plugin.getDataManager().saveAsync();
                plugin.getGodGui().openPowersMenu(player);
                return;
            }
            if (slot == 30) {
                plugin.getGodGui().openSettingsMenu(player);
                return;
            }
            if (slot == 31) {
                player.closeInventory();
                launchWildernessRtp(player);
                return;
            }
            if (slot == 32) {
                player.closeInventory();
                plugin.getAbilityService().activateDivineAwakening(player, data);
                return;
            }
            if (slot == 34) {
                player.closeInventory();
                player.performCommand("god guide");
                return;
            }

            GodPower power = plugin.getGodGui().getPowerAtSlot(slot);
            if (power == null) return;
            boolean free = player.getGameMode() == GameMode.CREATIVE || data.isOpAllUnlocked();
            if (!free && !data.isUnlocked(power)) {
                int cost = plugin.getConfig().getInt("unlock-xp-levels", 30);
                if (player.getLevel() < cost) {
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.7f);
                    plugin.sendPrefixed(player, "&cYou need &e" + cost + " XP Levels &cto unlock " + power.getColoredName() + "&c!");
                    return;
                }
                player.setLevel(player.getLevel() - cost);
                data.unlock(power);
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.2f);
                plugin.sendPrefixed(player, "&aUnlocked " + power.getColoredName() + "&a!");
            }
            data.setActivePower(power);
            syncHandRelic(player);
            plugin.getDataManager().saveAsync();
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.3f);
            plugin.getGodGui().openPowersMenu(player);
            return;
        }

        if (plugin.isEnabledWorld(player.getWorld())
                && event.getView().getTopInventory().getType() != InventoryType.CRAFTING) {
            boolean movingRelic = isHandRelic(event.getCurrentItem()) || isHandRelic(event.getCursor());
            if (!movingRelic && event.getHotbarButton() >= 0) {
                movingRelic = isHandRelic(player.getInventory().getItem(event.getHotbarButton()));
            }
            if (movingRelic) event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) return;

        ItemStack main = player.getInventory().getItemInMainHand();
        if (!isHandRelic(main)) return;

        Action action = event.getAction();
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            if (player.isSneaking()) {
                GodPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                plugin.getAbilityService().activateDivineAwakening(player, data);
            } else {
                plugin.getGodGui().openPowersMenu(player);
            }
            return;
        }
        if (action == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getClickedBlock().getType().isInteractable()) {
            return; // Preserve vanilla chest/door/villager clicks just like Hand of God!
        }
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            event.setCancelled(true);
            GodPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            plugin.getAbilityService().activate(player, data, player.isSneaking());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) return;
        if (!isHandRelic(player.getInventory().getItemInMainHand())) return;
        event.setCancelled(true);
        if (!player.isSneaking()) {
            plugin.sendPrefixed(player, "&eTip: &7Hold &fSneak + [F] &7to cycle unlocked Divine Powers!");
            return;
        }
        GodPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        GodPower[] all = GodPower.values();
        GodPower current = data.getActivePower() != null ? data.getActivePower() : GodPower.CELESTIAL;
        boolean free = player.getGameMode() == GameMode.CREATIVE || data.isOpAllUnlocked();
        for (int offset = 1; offset <= all.length; offset++) {
            GodPower candidate = all[(current.ordinal() + offset) % all.length];
            if (free || data.isUnlocked(candidate)) {
                if (candidate == current) break;
                data.setActivePower(candidate);
                syncHandRelic(player);
                plugin.getDataManager().saveAsync();
                player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.35f);
                plugin.sendPrefixed(player, "&6Switched Hand of God to " + candidate.getColoredName() + "&6!");
                return;
            }
        }
        plugin.sendPrefixed(player, "&7Unlock more powers in &e/god &7(30 XP Levels each) to quick-cycle with &fSneak+F&7!");
    }

    // Time Manipulation Auto-Rewind on Lethal Damage
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLethalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !plugin.isEnabledWorld(player.getWorld())) return;
        if (player.getHealth() - event.getFinalDamage() > 0.0) return;

        GodPlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        Location anchor = data.getActiveTimeAnchor();
        if (anchor != null && data.isUnlocked(GodPower.TIME)) {
            event.setCancelled(true);
            plugin.getAbilityService().triggerAnchorRewind(player, data, anchor, true);
        }
    }

    @EventHandler
    public void onEntityDeath(org.bukkit.event.entity.EntityDeathEvent event) {
        if (!plugin.isEnabledWorld(event.getEntity().getWorld())) return;
        if (plugin.getAbilityService().isOlympusTitan(event.getEntity())) {
            plugin.getAbilityService().onOlympusTitanDefeated(event.getEntity().getKiller(), event.getEntity().getLocation());
        } else if (event.getEntity() instanceof Player victim && victim.getKiller() != null
                && !victim.getKiller().getUniqueId().equals(victim.getUniqueId())) {
            Player killer = victim.getKiller();
            killer.setLevel(killer.getLevel() + 8);
            plugin.sendPrefixed(killer, "&6&l⚡ DIVINE KILL REWARD! &a+8 XP Levels &7toward unlocking Hand of God powers!");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onDamageMonitor(EntityDamageByEntityEvent event) {
        plugin.getAbilityService().recordDamageResult(event.getEntity().getUniqueId(), !event.isCancelled());
    }
}
