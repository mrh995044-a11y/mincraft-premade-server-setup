package gg.cybercraft.bootstrap;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ModeMenuManager implements Listener, CommandExecutor {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private enum MenuType { BEDWARS, SKYWARS, DUELS, MACE, SPEAR, ELYTRA, CRATE, CRATE_SPIN, SELECTOR }

    private static final class ModeHolder implements InventoryHolder {
        private final MenuType type;
        private final String crateModeWorld;
        private Inventory inventory;

        private ModeHolder(MenuType type) {
            this(type, "");
        }

        private ModeHolder(MenuType type, String crateModeWorld) {
            this.type = type;
            this.crateModeWorld = crateModeWorld;
        }

        private MenuType getType() { return type; }
        private String getCrateModeWorld() { return crateModeWorld; }
        private void setInventory(Inventory inventory) { this.inventory = inventory; }

        @Override
        public @NotNull Inventory getInventory() { return inventory; }
    }

    private final CyberBootstrapPlugin plugin;
    private final LobbyFeatureManager lobbyFeatureManager;
    private final NamespacedKey crateCooldownKey;
    private final NamespacedKey homeBedKey;
    private final Map<UUID, Long> jumpCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> padCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> npcMenuCooldowns = new ConcurrentHashMap<>();
    private final java.util.Random crateRandom = new java.util.Random();

    public ModeMenuManager(CyberBootstrapPlugin plugin, LobbyFeatureManager lobbyFeatureManager) {
        this.plugin = plugin;
        this.lobbyFeatureManager = lobbyFeatureManager;
        this.crateCooldownKey = new NamespacedKey(plugin, "last_crate_claim");
        this.homeBedKey = new NamespacedKey(plugin, "return_home_bed");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("cyberwarp")) {
            if (args.length < 1) {
                sender.sendMessage(AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &eUsage: /cyberwarp <world>"));
                return true;
            }
            String worldName = args[0].toLowerCase(Locale.ROOT);
            Player target;
            if (args.length >= 2 && sender.hasPermission("cyberbootstrap.admin")) {
                target = Bukkit.getPlayerExact(args[1]);
            } else if (sender instanceof Player p) {
                target = p;
            } else {
                sender.sendMessage("Specify an online player: /cyberwarp <world> <player>");
                return true;
            }
            if (target == null) {
                sender.sendMessage("Player not found.");
                return true;
            }
            if (!claimNpcGuard(target)) {
                return true;
            }
            warpToModeWorld(target, worldName);
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return true;
        }
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "selector";
        if (!claimNpcGuard(player)) {
            return true;
        }
        switch (mode) {
            case "bedwars", "bw" -> openBedWarsMenu(player);
            case "skywars", "sw" -> openSkyWarsMenu(player);
            case "duels", "duel" -> openDuelsMenu(player);
            case "mace", "pvp_mace" -> openPvpModeMenu(player, MenuType.MACE);
            case "spear", "pvp_spear" -> openPvpModeMenu(player, MenuType.SPEAR);
            case "elytra", "pvp_elytra" -> openPvpModeMenu(player, MenuType.ELYTRA);
            case "crate" -> openCrateMenu(player, player.getWorld().getName());
            default -> openServerSelector(player);
        }
        return true;
    }

    private boolean claimNpcGuard(Player player) {
        long now = System.currentTimeMillis();
        Long last = npcMenuCooldowns.get(player.getUniqueId());
        if (last != null && now - last < 350L) {
            return false;
        }
        npcMenuCooldowns.put(player.getUniqueId(), now);
        return true;
    }

    public void openServerSelector(Player player) {
        if (Bukkit.getPluginManager().isPluginEnabled("DeluxeMenus")) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                boolean dispatched = Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "dm open gameselector " + player.getName());
                if (!dispatched) {
                    openFallbackSelectorMenu(player);
                }
            });
            return;
        }
        openFallbackSelectorMenu(player);
    }

    private void runPlayerCmd(Player player, String commandLine) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.performCommand(commandLine);
            }
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onNpcRightClick(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (dispatchNpcByEntity(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onNpcLeftClick(EntityDamageByEntityEvent event) {
        Player attacker = null;
        if (event.getDamager() instanceof Player p) {
            attacker = p;
        } else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
        }
        if (attacker == null) {
            return;
        }
        if (dispatchNpcByEntity(attacker, event.getEntity())) {
            event.setCancelled(true);
        }
    }

    private boolean dispatchNpcByEntity(Player player, Entity target) {
        if (target == null || !target.hasMetadata("NPC")) {
            return false;
        }
        Component custom = target.customName();
        String raw = custom != null ? PLAIN.serialize(custom) : target.getName();
        String normalized = raw.replaceAll("[&§][0-9a-fk-orx]", "")
                .replaceAll("\\s+", " ")
                .trim()
                .toUpperCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return false;
        }

        Runnable action = switch (normalized) {
            case "BEDWARS" -> () -> openBedWarsMenu(player);
            case "SKYWARS" -> () -> openSkyWarsMenu(player);
            case "DUELS" -> () -> openDuelsMenu(player);
            case "CYBER-MACE" -> () -> openPvpModeMenu(player, MenuType.MACE);
            case "SELECT GAME", "SERVER SELECTOR" -> () -> openServerSelector(player);
            case "CYBER-SPEAR" -> () -> openPvpModeMenu(player, MenuType.SPEAR);
            case "CYBER-ELYTRA" -> () -> openPvpModeMenu(player, MenuType.ELYTRA);
            case "ELEMENTAL SMP" -> () -> warpToModeWorld(player, "elemental_smp");
            case "CYBER-SURVIVAL" -> () -> warpToModeWorld(player, "cyber_survival");
            case "GOD SMP" -> () -> warpToModeWorld(player, "god_smp");
            case "UNSTABLE SMP" -> () -> warpToModeWorld(player, "unstable_smp");
            case "HORROR SMP" -> () -> warpToModeWorld(player, "horror_smp");
            case "ELEMENTAL MASTER" -> () -> runPlayerCmd(player, "element");
            case "OLYMPUS ORACLE" -> () -> runPlayerCmd(player, "god");
            case "ORBITAL ARMORY" -> () -> runPlayerCmd(player, "unstable");
            case "CURSED ORACLE" -> () -> runPlayerCmd(player, "horror");
            default -> null;
        };
        if (action == null) {
            return false;
        }
        if (!claimNpcGuard(player)) {
            return true;
        }
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.25f);
        action.run();
        return true;
    }

    public void warpToModeWorld(Player player, String worldName) {
        if ("world".equals(worldName)) {
            lobbyFeatureManager.teleportToLobby(player);
            return;
        }
        if (worldName.startsWith("unstable_")
                && player.getGameMode() != org.bukkit.GameMode.CREATIVE
                && player.getGameMode() != org.bukkit.GameMode.SPECTATOR
                && isUnstableEliminated(player.getUniqueId())) {
            player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.7f, 0.8f);
            player.showTitle(net.kyori.adventure.title.Title.title(
                    AMP.deserialize("&4&l☠ HARDCORE ELIMINATED ☠"),
                    AMP.deserialize("&7You died in Unstable SMP! Await &e/unstable revive &7or new season.")
            ));
            player.sendMessage(AMP.deserialize(
                    "&4&lUNSTABLE HARDCORE &8» &cYou are permanently eliminated from Unstable SMP for this season!"));
            return;
        }
        World dest = Bukkit.getWorld(worldName);
        if (dest == null) {
            player.sendMessage(AMP.deserialize("&c&lERROR &8» &7World &f" + worldName + " &7is not loaded yet."));
            return;
        }
        Location targetLoc;
        if ("elemental_smp".equals(worldName) || "god_smp".equals(worldName) || "horror_smp".equals(worldName)) {
            targetLoc = new Location(dest, 0.5, 200.0, -24.5, 0.0f, 0.0f);
        } else if ("unstable_smp".equals(worldName)) {
            targetLoc = new Location(dest, 0.5, 200.0, -23.5, 0.0f, 0.0f);
        } else if ("unstable_great_sea".equals(worldName) || "unstable_farlands".equals(worldName)
                || "unstable_underworld".equals(worldName)) {
            dest.getChunkAt(0, 0).load(true);
            int y = Math.max(66, dest.getHighestBlockYAt(0, 0) + 1);
            targetLoc = new Location(dest, 0.5, y, 0.5, 0.0f, 0.0f);
        } else {
            targetLoc = dest.getSpawnLocation();
        }
        player.setFallDistance(0f);
        player.teleport(targetLoc);
        player.playSound(targetLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.2f);
        lobbyFeatureManager.stripLobbyItemsIfOutsideLobby(player);
        stripHomeBedIfNeeded(player);
        if (lobbyFeatureManager.isInsideModeSkyLobby(targetLoc)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> lobbyFeatureManager.equipModeLobbyHotbar(player), 2L);
        } else {
            lobbyFeatureManager.stripModeLobbyItems(player);
        }
    }

    private boolean isUnstableEliminated(UUID uuid) {
        org.bukkit.plugin.Plugin unstable = Bukkit.getPluginManager().getPlugin("CyberUnstableSMP");
        if (unstable == null || !unstable.isEnabled()) {
            return false;
        }
        try {
            Object res = unstable.getClass().getMethod("isPlayerEliminated", UUID.class).invoke(unstable, uuid);
            return Boolean.TRUE.equals(res);
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    public void tickModeSkyLobbies() {
        long now = System.currentTimeMillis();
        // Particle rings on active mode jump holes & portals
        spawnHoleRing("cyber_survival", 0.5, 147.8, 0.5, Particle.HAPPY_VILLAGER);
        spawnHoleRing("bedwars_arena1", 0.5, 120.8, 0.5, Particle.PORTAL);
        spawnHoleRing("skywars_arena1", 0.5, 101.8, 0.5, Particle.END_ROD);
        spawnHoleRing("duels_arena1", 0.5, 84.8, 0.5, Particle.ENCHANT);
        spawnHoleRing("pvp_mace", 0.5, 95.8, 0.5, Particle.WITCH);
        spawnHoleRing("pvp_spear", 0.5, 97.8, 0.5, Particle.BUBBLE_POP);
        spawnHoleRing("pvp_elytra", 0.5, 105.8, 0.5, Particle.CLOUD);
        spawnHoleRing("elemental_smp", 0.5, 201.5, 28.0, Particle.SOUL_FIRE_FLAME);
        spawnHoleRing("god_smp", 0.5, 201.5, 28.0, Particle.FLAME);
        spawnHoleRing("unstable_smp", 0.5, 201.5, 28.0, Particle.CRIMSON_SPORE);
        spawnHoleRing("horror_smp", 0.5, 201.5, 28.0, Particle.SOUL);

        for (Player player : Bukkit.getOnlinePlayers()) {
            String w = player.getWorld().getName();
            Location loc = player.getLocation();

            // Convert FFA Sky Deck temporary lobby hotbar into full PvP combat kit the instant they dive below deck!
            if (("pvp_mace".equals(w) || "pvp_spear".equals(w) || "pvp_elytra".equals(w))
                    && Math.abs(loc.getX()) < 115.0 && Math.abs(loc.getZ()) < 115.0) {
                double deckMinY = "pvp_mace".equals(w) ? 92.0 : ("pvp_spear".equals(w) ? 94.0 : 102.0);
                if (loc.getY() >= deckMinY) {
                    if (!lobbyFeatureManager.hasModeLobbyItem(player) && player.getInventory().isEmpty()) {
                        lobbyFeatureManager.equipModeLobbyHotbar(player);
                    }
                } else if (lobbyFeatureManager.hasModeLobbyItem(player)) {
                    player.setFallDistance(0f);
                    lobbyFeatureManager.stripModeLobbyItems(player);
                    equipFfaKit(player, w);
                }
            } else if (!lobbyFeatureManager.isLobbyWorld(player.getWorld())
                    && !lobbyFeatureManager.isInsideModeSkyLobby(loc)
                    && lobbyFeatureManager.hasModeLobbyItem(player)) {
                lobbyFeatureManager.stripModeLobbyItems(player);
            }

            // Check emerald Return-to-Home-Lobby Pad underneath player in Sky Lobbies
            Block below = loc.clone().add(0, -0.35, 0).getBlock();
            if (below.getType() == Material.EMERALD_BLOCK && !"world".equals(w)
                    && lobbyFeatureManager.isInsideModeSkyLobby(loc)) {
                long lastPad = padCooldowns.getOrDefault(player.getUniqueId(), 0L);
                if (now - lastPad > 2500L) {
                    padCooldowns.put(player.getUniqueId(), now);
                    player.playSound(loc, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.2f);
                    lobbyFeatureManager.teleportToLobby(player);
                    continue;
                }
            }

            long lastJump = jumpCooldowns.getOrDefault(player.getUniqueId(), 0L);
            if (now - lastJump < 3000L) {
                continue;
            }

            if ("cyber_survival".equals(w)
                    && loc.getY() >= 141.0 && loc.getY() <= 147.3
                    && Math.abs(loc.getX() - 0.5) <= 2.2 && Math.abs(loc.getZ() - 0.5) <= 2.2) {
                jumpCooldowns.put(player.getUniqueId(), now);
                lobbyFeatureManager.stripModeLobbyItems(player);
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 220, 0, true, false, true));
                player.playSound(loc, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.9f, 1.1f);
                player.sendMessage(AMP.deserialize("&a&lCYBER-SURVIVAL &8» &aDropping into Spawn Town! Run &e/rtp &ato explore or claim with a Golden Shovel!"));
            } else if ("bedwars_arena1".equals(w)
                    && loc.getY() >= 112.0 && loc.getY() <= 119.3
                    && Math.abs(loc.getX() - 0.5) <= 2.2 && Math.abs(loc.getZ() - 0.5) <= 2.2) {
                jumpCooldowns.put(player.getUniqueId(), now);
                lobbyFeatureManager.stripModeLobbyItems(player);
                player.playSound(loc, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.2f);
                runPlayerCmd(player, "bw autojoin");
            } else if ("skywars_arena1".equals(w)
                    && loc.getY() >= 92.0 && loc.getY() <= 100.3
                    && Math.abs(loc.getX() - 0.5) <= 2.2 && Math.abs(loc.getZ() - 0.5) <= 2.2) {
                jumpCooldowns.put(player.getUniqueId(), now);
                lobbyFeatureManager.stripModeLobbyItems(player);
                player.playSound(loc, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.2f);
                runPlayerCmd(player, "sw play SOLO");
            } else if ("duels_arena1".equals(w)
                    && loc.getY() >= 76.0 && loc.getY() <= 83.3
                    && Math.abs(loc.getX() - 0.5) <= 2.2 && Math.abs(loc.getZ() - 0.5) <= 2.2) {
                jumpCooldowns.put(player.getUniqueId(), now);
                lobbyFeatureManager.stripModeLobbyItems(player);
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 100, 0, true, false, false));
                Location arena = new Location(player.getWorld(), 0.5, 65.5, 0.5, 0.0f, 0.0f);
                player.teleport(arena);
                player.playSound(arena, Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
                openDuelsMenu(player);
            } else if ("pvp_mace".equals(w)
                    && loc.getY() >= 86.0 && loc.getY() <= 94.3
                    && Math.abs(loc.getX() - 0.5) <= 2.2 && Math.abs(loc.getZ() - 0.5) <= 2.2) {
                jumpCooldowns.put(player.getUniqueId(), now);
                player.playSound(loc, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.9f, 1.1f);
                player.sendMessage(AMP.deserialize("&5&lCYBER-MACE &8» &dEntered the Neon Colosseum! Fight!"));
            } else if ("pvp_spear".equals(w)
                    && loc.getY() >= 88.0 && loc.getY() <= 96.3
                    && Math.abs(loc.getX() - 0.5) <= 2.2 && Math.abs(loc.getZ() - 0.5) <= 2.2) {
                jumpCooldowns.put(player.getUniqueId(), now);
                player.playSound(loc, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.9f, 1.1f);
                player.sendMessage(AMP.deserialize("&3&lCYBER-SPEAR &8» &bDived into the Abyssal Trench! Fight!"));
            } else if ("pvp_elytra".equals(w)
                    && loc.getY() >= 96.0 && loc.getY() <= 104.3
                    && Math.abs(loc.getX() - 0.5) <= 2.2 && Math.abs(loc.getZ() - 0.5) <= 2.2) {
                jumpCooldowns.put(player.getUniqueId(), now);
                player.playSound(loc, Sound.ITEM_ELYTRA_FLYING, 0.8f, 1.2f);
                player.sendMessage(AMP.deserialize("&b&lCYBER-ELYTRA &8» &fLaunched into SkyForge! Fight!"));
            } else if ("elemental_smp".equals(w)
                    && loc.getY() >= 199.5 && loc.getY() <= 205.5
                    && Math.abs(loc.getX() - 0.5) <= 2.8 && loc.getZ() >= 27.2 && loc.getZ() <= 29.5) {
                jumpCooldowns.put(player.getUniqueId(), now);
                lobbyFeatureManager.stripModeLobbyItems(player);
                player.playSound(loc, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.15f);
                runPlayerCmd(player, "element rtp");
            } else if ("god_smp".equals(w)
                    && loc.getY() >= 199.5 && loc.getY() <= 205.5
                    && Math.abs(loc.getX() - 0.5) <= 2.8 && loc.getZ() >= 27.2 && loc.getZ() <= 29.5) {
                jumpCooldowns.put(player.getUniqueId(), now);
                lobbyFeatureManager.stripModeLobbyItems(player);
                player.playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 1.3f);
                runPlayerCmd(player, "god rtp");
            } else if ("unstable_smp".equals(w) && loc.getY() >= 199.5 && loc.getY() <= 205.5) {
                if (Math.abs(loc.getX() - 0.5) <= 2.8 && loc.getZ() >= 27.2 && loc.getZ() <= 29.5) {
                    jumpCooldowns.put(player.getUniqueId(), now);
                    lobbyFeatureManager.stripModeLobbyItems(player);
                    player.playSound(loc, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.1f);
                    runPlayerCmd(player, "unstable rtp");
                } else if (loc.getX() <= -26.0 && loc.getX() >= -28.5 && Math.abs(loc.getZ() - 0.5) <= 2.5) {
                    jumpCooldowns.put(player.getUniqueId(), now);
                    warpToModeWorld(player, "unstable_great_sea");
                } else if (loc.getX() >= 26.0 && loc.getX() <= 28.5 && Math.abs(loc.getZ() - 0.5) <= 2.5) {
                    jumpCooldowns.put(player.getUniqueId(), now);
                    warpToModeWorld(player, "unstable_farlands");
                } else if (loc.getZ() <= -30.0 && loc.getZ() >= -32.5 && Math.abs(loc.getX() - 0.5) <= 2.5) {
                    jumpCooldowns.put(player.getUniqueId(), now);
                    warpToModeWorld(player, "unstable_underworld");
                }
            } else if ("horror_smp".equals(w)
                    && loc.getY() >= 199.5 && loc.getY() <= 205.5
                    && Math.abs(loc.getX() - 0.5) <= 2.8 && loc.getZ() >= 27.2 && loc.getZ() <= 29.5) {
                jumpCooldowns.put(player.getUniqueId(), now);
                lobbyFeatureManager.stripModeLobbyItems(player);
                player.playSound(loc, Sound.AMBIENT_CAVE, 0.9f, 0.7f);
                runPlayerCmd(player, "horror rtp");
            }
        }
    }

    private void spawnHoleRing(String worldName, double cx, double y, double cz, Particle particle) {
        World w = Bukkit.getWorld(worldName);
        if (w == null || w.getPlayers().isEmpty()) {
            return;
        }
        double angle = (System.currentTimeMillis() / 220.0);
        for (int i = 0; i < 4; i++) {
            double a = angle + (i * Math.PI * 0.5);
            w.spawnParticle(particle, cx + Math.cos(a) * 1.45, y, cz + Math.sin(a) * 1.45, 2, 0.06, 0.1, 0.06, 0.01);
        }
    }

    @EventHandler
    public void onCrateOrBedClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        Player player = event.getPlayer();

        ItemStack held = player.getInventory().getItemInMainHand();
        if ((action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK)
                && held.hasItemMeta()
                && held.getItemMeta().getPersistentDataContainer().has(homeBedKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
            lobbyFeatureManager.teleportToLobby(player);
            return;
        }

        if (action == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getClickedBlock().getType() == Material.ENDER_CHEST) {
            Location bLoc = event.getClickedBlock().getLocation();
            String w = player.getWorld().getName();
            if ("world".equals(w)
                    || (("elemental_smp".equals(w) || "god_smp".equals(w) || "unstable_smp".equals(w) || "horror_smp".equals(w)) && bLoc.getY() >= 188)
                    || ("cyber_survival".equals(w) && bLoc.getY() >= 145)
                    || ("bedwars_arena1".equals(w) && bLoc.getY() >= 117)
                    || ("skywars_arena1".equals(w) && bLoc.getY() >= 98)
                    || ("duels_arena1".equals(w) && bLoc.getY() >= 81)
                    || ("pvp_mace".equals(w) && bLoc.getY() >= 92)
                    || ("pvp_spear".equals(w) && bLoc.getY() >= 94)
                    || ("pvp_elytra".equals(w) && bLoc.getY() >= 102)) {
                event.setCancelled(true);
                player.playSound(bLoc, Sound.BLOCK_ENDER_CHEST_OPEN, 0.9f, 1.2f);
                openCrateMenu(player, w);
            }
        }
    }

    public void openCrateMenu(Player player, String modeWorld) {
        ModeHolder holder = new ModeHolder(MenuType.CRATE, modeWorld);
        Inventory inv = Bukkit.createInventory(holder, 27, AMP.deserialize("&6&lMODE CRATE &8» &eRewards & Launch"));
        holder.setInventory(inv);
        fillBorder(inv, Material.ORANGE_STAINED_GLASS_PANE);

        long last = player.getPersistentDataContainer().getOrDefault(crateCooldownKey, PersistentDataType.LONG, 0L);
        long remMs = Math.max(0L, (last + 43_200_000L) - System.currentTimeMillis());
        inv.setItem(11, makeItem(Material.NETHER_STAR, "&6&lSPIN DAILY CRATE ROULETTE", List.of(
                "&7Spin this Mystery Crate every 12 hours!",
                " &8• &fCommon (40%): &a+$1,000 Coins &7+ &b+100 XP",
                " &8• &bRare (30%): &a+$2,500 Coins &7+ &b+200 XP",
                " &8• &dEpic (20%): &a+$5,000 Coins &7+ &b+350 XP",
                " &8• &6&lLEGENDARY JACKPOT (10%): &e+$10,000 + 750 XP!",
                "",
                remMs <= 0L ? "&a&lREADY — CLICK TO SPIN ROULETTE!"
                        : "&eReady in &f" + (remMs / 3_600_000L) + "h " + ((remMs % 3_600_000L) / 60_000L) + "m"
        ), remMs <= 0L));

        inv.setItem(13, makeItem(Material.COMPASS, "&b&lOPEN MODE MENU / KIT", List.of(
                "&7Inspect Kits, Stats, or Queue directly",
                "&7for &f" + modeWorld,
                "",
                "&b&lCLICK TO OPEN MODE MENU"
        ), true));

        inv.setItem(15, makeItem(Material.RED_BED, "&c&l◀ RETURN TO HOME LOBBY", List.of(
                "&7Teleport safely back to Cyber-Lobby (/lobby).",
                "",
                "&c&lCLICK TO RETURN HOME"
        ), false));

        player.openInventory(inv);
    }

    private void openBedWarsMenu(Player player) {
        ModeHolder holder = new ModeHolder(MenuType.BEDWARS);
        Inventory inv = Bukkit.createInventory(holder, 27, AMP.deserialize("&d&lBEDWARS &8» &fSelect Mode"));
        holder.setInventory(inv);
        fillBorder(inv, Material.MAGENTA_STAINED_GLASS_PANE);

        inv.setItem(11, makeItem(Material.RED_BED, "&d&lQUICK JOIN BEDWARS", List.of(
                "&7Join the active CyberBedWars queue",
                "&74-Team Void Islands · Auto Map Reset",
                "",
                "&a&lCLICK TO PLAY! &8(/bw autojoin)"
        ), true));

        inv.setItem(13, makeItem(Material.ENDER_PEARL, "&b&lJOIN CYBERBEDWARS", List.of(
                "&7Map: &bCyberBedWars &8(&74 Teams x 2 Players&8)",
                "&7Bronze/Iron Forges + Diamond & Gold Shrines",
                "",
                "&e&lCLICK TO JOIN! &8(/bw join CyberBedWars)"
        ), false));

        inv.setItem(15, makeItem(Material.PAPER, "&e&lYOUR BEDWARS STATS", List.of(
                "&7Inspect wins, kills, beds broken & KD.",
                "",
                "&b&lCLICK TO VIEW &8(/bw stats)"
        ), false));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK TO SERVER SELECTOR", List.of("&7Return to /menu"), false));
        player.openInventory(inv);
    }

    private void openSkyWarsMenu(Player player) {
        ModeHolder holder = new ModeHolder(MenuType.SKYWARS);
        Inventory inv = Bukkit.createInventory(holder, 27, AMP.deserialize("&e&lSKYWARS &8» &fSelect Mode"));
        holder.setInventory(inv);
        fillBorder(inv, Material.YELLOW_STAINED_GLASS_PANE);

        inv.setItem(11, makeItem(Material.ENDER_EYE, "&e&lQUICK JOIN SOLO SKYWARS", List.of(
                "&7Jump directly into &bCyberSky (8-Player Solo)&7!",
                "&7Loot island & MID chests, bridge & fight!",
                "",
                "&a&lCLICK TO PLAY! &8(/sw play SOLO)"
        ), true));

        inv.setItem(13, makeItem(Material.MAP, "&b&lSKYWARS MAP BROWSER", List.of(
                "&7Open the RealSkywars arena & status menu.",
                "",
                "&e&lCLICK TO OPEN &8(/sw list)"
        ), false));

        inv.setItem(15, makeItem(Material.EMERALD, "&a&lKITS & COSMETICS SHOP", List.of(
                "&7Unlock SkyWars kits, cages & win effects.",
                "",
                "&b&lCLICK TO BROWSE &8(/sw shop)"
        ), false));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK TO SERVER SELECTOR", List.of("&7Return to /menu"), false));
        player.openInventory(inv);
    }

    private void openDuelsMenu(Player player) {
        ModeHolder holder = new ModeHolder(MenuType.DUELS);
        Inventory inv = Bukkit.createInventory(holder, 27, AMP.deserialize("&9&l1.8 DUELS &8» &fChoose Kit"));
        holder.setInventory(inv);
        fillBorder(inv, Material.BLUE_STAINED_GLASS_PANE);

        inv.setItem(10, makeItem(Material.SPLASH_POTION, "&b&lNODEBUFF &8(1v1)", List.of(
                "&7Classic 1.8 Pot PvP · Protection II + Pearls",
                "&a&lCLICK TO QUEUE"
        ), false));

        inv.setItem(12, makeItem(Material.SLIME_BALL, "&a&lSUMO &8(1v1)", List.of(
                "&7Pure knockback! Knock opponent off platform",
                "&a&lCLICK TO QUEUE"
        ), false));

        inv.setItem(14, makeItem(Material.DIAMOND_SWORD, "&e&lBOXING &8(1v1)", List.of(
                "&7First to 100 hits wins · Speed & Combos",
                "&a&lCLICK TO QUEUE"
        ), false));

        inv.setItem(16, makeItem(Material.GOLDEN_APPLE, "&6&lBUILD UHC &8(1v1)", List.of(
                "&7Rod, Bow, Lava/Water & Golden Heads",
                "&a&lCLICK TO QUEUE"
        ), false));

        inv.setItem(20, makeItem(Material.NETHER_STAR, "&d&lALL DUEL QUEUES", List.of(
                "&7Browse all 7 queues including 1.21 Mace/Spear/Elytra!",
                "&e&lCLICK TO OPEN &8(/queue)"
        ), true));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK TO SERVER SELECTOR", List.of("&7Return to /menu"), false));
        player.openInventory(inv);
    }

    private void openPvpModeMenu(Player player, MenuType type) {
        String title;
        Material accent;
        Material centerIcon;
        String arenaTitle;
        List<String> kitLore;
        switch (type) {
            case MACE -> {
                title = "&5&lCYBER-MACE &8» &fFFA or 1v1";
                accent = Material.PURPLE_STAINED_GLASS_PANE;
                centerIcon = Material.MACE;
                arenaTitle = "&d&lNEON COLOSSEUM";
                kitLore = List.of(
                        "&7Auto-equipped Gear on Entry:",
                        " &8• &dWind Breaker Mace &8(Density V, Wind Burst II)",
                        " &8• &bArmor Crusher Mace &8(Breach IV, Wind Burst I)",
                        " &8• &7Netherite Armor + Wind Charges + Totems + Gapples"
                );
            }
            case SPEAR -> {
                title = "&3&lCYBER-SPEAR &8» &fFFA or 1v1";
                accent = Material.CYAN_STAINED_GLASS_PANE;
                centerIcon = Material.NETHERITE_SPEAR;
                arenaTitle = "&b&lABYSSAL TRENCH";
                kitLore = List.of(
                        "&7Auto-equipped 1.21.11 Gear on Entry:",
                        " &8• &bCyber Lunge Spear &8(Netherite, Lunge III, Sharp V)",
                        " &8• &dTempest Spear &8(Diamond, Lunge II) + Tridents",
                        " &8• &7Netherite Armor (Depth Strider III) + Wind Charges + Totems"
                );
            }
            default -> {
                title = "&b&lCYBER-ELYTRA &8» &fFFA or 1v1";
                accent = Material.LIGHT_BLUE_STAINED_GLASS_PANE;
                centerIcon = Material.ELYTRA;
                arenaTitle = "&d&lSKYFORGE";
                kitLore = List.of(
                        "&7Auto-equipped 3D Aerial Gear on Entry:",
                        " &8• &bSkysmash Mace &8(Density V, Wind Burst II)",
                        " &8• &dSky Lancer Spear &8(Netherite, Lunge III, Sharp V)",
                        " &8• &7Elytra + Firework Rockets + Wind Charges + Totems"
                );
            }
        }

        ModeHolder holder = new ModeHolder(type);
        Inventory inv = Bukkit.createInventory(holder, 27, AMP.deserialize(title));
        holder.setInventory(inv);
        fillBorder(inv, accent);

        inv.setItem(11, makeItem(Material.IRON_AXE, "&a&lJOIN FFA ARENA &8(&fAuto-Kit&8)", List.of(
                "&7Drop into " + arenaTitle + " Sky Crate Lobby!",
                "&7Jump through the center Hole into PvP!",
                "&a&lFull Kit equipped automatically on spawn!",
                "",
                "&a&lCLICK TO JOIN FFA"
        ), true));

        inv.setItem(13, makeItem(centerIcon, arenaTitle + " &8LOADOUT", kitLore, true));

        inv.setItem(15, makeItem(Material.DIAMOND_SWORD, "&d&lQUEUE 1v1 DUEL", List.of(
                "&7Fight a dedicated 1v1 match on the",
                "&7separated 1v1 Duel Court with this exact kit!",
                "",
                "&d&lCLICK TO QUEUE 1v1"
        ), false));

        inv.setItem(22, makeItem(Material.ARROW, "&c&lBACK TO SERVER SELECTOR", List.of("&7Return to /menu"), false));
        player.openInventory(inv);
    }

    private void openFallbackSelectorMenu(Player player) {
        ModeHolder holder = new ModeHolder(MenuType.SELECTOR);
        Inventory inv = Bukkit.createInventory(holder, 45, AMP.deserialize("&b&lCYBER&d&lCRAFT &8» &fSelect Game"));
        holder.setInventory(inv);
        fillBorder(inv, Material.CYAN_STAINED_GLASS_PANE);

        inv.setItem(10, makeItem(Material.GRASS_BLOCK, "&a&lCYBER-SURVIVAL", List.of("&7Claims, Shops, Auctions & Jobs", "", "&a&lCLICK TO JOIN"), false));
        inv.setItem(12, makeItem(Material.BLAZE_POWDER, "&6&lELEMENTAL SMP", List.of("&78 Elements, Forging, Bending & Fusion", "", "&6&lCLICK TO JOIN"), true));
        inv.setItem(14, makeItem(Material.RED_BED, "&d&lBEDWARS", List.of("&74-Team Void Islands", "", "&d&lCLICK TO OPEN MENU"), false));
        inv.setItem(16, makeItem(Material.ENDER_EYE, "&e&lSKYWARS", List.of("&78-Player Solo SkyWars", "", "&e&lCLICK TO OPEN MENU"), false));
        inv.setItem(20, makeItem(Material.NETHER_STAR, "&6&l★ GOD SMP", List.of("&7Hand of God: 9 Divine Powers", "", "&6&lCLICK TO JOIN"), true));
        inv.setItem(22, makeItem(Material.SOUL_LANTERN, "&4&l☠ HORROR SMP", List.of("&7Pale Oak Night, Creakings, Herobrine & Sanity", "", "&4&lCLICK TO JOIN"), true));
        inv.setItem(24, makeItem(Material.TNT, "&c&l⚡ UNSTABLE SMP", List.of("&74 Custom Realms & Orbital Rods", "", "&c&lCLICK TO JOIN"), false));
        inv.setItem(28, makeItem(Material.IRON_SWORD, "&9&l1.8 DUELS", List.of("&7Nodebuff · Sumo · Boxing · BuildUHC", "", "&9&lCLICK TO OPEN MENU"), false));
        inv.setItem(30, makeItem(Material.MACE, "&5&lCYBER-MACE", List.of("&71.21 Mace FFA + 1v1", "", "&5&lCLICK TO OPEN MENU"), false));
        inv.setItem(32, makeItem(Material.NETHERITE_SPEAR, "&3&lCYBER-SPEAR", List.of("&71.21.11 Lunge Spear FFA + 1v1", "", "&3&lCLICK TO OPEN MENU"), false));
        inv.setItem(34, makeItem(Material.ELYTRA, "&b&lCYBER-ELYTRA", List.of("&7Aerial Mace & Spear FFA + 1v1", "", "&b&lCLICK TO OPEN MENU"), false));
        inv.setItem(40, makeItem(Material.BARRIER, "&c&lCLOSE", List.of("&7Close selector"), false));
        player.openInventory(inv);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getView().getTopInventory().getHolder() instanceof ModeHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() == null
                || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return;
        }
        int slot = event.getRawSlot();
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);

        switch (holder.getType()) {
            case SELECTOR -> {
                switch (slot) {
                    case 10 -> { player.closeInventory(); warpToModeWorld(player, "cyber_survival"); }
                    case 12 -> { player.closeInventory(); warpToModeWorld(player, "elemental_smp"); }
                    case 14 -> openBedWarsMenu(player);
                    case 16 -> openSkyWarsMenu(player);
                    case 20 -> { player.closeInventory(); warpToModeWorld(player, "god_smp"); }
                    case 22 -> { player.closeInventory(); warpToModeWorld(player, "horror_smp"); }
                    case 24 -> { player.closeInventory(); warpToModeWorld(player, "unstable_smp"); }
                    case 28 -> openDuelsMenu(player);
                    case 30 -> openPvpModeMenu(player, MenuType.MACE);
                    case 32 -> openPvpModeMenu(player, MenuType.SPEAR);
                    case 34 -> openPvpModeMenu(player, MenuType.ELYTRA);
                    case 40 -> player.closeInventory();
                    default -> { }
                }
            }
            case CRATE -> {
                if (slot == 11) {
                    long last = player.getPersistentDataContainer().getOrDefault(crateCooldownKey, PersistentDataType.LONG, 0L);
                    long remMs = Math.max(0L, (last + 43_200_000L) - System.currentTimeMillis());
                    if (remMs > 0L) {
                        player.sendMessage(AMP.deserialize("&6&lCRATE &8» &eAlready claimed! Come back in &f" + (remMs / 3_600_000L) + "h " + ((remMs % 3_600_000L) / 60_000L) + "m."));
                        return;
                    }
                    player.getPersistentDataContainer().set(crateCooldownKey, PersistentDataType.LONG, System.currentTimeMillis());
                    startCrateRoulette(player, holder.getCrateModeWorld());
                } else if (slot == 13) {
                    player.closeInventory();
                    switch (holder.getCrateModeWorld()) {
                        case "bedwars_arena1" -> openBedWarsMenu(player);
                        case "skywars_arena1" -> openSkyWarsMenu(player);
                        case "duels_arena1" -> openDuelsMenu(player);
                        case "pvp_mace" -> openPvpModeMenu(player, MenuType.MACE);
                        case "pvp_spear" -> openPvpModeMenu(player, MenuType.SPEAR);
                        case "pvp_elytra" -> openPvpModeMenu(player, MenuType.ELYTRA);
                        case "elemental_smp" -> runPlayerCmd(player, "element");
                        case "god_smp" -> runPlayerCmd(player, "god");
                        case "unstable_smp" -> runPlayerCmd(player, "unstable");
                        case "horror_smp" -> runPlayerCmd(player, "horror");
                        default -> openServerSelector(player);
                    }
                } else if (slot == 15) {
                    player.closeInventory();
                    lobbyFeatureManager.teleportToLobby(player);
                }
            }
            case BEDWARS -> {
                if (slot == 11) {
                    player.closeInventory();
                    runPlayerCmd(player, "bw autojoin");
                } else if (slot == 13) {
                    player.closeInventory();
                    runPlayerCmd(player, "bw join CyberBedWars");
                } else if (slot == 15) {
                    player.closeInventory();
                    runPlayerCmd(player, "bw stats");
                } else if (slot == 22) {
                    player.closeInventory();
                    openServerSelector(player);
                }
            }
            case SKYWARS -> {
                if (slot == 11) {
                    player.closeInventory();
                    runPlayerCmd(player, "sw play SOLO");
                } else if (slot == 13) {
                    player.closeInventory();
                    runPlayerCmd(player, (player.isOp() || player.hasPermission("rsw.admin")) ? "sw list" : "sw");
                } else if (slot == 15) {
                    player.closeInventory();
                    runPlayerCmd(player, "sw shop");
                } else if (slot == 22) {
                    player.closeInventory();
                    openServerSelector(player);
                }
            }
            case DUELS -> {
                if (slot == 10) {
                    player.closeInventory();
                    runPlayerCmd(player, "queue join Nodebuff");
                } else if (slot == 12) {
                    player.closeInventory();
                    runPlayerCmd(player, "queue join Sumo");
                } else if (slot == 14) {
                    player.closeInventory();
                    runPlayerCmd(player, "queue join Boxing");
                } else if (slot == 16) {
                    player.closeInventory();
                    runPlayerCmd(player, "queue join BuildUHC");
                } else if (slot == 20) {
                    player.closeInventory();
                    runPlayerCmd(player, "queue");
                } else if (slot == 22) {
                    player.closeInventory();
                    openServerSelector(player);
                }
            }
            case CRATE_SPIN -> { }
            case MACE -> handlePvpClick(player, slot, "pvp_mace", "Mace");
            case SPEAR -> handlePvpClick(player, slot, "pvp_spear", "Spear");
            case ELYTRA -> handlePvpClick(player, slot, "pvp_elytra", "Elytra");
        }
    }

    private record CratePrize(int coins, int xp, Material icon, String title, boolean jackpot) {}

    private void startCrateRoulette(Player player, String modeWorld) {
        int roll = crateRandom.nextInt(100);
        CratePrize finalPrize;
        if (roll < 40) {
            finalPrize = new CratePrize(1000, 100, Material.GOLD_INGOT, "&f&lCOMMON &8» &a+$1,000 Coins &7+ &b+100 XP", false);
        } else if (roll < 70) {
            finalPrize = new CratePrize(2500, 200, Material.DIAMOND, "&b&lRARE &8» &a+$2,500 Coins &7+ &b+200 XP", false);
        } else if (roll < 90) {
            finalPrize = new CratePrize(5000, 350, Material.EMERALD_BLOCK, "&d&lEPIC &8» &a+$5,000 Coins &7+ &b+350 XP", false);
        } else {
            finalPrize = new CratePrize(10000, 750, Material.NETHER_STAR, "&6&l★ LEGENDARY JACKPOT ★ &8» &e+$10,000 Coins &7+ &b+750 XP!", true);
        }

        List<CratePrize> pool = List.of(
                new CratePrize(1000, 100, Material.GOLD_INGOT, "&f&lCOMMON &7(+$1,000)", false),
                new CratePrize(2500, 200, Material.DIAMOND, "&b&lRARE &7(+$2,500)", false),
                new CratePrize(5000, 350, Material.EMERALD_BLOCK, "&d&lEPIC &7(+$5,000)", false),
                new CratePrize(10000, 750, Material.NETHER_STAR, "&6&l★ JACKPOT ★ &e(+$10,000)", true)
        );
        List<CratePrize> reel = new ArrayList<>();
        for (int i = 0; i < 28; i++) {
            reel.add(i == 20 ? finalPrize : pool.get(crateRandom.nextInt(pool.size())));
        }

        ModeHolder spinHolder = new ModeHolder(MenuType.CRATE_SPIN, modeWorld);
        Inventory inv = Bukkit.createInventory(spinHolder, 27, AMP.deserialize("&6&l✦ SPINNING MODE CRATE ✦"));
        spinHolder.setInventory(inv);
        fillBorder(inv, Material.BLACK_STAINED_GLASS_PANE);
        inv.setItem(4, makeItem(Material.HOPPER, "&e&l▼ WINNING PRIZE ▼", List.of("&7Good luck!"), true));
        inv.setItem(22, makeItem(Material.BEACON, "&e&l▲ PRIZE POINTER ▲", List.of("&7Center slot wins!"), true));
        player.openInventory(inv);

        final int[] step = {0};
        final int[] wait = {0};
        final int targetOffset = 17; // puts index 20 directly in slot 13!
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!player.isOnline()) {
                task.cancel();
                return;
            }
            int delayInterval = (step[0] < 10) ? 1 : (step[0] < 14 ? 2 : 3);
            if (++wait[0] < delayInterval) {
                return;
            }
            wait[0] = 0;
            for (int col = 0; col < 7; col++) {
                CratePrize cp = reel.get(step[0] + col);
                inv.setItem(10 + col, makeItem(cp.icon(), cp.title(), List.of("&7Mode: &f" + modeWorld), cp.jackpot()));
            }
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 0.8f + (step[0] * 0.06f));
            if (step[0] >= targetOffset) {
                task.cancel();
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "eco give " + player.getName() + " " + finalPrize.coins());
                player.giveExp(finalPrize.xp());
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, finalPrize.jackpot() ? 1.3f : 1.1f);
                player.sendMessage(AMP.deserialize("&6&lCRATE ROULETTE &8» " + finalPrize.title()));
                if (finalPrize.jackpot()) {
                    player.getWorld().spawnParticle(Particle.FIREWORK, player.getLocation().add(0, 1.5, 0), 35, 0.6, 0.6, 0.6, 0.1);
                    Bukkit.broadcast(AMP.deserialize("&6&l★ CRATE JACKPOT ★ &f" + player.getName()
                            + " &ewon &a+$10,000 Coins &e+ &b+750 XP &efrom a Mode Crate!"));
                }
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == spinHolder) {
                        player.closeInventory();
                    }
                }, 35L);
                return;
            }
            step[0]++;
        }, 1L, 2L);
    }

    private void handlePvpClick(Player player, int slot, String worldName, String queueKit) {
        if (slot == 11) {
            player.closeInventory();
            warpToModeWorld(player, worldName);
        } else if (slot == 15) {
            player.closeInventory();
            runPlayerCmd(player, "queue join " + queueKit);
        } else if (slot == 22) {
            player.closeInventory();
            openServerSelector(player);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        lobbyFeatureManager.stripLobbyItemsIfOutsideLobby(p);
        stripHomeBedIfNeeded(p);
        scheduleAutoKitIfFfa(p, 2L);
        scheduleAutoKitIfFfa(p, 10L);
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        lobbyFeatureManager.stripLobbyItemsIfOutsideLobby(player);
        stripHomeBedIfNeeded(player);
        scheduleAutoKitIfFfa(player, 2L);
        scheduleAutoKitIfFfa(player, 8L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null || event.getTo().getWorld() == null) {
            return;
        }
        Player player = event.getPlayer();
        String destWorld = event.getTo().getWorld().getName();
        if ("pvp_mace".equals(destWorld) || "pvp_spear".equals(destWorld) || "pvp_elytra".equals(destWorld)) {
            Location dest = event.getTo();
            if (Math.abs(dest.getX()) < 115.0 && Math.abs(dest.getZ()) < 115.0) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline() && player.getWorld().getName().equals(destWorld)) {
                        if (lobbyFeatureManager.isInsideModeSkyLobby(player.getLocation())) {
                            lobbyFeatureManager.equipModeLobbyHotbar(player);
                        } else {
                            lobbyFeatureManager.stripModeLobbyItems(player);
                            lobbyFeatureManager.stripLobbyItemsIfOutsideLobby(player);
                            equipFfaKit(player, destWorld);
                        }
                    }
                }, 2L);
            }
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player p = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            lobbyFeatureManager.stripLobbyItemsIfOutsideLobby(p);
            stripHomeBedIfNeeded(p);
        }, 2L);
        scheduleAutoKitIfFfa(p, 2L);
        scheduleAutoKitIfFfa(p, 8L);
    }

    private void stripHomeBedIfNeeded(Player player) {
        String w = player.getWorld().getName();
        if ("bedwars_arena1".equals(w) || "skywars_arena1".equals(w) || "duels_arena1".equals(w)) {
            return;
        }
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item != null && item.hasItemMeta()
                    && item.getItemMeta().getPersistentDataContainer().has(homeBedKey, PersistentDataType.BYTE)) {
                inv.setItem(i, null);
            }
        }
    }

    private void scheduleAutoKitIfFfa(Player player, long delayTicks) {
        String worldName = player.getWorld().getName();
        if (!"pvp_mace".equals(worldName) && !"pvp_spear".equals(worldName) && !"pvp_elytra".equals(worldName)) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || !player.getWorld().getName().equals(worldName)) {
                return;
            }
            Location loc = player.getLocation();
            if (Math.abs(loc.getX()) >= 115.0 || Math.abs(loc.getZ()) >= 115.0) {
                return;
            }
            if (lobbyFeatureManager.isInsideModeSkyLobby(loc)) {
                lobbyFeatureManager.equipModeLobbyHotbar(player);
            } else {
                lobbyFeatureManager.stripModeLobbyItems(player);
                equipFfaKit(player, worldName);
            }
        }, delayTicks);
    }

    public void equipFfaKit(Player player, String worldName) {
        var inv = player.getInventory();
        inv.clear();
        inv.setArmorContents(new ItemStack[4]);
        inv.setItemInOffHand(null);
        player.setFireTicks(0);
        player.setFreezeTicks(0);
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        AttributeInstance maxHp = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHp != null) {
            player.setHealth(maxHp.getValue());
        } else {
            player.setHealth(20.0);
        }

        switch (worldName) {
            case "pvp_mace" -> {
                inv.setHelmet(enchanted(Material.NETHERITE_HELMET, "&b&lCYBER Mace Helm", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setChestplate(enchanted(Material.NETHERITE_CHESTPLATE, "&b&lCYBER Mace Chest", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setLeggings(enchanted(Material.NETHERITE_LEGGINGS, "&b&lCYBER Mace Legs", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setBoots(enchanted(Material.NETHERITE_BOOTS, "&b&lCYBER Mace Boots", Map.of(Enchantment.PROTECTION, 4, Enchantment.FEATHER_FALLING, 4, Enchantment.UNBREAKING, 3)));
                inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(0, enchanted(Material.MACE, "&d&lWIND BREAKER MACE", Map.of(Enchantment.DENSITY, 5, Enchantment.WIND_BURST, 2, Enchantment.UNBREAKING, 3)));
                inv.setItem(1, enchanted(Material.MACE, "&b&lARMOR CRUSHER MACE", Map.of(Enchantment.BREACH, 4, Enchantment.WIND_BURST, 1, Enchantment.UNBREAKING, 3)));
                inv.setItem(2, enchanted(Material.NETHERITE_SWORD, "&b&lCYBER Blade", Map.of(Enchantment.SHARPNESS, 5, Enchantment.UNBREAKING, 3)));
                inv.setItem(3, new ItemStack(Material.WIND_CHARGE, 64));
                inv.setItem(4, new ItemStack(Material.GOLDEN_APPLE, 16));
                inv.setItem(5, enchanted(Material.SHIELD, "&7Shield", Map.of(Enchantment.UNBREAKING, 3)));
                inv.setItem(6, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 2));
                inv.setItem(7, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(8, new ItemStack(Material.COOKED_BEEF, 16));
                player.sendMessage(AMP.deserialize("&5&lCYBER-MACE &8» &aFull Mace FFA Kit equipped! &7Jump into the Portal Hole to Fight! &8(/lobby to return)"));
            }
            case "pvp_spear" -> {
                inv.setHelmet(enchanted(Material.NETHERITE_HELMET, "&3&lVANGUARD Helm", Map.of(Enchantment.PROTECTION, 4, Enchantment.RESPIRATION, 3, Enchantment.AQUA_AFFINITY, 1, Enchantment.UNBREAKING, 3)));
                inv.setChestplate(enchanted(Material.NETHERITE_CHESTPLATE, "&3&lVANGUARD Chest", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setLeggings(enchanted(Material.NETHERITE_LEGGINGS, "&3&lVANGUARD Legs", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setBoots(enchanted(Material.NETHERITE_BOOTS, "&3&lVANGUARD Boots", Map.of(Enchantment.PROTECTION, 4, Enchantment.DEPTH_STRIDER, 3, Enchantment.FEATHER_FALLING, 4, Enchantment.UNBREAKING, 3)));
                inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(0, enchanted(Material.NETHERITE_SPEAR, "&b&lCYBER LUNGE SPEAR", Map.of(Enchantment.SHARPNESS, 5, Enchantment.LUNGE, 3, Enchantment.FIRE_ASPECT, 2, Enchantment.UNBREAKING, 3)));
                inv.setItem(1, enchanted(Material.DIAMOND_SPEAR, "&d&lTEMPEST SPEAR", Map.of(Enchantment.SHARPNESS, 4, Enchantment.LUNGE, 2, Enchantment.KNOCKBACK, 1, Enchantment.UNBREAKING, 3)));
                inv.setItem(2, enchanted(Material.TRIDENT, "&3&lABYSSAL TRIDENT", Map.of(Enchantment.IMPALING, 5, Enchantment.LOYALTY, 3, Enchantment.UNBREAKING, 3)));
                inv.setItem(3, enchanted(Material.TRIDENT, "&b&lRIPTIDE LANCE", Map.of(Enchantment.RIPTIDE, 3, Enchantment.IMPALING, 5, Enchantment.UNBREAKING, 3)));
                inv.setItem(4, new ItemStack(Material.WIND_CHARGE, 64));
                inv.setItem(5, new ItemStack(Material.GOLDEN_APPLE, 16));
                inv.setItem(6, enchanted(Material.SHIELD, "&7Shield", Map.of(Enchantment.UNBREAKING, 3)));
                inv.setItem(7, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(8, new ItemStack(Material.COOKED_BEEF, 16));
                player.sendMessage(AMP.deserialize("&3&lCYBER-SPEAR &8» &aFull 1.21.11 Spear FFA Kit equipped! &7Jump into the Trench Hole! &8(/lobby to return)"));
            }
            case "pvp_elytra" -> {
                inv.setHelmet(enchanted(Material.NETHERITE_HELMET, "&d&lSKYFORGE Helm", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setChestplate(enchanted(Material.ELYTRA, "&b&lSKYFORGE WINGS", Map.of(Enchantment.UNBREAKING, 3, Enchantment.MENDING, 1)));
                inv.setLeggings(enchanted(Material.NETHERITE_LEGGINGS, "&d&lSKYFORGE Legs", Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3)));
                inv.setBoots(enchanted(Material.NETHERITE_BOOTS, "&d&lSKYFORGE Boots", Map.of(Enchantment.PROTECTION, 4, Enchantment.FEATHER_FALLING, 4, Enchantment.UNBREAKING, 3)));
                inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(0, enchanted(Material.MACE, "&b&lSKYSMASH MACE", Map.of(Enchantment.WIND_BURST, 2, Enchantment.DENSITY, 5, Enchantment.UNBREAKING, 3)));
                inv.setItem(1, enchanted(Material.NETHERITE_SPEAR, "&d&lSKY LANCER SPEAR", Map.of(Enchantment.SHARPNESS, 5, Enchantment.LUNGE, 3, Enchantment.UNBREAKING, 3)));
                inv.setItem(2, new ItemStack(Material.FIREWORK_ROCKET, 64));
                inv.setItem(3, new ItemStack(Material.WIND_CHARGE, 64));
                inv.setItem(4, new ItemStack(Material.GOLDEN_APPLE, 12));
                inv.setItem(5, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 1));
                inv.setItem(6, new ItemStack(Material.COOKED_BEEF, 16));
                inv.setItem(7, new ItemStack(Material.TOTEM_OF_UNDYING, 1));
                inv.setItem(8, new ItemStack(Material.FIREWORK_ROCKET, 64));
                player.sendMessage(AMP.deserialize("&b&lCYBER-ELYTRA &8» &aFull SkyForge Elytra Kit equipped! &7Dive into the Launch Hole! &8(/lobby to return)"));
            }
            default -> { }
        }
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.9f, 1.1f);
    }

    private ItemStack enchanted(Material mat, String name, Map<Enchantment, Integer> enchants) {
        ItemStack stack = new ItemStack(mat, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(AMP.deserialize(name));
            for (Map.Entry<Enchantment, Integer> e : enchants.entrySet()) {
                meta.addEnchant(e.getKey(), e.getValue(), true);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack makeItem(Material mat, String name, List<String> loreLines, boolean glow) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(AMP.deserialize(name));
        List<Component> lore = new ArrayList<>(loreLines.size());
        for (String line : loreLines) {
            lore.add(AMP.deserialize(line));
        }
        meta.lore(lore);
        if (glow) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }

    private void fillBorder(Inventory inv, Material accent) {
        ItemStack dark = makeItem(Material.BLACK_STAINED_GLASS_PANE, " ", List.of(), false);
        ItemStack trim = makeItem(accent, " ", List.of(), false);
        for (int i = 0; i < inv.getSize(); i++) {
            boolean edge = (i < 9 || i >= inv.getSize() - 9 || i % 9 == 0 || i % 9 == 8);
            inv.setItem(i, edge ? trim : dark);
        }
    }
}
