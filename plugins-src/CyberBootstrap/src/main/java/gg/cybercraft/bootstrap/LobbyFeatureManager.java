package gg.cybercraft.bootstrap;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LobbyFeatureManager implements Listener, CommandExecutor {

    private static final LegacyComponentSerializer AMPERSAND = LegacyComponentSerializer.legacyAmpersand();
    private static final String LOBBY_WORLD = "world";

    private enum GuiType { RATE, STAFF }

    private static final class LobbyGuiHolder implements InventoryHolder {
        private final GuiType type;
        private Inventory inventory;

        private LobbyGuiHolder(GuiType type) {
            this.type = type;
        }

        private GuiType getType() {
            return type;
        }

        private void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    private final CyberBootstrapPlugin plugin;
    private final NamespacedKey actionKey;
    private final NamespacedKey modeLobbyItemKey;
    private final File ratingsFile;
    private final File parkourFile;
    private final Map<UUID, Integer> ratings = new ConcurrentHashMap<>();
    private final Map<UUID, Long> boostCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> portalCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, ParkourRun> activeParkour = new ConcurrentHashMap<>();
    private final Map<String, Long> parkourBestMs = new ConcurrentHashMap<>();
    private final Map<UUID, Long> parkourRewardCooldowns = new ConcurrentHashMap<>();
    private ModeMenuManager modeMenuManager;

    private record ParkourRun(String course, long startedMs) {}

    public LobbyFeatureManager(CyberBootstrapPlugin plugin) {
        this.plugin = plugin;
        this.actionKey = new NamespacedKey(plugin, "lobby_action");
        this.modeLobbyItemKey = new NamespacedKey(plugin, "mode_lobby_item");
        this.ratingsFile = new File(plugin.getDataFolder(), "ratings.yml");
        this.parkourFile = new File(plugin.getDataFolder(), "parkour.yml");
        loadRatings();
        loadParkourBests();
    }

    public void setModeMenuManager(ModeMenuManager modeMenuManager) {
        this.modeMenuManager = modeMenuManager;
    }

    public Location getLobbySpawn() {
        World w = Bukkit.getWorld(LOBBY_WORLD);
        if (w == null && !Bukkit.getWorlds().isEmpty()) {
            w = Bukkit.getWorlds().get(0);
        }
        return w != null ? new Location(w, 0.5, 65.0, 2.5, 180.0f, 0.0f) : null;
    }

    public boolean isLobbyWorld(World world) {
        return world != null && LOBBY_WORLD.equals(world.getName());
    }

    public void equipLobbyHotbar(Player player) {
        if (!player.isOnline() || !isLobbyWorld(player.getWorld())) {
            return;
        }
        if (player.getGameMode() == GameMode.CREATIVE) {
            // Preserve admin building hotbars, only fill empty slots if completely blank
            return;
        }
        var inv = player.getInventory();
        inv.setItem(0, makeLobbyItem(Material.COMPASS, "game_selector",
                "&b&lGAME SELECTOR &8(&7Right-Click&8)",
                List.of("&7Open all CyberCraft gamemodes:", "&aSurvival &8· &6Elemental SMP &8· &dPvP &8· &eMinigames"),
                true));

        inv.setItem(1, makeLobbyItem(Material.BLAZE_POWDER, "elemental_warp",
                "&6&lELEMENTAL SMP &8(&78 Elements + Shadow&8)",
                List.of("&7Jump straight into Elemental SMP!", "&7Master &cFire&7, &bWater&7, &aEarth&7, &fAir&7, &eLightning&7, &3Frost&7,", "&7Forge Mythic Weapons & hunt &5★ Shadow/Void&7!"),
                true));

        inv.setItem(2, makeLobbyItem(Material.SOUL_LANTERN, "horror_warp",
                "&4&lHORROR SMP &8(&cSanity · Blood Moon&8)",
                List.of("&7Dare enter the haunted realm?", "&7Survive &cBlood Moons&7, &5Shadow Stalkers&7,", "&7Sanity dread, Cursed Relics & Rituals!"),
                true));

        inv.setItem(3, makeLobbyItem(Material.FEATHER, "cyber_wings",
                "&d&lCYBER WINGS &8(&7Skyscraper Boost&8)",
                List.of("&7Right-click to launch into the sky!", "&7Explore the skyscrapers & floating islands."),
                false));

        inv.setItem(4, makeLobbyItem(Material.NETHER_STAR, "goto_lobby",
                "&b&lGO TO LOBBY &8(&7Hub Spawn&8)",
                List.of("&7Warp straight back to the central", "&7Cyber-Lobby Spawn Plaza! &8(/lobby)"),
                true));

        inv.setItem(6, makeLobbyItem(Material.AMETHYST_SHARD, "rate_server",
                "&e&lRATE SERVER ★ &8(&7" + formatAverageRating() + "&8)",
                List.of("&7Enjoying &b&lCYBER&d&lCRAFT&7?", "&7Click to rate us &e1 to 5 Stars&7! &8(/rate)"),
                true));

        boolean isStaff = player.hasPermission("cybercraft.staff");
        inv.setItem(7, makeLobbyItem(isStaff ? Material.COMMAND_BLOCK : Material.ENCHANTED_BOOK, "staff_hub",
                isStaff ? "&c&lSTAFF PANEL & ONLINE &8(&7Click&8)" : "&c&lSTAFF & SERVER INFO &8(&7Click&8)",
                isStaff ? List.of("&7View online staff, toggle Vanish,", "&7Gamemode, TPS & admin tools! &8(/staff)")
                        : List.of("&7See live online Staff, Server Rules,", "&7Discord & quick help! &8(/staff)"),
                false));

        inv.setItem(8, makePlayerHeadItem(player));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> finishLobbyWelcome(player), 4L);
    }

    private void finishLobbyWelcome(Player player) {
        if (!player.isOnline()) {
            return;
        }
        player.setNoDamageTicks(0);
        if (isLobbyWorld(player.getWorld())) {
            equipLobbyHotbar(player);
            player.showTitle(Title.title(
                    AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT"),
                    AMPERSAND.deserialize("&7Welcome! Use &bCompass &7or &6NPCs &7to play &8· &e/rate ★"),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2200), Duration.ofMillis(500))
            ));
        } else {
            stripLobbyItemsIfOutsideLobby(player);
            if (isInsideModeSkyLobby(player.getLocation())) {
                equipModeLobbyHotbar(player);
            }
        }
        sendQuickActionChatBar(player);
    }

    public void stripLobbyItemsIfOutsideLobby(Player player) {
        if (!player.isOnline() || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        boolean inHome = isLobbyWorld(player.getWorld());
        boolean inModeSky = !inHome && isInsideModeSkyLobby(player.getLocation());
        if (inHome) {
            return;
        }
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item == null) continue;
            boolean isModeTemp = isModeLobbyItem(item);
            if (getLobbyAction(item) != null && (!inModeSky || !isModeTemp)) {
                inv.setItem(i, null);
            }
        }
        ItemStack offhand = inv.getItemInOffHand();
        if (offhand != null && getLobbyAction(offhand) != null && (!inModeSky || !isModeLobbyItem(offhand))) {
            inv.setItemInOffHand(null);
        }
    }

    public void stripModeLobbyItems(Player player) {
        if (!player.isOnline() || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isModeLobbyItem(inv.getItem(i))) {
                inv.setItem(i, null);
            }
        }
        if (isModeLobbyItem(inv.getItemInOffHand())) {
            inv.setItemInOffHand(null);
        }
    }

    public boolean hasModeLobbyItem(Player player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isModeLobbyItem(inv.getItem(i))) {
                return true;
            }
        }
        return isModeLobbyItem(inv.getItemInOffHand());
    }

    public boolean isModeLobbyItem(ItemStack stack) {
        return stack != null && !stack.getType().isAir() && stack.hasItemMeta()
                && stack.getItemMeta().getPersistentDataContainer().has(modeLobbyItemKey, PersistentDataType.BYTE);
    }

    public boolean isInsideModeSkyLobby(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return false;
        }
        String w = loc.getWorld().getName();
        double x = Math.abs(loc.getX());
        double z = Math.abs(loc.getZ());
        double y = loc.getY();
        return switch (w) {
            case "bedwars_arena1" -> y >= 117.0 && x <= 28.0 && z <= 28.0;
            case "skywars_arena1" -> y >= 98.0 && x <= 28.0 && z <= 28.0;
            case "duels_arena1" -> y >= 81.0 && x <= 28.0 && z <= 28.0;
            case "pvp_mace" -> y >= 92.0 && x <= 26.0 && z <= 26.0;
            case "pvp_spear" -> y >= 94.0 && x <= 26.0 && z <= 26.0;
            case "pvp_elytra" -> y >= 102.0 && x <= 26.0 && z <= 26.0;
            case "cyber_survival" -> y >= 145.0 && x <= 28.0 && z <= 28.0;
            case "elemental_smp", "god_smp", "horror_smp", "unstable_smp" -> y >= 188.0 && x <= 40.0 && z <= 40.0;
            default -> false;
        };
    }

    public void equipModeLobbyHotbar(Player player) {
        if (!player.isOnline() || isLobbyWorld(player.getWorld())
                || player.getGameMode() == GameMode.CREATIVE
                || !isInsideModeSkyLobby(player.getLocation())) {
            return;
        }
        String w = player.getWorld().getName();
        var inv = player.getInventory();
        boolean ffaSkyDeck = "pvp_mace".equals(w) || "pvp_spear".equals(w) || "pvp_elytra".equals(w);

        if (ffaSkyDeck) {
            if (isModeLobbyItem(inv.getItem(0)) && isModeLobbyItem(inv.getItem(4)) && isModeLobbyItem(inv.getItem(8))) {
                return;
            }
            inv.clear();
            inv.setArmorContents(new ItemStack[4]);
            inv.setItemInOffHand(null);
            inv.setItem(0, makeModeLobbyItem(Material.COMPASS, "mode_selector",
                    "&b&lGAME SELECTOR &8(&7Switch Mode&8)",
                    List.of("&7Browse all 11 CyberCraft gamemodes", "&a&lRIGHT-CLICK TO OPEN"), true));
            inv.setItem(2, makeModeLobbyItem(Material.ENDER_EYE, "mode_quick_menu",
                    "&a&lPLAY / 1v1 QUEUE &8(&7Mode Menu&8)",
                    List.of("&7Open instant 1v1 duel queue & kit info for &f" + w, "&e&lRIGHT-CLICK TO OPEN"), true));
            inv.setItem(4, makeModeLobbyItem(Material.AMETHYST_SHARD, "mode_crate",
                    "&6&lMODE CRATE ★ &8(&7Roulette&8)",
                    List.of("&7Spin the Mode Crate Roulette", "&7for bonus Coins & XP!"), true));
            inv.setItem(6, makeModeLobbyItem(Material.FEATHER, "cyber_wings",
                    "&d&lCYBER WINGS &8(&7Sky Deck Boost&8)",
                    List.of("&7Right-click to soar across this Sky Citadel!"), false));
            inv.setItem(8, makeModeLobbyItem(Material.RED_BED, "goto_lobby",
                    "&c&l◀ HOME LOBBY &8(&7Right-Click&8)",
                    List.of("&7Teleport safely back to Main Cyber-Lobby (/lobby)"), false));
            return;
        }

        boolean minigameDeck = "bedwars_arena1".equals(w) || "skywars_arena1".equals(w) || "duels_arena1".equals(w);
        // Minigames, Survival & SMP Sky Citadels: ONLY fill empty slots so plugin Team/Kit Selectors & Player Gear/Relics are NEVER wiped!
        if (!hasModeAction(player, "mode_selector")) {
            placeInFirstEmpty(inv, makeModeLobbyItem(Material.COMPASS, "mode_selector",
                    "&b&lGAME SELECTOR &8(&7Temporary Lobby Item&8)",
                    List.of("&7Switch gamemode (/menu)", "&8Auto-removes when match/wilderness starts!"), true),
                    minigameDeck ? new int[]{0, 4, 6, 7, 5, 3, 2, 1} : new int[]{4, 6, 7, 5, 3, 2, 1, 0});
        }
        if (minigameDeck && !hasModeAction(player, "mode_quick_menu")) {
            placeInFirstEmpty(inv, makeModeLobbyItem(Material.ENDER_EYE, "mode_quick_menu",
                    "&a&lPLAY / QUEUE &8(&7Mode Menu&8)",
                    List.of("&7Open instant queue, stats & kits for &f" + w), true),
                    new int[]{2, 1, 3, 5, 4, 6, 7, 0});
        }
        if (minigameDeck && !hasModeAction(player, "mode_crate")) {
            placeInFirstEmpty(inv, makeModeLobbyItem(Material.AMETHYST_SHARD, "mode_crate",
                    "&6&lMODE CRATE ★ &8(&7Roulette&8)",
                    List.of("&7Spin the Mode Crate Roulette for Coins & XP!"), true),
                    new int[]{4, 5, 3, 6, 2, 7, 1, 0});
        }
        if (!hasModeAction(player, "cyber_wings")) {
            placeInFirstEmpty(inv, makeModeLobbyItem(Material.FEATHER, "cyber_wings",
                    "&d&lCYBER WINGS &8(&7Sky Citadel Boost&8)",
                    List.of("&7Fly around this spawn sanctuary!", "&8Auto-removes on exit!"), false),
                    new int[]{6, 5, 7, 3, 4, 2, 1, 0});
        }
        if (!hasModeAction(player, "goto_lobby")) {
            placeInFirstEmpty(inv, makeModeLobbyItem(Material.RED_BED, "goto_lobby",
                    "&c&l◀ HOME LOBBY &8(&7Right-Click&8)",
                    List.of("&7Return safely to Main Cyber-Lobby (/lobby)", "&8Auto-removes on exit!"), false),
                    minigameDeck ? new int[]{8, 7, 6, 5, 4, 3, 2, 1} : new int[]{7, 6, 5, 4, 3, 2, 1, 0});
        }
    }

    private boolean hasModeAction(Player player, String action) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (isModeLobbyItem(item) && action.equals(getLobbyAction(item))) {
                return true;
            }
        }
        return false;
    }

    private void placeInFirstEmpty(org.bukkit.inventory.PlayerInventory inv, ItemStack item, int[] preferredSlots) {
        for (int s : preferredSlots) {
            ItemStack cur = inv.getItem(s);
            if (cur == null || cur.getType().isAir()) {
                inv.setItem(s, item);
                return;
            }
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        activeParkour.remove(player.getUniqueId());
        if (isLobbyWorld(player.getWorld())) {
            stripModeLobbyItems(player);
            Bukkit.getScheduler().runTaskLater(plugin, () -> equipLobbyHotbar(player), 4L);
        } else {
            stripModeLobbyItems(player);
            stripLobbyItemsIfOutsideLobby(player);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                stripLobbyItemsIfOutsideLobby(player);
                if (isInsideModeSkyLobby(player.getLocation())) {
                    equipModeLobbyHotbar(player);
                }
            }, 4L);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null || event.getTo().getWorld() == null) {
            return;
        }
        Player player = event.getPlayer();
        if (!isLobbyWorld(event.getTo().getWorld())) {
            activeParkour.remove(player.getUniqueId());
            if (!isInsideModeSkyLobby(event.getTo())) {
                stripModeLobbyItems(player);
            }
            stripLobbyItemsIfOutsideLobby(player);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!isInsideModeSkyLobby(player.getLocation())) {
                    stripModeLobbyItems(player);
                } else {
                    equipModeLobbyHotbar(player);
                }
                stripLobbyItemsIfOutsideLobby(player);
            }, 3L);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (isLobbyWorld(player.getWorld())) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> equipLobbyHotbar(player), 4L);
        } else {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                stripLobbyItemsIfOutsideLobby(player);
                if (isInsideModeSkyLobby(player.getLocation())) {
                    equipModeLobbyHotbar(player);
                } else {
                    stripModeLobbyItems(player);
                }
            }, 4L);
        }
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        Player p = event.getPlayer();
        activeParkour.remove(p.getUniqueId());
        stripModeLobbyItems(p);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFallInLobby(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                && event.getEntity() instanceof Player player
                && isLobbyWorld(player.getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onLobbyMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!isLobbyWorld(player.getWorld())) {
            return;
        }
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        if (to.getY() < 42.0) {
            activeParkour.remove(player.getUniqueId());
            Location spawn = getLobbySpawn();
            if (spawn != null) {
                player.teleport(spawn);
                player.setFallDistance(0f);
                player.sendMessage(AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &7Returned safely to the Spawn Plaza!"));
            }
            return;
        }
        Location from = event.getFrom();
        if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY() && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        int bx = to.getBlockX();
        int by = to.getBlockY();
        int bz = to.getBlockZ();

        // Parkour Starts & Finishes (Plaza & East Coliseum)
        if (bx == 11 && bz == 8 && (by == 66 || by == 65)) {
            startParkour(player, "Plaza");
            return;
        }
        if (bx == 55 && bz == 8 && (by == 67 || by == 66)) {
            startParkour(player, "Coliseum");
            return;
        }
        if (bx == 19 && bz == 16 && (by == 70 || by == 69)) {
            finishParkour(player, "Plaza");
            return;
        }
        if (bx == 66 && bz == 7 && (by == 73 || by == 72)) {
            finishParkour(player, "Coliseum");
            return;
        }

        if (by < 65 || by > 71) {
            return;
        }
        // Emerald Sky Launch Pads at (0,16), (15,0), (-15,0), (0,-34)
        if (by == 65 && ((bx == 0 && (bz == 16 || bz == -34)) || (bz == 0 && (bx == 15 || bx == -15)))) {
            triggerPortalCooldown(player, () -> {
                Vector boost = player.getLocation().getDirection().setY(0);
                if (boost.lengthSquared() < 0.01) boost = new Vector(0, 0, -1);
                boost.normalize().multiply(1.45).setY(1.15);
                player.setVelocity(boost);
                player.playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1.1f, 1.2f);
                player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 0.5, 0), 20, 0.35, 0.35, 0.35, 0.08);
            });
            return;
        }
        if (Math.abs(bx) <= 2 && bz == -23) {
            triggerPortalCooldown(player, () -> openDeluxeMenu(player, "gameselector", "cybermenu selector"));
        } else if (Math.abs(bx) <= 2 && bz == 23) {
            triggerPortalCooldown(player, () -> openDeluxeMenu(player, "gameselector", "cybermenu selector"));
        } else if (bx == 23 && Math.abs(bz) <= 2) {
            triggerPortalCooldown(player, () ->
                    player.performCommand("cyberwarp elemental_smp"));
        } else if (bx == -23 && Math.abs(bz) <= 2) {
            triggerPortalCooldown(player, () ->
                    player.performCommand("cyberwarp cyber_survival"));
        } else if (Math.abs(bx + 28) <= 2 && bz == -42) {
            triggerPortalCooldown(player, () ->
                    player.performCommand("cyberwarp god_smp"));
        } else if (Math.abs(bx - 28) <= 2 && bz == -42) {
            triggerPortalCooldown(player, () ->
                    player.performCommand("cyberwarp unstable_smp"));
        } else if (Math.abs(bx + 28) <= 2 && bz == 42) {
            triggerPortalCooldown(player, () ->
                    player.performCommand("cyberwarp horror_smp"));
        }
    }

    private void triggerPortalCooldown(Player player, Runnable action) {
        long now = System.currentTimeMillis();
        Long last = portalCooldowns.get(player.getUniqueId());
        if (last != null && now - last < 3000L) {
            return;
        }
        portalCooldowns.put(player.getUniqueId(), now);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.3f);
        action.run();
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
        ItemStack item = player.getInventory().getItemInMainHand();
        String lobbyAction = getLobbyAction(item);
        if (lobbyAction == null) {
            return;
        }
        event.setCancelled(true);
        handleItemAction(player, lobbyAction, player.isSneaking());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getView().getTopInventory().getHolder() instanceof LobbyGuiHolder holder) {
            event.setCancelled(true);
            if (event.getClickedInventory() != null
                    && event.getClickedInventory().equals(event.getView().getTopInventory())) {
                handleGuiClick(player, holder, event.getRawSlot());
            }
            return;
        }
        if (isLobbyWorld(player.getWorld()) && player.getGameMode() != GameMode.CREATIVE) {
            if (getLobbyAction(event.getCurrentItem()) != null || getLobbyAction(event.getCursor()) != null) {
                event.setCancelled(true);
            }
        } else if (player.getGameMode() != GameMode.CREATIVE
                && (isModeLobbyItem(event.getCurrentItem()) || isModeLobbyItem(event.getCursor()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        ItemStack dropped = event.getItemDrop().getItemStack();
        if (player.getGameMode() != GameMode.CREATIVE
                && (isModeLobbyItem(dropped) || (isLobbyWorld(player.getWorld()) && getLobbyAction(dropped) != null))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.CREATIVE
                && (isModeLobbyItem(event.getMainHandItem()) || isModeLobbyItem(event.getOffHandItem())
                || (isLobbyWorld(player.getWorld()) && (getLobbyAction(event.getMainHandItem()) != null
                || getLobbyAction(event.getOffHandItem()) != null)))) {
            event.setCancelled(true);
        }
    }

    private void openDeluxeMenu(Player player, String menuId, String fallbackCommand) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            if (Bukkit.getPluginManager().isPluginEnabled("DeluxeMenus")) {
                if (Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "dm open " + menuId + " " + player.getName())) {
                    return;
                }
            }
            if (fallbackCommand != null && !fallbackCommand.isBlank()) {
                player.performCommand(fallbackCommand);
            }
        });
    }

    private void handleItemAction(Player player, String action, boolean sneaking) {
        switch (action) {
            case "game_selector", "mode_selector" -> openDeluxeMenu(player, "gameselector", "cybermenu selector");
            case "mode_quick_menu" -> {
                String w = player.getWorld().getName();
                String sub = switch (w) {
                    case "bedwars_arena1" -> "bedwars";
                    case "skywars_arena1" -> "skywars";
                    case "duels_arena1" -> "duels";
                    case "pvp_mace" -> "mace";
                    case "pvp_spear" -> "spear";
                    case "pvp_elytra" -> "elytra";
                    default -> "selector";
                };
                player.performCommand("cybermenu " + sub);
            }
            case "mode_crate" -> {
                if (modeMenuManager != null) {
                    modeMenuManager.openCrateMenu(player, player.getWorld().getName());
                } else {
                    player.performCommand("cybermenu crate");
                }
            }
            case "elemental_warp" ->
                    player.performCommand("cyberwarp elemental_smp");
            case "horror_warp" ->
                    player.performCommand("cyberwarp horror_smp");
            case "cyber_wings" -> {
                if (activeParkour.remove(player.getUniqueId()) != null) {
                    player.sendMessage(AMPERSAND.deserialize("&c&lPARKOUR &8» &7Cyber Wings cancelled your timed parkour run!"));
                }
                activateCyberWings(player);
            }
            case "goto_lobby" -> teleportToLobby(player);
            case "rate_server" -> openRateGui(player);
            case "staff_hub" -> openStaffGui(player);
            case "profile_ranks" -> openDeluxeMenu(player, sneaking ? "rankshop" : "profile", sneaking ? "ranks" : "profile");
            default -> { }
        }
    }

    private void activateCyberWings(Player player) {
        long now = System.currentTimeMillis();
        Long last = boostCooldowns.get(player.getUniqueId());
        if (last != null && now - last < 2500L) {
            return;
        }
        boostCooldowns.put(player.getUniqueId(), now);
        Vector vel = player.getLocation().getDirection().normalize().multiply(1.25);
        vel.setY(Math.max(vel.getY() + 0.55, 0.85));
        player.setVelocity(vel);
        player.playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.9f, 1.25f);
        player.getWorld().spawnParticle(Particle.DUST, player.getLocation().add(0, 0.4, 0), 18, 0.4, 0.2, 0.4,
                new Particle.DustOptions(Color.fromRGB(0, 255, 255), 1.3f));
        player.getWorld().spawnParticle(Particle.DUST, player.getLocation().add(0, 0.4, 0), 14, 0.4, 0.2, 0.4,
                new Particle.DustOptions(Color.fromRGB(255, 0, 255), 1.3f));
    }

    public void teleportToLobby(Player player) {
        if (isCombatTagged(player)) {
            player.sendMessage(AMPERSAND.deserialize("&c&lCOMBAT TAG &8» &7You cannot teleport to Lobby during PvP combat!"));
            return;
        }
        Location spawn = getLobbySpawn();
        if (spawn == null) {
            return;
        }
        player.teleport(spawn);
        player.setFallDistance(0f);
        player.playSound(spawn, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.2f);
        spawn.getWorld().spawnParticle(Particle.END_ROD, spawn.clone().add(0, 1.0, 0), 20, 0.5, 0.6, 0.5, 0.05);
        player.sendMessage(AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &aTeleported to &bCyber-Lobby&a!"));
        Bukkit.getScheduler().runTaskLater(plugin, () -> equipLobbyHotbar(player), 4L);
    }

    private boolean isCombatTagged(Player player) {
        NamespacedKey key = NamespacedKey.fromString("cyberelementalsmp:combat_tag_until");
        if (key == null) {
            return false;
        }
        Long until = player.getPersistentDataContainer().get(key, PersistentDataType.LONG);
        return until != null && until > System.currentTimeMillis();
    }

    public void openRateGui(Player player) {
        LobbyGuiHolder holder = new LobbyGuiHolder(GuiType.RATE);
        Inventory inv = Bukkit.createInventory(holder, 27, AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &eRate Server ★"));
        holder.setInventory(inv);
        fillBorder(inv);

        Integer existing = ratings.get(player.getUniqueId());
        inv.setItem(4, makeMenuItem(Material.BOOK, "&b&lSERVER RATING STATS", List.of(
                "&7Community Average &8» &e" + formatAverageRating(),
                "&7Your Current Rating &8» " + (existing == null ? "&7Not rated yet" : "&e" + existing + " ★"),
                "",
                "&7Click a star tier below to vote!"
        ), false));

        inv.setItem(11, makeMenuItem(Material.RED_STAINED_GLASS_PANE, "&c★ 1 STAR &8— &7Needs Work",
                List.of("&7Click to rate &c1 ★", "&8Feedback helps us improve!"), existing != null && existing == 1));
        inv.setItem(12, makeMenuItem(Material.ORANGE_STAINED_GLASS_PANE, "&6★★ 2 STARS &8— &7Fair",
                List.of("&7Click to rate &62 ★"), existing != null && existing == 2));
        inv.setItem(13, makeMenuItem(Material.YELLOW_STAINED_GLASS_PANE, "&e★★★ 3 STARS &8— &7Good",
                List.of("&7Click to rate &e3 ★"), existing != null && existing == 3));
        inv.setItem(14, makeMenuItem(Material.LIME_STAINED_GLASS_PANE, "&a★★★★ 4 STARS &8— &7Awesome",
                List.of("&7Click to rate &a4 ★"), existing != null && existing == 4));
        inv.setItem(15, makeMenuItem(Material.NETHER_STAR, "&d★★★★★ 5 STARS &8— &bCyber Legend!",
                List.of("&7Click to rate &e5 ★&7!", "&aShow your support for CyberCraft!"), true));

        inv.setItem(22, makeMenuItem(Material.BARRIER, "&c&lCLOSE", List.of("&7Close menu"), false));
        player.openInventory(inv);
    }

    public void openStaffGui(Player player) {
        LobbyGuiHolder holder = new LobbyGuiHolder(GuiType.STAFF);
        boolean isStaff = player.hasPermission("cybercraft.staff");
        Inventory inv = Bukkit.createInventory(holder, isStaff ? 36 : 27,
                AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &cStaff & Server Hub"));
        holder.setInventory(inv);
        fillBorder(inv);

        List<Player> onlineStaff = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.hasPermission("cybercraft.staff")) {
                onlineStaff.add(p);
            }
        }

        if (onlineStaff.isEmpty()) {
            inv.setItem(13, makeMenuItem(Material.GRAY_DYE, "&7&lNO STAFF ONLINE",
                    List.of("&7Need help right now?", "&7Join &bdiscord.gg/cybercraft &7for 24/7 support!"), false));
        } else {
            int[] slots = {10, 11, 12, 13, 14, 15, 16};
            for (int i = 0; i < Math.min(onlineStaff.size(), slots.length); i++) {
                Player st = onlineStaff.get(i);
                ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta meta = (SkullMeta) head.getItemMeta();
                meta.setOwningPlayer(st);
                String role = st.isOp() || st.hasPermission("group.owner") ? "&4&lOWNER"
                        : st.hasPermission("group.admin") ? "&c&lADMIN"
                        : st.hasPermission("group.mod") ? "&6&lMOD" : "&e&lHELPER";
                meta.displayName(AMPERSAND.deserialize(role + " &f" + st.getName()));
                meta.lore(List.of(
                        AMPERSAND.deserialize("&7Status &8» &aOnline"),
                        AMPERSAND.deserialize("&7World &8» &b" + st.getWorld().getName())
                ));
                head.setItemMeta(meta);
                inv.setItem(slots[i], head);
            }
        }

        inv.setItem(19, makeMenuItem(Material.NETHER_STAR, "&b&lGO TO LOBBY",
                List.of("&7Return to Cyber-Lobby Spawn"), true));
        inv.setItem(22, makeMenuItem(Material.BOOK, "&e&lSERVER INFO & RULES",
                List.of("&7Open /info & full network rules"), false));
        inv.setItem(25, makeMenuItem(Material.AMETHYST_SHARD, "&d&lRATE CYBERCRAFT ★",
                List.of("&7Current Score &8» &e" + formatAverageRating()), false));

        if (isStaff) {
            inv.setItem(28, makeMenuItem(Material.ENDER_EYE, "&b&lTOGGLE VANISH",
                    List.of("&7Execute /vanish for silent moderation"), false));
            inv.setItem(30, makeMenuItem(Material.GRASS_BLOCK, "&a&lTOGGLE CREATIVE",
                    List.of("&7Switch between Creative & Survival"), false));
            inv.setItem(31, makeMenuItem(Material.SPECTRAL_ARROW, "&e&lSPECTATOR MODE",
                    List.of("&7Enter Spectator mode quickly"), false));
            inv.setItem(32, makeMenuItem(Material.BEACON, "&6&lSTART CONVERGENCE EVENT",
                    List.of("&7Launch an Elemental Convergence event in Elemental SMP!"), true));
            inv.setItem(34, makeMenuItem(Material.REDSTONE, "&c&lCHECK TPS & HEALTH",
                    List.of("&7Run /spark tps"), false));
        }

        player.openInventory(inv);
    }

    private void handleGuiClick(Player player, LobbyGuiHolder holder, int slot) {
        if (holder.getType() == GuiType.RATE) {
            if (slot == 22) {
                player.closeInventory();
                return;
            }
            int stars = switch (slot) {
                case 11 -> 1;
                case 12 -> 2;
                case 13 -> 3;
                case 14 -> 4;
                case 15 -> 5;
                default -> -1;
            };
            if (stars == -1) {
                return;
            }
            boolean firstFive = stars == 5 && !Integer.valueOf(5).equals(ratings.get(player.getUniqueId()));
            ratings.put(player.getUniqueId(), stars);
            saveRatings();
            player.closeInventory();
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
            player.sendMessage(AMPERSAND.deserialize(
                    "&b&lCYBER&d&lCRAFT &8» &aThank you for rating us &e" + stars + " ★&a! &8(" + formatAverageRating() + ")"));
            if (firstFive) {
                player.getWorld().spawnParticle(Particle.FIREWORK, player.getLocation().add(0, 1.5, 0), 25, 0.5, 0.5, 0.5, 0.1);
                Bukkit.broadcast(AMPERSAND.deserialize(
                        "&d&l★ &f" + player.getName() + " &7rated &b&lCYBER&d&lCRAFT &e★★★★★ (5/5)&7! Vote with &b/rate"));
            }
            if (isLobbyWorld(player.getWorld())) {
                equipLobbyHotbar(player);
            }
        } else if (holder.getType() == GuiType.STAFF) {
            switch (slot) {
                case 19 -> {
                    player.closeInventory();
                    teleportToLobby(player);
                }
                case 22 -> {
                    player.closeInventory();
                    openDeluxeMenu(player, "serverinfo", "info");
                }
                case 25 -> openRateGui(player);
                case 28 -> {
                    if (player.hasPermission("cybercraft.staff")) {
                        player.closeInventory();
                        Bukkit.getScheduler().runTask(plugin, () -> player.performCommand("vanish"));
                    }
                }
                case 30 -> {
                    if (player.hasPermission("cybercraft.staff")) {
                        player.closeInventory();
                        player.setGameMode(player.getGameMode() == GameMode.CREATIVE ? GameMode.SURVIVAL : GameMode.CREATIVE);
                        player.sendMessage(AMPERSAND.deserialize("&b&lSTAFF &8» &aGamemode set to &f" + player.getGameMode()));
                    }
                }
                case 31 -> {
                    if (player.hasPermission("cybercraft.staff")) {
                        player.closeInventory();
                        player.setGameMode(GameMode.SPECTATOR);
                    }
                }
                case 32 -> {
                    if (player.hasPermission("cybercraft.staff")) {
                        player.closeInventory();
                        Bukkit.getScheduler().runTask(plugin, () -> player.performCommand("element event start convergence"));
                    }
                }
                case 34 -> {
                    if (player.hasPermission("cybercraft.staff")) {
                        player.closeInventory();
                        Bukkit.getScheduler().runTask(plugin, () -> player.performCommand("spark tps"));
                    }
                }
                default -> { }
            }
        }
    }

    private void sendQuickActionChatBar(Player player) {
        Component msg = AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» ")
                .append(AMPERSAND.deserialize("&b[&lMENU&b] ")
                        .clickEvent(ClickEvent.runCommand("/menu"))
                        .hoverEvent(HoverEvent.showText(AMPERSAND.deserialize("&7Open Game Selector"))))
                .append(AMPERSAND.deserialize("&a[&lLOBBY&a] ")
                        .clickEvent(ClickEvent.runCommand("/lobby"))
                        .hoverEvent(HoverEvent.showText(AMPERSAND.deserialize("&7Return to Cyber-Lobby"))))
                .append(AMPERSAND.deserialize("&e[&lRATE ★&e] ")
                        .clickEvent(ClickEvent.runCommand("/rate"))
                        .hoverEvent(HoverEvent.showText(AMPERSAND.deserialize("&7Rate the Server 1-5 Stars"))))
                .append(AMPERSAND.deserialize("&c[&lSTAFF&c]")
                        .clickEvent(ClickEvent.runCommand("/staff"))
                        .hoverEvent(HoverEvent.showText(AMPERSAND.deserialize("&7Online Staff & Info"))));
        player.sendMessage(msg);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only. Community rating: " + formatAverageRating());
            return true;
        }
        String name = command.getName().toLowerCase();
        switch (name) {
            case "lobby" -> teleportToLobby(player);
            case "rate" -> openRateGui(player);
            case "staff" -> openStaffGui(player);
            case "lobbyitems" -> {
                if (isLobbyWorld(player.getWorld())) {
                    equipLobbyHotbar(player);
                    player.sendMessage(AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &aLobby hotbar refreshed!"));
                } else if (isInsideModeSkyLobby(player.getLocation())) {
                    equipModeLobbyHotbar(player);
                    player.sendMessage(AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &aMode Sky Lobby items refreshed!"));
                } else {
                    player.sendMessage(AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &7Use &b/lobby &7to return to Cyber-Lobby!"));
                }
            }
            default -> { }
        }
        return true;
    }

    private void startParkour(Player player, String course) {
        long now = System.currentTimeMillis();
        ParkourRun existing = activeParkour.get(player.getUniqueId());
        if (existing != null && course.equals(existing.course()) && now - existing.startedMs() < 1500L) {
            return;
        }
        activeParkour.put(player.getUniqueId(), new ParkourRun(course, now));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.9f, 1.4f);
        player.sendMessage(AMPERSAND.deserialize("&e&l🏃 PARKOUR &8» &aStarted &f" + course + " Course&a! Reach the Emerald Plate without Cyber Wings!"));
    }

    private void finishParkour(Player player, String course) {
        ParkourRun run = activeParkour.get(player.getUniqueId());
        if (run == null || !course.equals(run.course())) {
            return;
        }
        activeParkour.remove(player.getUniqueId());
        long now = System.currentTimeMillis();
        long elapsedMs = Math.max(100L, now - run.startedMs());
        String pbKey = course + ":" + player.getUniqueId();
        Long prevBest = parkourBestMs.get(pbKey);
        boolean isNewBest = prevBest == null || elapsedMs < prevBest;
        if (isNewBest) {
            parkourBestMs.put(pbKey, elapsedMs);
            saveParkourBests();
        }
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.35f);
        player.getWorld().spawnParticle(Particle.FIREWORK, player.getLocation().add(0, 1.2, 0), 28, 0.5, 0.5, 0.5, 0.08);
        String formatted = formatParkourTime(elapsedMs);
        String pbNote = isNewBest ? " &d&l(NEW PERSONAL BEST!)" : " &8(&7PB: " + formatParkourTime(prevBest) + "&8)";
        player.sendMessage(AMPERSAND.deserialize("&a&l★ PARKOUR COMPLETE &8» &f" + course + " &7in &e" + formatted + pbNote));
        long lastReward = parkourRewardCooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (now - lastReward >= 600_000L) {
            parkourRewardCooldowns.put(player.getUniqueId(), now);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "eco give " + player.getName() + " 500");
            player.giveExp(75);
            player.sendMessage(AMPERSAND.deserialize("&e&lREWARD &8» &a+$500 Coins &f+ &b+75 XP!"));
        }
    }

    public void tickParkourAndActionBars() {
        long now = System.currentTimeMillis();
        long hintPhase = (now / 4500L) % 3;
        for (Player player : Bukkit.getOnlinePlayers()) {
            ParkourRun run = activeParkour.get(player.getUniqueId());
            if (run != null) {
                if (!isLobbyWorld(player.getWorld())) {
                    activeParkour.remove(player.getUniqueId());
                    continue;
                }
                long elapsed = now - run.startedMs();
                Long pb = parkourBestMs.get(run.course() + ":" + player.getUniqueId());
                String bar = "&e&l🏃 " + run.course().toUpperCase() + " PARKOUR &8» &b" + formatParkourTime(elapsed)
                        + (pb != null ? " &8(&7PB: " + formatParkourTime(pb) + "&8)" : "");
                player.sendActionBar(AMPERSAND.deserialize(bar));
                continue;
            }
            if (isLobbyWorld(player.getWorld())) {
                String hint = switch ((int) hintPhase) {
                    case 0 -> "&b&lCYBER&d&lCRAFT &8• &f11 Gamemodes &8• &eClick NPCs or &b/menu &fto Play!";
                    case 1 -> "&a&l★ NEW ★ &fTimed Parkour in &eEast Plaza & Coliseum &8• &a+$500 Coins!";
                    default -> "&6&lDAILY MODE CRATES &8• &fHuge Sky Citadels &7in Every Game &8• &e/rate ★";
                };
                player.sendActionBar(AMPERSAND.deserialize(hint));
            }
        }
    }

    private String formatParkourTime(long ms) {
        long tenths = (ms / 100L) % 10L;
        long totalSec = ms / 1000L;
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        return String.format("%02d:%02d.%d", mins, secs, tenths);
    }

    private String formatAverageRating() {
        if (ratings.isEmpty()) {
            return "No votes yet";
        }
        double sum = 0.0;
        for (int r : ratings.values()) {
            sum += r;
        }
        double avg = sum / ratings.size();
        return String.format("%.1f/5.0 (%d votes)", avg, ratings.size());
    }

    private String getLobbyAction(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return null;
        }
        return stack.getItemMeta().getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);
    }

    private ItemStack makeLobbyItem(Material mat, String action, String name, List<String> loreLines, boolean glow) {
        ItemStack stack = makeMenuItem(mat, name, loreLines, glow);
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, action);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack makeModeLobbyItem(Material mat, String action, String name, List<String> loreLines, boolean glow) {
        ItemStack stack = makeLobbyItem(mat, action, name, loreLines, glow);
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(modeLobbyItemKey, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack makePlayerHeadItem(Player player) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        meta.setOwningPlayer(player);
        meta.displayName(AMPERSAND.deserialize("&d&lPROFILE & RANKS &8(&7Click&8)"));
        meta.lore(List.of(
                AMPERSAND.deserialize("&7Left-Click &8» &fView stats & balance &8(/profile)"),
                AMPERSAND.deserialize("&7Shift-Click &8» &dBrowse Ranks & Perks &8(/ranks)")
        ));
        meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, "profile_ranks");
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack makeMenuItem(Material mat, String name, List<String> loreLines, boolean glow) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(AMPERSAND.deserialize(name));
        if (!loreLines.isEmpty()) {
            List<Component> lore = new ArrayList<>(loreLines.size());
            for (String line : loreLines) {
                lore.add(AMPERSAND.deserialize(line));
            }
            meta.lore(lore);
        }
        if (glow) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }

    private void fillBorder(Inventory inv) {
        ItemStack pane = makeMenuItem(Material.BLACK_STAINED_GLASS_PANE, " ", List.of(), false);
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
        }
    }

    private void loadRatings() {
        ratings.clear();
        if (!ratingsFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(ratingsFile);
        ConfigurationSection sec = yaml.getConfigurationSection("ratings");
        if (sec == null) {
            return;
        }
        for (String key : sec.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                int val = Math.max(1, Math.min(5, sec.getInt(key)));
                ratings.put(id, val);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    private void saveRatings() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Integer> entry : ratings.entrySet()) {
            yaml.set("ratings." + entry.getKey(), entry.getValue());
        }
        try {
            yaml.save(ratingsFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save ratings.yml: " + ex.getMessage());
        }
    }

    private void loadParkourBests() {
        parkourBestMs.clear();
        if (!parkourFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(parkourFile);
        ConfigurationSection sec = yaml.getConfigurationSection("best");
        if (sec == null) {
            return;
        }
        for (String course : sec.getKeys(false)) {
            ConfigurationSection cSec = sec.getConfigurationSection(course);
            if (cSec == null) continue;
            for (String uuid : cSec.getKeys(false)) {
                long ms = cSec.getLong(uuid, -1L);
                if (ms > 0) {
                    parkourBestMs.put(course + ":" + uuid, ms);
                }
            }
        }
    }

    private void saveParkourBests() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, Long> entry : parkourBestMs.entrySet()) {
            String[] parts = entry.getKey().split(":", 2);
            if (parts.length == 2) {
                yaml.set("best." + parts[0] + "." + parts[1], entry.getValue());
            }
        }
        try {
            yaml.save(parkourFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save parkour.yml: " + ex.getMessage());
        }
    }
}
