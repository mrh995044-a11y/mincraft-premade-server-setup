package gg.cybercraft.elementalsmp.listener;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.model.Element;
import gg.cybercraft.elementalsmp.service.AbilityService;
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
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ElementListener implements Listener {

    private static final Set<Material> STONE_AND_DIRT_BLOCKS = Set.of(
            Material.STONE, Material.COBBLESTONE, Material.MOSSY_COBBLESTONE,
            Material.DEEPSLATE, Material.COBBLED_DEEPSLATE, Material.POLISHED_DEEPSLATE,
            Material.GRANITE, Material.DIORITE, Material.ANDESITE, Material.TUFF,
            Material.BLACKSTONE, Material.BASALT, Material.SMOOTH_BASALT,
            Material.NETHERRACK, Material.END_STONE, Material.SANDSTONE, Material.RED_SANDSTONE,
            Material.DIRT, Material.COARSE_DIRT, Material.ROOTED_DIRT, Material.GRASS_BLOCK,
            Material.PODZOL, Material.MYCELIUM, Material.MUD, Material.CLAY, Material.GRAVEL,
            Material.MOSS_BLOCK
    );

    private final ElementalSmpPlugin plugin;
    private final NamespacedKey combatTagKey;
    private final Random random = new Random();
    private final Map<UUID, Long> pendingDropLanding = new ConcurrentHashMap<>();

    public ElementListener(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
        this.combatTagKey = new NamespacedKey(plugin, "combat_tag_until");
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (plugin.isEnabledWorld(player.getWorld())) {
            handleEnabledWorldEntry(player, data);
        } else {
            plugin.getItemManager().stripRelics(player);
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (plugin.isEnabledWorld(player.getWorld())) {
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            handleEnabledWorldEntry(player, data);
        } else {
            pendingDropLanding.remove(player.getUniqueId());
            plugin.getItemManager().stripRelics(player);
            plugin.getAbilityService().clearPassives(player);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && plugin.isEnabledWorld(player.getWorld())) {
                PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                data.setMana(plugin.getAbilityService().getMaxMana(player, data));
                plugin.getItemManager().syncRelicInInventory(player, data.getElement(), data.getLevel());
                plugin.getAbilityService().applyPassives(player, data);
            }
        }, 5L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        pendingDropLanding.remove(player.getUniqueId());
        if (plugin.isEnabledWorld(player.getWorld())
                && plugin.getCooldownManager().getCombatRemainingMillis(player.getUniqueId()) > 0L) {
            plugin.getCooldownManager().clearCombat(player.getUniqueId());
            player.getPersistentDataContainer().remove(combatTagKey);

            // Instant death dropping all items + 1 Elemental Core on combat logout
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            if (data.getLevel() > 1) {
                data.setLevel(data.getLevel() - 1);
            }
            player.getWorld().dropItemNaturally(player.getLocation(),
                    plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 1));
            Bukkit.broadcast(plugin.color("&c&lCOMBAT LOG &8» &e" + player.getName()
                    + " &7logged out during combat and dropped all items + &61x Elemental Core&7!"));
            player.setHealth(0.0);
        }
        plugin.getAbilityService().clearPassives(player);
        plugin.getDataManager().saveAsync();
    }

    private void handleEnabledWorldEntry(Player player, PlayerData data) {
        if (!data.isGraceInitialized()) {
            data.setGraceInitialized(true);
            long graceSecs = plugin.getConfig().getLong("grace-period-seconds", 172800L);
            if (graceSecs > 0L) {
                data.setGraceUntilMillis(System.currentTimeMillis() + (graceSecs * 1000L));
            }
        }
        Element el = data.getElement();
        if (el == null) {
            plugin.getItemManager().stripRelics(player);
            plugin.getDataManager().saveAsync();
            player.showTitle(Title.title(
                    plugin.color("&6&lELEMENTAL SANCTUARY"),
                    plugin.color("&eChoose your Starter Element or Roll Random!"),
                    Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(3), Duration.ofMillis(400))));
            plugin.sendPrefixed(player, "&eChoose your Starter Element in the Sanctuary menu! &8(&b/element select&8)");
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && plugin.isEnabledWorld(player.getWorld())
                        && !plugin.getDataManager().getOrCreate(player.getUniqueId()).hasElement()) {
                    plugin.getElementGui().openSelectGui(player, false);
                }
            }, 10L);
            return;
        }

        data.setMana(plugin.getAbilityService().getMaxMana(player, data));
        plugin.getItemManager().syncRelicInInventory(player, el, data.getLevel());
        plugin.getAbilityService().applyPassives(player, data);
        plugin.getDataManager().saveAsync();

        player.showTitle(Title.title(
                plugin.color(el.getColoredName() + " &8[&eTier " + data.getLevel() + "&8]"),
                plugin.color("&7Passive Active &8• &fRMB: T2 &8| &fShift+RMB: T3"),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(400))));
        plugin.sendPrefixed(player, el.getColoredName() + " &7(&eTier " + data.getLevel()
                + " Core&7) &8| &fPassive: &e" + el.getPassiveName()
                + " &8| &7Hub: &b/element &8| &7Wilderness: &d/element rtp");
    }

    public void launchWildernessRtp(Player player) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (!data.hasElement()) {
            plugin.sendPrefixed(player, "&eChoose your Starter Element first before dropping into the Wilderness!");
            plugin.getElementGui().openSelectGui(player, false);
            return;
        }
        World smp = Bukkit.getWorld("elemental_smp");
        if (smp == null) {
            plugin.sendPrefixed(player, "&cElemental SMP world is not loaded.");
            return;
        }
        Location rtp = findSafeOverworldSpot(smp);
        Location skyDrop = rtp.clone().add(0.0, 22.0, 0.0);
        skyDrop.setPitch(30.0f);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 600, 0, true, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 300, 4, true, false, false));
        player.setFallDistance(0.0f);
        player.teleport(skyDrop);
        pendingDropLanding.put(player.getUniqueId(), System.currentTimeMillis());
        player.playSound(skyDrop, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.9f);
        player.showTitle(Title.title(
                plugin.color("&d&lELEMENTAL WILDERNESS"),
                plugin.color("&7Descending safely into the 10,000 × 10,000 Overworld..."),
                Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(2), Duration.ofMillis(400))));
    }

    public void tickSkyTempleAndDrops() {
        World smp = Bukkit.getWorld("elemental_smp");
        if (smp == null || smp.getPlayers().isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Player player : smp.getPlayers()) {
            Long dropStart = pendingDropLanding.get(player.getUniqueId());
            if (dropStart == null) {
                continue;
            }
            Location loc = player.getLocation();
            player.getWorld().spawnParticle(Particle.PORTAL, loc.clone().add(0, 0.4, 0), 6, 0.25, 0.25, 0.25, 0.04);
            boolean landed = player.isOnGround() && loc.getY() < 180.0;
            boolean expired = (now - dropStart) > 9500L;
            if (landed || expired) {
                pendingDropLanding.remove(player.getUniqueId());
                player.removePotionEffect(PotionEffectType.SLOW_FALLING);
                player.setFallDistance(0.0f);
                player.playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.15f);
                long graceMs = plugin.getDataManager().getOrCreate(player.getUniqueId()).getRemainingGraceMillis();
                if (graceMs > 0L) {
                    plugin.sendPrefixed(player, "&aWelcome to the Wilderness! &eGrace active (&f"
                            + AbilityService.formatDuration(graceMs) + "&e) · /element grace off");
                }
            }
        }
    }

    private Location findSafeOverworldSpot(World smp) {
        int minR = plugin.getConfig().getInt("rtp.min-radius", 350);
        int maxR = plugin.getConfig().getInt("rtp.max-radius", 3500);
        for (int attempt = 0; attempt < 18; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double dist = minR + random.nextDouble() * Math.max(100, maxR - minR);
            int x = (int) Math.round(Math.cos(angle) * dist);
            int z = (int) Math.round(Math.sin(angle) * dist);
            smp.getChunkAt(x >> 4, z >> 4).load(true);
            int y = smp.getHighestBlockYAt(x, z);
            if (y < 60 || y > 160) continue;
            Block ground = smp.getBlockAt(x, y, z);
            if (!ground.getType().isSolid() || ground.isLiquid()) continue;
            Block feet = smp.getBlockAt(x, y + 1, z);
            Block head = smp.getBlockAt(x, y + 2, z);
            if (!feet.getType().isAir() || !head.getType().isAir()) continue;
            return new Location(smp, x + 0.5, y + 1.0, z + 0.5);
        }
        int fallbackY = Math.max(66, smp.getHighestBlockYAt(420, 420) + 1);
        return new Location(smp, 420.5, fallbackY, 420.5);
    }

    // --- Un-droppable Relic, Off-Hand Totem Ban, & 1-of-1 Shadow Craft Check ---

    @EventHandler(ignoreCancelled = true)
    public void onDropItem(PlayerDropItemEvent event) {
        if (plugin.getItemManager().isBoundRelic(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();

        // Keep bound Element Relic inside the player's own inventory
        if (event.getView().getTopInventory().getType() != InventoryType.CRAFTING) {
            boolean movingRelic = plugin.getItemManager().isBoundRelic(current)
                    || plugin.getItemManager().isBoundRelic(cursor);
            if (!movingRelic && event.getHotbarButton() >= 0) {
                movingRelic = plugin.getItemManager().isBoundRelic(player.getInventory().getItem(event.getHotbarButton()));
            }
            if (movingRelic) {
                event.setCancelled(true);
                return;
            }
        }

        // Disable Off-Hand Totem stacking inside Elemental SMP
        if (plugin.getConfig().getBoolean("rules.disable-offhand-totem", true)
                && event.getSlot() == 40
                && event.getClickedInventory() != null
                && event.getClickedInventory().equals(player.getInventory())) {
            boolean placingTotem = (cursor != null && cursor.getType() == Material.TOTEM_OF_UNDYING);
            if (!placingTotem && event.getHotbarButton() >= 0) {
                ItemStack hb = player.getInventory().getItem(event.getHotbarButton());
                placingTotem = hb != null && hb.getType() == Material.TOTEM_OF_UNDYING;
            }
            if (placingTotem) {
                event.setCancelled(true);
                plugin.sendPrefixed(player, "&cOff-hand Totem stacking is disabled in Elemental SMP!");
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player) || !plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        if (!plugin.getConfig().getBoolean("rules.disable-offhand-totem", true)) {
            return;
        }
        if (event.getHand() == EquipmentSlot.OFF_HAND) {
            event.setCancelled(true);
            plugin.sendPrefixed(player, "&cOff-hand Totems cannot activate in Elemental SMP!");
        }
    }

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (plugin.getItemManager().isCustomItem(result, ItemManager.ID_SHADOW_CORE)
                && plugin.getConfig().getBoolean("shadow.unique-one-of-one", true)
                && plugin.getDataManager().findShadowHolderExcept(null) != null) {
            event.getInventory().setResult(null);
        }
    }

    // --- Air Tier 1 Double-Jump (3s CD) ---

    @EventHandler(ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) return;
        if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) return;

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (data.getElement() != Element.AIR) {
            return;
        }

        event.setCancelled(true);
        player.setAllowFlight(false);
        player.setFlying(false);

        long rem = plugin.getCooldownManager().getDoubleJumpRemainingMillis(player.getUniqueId());
        if (rem > 0L) {
            return;
        }
        double cd = plugin.getAbilityService().getSkillCooldown(Element.AIR, 1);
        plugin.getCooldownManager().setDoubleJumpCooldown(player.getUniqueId(), cd);

        Vector jump = player.getLocation().getDirection().multiply(0.75);
        jump.setY(0.68);
        player.setVelocity(jump);
        player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation(), 18, 0.35, 0.15, 0.35, 0.08);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.85f, 1.35f);
    }

    // --- Overworld Respawn Anchor PvP Ban + 10s Ender Pearl Cooldown ---

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (plugin.getItemManager().getCustomId(event.getItemInHand()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onAnchorExplode(BlockExplodeEvent event) {
        if (plugin.getConfig().getBoolean("rules.ban-overworld-respawn-anchor", true)
                && plugin.isEnabledWorld(event.getBlock().getWorld())
                && event.getBlock().getWorld().getEnvironment() == World.Environment.NORMAL
                && event.getBlock().getType() == Material.RESPAWN_ANCHOR) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPearlLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof AbstractArrow arrow && arrow.getShooter() instanceof Player shooter
                && plugin.isEnabledWorld(shooter.getWorld())) {
            ItemStack main = shooter.getInventory().getItemInMainHand();
            if (plugin.getItemManager().isCustomItem(main, ItemManager.ID_WEAPON_STORM)) {
                arrow.getPersistentDataContainer().set(
                        new NamespacedKey(plugin, "storm_arrow"), PersistentDataType.BYTE, (byte) 1);
            }
            return;
        }
        if (!(event.getEntity() instanceof EnderPearl pearl)
                || !(pearl.getShooter() instanceof Player player)
                || !plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        int pearlSecs = plugin.getConfig().getInt("rules.ender-pearl-cooldown-seconds", 10);
        if (pearlSecs > 0) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    player.setCooldown(Material.ENDER_PEARL, pearlSecs * 20);
                }
            }, 1L);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) return;

        // Ban Respawn Anchor PvP in Overworld
        if (action == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getClickedBlock().getType() == Material.RESPAWN_ANCHOR
                && player.getWorld().getEnvironment() == World.Environment.NORMAL
                && plugin.getConfig().getBoolean("rules.ban-overworld-respawn-anchor", true)) {
            event.setCancelled(true);
            plugin.sendPrefixed(player, "&cRespawn Anchor PvP is banned in the Overworld!");
            return;
        }

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        String customId = plugin.getItemManager().getCustomId(mainHand);

        if ((action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK)
                && customId != null) {
            if (ItemManager.ID_RELIC.equals(customId) && player.hasPermission("elementalsmp.use")) {
                event.setCancelled(true);
                PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                if (player.isSneaking()) {
                    plugin.getAbilityService().activateTier1QuickBurst(player, data);
                } else if (data.getElement() == Element.WATER && (player.isInWater() || player.isInRain())) {
                    plugin.getAbilityService().activateRiptideDash(player, data);
                } else if (data.getElement() == Element.SHADOW) {
                    plugin.getAbilityService().activateSkill(player, data, 1);
                } else {
                    plugin.getElementGui().openMainGui(player);
                }
                return;
            }
            if ((ItemManager.ID_WEAPON_STORM.equals(customId) && player.isSneaking())
                    || (ItemManager.ID_WEAPON_TIDAL.equals(customId) && action == Action.LEFT_CLICK_AIR)) {
                event.setCancelled(true);
                plugin.getAbilityService().activateMythicWeaponSkill(player, customId);
                return;
            }
        }

        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        if (ItemManager.ID_RELIC.equals(customId)) {
            event.setCancelled(true);
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            if (data.getElement() == Element.WATER && !player.isSneaking()
                    && (player.isInWater() || player.isInRain()) && data.getLevel() < 2) {
                plugin.getAbilityService().activateRiptideDash(player, data);
                return;
            }
            int slot = player.isSneaking() ? 3 : 2;
            plugin.getAbilityService().activateSkill(player, data, slot);
            return;
        }

        if (customId != null) {
            if (customId.startsWith("weapon_")) {
                if (ItemManager.ID_WEAPON_STORM.equals(customId)) return; // Preserve bow draw
                if (ItemManager.ID_WEAPON_TIDAL.equals(customId) && !player.isSneaking()) return; // Preserve trident throw
                if (action == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                        && event.getClickedBlock().getType().isInteractable()) return;
                event.setCancelled(true);
                plugin.getAbilityService().activateMythicWeaponSkill(player, customId);
                return;
            }
            event.setCancelled(true);
            handleCustomItemUse(player, mainHand, customId);
            return;
        }

        if (!mainHand.getType().isAir()) return;
        if (action == Action.RIGHT_CLICK_BLOCK) {
            Block clicked = event.getClickedBlock();
            if (clicked != null && clicked.getType().isInteractable()) return;
        }
        if (!player.hasPermission("elementalsmp.use")) return;

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (data.getElement() == Element.WATER && (player.isInWater() || player.isInRain())
                && !player.isSneaking() && data.getLevel() < 2) {
            plugin.getAbilityService().activateRiptideDash(player, data);
            return;
        }
        int slot = player.isSneaking() ? 3 : 2;
        plugin.getAbilityService().activateSkill(player, data, slot);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) return;

        if (plugin.getConfig().getBoolean("rules.disable-offhand-totem", true)
                && event.getOffHandItem() != null
                && event.getOffHandItem().getType() == Material.TOTEM_OF_UNDYING) {
            event.setCancelled(true);
            plugin.sendPrefixed(player, "&cOff-hand Totem stacking is disabled in Elemental SMP!");
            return;
        }

        if (!player.hasPermission("elementalsmp.use")) return;
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        boolean relicOrEmpty = (main.getType().isAir() && off.getType().isAir())
                || plugin.getItemManager().isBoundRelic(main);
        if (!relicOrEmpty && !player.isSneaking()) {
            return;
        }
        event.setCancelled(true);
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        plugin.getAbilityService().activateSkill(player, data, 3);
    }

    private void handleCustomItemUse(Player player, ItemStack stack, String id) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        switch (id) {
            case ItemManager.ID_REROLL -> {
                plugin.getAbilityService().spawnScrollRitualVfx(player.getLocation());
                plugin.getElementGui().openSelectGui(player, true);
            }
            case ItemManager.ID_CORE_FRAGMENT -> {
                if (data.getLevel() >= 3) {
                    plugin.sendPrefixed(player, "&eYour Element is already &dTier 3 Max (3 Cores)&e!");
                    return;
                }
                consumeOneFromHand(player, stack);
                int nextTier = data.getLevel() + 1;
                data.setLevel(nextTier);
                data.setMana(plugin.getAbilityService().getMaxMana(player, data));
                plugin.getItemManager().syncRelicInInventory(player, data.getElement(), nextTier);
                plugin.getDataManager().saveAsync();
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.3f);
                Element cur = data.getElement();
                plugin.sendPrefixed(player, "&aAbsorbed &6Elemental Core&a! "
                        + (cur != null ? cur.getColoredName() : "") + " &ais now &eTier " + nextTier
                        + " &a(Unlocked: &f" + (cur != null ? cur.getSkillName(nextTier) : "") + "&a)!");
            }
            case ItemManager.ID_MANA_CRYSTAL -> {
                long rem = plugin.getCooldownManager().getManaCrystalRemainingMillis(player.getUniqueId());
                if (rem > 0L) {
                    plugin.sendPrefixed(player, "&bMana Crystal on cooldown! &f" + String.format("%.1fs", rem / 1000.0));
                    return;
                }
                consumeOneFromHand(player, stack);
                double max = plugin.getAbilityService().getMaxMana(player, data);
                data.setMana(Math.min(max, data.getMana() + 60.0));
                plugin.getCooldownManager().setManaCrystalCooldown(player.getUniqueId(), 30.0);
                player.playSound(player.getLocation(), Sound.ENTITY_ALLAY_AMBIENT_WITH_ITEM, 1.0f, 1.4f);
                plugin.sendPrefixed(player, "&bRestored &f+60 Mana &8(" + (int) data.getMana() + "/" + (int) max + ")");
            }
            case ItemManager.ID_SHADOW_CORE -> {
                if (plugin.getConfig().getBoolean("shadow.unique-one-of-one", true)) {
                    UUID holderId = plugin.getDataManager().findShadowHolderExcept(player.getUniqueId());
                    if (holderId != null) {
                        String holderName = Bukkit.getOfflinePlayer(holderId).getName();
                        plugin.sendPrefixed(player, "&5&lSHADOW / VOID &cis the 1-of-1 Mythic, currently held by &f"
                                + (holderName != null ? holderName : "another player") + "&c!");
                        return;
                    }
                }
                consumeOneFromHand(player, stack);
                data.unlockElement(Element.SHADOW);
                plugin.getAbilityService().clearPassives(player);
                plugin.getCooldownManager().clear(player.getUniqueId());
                data.setElement(Element.SHADOW);
                data.setMana(plugin.getAbilityService().getMaxMana(player, data));
                plugin.getItemManager().syncRelicInInventory(player, Element.SHADOW, data.getLevel());
                plugin.getDataManager().saveAsync();
                plugin.getAbilityService().applyPassives(player, data);
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.9f);
                Bukkit.broadcast(plugin.color("&5&l★ MYTHIC AWAKENING! &f" + player.getName()
                        + " &dclaimed the 1-of-1 &5&lSHADOW / VOID &dElement! ★"));
            }
            case ItemManager.ID_NATURE_CORE -> {
                consumeOneFromHand(player, stack);
                data.unlockElement(Element.NATURE);
                plugin.getAbilityService().clearPassives(player);
                plugin.getCooldownManager().clear(player.getUniqueId());
                data.setElement(Element.NATURE);
                data.setMana(plugin.getAbilityService().getMaxMana(player, data));
                plugin.getItemManager().syncRelicInInventory(player, Element.NATURE, data.getLevel());
                plugin.getDataManager().saveAsync();
                plugin.getAbilityService().applyPassives(player, data);
                player.playSound(player.getLocation(), Sound.BLOCK_AZALEA_LEAVES_BREAK, 1.2f, 1.0f);
                plugin.sendPrefixed(player, "&2&l🌿 NATURE AWAKENED! &aBonded with &2Nature / Venom &a!");
            }
            case ItemManager.ID_STORM_CORE -> {
                consumeOneFromHand(player, stack);
                data.unlockElement(Element.LIGHTNING);
                plugin.getAbilityService().clearPassives(player);
                plugin.getCooldownManager().clear(player.getUniqueId());
                data.setElement(Element.LIGHTNING);
                data.setMana(plugin.getAbilityService().getMaxMana(player, data));
                plugin.getItemManager().syncRelicInInventory(player, Element.LIGHTNING, data.getLevel());
                plugin.getDataManager().saveAsync();
                plugin.getAbilityService().applyPassives(player, data);
                player.getWorld().strikeLightningEffect(player.getLocation());
                plugin.sendPrefixed(player, "&e&l⚡ STORM AWAKENED! &eBonded with &e&lLIGHTNING&e!");
            }
            case ItemManager.ID_FROST_CORE -> {
                consumeOneFromHand(player, stack);
                data.unlockElement(Element.ICE);
                plugin.getAbilityService().clearPassives(player);
                plugin.getCooldownManager().clear(player.getUniqueId());
                data.setElement(Element.ICE);
                data.setMana(plugin.getAbilityService().getMaxMana(player, data));
                plugin.getItemManager().syncRelicInInventory(player, Element.ICE, data.getLevel());
                plugin.getDataManager().saveAsync();
                plugin.getAbilityService().applyPassives(player, data);
                player.playSound(player.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.2f, 1.4f);
                plugin.sendPrefixed(player, "&3&l❄ FROST AWAKENED! &bBonded with &3&lFROST&b!");
            }
            default -> { }
        }
    }

    private void consumeOneFromHand(Player player, ItemStack stack) {
        if (stack.getAmount() > 1) {
            stack.setAmount(stack.getAmount() - 1);
        } else {
            player.getInventory().setItemInMainHand(null);
        }
    }

    // --- Combat, Fire Aspect, Grace Period, Combat Tag ---

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (!plugin.isEnabledWorld(attacker.getWorld())) return;

        if (plugin.getCooldownManager().hasTempInvuln(target.getUniqueId())) {
            event.setCancelled(true);
            return;
        }

        if (target instanceof Player victim) {
            if (plugin.getClanManager().areAlliedOrSameClan(attacker.getUniqueId(), victim.getUniqueId())) {
                event.setCancelled(true);
                return;
            }
            PlayerData atkGrace = plugin.getDataManager().getOrCreate(attacker.getUniqueId());
            PlayerData vicGrace = plugin.getDataManager().getOrCreate(victim.getUniqueId());
            if (atkGrace.getRemainingGraceMillis() > 0L) {
                event.setCancelled(true);
                plugin.sendPrefixed(attacker, "&aPvP Grace active (&f"
                        + AbilityService.formatDuration(atkGrace.getRemainingGraceMillis())
                        + "&a)! Disable early with &e/element grace off&a.");
                return;
            }
            if (vicGrace.getRemainingGraceMillis() > 0L) {
                event.setCancelled(true);
                plugin.sendPrefixed(attacker, "&e" + victim.getName() + " &ahas PvP Grace Protection (&f"
                        + AbilityService.formatDuration(vicGrace.getRemainingGraceMillis()) + "&a)!");
                return;
            }

            int tagSecs = plugin.getConfig().getInt("combat-tag-seconds", 15);
            long until = System.currentTimeMillis() + (tagSecs * 1000L);
            plugin.getCooldownManager().tagCombat(attacker.getUniqueId(), tagSecs);
            plugin.getCooldownManager().tagCombat(victim.getUniqueId(), tagSecs);
            attacker.getPersistentDataContainer().set(combatTagKey, PersistentDataType.LONG, until);
            victim.getPersistentDataContainer().set(combatTagKey, PersistentDataType.LONG, until);
        }

        PlayerData atkData = plugin.getDataManager().getOrCreate(attacker.getUniqueId());
        Element atkEl = atkData.getElement();
        if (plugin.getAbilityService().consumeOverchargeStrike(attacker, target, atkEl)) {
            event.setDamage(event.getDamage() + 3.5);
        }
        if (atkEl == Element.FIRE) {
            target.setFireTicks(Math.max(target.getFireTicks(), 80));
            target.getWorld().spawnParticle(Particle.FLAME, target.getLocation().add(0, 1.0, 0), 8, 0.25, 0.3, 0.25, 0.03);
        } else if (atkEl == Element.SHADOW) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 40, 0));
        } else if (atkEl == Element.ICE) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0));
            target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1.0, 0), 6, 0.2, 0.3, 0.2, 0.02);
        } else if (atkEl == Element.LIGHTNING && attacker.getFallDistance() > 0.1f) {
            target.getWorld().strikeLightningEffect(target.getLocation());
            target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, target.getLocation().add(0, 1, 0), 10, 0.3, 0.4, 0.3, 0.05);
        }

        String weaponId = plugin.getItemManager().getCustomId(attacker.getInventory().getItemInMainHand());
        if (ItemManager.ID_WEAPON_INFERNO.equals(weaponId)) {
            target.setFireTicks(Math.max(target.getFireTicks(), 120));
            target.getWorld().spawnParticle(Particle.FLAME, target.getLocation().add(0, 1, 0), 14, 0.5, 0.4, 0.5, 0.05);
        } else if (ItemManager.ID_WEAPON_TECTONIC.equals(weaponId) && attacker.getFallDistance() > 1.2f) {
            target.getWorld().spawnParticle(Particle.BLOCK, target.getLocation(), 20, 0.6, 0.2, 0.6, Material.STONE.createBlockData());
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 1));
        } else if (ItemManager.ID_WEAPON_VOID.equals(weaponId)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 80, 1));
            plugin.getAbilityService().heal(attacker, 2.0);
        }

        if (target instanceof Player victim) {
            Element defEl = plugin.getDataManager().getOrCreate(victim.getUniqueId()).getElement();
            if (defEl == Element.FIRE && (victim.isInWater() || victim.isInRain())) {
                event.setDamage(event.getDamage() * 1.20);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onEntityDamageMonitor(EntityDamageByEntityEvent event) {
        plugin.getAbilityService().recordDamageResult(event.getEntity().getUniqueId(), !event.isCancelled());
    }

    @EventHandler(ignoreCancelled = true)
    public void onEnvironmentalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        if (pendingDropLanding.containsKey(player.getUniqueId()) && event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
            return;
        }
        if (plugin.getCooldownManager().hasTempInvuln(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Element el = plugin.getDataManager().getOrCreate(player.getUniqueId()).getElement();
        if (el == null) return;

        EntityDamageEvent.DamageCause cause = event.getCause();
        if (el == Element.AIR && cause == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
        } else if (el == Element.EARTH && (cause == EntityDamageEvent.DamageCause.FALL || cause == EntityDamageEvent.DamageCause.FLY_INTO_WALL)) {
            Material underfoot = player.getLocation().getBlock().getType();
            Material below = player.getLocation().clone().add(0, -1, 0).getBlock().getType();
            if (STONE_AND_DIRT_BLOCKS.contains(underfoot) || STONE_AND_DIRT_BLOCKS.contains(below)) {
                event.setCancelled(true);
            }
        }
    }

    // --- Fireball Blast Explosion ---

    @EventHandler(ignoreCancelled = true)
    public void onExplosionPrime(ExplosionPrimeEvent event) {
        if (event.getEntity() instanceof LargeFireball fireball
                && fireball.getPersistentDataContainer().has(plugin.getAbilityService().getFireballDamageKey(), PersistentDataType.DOUBLE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getEntity() instanceof AbstractArrow arrow
                && arrow.getPersistentDataContainer().has(new NamespacedKey(plugin, "storm_arrow"), PersistentDataType.BYTE)) {
            Location hit = event.getHitEntity() != null ? event.getHitEntity().getLocation() : arrow.getLocation();
            hit.getWorld().strikeLightningEffect(hit);
            if (event.getHitEntity() instanceof LivingEntity le && arrow.getShooter() instanceof Player shooter) {
                plugin.getAbilityService().damageWithProtectionCheck(le, shooter, 3.0);
            }
            return;
        }
        if (!(event.getEntity() instanceof LargeFireball fireball)) return;
        PersistentDataContainer pdc = fireball.getPersistentDataContainer();
        Double damage = pdc.get(plugin.getAbilityService().getFireballDamageKey(), PersistentDataType.DOUBLE);
        if (damage == null) return;
        double radius = pdc.getOrDefault(plugin.getAbilityService().getFireballRadiusKey(), PersistentDataType.DOUBLE, 4.2);
        String casterRaw = pdc.get(plugin.getAbilityService().getFireballCasterKey(), PersistentDataType.STRING);
        Player caster = casterRaw != null ? Bukkit.getPlayer(UUID.fromString(casterRaw)) : null;

        Location impact = fireball.getLocation();
        impact.getWorld().spawnParticle(Particle.EXPLOSION, impact, 2, 0.5, 0.5, 0.5);
        impact.getWorld().spawnParticle(Particle.FLAME, impact, 45, 1.5, 1.0, 1.5, 0.1);
        impact.getWorld().playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.1f, 0.9f);

        for (Entity nearby : impact.getWorld().getNearbyEntities(impact, radius, radius, radius)) {
            if (nearby instanceof LivingEntity target) {
                if (caster != null) {
                    if (plugin.getAbilityService().damageWithProtectionCheck(target, caster, damage)) {
                        target.setFireTicks(Math.max(target.getFireTicks(), 80));
                    }
                } else {
                    target.damage(damage);
                }
            }
        }
        fireball.remove();
    }

    // --- Fire Auto-Smelt + Temporary Block Guard ---

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (plugin.getTempBlockManager().isTemporaryBlock(event.getBlock().getLocation())) {
            event.setDropItems(false);
            plugin.getTempBlockManager().restoreBlock(event.getBlock().getLocation());
            event.setCancelled(true);
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) return;

        Material type = event.getBlock().getType();
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        boolean noSilk = !player.getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH);

        if (type.name().endsWith("_ORE") || type == Material.ANCIENT_DEBRIS) {
            data.incrementQuestOresMined();
        }

        if (data.getElement() == Element.FIRE && noSilk) {
            ItemStack smelted = switch (type) {
                case IRON_ORE, DEEPSLATE_IRON_ORE -> new ItemStack(Material.IRON_INGOT, 1);
                case GOLD_ORE, DEEPSLATE_GOLD_ORE, NETHER_GOLD_ORE -> new ItemStack(Material.GOLD_INGOT, 1);
                case COPPER_ORE, DEEPSLATE_COPPER_ORE -> new ItemStack(Material.COPPER_INGOT, 2);
                case ANCIENT_DEBRIS -> new ItemStack(Material.NETHERITE_SCRAP, 1);
                default -> null;
            };
            if (smelted != null) {
                event.setDropItems(false);
                event.setExpToDrop(Math.max(event.getExpToDrop(), 2));
                event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), smelted);
                event.getBlock().getWorld().spawnParticle(Particle.FLAME,
                        event.getBlock().getLocation().add(0.5, 0.5, 0.5), 6, 0.2, 0.2, 0.2, 0.01);
            }
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player || !plugin.isEnabledWorld(entity.getWorld())) return;
        Player killer = entity.getKiller();
        if (plugin.getBossManager().isElementalBoss(entity)) {
            event.getDrops().clear();
            plugin.getBossManager().onBossDefeated(killer, entity.getLocation());
            return;
        }
        if (killer == null) return;
        if (entity instanceof Monster) {
            plugin.getDataManager().getOrCreate(killer.getUniqueId()).incrementQuestMobKills();
        }
        EntityType type = entity.getType();
        if (type == EntityType.WITHER || type == EntityType.ENDER_DRAGON || type == EntityType.WARDEN) {
            event.getDrops().add(plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 1));
            plugin.sendPrefixed(killer, "&6Boss slain! Dropped &f1x Elemental Core&6!");
        }
    }

    // --- PvP Death Core Drops & Shadow/Void Tier Steal ---

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        if (!plugin.isEnabledWorld(victim.getWorld())) return;

        // Keep soulbound Element Relic out of ground drops
        event.getDrops().removeIf(plugin.getItemManager()::isBoundRelic);

        plugin.getCooldownManager().clearCombat(victim.getUniqueId());
        victim.getPersistentDataContainer().remove(combatTagKey);

        PlayerData victimData = plugin.getDataManager().getOrCreate(victim.getUniqueId());
        victimData.incrementDeaths();

        Player killer = victim.getKiller();
        plugin.getEventManager().onPlayerPvpDeathInEvent(victim, killer);

        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            PlayerData killerData = plugin.getDataManager().getOrCreate(killer.getUniqueId());
            killerData.incrementKills();

            int oldTier = victimData.getLevel();
            if (oldTier > 1) {
                victimData.setLevel(oldTier - 1);
                plugin.sendPrefixed(victim, "&cYou lost 1 Elemental Core (now &eTier " + victimData.getLevel() + "&c).");
            }
            if (victimData.getAscensionPower() > 0) {
                victimData.addAscensionPower(-1);
                plugin.sendPrefixed(victim, "&cAscension Power dropped to &d⚡ " + victimData.getAscensionPower() + "&c/5.");
            }

            long guardSecs = plugin.getConfig().getLong("death.anti-farm-cooldown-seconds", 60L);
            boolean rewardAllowed = plugin.getCooldownManager()
                    .canGrantKillReward(killer.getUniqueId(), victim.getUniqueId(), guardSecs);
            if (rewardAllowed && killerData.getAscensionPower() < 5) {
                killerData.addAscensionPower(1);
                plugin.sendPrefixed(killer, "&d⚡ &lASCENSION POWER UP! &fPower &d" + killerData.getAscensionPower() + "&f/5"
                        + (killerData.getAscensionPower() == 3 ? " &a— Unlocked &e/element fusion &aPhase 2!" : ""));
            }

            if (killerData.getElement() == Element.SHADOW && rewardAllowed) {
                plugin.getAbilityService().heal(killer, 6.0);
                if (killerData.getLevel() < 3) {
                    killerData.setLevel(killerData.getLevel() + 1);
                    plugin.getItemManager().syncRelicInInventory(killer, Element.SHADOW, killerData.getLevel());
                    plugin.sendPrefixed(killer, "&5&lSHADOW SIPHON! &dStole +1 Core Tier from "
                            + victim.getName() + " (now &eTier " + killerData.getLevel() + "&d)!");
                } else {
                    victim.getWorld().dropItemNaturally(victim.getLocation(),
                            plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 1));
                    plugin.sendPrefixed(killer, "&5&lSHADOW SIPHON! &6Dropped 1x Elemental Core!");
                }
            } else if (plugin.getConfig().getBoolean("death.drop-core-fragment", true) && rewardAllowed) {
                victim.getWorld().dropItemNaturally(victim.getLocation(),
                        plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 1));
                plugin.sendPrefixed(killer, "&6PvP Elimination! Dropped &f1x Elemental Core&6!");
            }
        }
        plugin.getDataManager().saveAsync();
    }

    @EventHandler(ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) return;
        long rem = plugin.getCooldownManager().getCombatRemainingMillis(player.getUniqueId());
        if (rem <= 0L) return;

        String cmd = event.getMessage().toLowerCase(Locale.ROOT);
        if (cmd.startsWith("/lobby") || cmd.startsWith("/hub") || cmd.startsWith("/spawn")
                || cmd.startsWith("/mv tp") || cmd.startsWith("/cyberwarp")
                || cmd.startsWith("/home") || cmd.startsWith("/tpa")) {
            event.setCancelled(true);
            plugin.sendPrefixed(player, "&c&lCOMBAT TAG &8» &7Wait &f"
                    + String.format("%.1fs", rem / 1000.0) + " &7before escaping!");
        }
    }
}
