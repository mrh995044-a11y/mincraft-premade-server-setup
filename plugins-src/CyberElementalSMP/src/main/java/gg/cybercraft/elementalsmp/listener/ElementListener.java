package gg.cybercraft.elementalsmp.listener;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.model.Element;
import gg.cybercraft.elementalsmp.service.AbilityService;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ElementListener implements Listener {

    private final ElementalSmpPlugin plugin;
    private final NamespacedKey combatTagKey;
    private final Random random = new Random();
    private final Map<UUID, Long> dropCooldown = new ConcurrentHashMap<>();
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
            pendingDropLanding.remove(player.getUniqueId());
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
            player.setHealth(0.0);
        }
        plugin.getAbilityService().clearPassives(player);
        plugin.getDataManager().saveAsync();
    }

    private void handleEnabledWorldEntry(Player player, PlayerData data) {
        if (!data.hasReceivedCodex() && plugin.getConfig().getBoolean("abilities.give-codex-on-entry", true)) {
            data.setReceivedCodex(true);
            ItemStack codex = plugin.getItemManager().createItem(ItemManager.ID_CODEX, 1);
            player.getInventory().addItem(codex);
            plugin.getDataManager().saveAsync();
        }
        if (!data.hasElement()) {
            promptSelectionLater(player);
        } else {
            data.setMana(plugin.getAbilityService().getMaxMana(player, data));
            plugin.getAbilityService().applyPassives(player, data);
            Element el = data.getElement();
            if (el != null) {
                player.showTitle(Title.title(
                        plugin.color(el.getColoredName() + " &8[&eTier " + data.getLevel() + "&8]"),
                        plugin.color("&7Passives Active &8• &fRMB / Shift+RMB / F &8| &dJump in Pit to Drop!"),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
                plugin.sendPrefixed(player, el.getColoredName() + " &7Active Passive: &f" + el.getPassiveSummary()
                        + " &8| &7Hub: &b/element &8| &7Quests: &e/element quests");
            }
        }
    }

    private void promptSelectionLater(Player player) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            if (!data.hasElement() && player.getOpenInventory().getTopInventory().getType() == InventoryType.CRAFTING) {
                plugin.getElementGui().openSelectGui(player, false);
            }
        }, 12L);
    }

    public void tickSkyTempleAndDrops() {
        World smp = Bukkit.getWorld("elemental_smp");
        if (smp == null || smp.getPlayers().isEmpty()) {
            return;
        }
        // Swirling portal visuals around "The Elemental Drop" at (0.5, 200.2, 0.5)
        Location portalCenter = new Location(smp, 0.5, 200.2, 0.5);
        for (int i = 0; i < 6; i++) {
            double angle = (System.currentTimeMillis() / 250.0) + (i * Math.PI / 3.0);
            double px = 0.5 + Math.cos(angle) * 2.1;
            double pz = 0.5 + Math.sin(angle) * 2.1;
            smp.spawnParticle(Particle.PORTAL, px, 200.1, pz, 4, 0.1, 0.3, 0.1, 0.05);
            smp.spawnParticle(Particle.END_ROD, px, 199.6, pz, 1, 0.0, 0.1, 0.0, 0.01);
        }

        long now = System.currentTimeMillis();
        for (Player player : smp.getPlayers()) {
            Location loc = player.getLocation();

            // Check landing completion after jumping through "The Elemental Drop"
            Long dropStart = pendingDropLanding.get(player.getUniqueId());
            if (dropStart != null) {
                player.getWorld().spawnParticle(Particle.PORTAL, loc.clone().add(0, 0.4, 0), 6, 0.25, 0.25, 0.25, 0.04);
                boolean landed = player.isOnGround() && loc.getY() < 180.0;
                boolean expired = (now - dropStart) > 9500L;
                if (landed || expired) {
                    pendingDropLanding.remove(player.getUniqueId());
                    player.removePotionEffect(PotionEffectType.SLOW_FALLING);
                    player.setFallDistance(0.0f);
                    completeElementalDrop(player);
                }
                continue;
            }

            // Detect jumping into "The Elemental Drop" pit in Sky Temple (0.5, 199, 0.5)
            if (loc.getY() >= 186.0 && loc.getY() <= 199.2
                    && Math.abs(loc.getX() - 0.5) <= 2.8 && Math.abs(loc.getZ() - 0.5) <= 2.8) {
                long lastCd = dropCooldown.getOrDefault(player.getUniqueId(), 0L);
                if (now - lastCd < 2000L) {
                    continue;
                }
                dropCooldown.put(player.getUniqueId(), now);

                PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                if (!data.hasElement()) {
                    Location deck = new Location(smp, 0.5, 201.5, -8.5, 0.0f, 0.0f);
                    player.teleport(deck);
                    player.setVelocity(new Vector(0, 0.2, 0));
                    player.playSound(deck, Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                    plugin.sendPrefixed(player, "&cSelect or Roll your Element BEFORE jumping into &dThe Elemental Drop&c!");
                    plugin.getElementGui().openSelectGui(player, false);
                    continue;
                }

                launchElementalDropTunnel(player, smp);
            }
        }
    }

    private void launchElementalDropTunnel(Player player, World smp) {
        Location rtp = findSafeOverworldSpot(smp);
        Location skyDrop = rtp.clone().add(0.0, 24.0, 0.0);
        skyDrop.setPitch(35.0f);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 600, 0, true, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 300, 4, true, false, false));
        player.setFallDistance(0.0f);
        player.teleport(skyDrop);
        pendingDropLanding.put(player.getUniqueId(), System.currentTimeMillis());
        player.playSound(skyDrop, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.85f);
        player.showTitle(Title.title(
                plugin.color("&d&lTHE ELEMENTAL DROP"),
                plugin.color("&7Descending into the Survival Overworld..."),
                Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(2), Duration.ofMillis(400))));
    }

    private void completeElementalDrop(Player player) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        long graceSecs = plugin.getConfig().getLong("grace-period-seconds", 900L);
        data.setGraceUntilMillis(System.currentTimeMillis() + (graceSecs * 1000L));
        plugin.getDataManager().saveAsync();

        Element el = data.getElement();
        String elLabel = el != null ? el.getColoredName() : "&fElemental";
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.15f);
        player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1.0, 0), 35, 0.8, 0.8, 0.8, 0.15);
        Bukkit.broadcast(plugin.color("&6&lTHE ELEMENTAL SMP SURVIVAL BEGINS! &e"
                + player.getName() + " &7descended with " + elLabel + "&7!"));
        plugin.sendPrefixed(player, "&a15-Minute PvP Grace Period activated! (&f/element grace&a to check or disable early)");
    }

    private Location findSafeOverworldSpot(World smp) {
        int minR = plugin.getConfig().getInt("rtp.min-radius", 350);
        int maxR = plugin.getConfig().getInt("rtp.max-radius", 2200);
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

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (plugin.getItemManager().getCustomId(event.getItemInHand()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld())) return;

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        String customId = plugin.getItemManager().getCustomId(mainHand);

        if ((action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK)
                && ItemManager.ID_CODEX.equals(customId)
                && player.hasPermission("elementalsmp.use")) {
            event.setCancelled(true);
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            if (player.isSneaking()) {
                plugin.getAbilityService().activateSkill(player, data, 2);
            } else {
                plugin.getAbilityService().activateSmartCodexSkill(player, data);
            }
            return;
        }

        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        if (customId != null) {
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
        int slot = player.isSneaking() ? 2 : 1;
        plugin.getAbilityService().activateSkill(player, data, slot);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.isSneaking() || !plugin.isEnabledWorld(player.getWorld())) {
            return;
        }
        Element el = plugin.getDataManager().getOrCreate(player.getUniqueId()).getElement();
        if (el == Element.ICE) {
            plugin.getAbilityService().applyFrostWalkBridge(player);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!plugin.isEnabledWorld(player.getWorld()) || !player.hasPermission("elementalsmp.use")) {
            return;
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        boolean emptySwap = main.getType().isAir() && off.getType().isAir();
        if (!emptySwap && !player.isSneaking()) {
            return;
        }
        event.setCancelled(true);
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        plugin.getAbilityService().activateSkill(player, data, 3);
    }

    private void handleCustomItemUse(Player player, ItemStack stack, String id) {
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        switch (id) {
            case ItemManager.ID_REROLL -> plugin.getElementGui().openSelectGui(player, true);
            case ItemManager.ID_CODEX -> {
                if (player.isSneaking()) {
                    plugin.getElementGui().openRecipesGui(player);
                } else {
                    plugin.getElementGui().openMainGui(player);
                }
            }
            case ItemManager.ID_CORE_FRAGMENT -> {
                if (!data.hasElement()) {
                    plugin.sendPrefixed(player, "&cChoose an Element first before consuming Elemental Essence!");
                    return;
                }
                if (data.getLevel() >= 3) {
                    plugin.sendPrefixed(player, "&eYour Element is already &dTier 3 Ultimate&e! Keep Essence for rerolls or alts.");
                    return;
                }
                consumeOneFromHand(player, stack);
                int nextTier = data.getLevel() + 1;
                data.setLevel(nextTier);
                data.setMana(plugin.getAbilityService().getMaxMana(player, data));
                boolean unlockedShadow = checkAllBaseMastered(player, data);
                plugin.getDataManager().saveAsync();
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.3f);
                Element cur = data.getElement();
                plugin.sendPrefixed(player, "&aConsumed &6Elemental Essence&a! "
                        + (cur != null ? cur.getColoredName() : "") + " &ais now &eTier " + nextTier
                        + " &a(Unlocked: &f" + (cur != null ? cur.getSkillName(nextTier) : "") + "&a)!");
                if (unlockedShadow) {
                    plugin.sendPrefixed(player, "&5&l★ ALL 4 BASE ELEMENTS MASTERED! SECRET SHADOW ELEMENT UNLOCKED! ★");
                }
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
            case ItemManager.ID_SHARD -> {
                if (!plugin.getItemManager().consumeCustomItems(player, ItemManager.ID_SHARD, 4)) {
                    plugin.sendPrefixed(player, "&dHold &f4x Elemental Shards &dto condense into &61x Elemental Essence&d!");
                    return;
                }
                var left = player.getInventory().addItem(plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 1));
                for (ItemStack r : left.values()) player.getWorld().dropItemNaturally(player.getLocation(), r);
                player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.3f);
                plugin.sendPrefixed(player, "&6Condensed 4x Elemental Shards into &f1x Elemental Essence&6!");
            }
            case ItemManager.ID_LIGHTNING_CORE -> unlockAndApplyRare(player, data, stack, Element.LIGHTNING);
            case ItemManager.ID_ICE_CORE -> unlockAndApplyRare(player, data, stack, Element.ICE);
            case ItemManager.ID_LIGHT_CORE -> unlockAndApplyRare(player, data, stack, Element.LIGHT);
            case ItemManager.ID_SHADOW_CORE -> unlockAndApplyRare(player, data, stack, Element.SHADOW);
            default -> { }
        }
    }

    public boolean checkAllBaseMastered(Player player, PlayerData data) {
        if (data.hasMasteredAllBase() && !data.hasUnlocked(Element.SHADOW)) {
            data.unlockElement(Element.SHADOW);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.9f);
            return true;
        }
        return false;
    }

    private void unlockAndApplyRare(Player player, PlayerData data, ItemStack stack, Element rare) {
        if (rare == Element.SHADOW && plugin.getConfig().getBoolean("shadow.unique-one-of-one", true)) {
            UUID holderId = plugin.getDataManager().findShadowHolderExcept(player.getUniqueId());
            if (holderId != null) {
                String holderName = Bukkit.getOfflinePlayer(holderId).getName();
                plugin.sendPrefixed(player, "&5&lSHADOW &cis the One-of-One Ultimate Element, currently held by &f"
                        + (holderName != null ? holderName : "another player") + "&c!");
                return;
            }
        }
        if (!data.hasUnlocked(rare)) {
            consumeOneFromHand(player, stack);
            data.unlockElement(rare);
        }
        plugin.getAbilityService().clearPassives(player);
        plugin.getCooldownManager().clear(player.getUniqueId());
        data.setElement(rare);
        data.setLevel(1);
        data.setMana(plugin.getAbilityService().getMaxMana(player, data));
        plugin.getDataManager().saveAsync();
        plugin.getAbilityService().applyPassives(player, data);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.2f);
        plugin.sendPrefixed(player, "&a★ Unlocked & bonded with " + rare.getColoredName() + "&a! ★");
    }

    private void consumeOneFromHand(Player player, ItemStack stack) {
        if (stack.getAmount() > 1) {
            stack.setAmount(stack.getAmount() - 1);
        } else {
            player.getInventory().setItemInMainHand(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (!plugin.isEnabledWorld(attacker.getWorld())) {
            return;
        }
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
        }

        PlayerData atkData = plugin.getDataManager().getOrCreate(attacker.getUniqueId());
        Element atkEl = atkData.getElement();

        if (target instanceof Player victim) {
            int tagSecs = plugin.getConfig().getInt("combat-tag-seconds", 15);
            long until = System.currentTimeMillis() + (tagSecs * 1000L);
            plugin.getCooldownManager().tagCombat(attacker.getUniqueId(), tagSecs);
            plugin.getCooldownManager().tagCombat(victim.getUniqueId(), tagSecs);
            attacker.getPersistentDataContainer().set(combatTagKey, PersistentDataType.LONG, until);
            victim.getPersistentDataContainer().set(combatTagKey, PersistentDataType.LONG, until);
        }

        double dmg = event.getDamage();
        if (atkEl != null) {
            if (atkEl == Element.FIRE) {
                target.setFireTicks(Math.max(target.getFireTicks(), 60)); // 3s burn
                target.getWorld().spawnParticle(Particle.FLAME, target.getLocation().add(0, 1.0, 0), 8, 0.25, 0.3, 0.25, 0.03);
                if (attacker.isInWater() || attacker.isInRain()) {
                    dmg *= 0.80;
                }
            } else if (atkEl == Element.ICE) {
                target.setFreezeTicks(Math.max(target.getFreezeTicks(), 80));
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0));
                target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1.0, 0), 8, 0.25, 0.3, 0.25, 0.02);
            } else if (atkEl == Element.LIGHTNING) {
                boolean isCrit = attacker.getFallDistance() > 0.0f && !attacker.isOnGround();
                if (isCrit || (atkData.nextMeleeHit() % 5 == 0)) { // Crits + 20% melee lightning
                    target.getWorld().strikeLightningEffect(target.getLocation());
                    dmg += 3.0;
                    target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, target.getLocation().add(0, 1, 0), 16, 0.3, 0.4, 0.3, 0.08);
                    target.getWorld().playSound(target.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.6f, 1.8f);
                }
            } else if (atkEl == Element.AIR) {
                if (attacker.getLocation().getY() < 32.0) {
                    dmg *= 0.85;
                }
            } else if (atkEl == Element.LIGHT && AbilityService.isUndead(target)) {
                dmg *= 1.35;
            } else if (atkEl == Element.SHADOW) {
                if (AbilityService.isBrightSunlight(attacker)) {
                    dmg *= 0.90;
                }
                target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0));
                target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 50, 0));
            } else if (atkEl == Element.EARTH && !target.isOnGround()) {
                dmg *= 0.85;
            }
        }

        if (target instanceof Player victim) {
            Element defEl = plugin.getDataManager().getOrCreate(victim.getUniqueId()).getElement();
            if (defEl != null) {
                if (defEl == Element.FIRE && (victim.isInWater() || victim.isInRain())) {
                    dmg *= 1.25;
                } else if (defEl == Element.LIGHT && atkEl == Element.SHADOW) {
                    dmg *= 1.25;
                } else if (defEl == Element.SHADOW && atkEl == Element.LIGHT) {
                    dmg *= 1.25;
                } else if (defEl == Element.ICE && atkEl == Element.FIRE) {
                    dmg *= 1.30;
                } else if (defEl == Element.LIGHTNING && (atkEl == Element.EARTH || atkEl == Element.ICE)) {
                    dmg *= 1.25;
                } else if (defEl == Element.AIR && atkEl == Element.EARTH) {
                    dmg *= 1.20;
                }
            }
        }

        event.setDamage(dmg);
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
        } else if (el == Element.EARTH && cause == EntityDamageEvent.DamageCause.FALL && player.getFallDistance() >= 4.0f) {
            player.getWorld().spawnParticle(Particle.BLOCK, player.getLocation(), 24, 1.5, 0.2, 1.5,
                    Material.STONE.createBlockData());
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 0.8f, 0.7f);
            for (Entity near : player.getNearbyEntities(3.5, 2.0, 3.5)) {
                if (near instanceof LivingEntity enemy && plugin.getAbilityService().canHarm(enemy, player)) {
                    Vector push = enemy.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0).normalize().multiply(0.6).setY(0.35);
                    enemy.setVelocity(push);
                }
            }
        } else if (el == Element.LIGHTNING && cause == EntityDamageEvent.DamageCause.LIGHTNING) {
            event.setCancelled(true);
        } else if (el == Element.ICE && cause == EntityDamageEvent.DamageCause.FREEZE) {
            event.setCancelled(true);
        } else if (el == Element.ICE && (cause == EntityDamageEvent.DamageCause.FIRE || cause == EntityDamageEvent.DamageCause.FIRE_TICK || cause == EntityDamageEvent.DamageCause.LAVA)) {
            event.setDamage(event.getDamage() * 1.30);
        } else if (el == Element.WATER && (cause == EntityDamageEvent.DamageCause.FIRE || cause == EntityDamageEvent.DamageCause.FIRE_TICK || cause == EntityDamageEvent.DamageCause.LIGHTNING)) {
            event.setDamage(event.getDamage() * 1.20);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplosionPrime(ExplosionPrimeEvent event) {
        if (event.getEntity() instanceof LargeFireball fireball
                && fireball.getPersistentDataContainer().has(plugin.getAbilityService().getFireballDamageKey(), PersistentDataType.DOUBLE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getEntity() instanceof LargeFireball fireball) {
            PersistentDataContainer pdc = fireball.getPersistentDataContainer();
            Double damage = pdc.get(plugin.getAbilityService().getFireballDamageKey(), PersistentDataType.DOUBLE);
            if (damage == null) return;
            double radius = pdc.getOrDefault(plugin.getAbilityService().getFireballRadiusKey(), PersistentDataType.DOUBLE, 4.0);
            String casterRaw = pdc.get(plugin.getAbilityService().getFireballCasterKey(), PersistentDataType.STRING);
            boolean isMeteor = pdc.has(plugin.getAbilityService().getFireballMeteorKey(), PersistentDataType.BYTE);
            Player caster = casterRaw != null ? Bukkit.getPlayer(UUID.fromString(casterRaw)) : null;

            Location impact = fireball.getLocation();
            impact.getWorld().spawnParticle(Particle.FLAME, impact, 55, 1.6, 1.0, 1.6, 0.12);
            impact.getWorld().spawnParticle(Particle.LAVA, impact, isMeteor ? 35 : 15, 2.2, 0.8, 2.2, 0.08);
            impact.getWorld().playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.1f, 0.85f);
            if (isMeteor) {
                List<Location> ring = new ArrayList<>();
                Location base = impact.getBlock().getLocation();
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) <= 2) {
                            ring.add(base.clone().add(dx, 0, dz));
                        }
                    }
                }
                plugin.getAbilityService().getTempBlocks().placeTemporaryBlocks(ring, Material.MAGMA_BLOCK, 90L);
            }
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
        } else if (event.getEntity() instanceof Snowball sb) {
            PersistentDataContainer pdc = sb.getPersistentDataContainer();
            String iceCaster = pdc.get(plugin.getAbilityService().getIceLanceKey(), PersistentDataType.STRING);
            String boulderCaster = pdc.get(plugin.getAbilityService().getEarthBoulderKey(), PersistentDataType.STRING);
            double dmg = pdc.getOrDefault(plugin.getAbilityService().getFireballDamageKey(), PersistentDataType.DOUBLE, 6.0);

            if (iceCaster != null) {
                Player caster = Bukkit.getPlayer(UUID.fromString(iceCaster));
                sb.getWorld().spawnParticle(Particle.SNOWFLAKE, sb.getLocation(), 24, 0.5, 0.5, 0.5, 0.05);
                if (event.getHitEntity() instanceof LivingEntity hit && caster != null
                        && plugin.getAbilityService().damageWithProtectionCheck(hit, caster, dmg)) {
                    hit.setFreezeTicks(Math.max(hit.getFreezeTicks(), 100));
                    hit.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                }
            } else if (boulderCaster != null) {
                Player caster = Bukkit.getPlayer(UUID.fromString(boulderCaster));
                sb.getWorld().spawnParticle(Particle.BLOCK, sb.getLocation(), 35, 0.8, 0.6, 0.8, 0.1, Material.COBBLESTONE.createBlockData());
                sb.getWorld().playSound(sb.getLocation(), Sound.ENTITY_IRON_GOLEM_DAMAGE, 1.0f, 0.7f);
                if (event.getHitEntity() instanceof LivingEntity hit && caster != null
                        && plugin.getAbilityService().damageWithProtectionCheck(hit, caster, dmg)) {
                    Vector push = sb.getVelocity().setY(0);
                    if (push.lengthSquared() > 0.001) push.normalize().multiply(1.3);
                    push.setY(0.45);
                    hit.setVelocity(push);
                }
            }
        }
    }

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

        if (noSilk && (type == Material.DIAMOND_ORE || type == Material.DEEPSLATE_DIAMOND_ORE
                || type == Material.EMERALD_ORE || type == Material.DEEPSLATE_EMERALD_ORE
                || type == Material.ANCIENT_DEBRIS) && random.nextInt(100) < 12) {
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(),
                    plugin.getItemManager().createItem(ItemManager.ID_SHARD, 1));
            plugin.sendPrefixed(player, "&dYou discovered an &fElemental Shard &dwhile mining!");
        } else if (noSilk && (type == Material.IRON_ORE || type == Material.DEEPSLATE_IRON_ORE
                || type == Material.GOLD_ORE || type == Material.DEEPSLATE_GOLD_ORE
                || type == Material.LAPIS_ORE || type == Material.DEEPSLATE_LAPIS_ORE
                || type == Material.REDSTONE_ORE || type == Material.DEEPSLATE_REDSTONE_ORE) && random.nextInt(100) < 3) {
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(),
                    plugin.getItemManager().createItem(ItemManager.ID_SHARD, 1));
            plugin.sendPrefixed(player, "&dYou discovered an &fElemental Shard &dwhile mining!");
        }

        if (data.getElement() == Element.FIRE && noSilk) {
            ItemStack smelted = switch (type) {
                case IRON_ORE, DEEPSLATE_IRON_ORE -> new ItemStack(Material.IRON_INGOT, 1);
                case GOLD_ORE, DEEPSLATE_GOLD_ORE -> new ItemStack(Material.GOLD_INGOT, 1);
                case COPPER_ORE, DEEPSLATE_COPPER_ORE -> new ItemStack(Material.COPPER_INGOT, 2);
                default -> null;
            };
            if (smelted != null) {
                event.setDropItems(false);
                event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), smelted);
                event.getBlock().getWorld().spawnParticle(Particle.FLAME, event.getBlock().getLocation().add(0.5, 0.5, 0.5), 6, 0.2, 0.2, 0.2, 0.01);
            }
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player || !plugin.isEnabledWorld(entity.getWorld())) {
            return;
        }
        Player killer = entity.getKiller();
        if (killer == null) {
            return;
        }
        if (entity instanceof Monster) {
            plugin.getDataManager().getOrCreate(killer.getUniqueId()).incrementQuestMobKills();
        }
        EntityType type = entity.getType();
        if (type == EntityType.WITHER || type == EntityType.ENDER_DRAGON || type == EntityType.WARDEN) {
            event.getDrops().add(plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 1));
            event.getDrops().add(plugin.getItemManager().createItem(ItemManager.ID_SHARD, 2));
            if (random.nextInt(100) < 35) {
                event.getDrops().add(plugin.getItemManager().createItem(ItemManager.ID_LIGHTNING_CORE, 1));
            }
            plugin.sendPrefixed(killer, "&6Boss slain! Dropped &f1x Elemental Essence &6& &d2x Shards&6!");
        } else if ((type == EntityType.BLAZE || type == EntityType.ENDERMAN || type == EntityType.RAVAGER)
                && random.nextInt(100) < 25) {
            event.getDrops().add(plugin.getItemManager().createItem(ItemManager.ID_SHARD, 1));
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        if (!plugin.isEnabledWorld(victim.getWorld())) return;

        plugin.getCooldownManager().clearCombat(victim.getUniqueId());
        victim.getPersistentDataContainer().remove(combatTagKey);

        PlayerData victimData = plugin.getDataManager().getOrCreate(victim.getUniqueId());
        victimData.incrementDeaths();

        Player killer = victim.getKiller();
        plugin.getEventManager().onPlayerPvpDeathInEvent(victim, killer);

        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            PlayerData killerData = plugin.getDataManager().getOrCreate(killer.getUniqueId());
            killerData.incrementKills();
            if (killerData.getElement() == Element.SHADOW) {
                plugin.getAbilityService().heal(killer, 4.0);
            }
            if (plugin.getConfig().getBoolean("death.lose-level-on-pvp-death", true) && victimData.getLevel() > 1) {
                victimData.setLevel(victimData.getLevel() - 1);
                plugin.sendPrefixed(victim, "&cYou lost 1 Essence Tier in PvP (now &eTier " + victimData.getLevel() + "&c).");
            }
            long guardSecs = plugin.getConfig().getLong("death.anti-farm-cooldown-seconds", 600L);
            if (plugin.getConfig().getBoolean("death.drop-core-fragment", true)
                    && plugin.getCooldownManager().canGrantKillReward(killer.getUniqueId(), victim.getUniqueId(), guardSecs)) {
                victim.getWorld().dropItemNaturally(victim.getLocation(),
                        plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, 1));
                plugin.sendPrefixed(killer, "&6PvP Elimination! Dropped &f1x Elemental Essence&6!");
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
                || cmd.startsWith("/mv tp") || cmd.startsWith("/home") || cmd.startsWith("/tpa")) {
            event.setCancelled(true);
            plugin.sendPrefixed(player, "&c&lCOMBAT TAG &8» &7Wait &f"
                    + String.format("%.1fs", rem / 1000.0) + " &7before teleporting!");
        }
    }
}
