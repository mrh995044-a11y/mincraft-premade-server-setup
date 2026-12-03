# MineBerry-Style Network Blueprint (Velocity + 7 Paper Backends + BerryCore)

Clean multi-server production architecture scaled for **1,000+ concurrent cross-version players (`1.8.9` – `1.21.11`)**.

## Directory Layout

```text
network-blueprint/
├── proxy/
│   ├── velocity.toml                       # Velocity 3.3+ proxy linking hub + 6 backend nodes
│   └── plugins/
│       ├── ViaVersion/config.yml           # 1.8.9 – 1.21.11 packet forwarding
│       ├── ViaBackwards/config.yml
│       └── ViaRewind/config.yml            # 1.8 sword-blocking -> shield translation
├── permissions/
│   └── luckperms-commands.txt              # Default -> Bronze -> Silver -> Gold -> Diamond -> Mod -> Admin
├── hub/plugins/
│   ├── DeluxeMenus/gui_menus/gameselector.yml
│   ├── DecentHolograms/holograms/{weekly_top,monthly_top,alltime_top}.yml
│   ├── Citizens/npcs-commands.txt          # 7 Mode Selector NPCs + Parkour/Stats NPCs
│   ├── GadgetsMenu/config.yml              # Lobby Gadgets & Cosmetics
│   ├── LibsDisguises/config.yml            # VIP Disguise limits
│   └── Parties/config.yml                  # Cross-mode Party warp & chat
├── performance/
│   ├── paper-world-defaults.yml            # 1,000+ player tick & entity optimization
│   └── spigot.yml
└── anticheat/
    ├── Vulcan/config.yml                   # Fast-bridging & 1.8/1.21 KitPvP tuned
    └── GrimAC/config.yml                   # Packet-level reach/velocity without bridge falses
```

## Quick Deployment Checklist
1. Place `velocity.toml` and `forwarding.secret` in your Velocity root and set `online-mode = false` in every backend `server.properties` plus `proxies.velocity.enabled: true` in `config/paper-global.yml` (matching the exact `secret`).
2. Drop `BerryCore-1.0.0.jar` (built via `plugins-src/BerryCore`) into `hub` and backend servers; configure `server-display-name` and `auth.builtin-auth-enabled` (`true` on Hub/Auth, `false` on downstream backends).
3. Run `permissions/luckperms-commands.txt` in LuckPerms MySQL sync console so ranks & perks (`/dance`, `/chatcolor`, `/jm`, `/next`, `/resetstats`, `/editbwshop`) sync across every node.
4. Copy `performance/` and `anticheat/` configs into each PvP/Minigame backend (`bedwars`, `skywars`, `kitpvp-duels`, `anarchy`).
