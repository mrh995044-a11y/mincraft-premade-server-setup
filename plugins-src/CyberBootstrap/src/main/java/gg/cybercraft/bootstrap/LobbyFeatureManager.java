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
    private final File ratingsFile;
    private final Map<UUID, Integer> ratings = new ConcurrentHashMap<>();
    private final Map<UUID, Long> boostCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> portalCooldowns = new ConcurrentHashMap<>();
    private FallbackAuthManager fallbackAuthManager;

    public LobbyFeatureManager(CyberBootstrapPlugin plugin) {
        this.plugin = plugin;
        this.actionKey = new NamespacedKey(plugin, "lobby_action");
        this.ratingsFile = new File(plugin.getDataFolder(), "ratings.yml");
        loadRatings();
    }

    public void setFallbackAuthManager(FallbackAuthManager fallbackAuthManager) {
        this.fallbackAuthManager = fallbackAuthManager;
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
        if (!isPlayerAuthenticated(player)) {
            player.showTitle(Title.title(
                    AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT"),
                    AMPERSAND.deserialize("&eRegister: &a/register <password>  &8|  &7Login: &a/login <password>"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(4500), Duration.ofMillis(400))
            ));
            waitForAuthThenWelcome(player, 0);
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> finishLobbyWelcome(player), 6L);
    }

    private void waitForAuthThenWelcome(Player player, int checks) {
        if (!player.isOnline() || checks >= 240) { // up to 120s
            return;
        }
        if (isPlayerAuthenticated(player)) {
            finishLobbyWelcome(player);
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> waitForAuthThenWelcome(player, checks + 1), 10L);
    }

    private void finishLobbyWelcome(Player player) {
        if (!player.isOnline()) {
            return;
        }
        // Clear AuthMe's 1200-tick limbo noDamageTicks immediately upon login so combat works right away.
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
        }
        sendQuickActionChatBar(player);
    }

    private boolean isPlayerAuthenticated(Player player) {
        if (fallbackAuthManager != null && fallbackAuthManager.isFallbackActive()) {
            return fallbackAuthManager.isAuthenticated(player);
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("AuthMe")) {
            return true;
        }
        try {
            Class<?> apiClass = Class.forName("fr.xephi.authme.api.v3.AuthMeApi");
            Object api = apiClass.getMethod("getInstance").invoke(null);
            Object res = apiClass.getMethod("isAuthenticated", Player.class).invoke(api, player);
            return Boolean.TRUE.equals(res);
        } catch (Throwable ignored) {
            return true;
        }
    }

    public void stripLobbyItemsIfOutsideLobby(Player player) {
        if (!player.isOnline() || isLobbyWorld(player.getWorld()) || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        var inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (getLobbyAction(item) != null) {
                inv.setItem(i, null);
            }
        }
        ItemStack offhand = inv.getItemInOffHand();
        if (getLobbyAction(offhand) != null) {
            inv.setItemInOffHand(null);
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (isLobbyWorld(player.getWorld())) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> equipLobbyHotbar(player), 4L);
        } else {
            stripLobbyItemsIfOutsideLobby(player);
            Bukkit.getScheduler().runTaskLater(plugin, () -> stripLobbyItemsIfOutsideLobby(player), 2L);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null || event.getTo().getWorld() == null) {
            return;
        }
        Player player = event.getPlayer();
        if (!isLobbyWorld(event.getTo().getWorld())) {
            stripLobbyItemsIfOutsideLobby(player);
            Bukkit.getScheduler().runTaskLater(plugin, () -> stripLobbyItemsIfOutsideLobby(player), 2L);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (isLobbyWorld(player.getWorld())) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> equipLobbyHotbar(player), 4L);
        } else {
            Bukkit.getScheduler().runTaskLater(plugin, () -> stripLobbyItemsIfOutsideLobby(player), 2L);
        }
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
            Location spawn = getLobbySpawn();
            if (spawn != null) {
                player.teleport(spawn);
                player.setFallDistance(0f);
                player.sendMessage(AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &7Returned safely to the Spawn Plaza!"));
            }
            return;
        }
        Location from = event.getFrom();
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        int bx = to.getBlockX();
        int by = to.getBlockY();
        int bz = to.getBlockZ();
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
            triggerPortalCooldown(player, () -> Bukkit.dispatchCommand(player, "menu"));
        } else if (Math.abs(bx) <= 2 && bz == 23) {
            triggerPortalCooldown(player, () -> Bukkit.dispatchCommand(player, "menu"));
        } else if (bx == 23 && Math.abs(bz) <= 2) {
            triggerPortalCooldown(player, () ->
                    Bukkit.dispatchCommand(player, "cyberwarp elemental_smp"));
        } else if (bx == -23 && Math.abs(bz) <= 2) {
            triggerPortalCooldown(player, () ->
                    Bukkit.dispatchCommand(player, "cyberwarp cyber_survival"));
        } else if (Math.abs(bx + 28) <= 2 && bz == -42) {
            triggerPortalCooldown(player, () ->
                    Bukkit.dispatchCommand(player, "cyberwarp god_smp"));
        } else if (Math.abs(bx - 28) <= 2 && bz == -42) {
            triggerPortalCooldown(player, () ->
                    Bukkit.dispatchCommand(player, "cyberwarp unstable_smp"));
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
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (isLobbyWorld(player.getWorld())
                && player.getGameMode() != GameMode.CREATIVE
                && getLobbyAction(event.getItemDrop().getItemStack()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (isLobbyWorld(player.getWorld()) && player.getGameMode() != GameMode.CREATIVE) {
            if (getLobbyAction(event.getMainHandItem()) != null || getLobbyAction(event.getOffHandItem()) != null) {
                event.setCancelled(true);
            }
        }
    }

    private void handleItemAction(Player player, String action, boolean sneaking) {
        switch (action) {
            case "game_selector" -> Bukkit.dispatchCommand(player, "menu");
            case "elemental_warp" ->
                    Bukkit.dispatchCommand(player, "cyberwarp elemental_smp");
            case "cyber_wings" -> activateCyberWings(player);
            case "goto_lobby" -> teleportToLobby(player);
            case "rate_server" -> openRateGui(player);
            case "staff_hub" -> openStaffGui(player);
            case "profile_ranks" -> Bukkit.dispatchCommand(player, sneaking ? "ranks" : "profile");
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
                    Bukkit.dispatchCommand(player, "info");
                }
                case 25 -> openRateGui(player);
                case 28 -> {
                    if (player.hasPermission("cybercraft.staff")) {
                        player.closeInventory();
                        Bukkit.dispatchCommand(player, "vanish");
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
                        Bukkit.dispatchCommand(player, "element event start convergence");
                    }
                }
                case 34 -> {
                    if (player.hasPermission("cybercraft.staff")) {
                        player.closeInventory();
                        Bukkit.dispatchCommand(player, "spark tps");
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
                } else {
                    player.sendMessage(AMPERSAND.deserialize("&b&lCYBER&d&lCRAFT &8» &7Use &b/lobby &7to return to Cyber-Lobby!"));
                }
            }
            default -> { }
        }
        return true;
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
}
