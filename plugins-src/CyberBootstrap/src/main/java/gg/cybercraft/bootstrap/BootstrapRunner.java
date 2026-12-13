package gg.cybercraft.bootstrap;

import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.Material;
import org.bukkit.command.ConsoleCommandSender;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public final class BootstrapRunner {

    private final CyberBootstrapPlugin plugin;
    private final ArenaBuilder arenaBuilder;
    private final DuelsSeeder duelsSeeder;
    private final MinigameSeeder minigameSeeder;

    public BootstrapRunner(CyberBootstrapPlugin plugin) {
        this.plugin = plugin;
        this.arenaBuilder = new ArenaBuilder(plugin);
        this.duelsSeeder = new DuelsSeeder(plugin);
        this.minigameSeeder = new MinigameSeeder(plugin);
    }

    public void start() {
        plugin.getLogger().info("========================================================");
        plugin.getLogger().info(" Starting CyberCraft automated first-boot setup...");
        plugin.getLogger().info("========================================================");

        phase1LobbyAndWorlds();
    }

    private record WorldSpec(String name, World.Environment env, boolean voidFlat, String generator) {}

    private static final List<WorldSpec> EXTRA_WORLDS = List.of(
            new WorldSpec("cyber_survival", World.Environment.NORMAL, false, null),
            new WorldSpec("cyber_survival_nether", World.Environment.NETHER, false, null),
            new WorldSpec("cyber_survival_the_end", World.Environment.THE_END, false, null),
            new WorldSpec("elemental_smp", World.Environment.NORMAL, false, null),
            new WorldSpec("elemental_smp_nether", World.Environment.NETHER, false, null),
            new WorldSpec("elemental_smp_the_end", World.Environment.THE_END, false, null),
            new WorldSpec("god_smp", World.Environment.NORMAL, false, null),
            new WorldSpec("god_smp_nether", World.Environment.NETHER, false, null),
            new WorldSpec("god_smp_the_end", World.Environment.THE_END, false, null),
            new WorldSpec("horror_smp", World.Environment.NORMAL, false, null),
            new WorldSpec("horror_smp_nether", World.Environment.NETHER, false, null),
            new WorldSpec("horror_smp_the_end", World.Environment.THE_END, false, null),
            new WorldSpec("unstable_smp", World.Environment.NORMAL, false, "CyberUnstableSMP:shattered"),
            new WorldSpec("unstable_great_sea", World.Environment.NORMAL, false, "CyberUnstableSMP:great_sea"),
            new WorldSpec("unstable_farlands", World.Environment.NORMAL, false, "CyberUnstableSMP:farlands"),
            new WorldSpec("unstable_underworld", World.Environment.NETHER, false, "CyberUnstableSMP:underworld"),
            new WorldSpec("bedwars_arena1", World.Environment.NORMAL, true, null),
            new WorldSpec("skywars_arena1", World.Environment.NORMAL, true, null),
            new WorldSpec("duels_arena1", World.Environment.NORMAL, true, null),
            new WorldSpec("pvp_mace", World.Environment.NORMAL, true, null),
            new WorldSpec("pvp_spear", World.Environment.NORMAL, true, null),
            new WorldSpec("pvp_elytra", World.Environment.NORMAL, true, null)
    );

    private List<ArenaBuilder.BlockOp> pendingLobbyOps = List.of();

    private void phase1LobbyAndWorlds() {
        World lobby = Bukkit.getWorld("world");
        if (lobby != null) {
            pendingLobbyOps = arenaBuilder.buildCyberLobbyHub(lobby);
            lobby.setSpawnLocation(0, 65, 2, 180.0f);
            arenaBuilder.spawnLobbyHolograms(lobby);
            plugin.getLogger().info("[1/6] Cyber-Lobby central plaza & holograms placed at world (0, 65, 2); queued " + pendingLobbyOps.size() + " skyline/willow/island ops for post-world-init build.");
        }

        List<WorldSpec> toCreate = new ArrayList<>();
        for (WorldSpec spec : EXTRA_WORLDS) {
            if (Bukkit.getWorld(spec.name()) == null) {
                toCreate.add(spec);
            }
        }

        createWorldsSequentially(toCreate, 0, this::importWorldsIntoMultiverse);
    }

    private void createWorldsSequentially(List<WorldSpec> list, int index, Runnable onDone) {
        if (index >= list.size()) {
            onDone.run();
            return;
        }
        WorldSpec spec = list.get(index);
        if (Bukkit.getWorld(spec.name()) == null) {
            WorldCreator wc = new WorldCreator(spec.name()).environment(spec.env());
            if (spec.voidFlat()) {
                wc.type(WorldType.FLAT)
                        .generateStructures(false)
                        .generatorSettings("{\"layers\":[],\"biome\":\"minecraft:the_void\"}");
            } else if (spec.generator() != null && !spec.generator().isBlank()) {
                wc.generator(spec.generator());
            }
            World created = Bukkit.createWorld(wc);
            if (created == null) {
                plugin.getLogger().severe("Failed to create world: " + spec.name());
            } else {
                plugin.getLogger().info("Created world " + spec.name() + " (" + spec.env() + (spec.voidFlat() ? ", void" : "") + ")");
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin,
                () -> createWorldsSequentially(list, index + 1, onDone), 5L);
    }

    private void importWorldsIntoMultiverse() {
        if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
            List<String> mvCmds = new ArrayList<>();
            if (mvWorldMissing("world")) {
                mvCmds.add("mv import world normal --no-adjust-spawn");
            }
            for (WorldSpec spec : EXTRA_WORLDS) {
                if (mvWorldMissing(spec.name())) {
                    String envName = switch (spec.env()) {
                        case NETHER -> "nether";
                        case THE_END -> "end";
                        default -> "normal";
                    };
                    String genArg = (spec.generator() != null && !spec.generator().isBlank())
                            ? " -g " + spec.generator() : "";
                    mvCmds.add("mv import " + spec.name() + " " + envName + genArg + " --no-adjust-spawn");
                }
            }
            mvCmds.add("mv config enforce-access true");
            mvCmds.add("mv config enable-chat-prefix false");
            mvCmds.add("mv config teleport-intercept true");
            mvCmds.add("mv config first-spawn-override true");
            mvCmds.add("mv config first-spawn-location world");
            mvCmds.add("mv config debug-permissions false");
            mvCmds.add("mv config global-debug 0");
            mvCmds.add("mv config silent-start true");
            mvCmds.add("mv config auto-import-3rd-party-worlds true");
            dispatchBatch(mvCmds, 4, 2L, this::phase2WorldSettingsAndArenas);
            return;
        }
        phase2WorldSettingsAndArenas();
    }

    private void phase2WorldSettingsAndArenas() {
        plugin.getLogger().info("[2/6] Configuring world rules, borders, spawns, and building arenas...");

        // Multiverse per-world properties
        if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
            List<String> props = List.of(
                    "mv entity-spawn-config modify cyber_survival animal set spawn true",
                    "mv entity-spawn-config modify cyber_survival monster set spawn true",
                    "mv modify cyber_survival set pvp true",
                    "mv modify cyber_survival set gamemode survival",
                    "mv modify cyber_survival set hunger true",
                    "mv modify cyber_survival_nether set pvp true",
                    "mv modify cyber_survival_nether set gamemode survival",
                    "mv modify cyber_survival_the_end set pvp true",
                    "mv modify cyber_survival_the_end set gamemode survival",

                    "mv entity-spawn-config modify elemental_smp animal set spawn true",
                    "mv entity-spawn-config modify elemental_smp monster set spawn true",
                    "mv modify elemental_smp set pvp true",
                    "mv modify elemental_smp set gamemode survival",
                    "mv modify elemental_smp set hunger true",

                    "mv entity-spawn-config modify elemental_smp_nether animal set spawn true",
                    "mv entity-spawn-config modify elemental_smp_nether monster set spawn true",
                    "mv modify elemental_smp_nether set pvp true",
                    "mv modify elemental_smp_nether set gamemode survival",
                    "mv modify elemental_smp_nether set hunger true",

                    "mv entity-spawn-config modify elemental_smp_the_end animal set spawn true",
                    "mv entity-spawn-config modify elemental_smp_the_end monster set spawn true",
                    "mv modify elemental_smp_the_end set pvp true",
                    "mv modify elemental_smp_the_end set gamemode survival",
                    "mv modify elemental_smp_the_end set hunger true",

                    "mv modify god_smp set pvp true",
                    "mv modify god_smp set gamemode survival",
                    "mv modify god_smp set hunger true",
                    "mv modify god_smp_nether set pvp true",
                    "mv modify god_smp_nether set gamemode survival",
                    "mv modify god_smp_the_end set pvp true",
                    "mv modify god_smp_the_end set gamemode survival",

                    "mv entity-spawn-config modify horror_smp animal set spawn true",
                    "mv entity-spawn-config modify horror_smp monster set spawn true",
                    "mv modify horror_smp set pvp true",
                    "mv modify horror_smp set gamemode survival",
                    "mv modify horror_smp set hunger true",
                    "mv modify horror_smp set difficulty hard",
                    "mv modify horror_smp_nether set pvp true",
                    "mv modify horror_smp_nether set gamemode survival",
                    "mv modify horror_smp_nether set difficulty hard",
                    "mv modify horror_smp_the_end set pvp true",
                    "mv modify horror_smp_the_end set gamemode survival",
                    "mv modify horror_smp_the_end set difficulty hard",

                    "mv modify unstable_smp set pvp true",
                    "mv modify unstable_smp set gamemode survival",
                    "mv modify unstable_smp set hunger true",
                    "mv modify unstable_great_sea set pvp true",
                    "mv modify unstable_great_sea set gamemode survival",
                    "mv modify unstable_farlands set pvp true",
                    "mv modify unstable_farlands set gamemode survival",
                    "mv modify unstable_underworld set pvp true",
                    "mv modify unstable_underworld set gamemode survival",

                    "mv entity-spawn-config modify world animal set spawn false",
                    "mv entity-spawn-config modify world monster set spawn false",
                    "mv modify world set pvp false",
                    "mv modify world set gamemode adventure",
                    "mv modify world set hunger false",
                    "mv modify world set auto-heal true",
                    "mv setspawn world:0.5,65,2.5,180,0 --unsafe",

                    "mv entity-spawn-config modify bedwars_arena1 animal set spawn false",
                    "mv entity-spawn-config modify bedwars_arena1 monster set spawn false",
                    "mv modify bedwars_arena1 set pvp true",
                    "mv modify bedwars_arena1 set hunger false",

                    "mv entity-spawn-config modify skywars_arena1 animal set spawn false",
                    "mv entity-spawn-config modify skywars_arena1 monster set spawn false",
                    "mv modify skywars_arena1 set pvp true",
                    "mv modify skywars_arena1 set hunger false",

                    "mv entity-spawn-config modify duels_arena1 animal set spawn false",
                    "mv entity-spawn-config modify duels_arena1 monster set spawn false",
                    "mv modify duels_arena1 set pvp true",
                    "mv modify duels_arena1 set hunger false",

                    "mv entity-spawn-config modify pvp_mace animal set spawn false",
                    "mv entity-spawn-config modify pvp_mace monster set spawn false",
                    "mv modify pvp_mace set pvp true",
                    "mv modify pvp_mace set hunger false",
                    "mv modify pvp_mace set respawn-world pvp_mace",
                    "mv setspawn pvp_mace:0.5,96,-16.5,0,0 --unsafe",

                    "mv entity-spawn-config modify pvp_spear animal set spawn false",
                    "mv entity-spawn-config modify pvp_spear monster set spawn false",
                    "mv modify pvp_spear set pvp true",
                    "mv modify pvp_spear set hunger false",
                    "mv modify pvp_spear set respawn-world pvp_spear",
                    "mv setspawn pvp_spear:0.5,98,-16.5,0,0 --unsafe",

                    "mv entity-spawn-config modify pvp_elytra animal set spawn false",
                    "mv entity-spawn-config modify pvp_elytra monster set spawn false",
                    "mv modify pvp_elytra set pvp true",
                    "mv modify pvp_elytra set hunger false",
                    "mv modify pvp_elytra set respawn-world pvp_elytra",
                    "mv setspawn pvp_elytra:0.5,106,-16.5,0,0 --unsafe"
            );
            dispatchAll(props);
        }

        // World borders + GameRules via native Paper/Bukkit API
        setBorder("world", 1500);
        setBorder("cyber_survival", 10000);
        setBorder("cyber_survival_nether", 4000);
        setBorder("cyber_survival_the_end", 4000);
        setBorder("elemental_smp", 10000);
        setBorder("elemental_smp_nether", 3000);
        setBorder("elemental_smp_the_end", 3000);
        setBorder("god_smp", 10000);
        setBorder("god_smp_nether", 3000);
        setBorder("god_smp_the_end", 3000);
        setBorder("horror_smp", 10000);
        setBorder("horror_smp_nether", 3000);
        setBorder("horror_smp_the_end", 3000);
        setBorder("unstable_smp", 8000);
        setBorder("unstable_great_sea", 8000);
        setBorder("unstable_farlands", 8000);
        setBorder("unstable_underworld", 8000);
        setBorder("bedwars_arena1", 600);
        setBorder("skywars_arena1", 600);
        setBorder("duels_arena1", 600);
        setBorder("pvp_mace", 600);
        setBorder("pvp_spear", 600);
        setBorder("pvp_elytra", 800);

        configureLobbyAndArenaGameRules();

        // Build 1.8 Duels Colosseum (BedWars & SkyWars multi-island arenas are built asynchronously right below)
        arenaBuilder.buildClassicDuelsColosseum(Bukkit.getWorld("duels_arena1"));

        // Set colossal Sky Waiting Lobby spawns across ALL modes so every player arrives at a Grand Crate Lobby + Jump Hole
        setSpawn("pvp_mace", 0, 96, -16, 0.0f, 0.0f);
        setSpawn("pvp_spear", 0, 98, -16, 0.0f, 0.0f);
        setSpawn("pvp_elytra", 0, 106, -16, 0.0f, 0.0f);
        setSpawn("duels_arena1", 0, 85, -18, 0.0f, 0.0f);
        setSpawn("bedwars_arena1", 0, 121, -18, 0.0f, 0.0f);
        setSpawn("skywars_arena1", 0, 102, -18, 0.0f, 0.0f);
        if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn pvp_mace:0.5,96,-16.5,0,0 --unsafe");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn pvp_spear:0.5,98,-16.5,0,0 --unsafe");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn pvp_elytra:0.5,106,-16.5,0,0 --unsafe");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn duels_arena1:0.5,85,-18.5,0,0 --unsafe");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn bedwars_arena1:0.5,121,-18.5,0,0 --unsafe");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn skywars_arena1:0.5,102,-18.5,0,0 --unsafe");
        }

        setSurfaceSpawn("cyber_survival");
        World survival = Bukkit.getWorld("cyber_survival");
        if (survival != null) {
            int groundY = survival.getSpawnLocation().getBlockY();
            arenaBuilder.buildSurvivalSpawnPlaza(survival, groundY);
            setSpawn("cyber_survival", 0, 148, -18, 0.0f, 0.0f);
            if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn cyber_survival:0.5,148.0,-18.5,0,0 --unsafe");
            }
            plugin.getLogger().info("[2/6] Built Huge Cyber-Survival Spawn Town (R=28, Y=" + groundY + ") + Grand Sky Citadel (Y=148).");
        }
        World elemental = Bukkit.getWorld("elemental_smp");
        if (elemental != null) {
            arenaBuilder.buildElementalSanctuarySpawn(elemental, 200);
            setSpawn("elemental_smp", 0, 200, -24, 0.0f, 0.0f);
            if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "mv setspawn elemental_smp:0.5,200.0,-24.5,0,0 --unsafe");
            }
            plugin.getLogger().info("[2/6] Built Huge Elemental SMP Obsidian Cathedral (R=36) at Y=200.");
        }
        World godSmp = Bukkit.getWorld("god_smp");
        if (godSmp != null) {
            arenaBuilder.buildGodSmpOlympusSpawn(godSmp, 200);
            setSpawn("god_smp", 0, 200, -24, 0.0f, 0.0f);
            if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "mv setspawn god_smp:0.5,200.0,-24.5,0,0 --unsafe");
            }
            plugin.getLogger().info("[2/6] Built Huge God SMP Mount Olympus Pantheon (R=36) at Y=200.");
        }
        World unstableSmp = Bukkit.getWorld("unstable_smp");
        if (unstableSmp != null) {
            arenaBuilder.buildUnstableCitadelSpawn(unstableSmp, 200);
            setSpawn("unstable_smp", 0, 200, -23, 0.0f, 0.0f);
            if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "mv setspawn unstable_smp:0.5,200.0,-23.5,0,0 --unsafe");
            }
            plugin.getLogger().info("[2/6] Built Huge Unstable SMP Hardcore Shattered Citadel (R=36) at Y=200.");
        }
        World horrorSmp = Bukkit.getWorld("horror_smp");
        if (horrorSmp != null) {
            arenaBuilder.buildHorrorSanctumSpawn(horrorSmp, 200);
            setSpawn("horror_smp", 0, 200, -24, 0.0f, 0.0f);
            if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "mv setspawn horror_smp:0.5,200.0,-24.5,0,0 --unsafe");
            }
            plugin.getLogger().info("[2/6] Built Super-Scary Huge Horror SMP Gothic Cathedral (R=36) at Y=200.");
        }

        // Build Biophilic-Cyberpunk Lobby + 1.21 PvP Arenas + BedWars/SkyWars Multi-Island Arenas
        List<ArenaBuilder.BlockOp> ops = new ArrayList<>(pendingLobbyOps);
        ops.addAll(arenaBuilder.loadBundledArenaOps());
        pendingLobbyOps = List.of();
        arenaBuilder.executeBlockOpsAsyncTicked(ops, this::phase3RanksInventoriesPapi);
    }

    private void phase3RanksInventoriesPapi() {
        plugin.getLogger().info("[3/6] Arena builds finished. Building huge mode Crate Lobbies & applying LuckPerms/PAPI/WG...");
        arenaBuilder.buildAllModeSkyLobbies();
        arenaBuilder.buildParkourMarkers(Bukkit.getWorld("world"));

        // Multiverse-Inventories v5 groups: isolate every mode + lobby so items never leak across worlds
        ensureMvInventoryGroups();

        // WorldGuard + GriefPrevention + OldCombatMechanics reload so newly created worlds inherit staged configs
        if (Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "wg reload");
        }
        if (Bukkit.getPluginManager().isPluginEnabled("GriefPrevention")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "gpreload");
        }
        if (Bukkit.getPluginManager().isPluginEnabled("OldCombatMechanics")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "ocm reload");
        }

        // PlaceholderAPI expansions (already pre-downloaded into expansions/ when built via bundle/downloader)
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            List<String> missingPapi = new ArrayList<>();
            for (String exp : List.of("Vault", "Player", "Server", "Statistic", "Essentials")) {
                if (!papiExpansionExists(exp)) {
                    missingPapi.add("papi ecloud download " + exp);
                }
            }
            if (!missingPapi.isEmpty()) {
                dispatchAll(missingPapi);
                Bukkit.getScheduler().runTaskLater(plugin, () ->
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "papi reload"), 120L);
            } else {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "papi reload");
            }
        }

        // LuckPerms commands
        List<String> lpCmds = new ArrayList<>();
        if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            lpCmds = loadBundledCommands("luckperms-setup.txt");
        }
        dispatchBatch(lpCmds, 25, 2L, this::phase4CitizensNpcs);
    }

    private record NpcSpec(String rawName, String plainKey, String world, String coords, String command) {}

    private static final List<NpcSpec> REQUIRED_NPCS = List.of(
            new NpcSpec("&d&lBEDWARS", "BEDWARS", "world", "-12.5:65:-7.5:world:0:0", "cybermenu bedwars"),
            new NpcSpec("&e&lSKYWARS", "SKYWARS", "world", "-9.5:65:-9.5:world:0:0", "cybermenu skywars"),
            new NpcSpec("&9&lDUELS", "DUELS", "world", "-6.5:65:-10.5:world:0:0", "cybermenu duels"),
            new NpcSpec("&5&lCYBER-MACE", "CYBER-MACE", "world", "-3.5:65:-11.5:world:0:0", "cybermenu mace"),
            new NpcSpec("&b&lSELECT &8&lGAME", "SELECT GAME", "world", "0.5:65:-12.5:world:0:0", "cybermenu selector"),
            new NpcSpec("&3&lCYBER-SPEAR", "CYBER-SPEAR", "world", "4.5:65:-11.5:world:0:0", "cybermenu spear"),
            new NpcSpec("&b&lCYBER-ELYTRA", "CYBER-ELYTRA", "world", "7.5:65:-10.5:world:0:0", "cybermenu elytra"),
            new NpcSpec("&6&lELEMENTAL SMP", "ELEMENTAL SMP", "world", "10.5:65:-9.5:world:0:0", "cyberwarp elemental_smp"),
            new NpcSpec("&a&lCYBER-SURVIVAL", "CYBER-SURVIVAL", "world", "13.5:65:-7.5:world:0:0", "cyberwarp cyber_survival"),
            new NpcSpec("&6&lGOD SMP", "GOD SMP", "world", "-15.5:65:-5.5:world:0:0", "cyberwarp god_smp"),
            new NpcSpec("&c&lUNSTABLE SMP", "UNSTABLE SMP", "world", "16.5:65:-5.5:world:0:0", "cyberwarp unstable_smp"),
            new NpcSpec("&4&lHORROR SMP", "HORROR SMP", "world", "-18.5:65:-8.5:world:0:0", "cyberwarp horror_smp"),
            new NpcSpec("&6&lELEMENTAL &d&lMASTER", "ELEMENTAL MASTER", "elemental_smp", "4.5:200.0:-22.5:elemental_smp:135:0", "element"),
            new NpcSpec("&6&lOLYMPUS &e&lORACLE", "OLYMPUS ORACLE", "god_smp", "4.5:200.0:-22.5:god_smp:135:0", "god"),
            new NpcSpec("&c&lORBITAL &e&lARMORY", "ORBITAL ARMORY", "unstable_smp", "4.5:200.0:-21.5:unstable_smp:135:0", "unstable"),
            new NpcSpec("&4&lCURSED &c&lORACLE", "CURSED ORACLE", "horror_smp", "4.5:200.0:-22.5:horror_smp:135:0", "horror")
    );

    private void phase4CitizensNpcs() {
        plugin.getLogger().info("[4/6] Spawning Citizens Lobby & Arena NPCs...");

        if (Bukkit.getPluginManager().isPluginEnabled("Citizens") && citizensIsEmpty()) {
            List<String> npcCmds = new ArrayList<>();
            for (NpcSpec spec : REQUIRED_NPCS) {
                if (Bukkit.getWorld(spec.world()) == null) {
                    continue;
                }
                npcCmds.add("npc create " + spec.rawName() + " --type PLAYER --at " + spec.coords());
                npcCmds.add("npc command add -l -r -p " + spec.command());
                npcCmds.add("npc lookclose --range 4");
            }
            npcCmds.add("citizens save");
            dispatchBatch(npcCmds, 8, 2L, this::phase5DuelsAndFinish);
            return;
        }

        phase5DuelsAndFinish();
    }

    /**
     * Runs safely on EVERY reboot even after first-boot setup completed, upgrading
     * older CyberCraft installations (WorldBorder, MV-Inv isolation, Citizens -l -r/cyberwarp,
     * Duels queues, and RedishSMP Obsidian Shrine Chamber v2) without overwriting player data.
     */
    public void runMaintenancePass() {
        setBorder("world", 1500);
        setBorder("elemental_smp", 10000);
        setBorder("god_smp", 10000);
        setBorder("horror_smp", 10000);
        setBorder("unstable_smp", 8000);
        configureLobbyAndArenaGameRules();
        ensureMvInventoryGroups();
        duelsSeeder.seedAndReload();
        patchLegacyCitizensSaves();
        ensureMissingCitizensNpcs();

        if (plugin.getStateConfig().getInt("permissionsVersion", 0) < 3
                && Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            List<String> lpCmds = loadBundledCommands("luckperms-setup.txt");
            dispatchBatch(lpCmds, 25, 2L, () -> {
                plugin.getStateConfig().set("permissionsVersion", 3);
                plugin.saveStateConfig();
                plugin.getLogger().info("[Maintenance] Upgraded LuckPerms permissions to v3 (Citizens, RealSkywars, Duels, Staff Herobrine Horror SMP isolation).");
            });
        }

        if (plugin.getStateConfig().getInt("lobbyVersion", 0) < 5) {
            World lobby = Bukkit.getWorld("world");
            if (lobby != null) {
                arenaBuilder.executeBlockOpsAsyncTicked(
                        arenaBuilder.buildGrandLobbyExpansionOps(lobby.getName()),
                        () -> {
                            arenaBuilder.buildParkourMarkers(lobby);
                            arenaBuilder.spawnLobbyHolograms(lobby);
                        });
                plugin.getStateConfig().set("lobbyVersion", 5);
                plugin.saveStateConfig();
                plugin.getLogger().info("[Maintenance] Upgraded Cyber-Lobby to v5 (Daytime Sky + Parkour Timers + 150x150 Cyber-City).");
            }
        }

        if (plugin.getStateConfig().getInt("shrineVersion", 0) < 4) {
            World elemental = Bukkit.getWorld("elemental_smp");
            if (elemental != null) {
                arenaBuilder.buildElementalSanctuarySpawn(elemental, 200);
                setSpawn("elemental_smp", 0, 200, -24, 0.0f, 0.0f);
                if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                            "mv setspawn elemental_smp:0.5,200.0,-24.5,0,0 --unsafe");
                }
                plugin.getStateConfig().set("shrineVersion", 4);
                plugin.saveStateConfig();
                plugin.getLogger().info("[Maintenance] Upgraded Elemental SMP spawn to Huge Obsidian Cathedral v4 (R=36).");
            }
        }

        if (plugin.getStateConfig().getInt("godSmpVersion", 0) < 3) {
            World godSmp = Bukkit.getWorld("god_smp");
            if (godSmp != null) {
                arenaBuilder.buildGodSmpOlympusSpawn(godSmp, 200);
                setSpawn("god_smp", 0, 200, -24, 0.0f, 0.0f);
                if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                            "mv setspawn god_smp:0.5,200.0,-24.5,0,0 --unsafe");
                }
                plugin.getStateConfig().set("godSmpVersion", 3);
                plugin.saveStateConfig();
                plugin.getLogger().info("[Maintenance] Upgraded God SMP Mount Olympus Pantheon to Huge v3 (R=36).");
            }
        }

        if (plugin.getStateConfig().getInt("unstableSmpVersion", 0) < 3) {
            World unstable = Bukkit.getWorld("unstable_smp");
            if (unstable != null) {
                arenaBuilder.buildUnstableCitadelSpawn(unstable, 200);
                setSpawn("unstable_smp", 0, 200, -23, 0.0f, 0.0f);
                if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                            "mv setspawn unstable_smp:0.5,200.0,-23.5,0,0 --unsafe");
                }
                plugin.getStateConfig().set("unstableSmpVersion", 3);
                plugin.saveStateConfig();
                plugin.getLogger().info("[Maintenance] Upgraded Unstable SMP Hardcore Shattered Citadel to Huge v3 (R=36).");
            }
        }

        if (plugin.getStateConfig().getInt("horrorSmpVersion", 0) < 3) {
            World horror = Bukkit.getWorld("horror_smp");
            if (horror != null) {
                arenaBuilder.buildHorrorSanctumSpawn(horror, 200);
                setSpawn("horror_smp", 0, 200, -24, 0.0f, 0.0f);
                horror.setDifficulty(org.bukkit.Difficulty.HARD);
                horror.setTime(18000L);
                horror.setGameRule(GameRules.ADVANCE_TIME, false);
                if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                            "mv setspawn horror_smp:0.5,200.0,-24.5,0,0 --unsafe");
                }
                plugin.getStateConfig().set("horrorSmpVersion", 3);
                plugin.saveStateConfig();
                plugin.getLogger().info("[Maintenance] Upgraded Horror SMP to Super-Scary Huge Cathedral v3 (R=36) at Y=200.");
            }
        }

        if (plugin.getStateConfig().getInt("modeLobbyVersion", 0) < 2) {
            arenaBuilder.buildAllModeSkyLobbies();
            World survival = Bukkit.getWorld("cyber_survival");
            if (survival != null) {
                setSurfaceSpawn("cyber_survival");
                int groundY = survival.getSpawnLocation().getBlockY();
                arenaBuilder.buildSurvivalSpawnPlaza(survival, groundY);
                setSpawn("cyber_survival", 0, 148, -18, 0.0f, 0.0f);
            }
            setSpawn("pvp_mace", 0, 96, -16, 0.0f, 0.0f);
            setSpawn("pvp_spear", 0, 98, -16, 0.0f, 0.0f);
            setSpawn("pvp_elytra", 0, 106, -16, 0.0f, 0.0f);
            setSpawn("duels_arena1", 0, 85, -18, 0.0f, 0.0f);
            setSpawn("bedwars_arena1", 0, 121, -18, 0.0f, 0.0f);
            setSpawn("skywars_arena1", 0, 102, -18, 0.0f, 0.0f);
            if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn cyber_survival:0.5,148.0,-18.5,0,0 --unsafe");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn pvp_mace:0.5,96,-16.5,0,0 --unsafe");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn pvp_spear:0.5,98,-16.5,0,0 --unsafe");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn pvp_elytra:0.5,106,-16.5,0,0 --unsafe");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn duels_arena1:0.5,85,-18.5,0,0 --unsafe");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn bedwars_arena1:0.5,121,-18.5,0,0 --unsafe");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv setspawn skywars_arena1:0.5,102,-18.5,0,0 --unsafe");
            }
            minigameSeeder.seedAndReload();
            plugin.getStateConfig().set("modeLobbyVersion", 2);
            plugin.saveStateConfig();
            plugin.getLogger().info("[Maintenance] Upgraded ALL mode Sky Lobbies & Survival Town to Huge v2!");
        }
    }

    private void ensureMvInventoryGroups() {
        if (!Bukkit.getPluginManager().isPluginEnabled("Multiverse-Inventories")) {
            return;
        }
        File groupsFile = new File(plugin.getDataFolder().getParentFile(), "Multiverse-Inventories/groups.yml");
        String existing = "";
        if (groupsFile.exists()) {
            try {
                existing = Files.readString(groupsFile.toPath(), StandardCharsets.UTF_8);
            } catch (IOException ignored) { }
        }
        List<String[]> required = List.of(
                new String[]{"lobby", "world"},
                new String[]{"survival", "cyber_survival,cyber_survival_nether,cyber_survival_the_end"},
                new String[]{"elemental_smp", "elemental_smp,elemental_smp_nether,elemental_smp_the_end"},
                new String[]{"god_smp", "god_smp,god_smp_nether,god_smp_the_end"},
                new String[]{"horror_smp", "horror_smp,horror_smp_nether,horror_smp_the_end"},
                new String[]{"unstable_smp", "unstable_smp,unstable_great_sea,unstable_farlands,unstable_underworld"},
                new String[]{"mace_ffa", "pvp_mace"},
                new String[]{"spear_ffa", "pvp_spear"},
                new String[]{"elytra_ffa", "pvp_elytra"},
                new String[]{"duels", "duels_arena1"},
                new String[]{"bedwars", "bedwars_arena1"},
                new String[]{"skywars", "skywars_arena1"}
        );
        List<String> cmds = new ArrayList<>();
        for (String[] g : required) {
            if (!existing.contains("  " + g[0] + ":") && !existing.contains("\n" + g[0] + ":")) {
                cmds.add("mvinv create-group " + g[0] + " " + g[1] + " all");
            }
        }
        if (!cmds.isEmpty()) {
            dispatchAll(cmds);
        }
    }

    private void patchLegacyCitizensSaves() {
        if (!Bukkit.getPluginManager().isPluginEnabled("Citizens")) {
            return;
        }
        File saves = new File(plugin.getDataFolder().getParentFile(), "Citizens/saves.yml");
        if (!saves.exists() || saves.length() == 0) {
            return;
        }
        try {
            org.bukkit.configuration.file.YamlConfiguration cfg =
                    org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(saves);
            org.bukkit.configuration.ConfigurationSection npcs = cfg.getConfigurationSection("npc");
            if (npcs == null) {
                return;
            }
            boolean changed = false;
            for (String id : npcs.getKeys(false)) {
                org.bukkit.configuration.ConfigurationSection cmds =
                        npcs.getConfigurationSection(id + ".traits.commandtrait.commands");
                if (cmds == null) {
                    continue;
                }
                for (String key : cmds.getKeys(false)) {
                    org.bukkit.configuration.ConfigurationSection c = cmds.getConfigurationSection(key);
                    if (c == null) {
                        continue;
                    }
                    String raw = c.getString("command", "");
                    if (raw.contains("mv tp %player% ")) {
                        String world = raw.replace("mv tp %player% ", "").trim();
                        c.set("command", "cyberwarp " + world);
                        c.set("player", true);
                        changed = true;
                    } else if ("dm open gameselector".equalsIgnoreCase(raw.trim())) {
                        c.set("command", "cybermenu selector");
                        c.set("player", true);
                        changed = true;
                    }
                    String hand = c.getString("hand", "RIGHT");
                    if (!"BOTH".equalsIgnoreCase(hand)) {
                        c.set("hand", "BOTH");
                        changed = true;
                    }
                }
                // Relocate SMP sanctuary NPCs from legacy compact balconies (-9.5 / -7.5) to expanded R=36 cathedrals
                String locWorld = npcs.getString(id + ".traits.location.world", "");
                String locZ = npcs.getString(id + ".traits.location.z", "");
                if (("elemental_smp".equals(locWorld) || "god_smp".equals(locWorld) || "horror_smp".equals(locWorld))
                        && ("-9.5".equals(locZ) || "-9.50".equals(locZ) || "-9".equals(locZ))) {
                    npcs.set(id + ".traits.location.x", "4.5");
                    npcs.set(id + ".traits.location.z", "-22.5");
                    changed = true;
                } else if ("unstable_smp".equals(locWorld) && ("-7.5".equals(locZ) || "-7.50".equals(locZ) || "-7".equals(locZ))) {
                    npcs.set(id + ".traits.location.x", "4.5");
                    npcs.set(id + ".traits.location.z", "-21.5");
                    changed = true;
                }
            }
            if (changed) {
                cfg.save(saves);
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "citizens reload");
                plugin.getLogger().info("[Maintenance] Upgraded Citizens NPC clicks (hand=BOTH, /cyberwarp, /cybermenu selector) & reloaded Citizens.");
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("[Maintenance] Citizens saves.yml patch skipped: " + ex.getMessage());
        }
    }

    private void ensureMissingCitizensNpcs() {
        if (!Bukkit.getPluginManager().isPluginEnabled("Citizens")) {
            return;
        }
        File saves = new File(plugin.getDataFolder().getParentFile(), "Citizens/saves.yml");
        if (!saves.exists() || saves.length() == 0) {
            return;
        }
        try {
            org.bukkit.configuration.file.YamlConfiguration cfg =
                    org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(saves);
            org.bukkit.configuration.ConfigurationSection npcs = cfg.getConfigurationSection("npc");
            java.util.Set<String> present = new java.util.HashSet<>();
            if (npcs != null) {
                for (String id : npcs.getKeys(false)) {
                    String name = npcs.getString(id + ".name", "");
                    String plain = name.replaceAll("[&§][0-9a-fk-orx]", "")
                            .replaceAll("\\s+", " ")
                            .trim()
                            .toUpperCase(java.util.Locale.ROOT);
                    if (!plain.isEmpty()) {
                        present.add(plain);
                    }
                }
            }
            List<String> createCmds = new ArrayList<>();
            int created = 0;
            for (NpcSpec spec : REQUIRED_NPCS) {
                if (Bukkit.getWorld(spec.world()) == null || present.contains(spec.plainKey())) {
                    continue;
                }
                createCmds.add("npc create " + spec.rawName() + " --type PLAYER --at " + spec.coords());
                createCmds.add("npc command add -l -r -p " + spec.command());
                createCmds.add("npc lookclose --range 4");
                created++;
            }
            if (created > 0) {
                createCmds.add("citizens save");
                int count = created;
                dispatchBatch(createCmds, 8, 2L, () ->
                        plugin.getLogger().info("[Maintenance] Reconciled " + count + " missing Citizens NPCs."));
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("[Maintenance] Citizens reconciliation skipped: " + ex.getMessage());
        }
    }

    private void phase5DuelsAndFinish() {
        plugin.getLogger().info("[5/6] Seeding Duels 1.8/1.21 & BedWars/SkyWars arenas...");
        duelsSeeder.seedAndReload();
        minigameSeeder.seedAndReload();

        int missingWorlds = 0;
        if (Bukkit.getWorld("world") == null) {
            plugin.getLogger().severe("Missing CyberCraft world: world");
            missingWorlds++;
        }
        for (WorldSpec spec : EXTRA_WORLDS) {
            if (Bukkit.getWorld(spec.name()) == null) {
                plugin.getLogger().severe("Missing CyberCraft world: " + spec.name());
                missingWorlds++;
            }
        }
        if (missingWorlds == 0) {
            plugin.getLogger().info("Verified all " + (1 + EXTRA_WORLDS.size()) + " CyberCraft worlds loaded.");
        }

        plugin.getStateConfig().set("permissionsVersion", 3);
        plugin.getStateConfig().set("lobbyVersion", 5);
        plugin.getStateConfig().set("shrineVersion", 4);
        plugin.getStateConfig().set("godSmpVersion", 3);
        plugin.getStateConfig().set("unstableSmpVersion", 3);
        plugin.getStateConfig().set("horrorSmpVersion", 3);
        plugin.getStateConfig().set("modeLobbyVersion", 2);
        plugin.markCompleted();
        plugin.getLogger().info("========================================================");
        plugin.getLogger().info(" [6/6] CyberCraft automatic setup COMPLETE!");
        plugin.getLogger().info(" Lobby, " + (1 + EXTRA_WORLDS.size()) + " worlds, PvP arenas, Horror & Elemental SMPs,");
        plugin.getLogger().info(" LuckPerms, MV-Inventories, WorldGuard, and NPCs are live.");
        plugin.getLogger().info("========================================================");
    }

    private boolean mvWorldMissing(String worldName) {
        File worldsFile = new File(plugin.getDataFolder().getParentFile(), "Multiverse-Core/worlds.yml");
        if (!worldsFile.exists()) {
            return true;
        }
        try {
            String content = Files.readString(worldsFile.toPath(), StandardCharsets.UTF_8);
            return !content.contains("\n" + worldName + ":") && !content.startsWith(worldName + ":");
        } catch (IOException ex) {
            return true;
        }
    }

    private boolean papiExpansionExists(String name) {
        File expDir = new File(plugin.getDataFolder().getParentFile(), "PlaceholderAPI/expansions");
        File[] files = expDir.listFiles();
        if (files == null) {
            return false;
        }
        String needle = name.toLowerCase(java.util.Locale.ROOT);
        for (File f : files) {
            if (f.isFile() && f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".jar")
                    && f.getName().toLowerCase(java.util.Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private boolean citizensIsEmpty() {
        File saves = new File(plugin.getDataFolder().getParentFile(), "Citizens/saves.yml");
        if (!saves.exists() || saves.length() == 0) {
            return true;
        }
        try {
            String content = Files.readString(saves.toPath(), StandardCharsets.UTF_8);
            return !content.contains("npc:");
        } catch (IOException ex) {
            return false;
        }
    }

    private void configureLobbyAndArenaGameRules() {
        World lobby = Bukkit.getWorld("world");
        if (lobby != null) {
            lobby.setPVP(false);
            lobby.setGameRule(GameRules.PVP, false);
            lobby.setGameRule(GameRules.FALL_DAMAGE, false);
            lobby.setGameRule(GameRules.ADVANCE_TIME, false);
            lobby.setGameRule(GameRules.ADVANCE_WEATHER, false);
            lobby.setGameRule(GameRules.SPAWN_MOBS, false);
            lobby.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
            lobby.setGameRule(GameRules.RESPAWN_RADIUS, 0);
            lobby.setTime(6000L);
            lobby.setStorm(false);
        }

        for (String survName : List.of("cyber_survival", "cyber_survival_nether", "cyber_survival_the_end",
                "elemental_smp", "elemental_smp_nether", "elemental_smp_the_end",
                "god_smp", "god_smp_nether", "god_smp_the_end",
                "horror_smp", "horror_smp_nether", "horror_smp_the_end",
                "unstable_smp", "unstable_great_sea", "unstable_farlands", "unstable_underworld")) {
            World w = Bukkit.getWorld(survName);
            if (w == null) continue;
            w.setPVP(true);
            w.setGameRule(GameRules.PVP, true);
            w.setGameRule(GameRules.FALL_DAMAGE, true);
            w.setGameRule(GameRules.FIRE_DAMAGE, true);
            w.setGameRule(GameRules.DROWNING_DAMAGE, true);
            w.setGameRule(GameRules.FREEZE_DAMAGE, true);
            if ("horror_smp".equals(survName)) {
                w.setDifficulty(org.bukkit.Difficulty.HARD);
                w.setTime(18000L);
                w.setGameRule(GameRules.ADVANCE_TIME, false);
            } else if ("horror_smp_nether".equals(survName) || "horror_smp_the_end".equals(survName)) {
                w.setDifficulty(org.bukkit.Difficulty.HARD);
            } else {
                w.setGameRule(GameRules.ADVANCE_TIME, true);
            }
        }

        for (String arenaName : List.of("bedwars_arena1", "skywars_arena1", "duels_arena1",
                "pvp_mace", "pvp_spear", "pvp_elytra")) {
            World w = Bukkit.getWorld(arenaName);
            if (w == null) continue;
            w.setPVP(true);
            w.setGameRule(GameRules.PVP, true);
            w.setGameRule(GameRules.FALL_DAMAGE, true);
            w.setGameRule(GameRules.FIRE_DAMAGE, true);
            w.setGameRule(GameRules.DROWNING_DAMAGE, true);
            w.setGameRule(GameRules.FREEZE_DAMAGE, true);
            w.setGameRule(GameRules.ADVANCE_TIME, false);
            w.setGameRule(GameRules.ADVANCE_WEATHER, false);
            w.setGameRule(GameRules.SPAWN_MOBS, false);
            w.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
            w.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
            w.setGameRule(GameRules.RESPAWN_RADIUS, 0);
            w.setTime(6000L);
            w.setStorm(false);
        }
    }

    private void setBorder(String worldName, double diameter) {
        World w = Bukkit.getWorld(worldName);
        if (w != null) {
            w.getWorldBorder().setCenter(0.0, 0.0);
            w.getWorldBorder().setSize(diameter);
        }
    }

    private void setSpawn(String worldName, int x, int y, int z, float yaw, float pitch) {
        World w = Bukkit.getWorld(worldName);
        if (w != null) {
            w.setSpawnLocation(x, y, z, yaw);
        }
    }

    private void setSurfaceSpawn(String worldName) {
        World w = Bukkit.getWorld(worldName);
        if (w != null) {
            int highest = w.getHighestBlockYAt(0, 0);
            int spawnY = Math.max(64, highest + 1);
            if (!w.getBlockAt(0, highest, 0).getType().isSolid()) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        w.getBlockAt(dx, spawnY - 1, dz).setType(Material.POLISHED_ANDESITE, false);
                    }
                }
            }
            w.setSpawnLocation(0, spawnY, 0, 0.0f);
            if (Bukkit.getPluginManager().isPluginEnabled("Multiverse-Core")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "mv setspawn " + worldName + ":0.5," + spawnY + ",0.5,0,0 --unsafe");
            }
        }
    }

    private List<String> loadBundledCommands(String resourcePath) {
        List<String> cmds = new ArrayList<>();
        try (InputStream in = plugin.getResource(resourcePath)) {
            if (in == null) {
                plugin.getLogger().warning("Missing resource: " + resourcePath);
                return cmds;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                        continue;
                    }
                    if (trimmed.startsWith("/")) {
                        trimmed = trimmed.substring(1);
                    }
                    cmds.add(trimmed);
                }
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed reading " + resourcePath + ": " + ex.getMessage());
        }
        return cmds;
    }

    private void dispatchAll(List<String> commands) {
        ConsoleCommandSender console = Bukkit.getConsoleSender();
        for (String cmd : commands) {
            try {
                Bukkit.dispatchCommand(console, cmd);
            } catch (Throwable ex) {
                plugin.getLogger().warning("Command failed [" + cmd + "]: " + ex.getMessage());
            }
        }
    }

    private void dispatchBatch(List<String> commands, int perSlice, long periodTicks, Runnable onComplete) {
        if (commands.isEmpty()) {
            onComplete.run();
            return;
        }
        final int[] idx = {0};
        ConsoleCommandSender console = Bukkit.getConsoleSender();
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            int count = 0;
            while (idx[0] < commands.size() && count < perSlice) {
                String cmd = commands.get(idx[0]++);
                try {
                    Bukkit.dispatchCommand(console, cmd);
                } catch (Throwable ex) {
                    plugin.getLogger().warning("Command failed [" + cmd + "]: " + ex.getMessage());
                }
                count++;
            }
            if (idx[0] >= commands.size()) {
                task.cancel();
                onComplete.run();
            }
        }, 2L, periodTicks);
    }
}
