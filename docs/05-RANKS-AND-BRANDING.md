# 05 — Ranks & CyberCraft Branding

## 1. The rank ladder

Eight groups, exactly as specified. LuckPerms group names are **lowercase** —
that is LuckPerms' own convention and `TAB/groups.yml` matches it.

| Group | Weight | Colour | Tag | Inherits | Audience |
|---|---:|---|---|---|---|
| `owner` | 100 | `&4` dark red | `&4&lOWNER` | `admin` | You |
| `admin` | 60 | `&c` red | `&c&lADMIN` | `mod` | Senior staff |
| `mod` | 50 | `&6` gold | `&6&lMOD` | `helper` | Moderators |
| `helper` | 40 | `&e` yellow | `&e&lHELPER` | `overlord` | Junior staff |
| `overlord` | 30 | `&d` light purple | `&d&lOVERLORD` | `neon` | Top paid tier |
| `neon` | 20 | `&b` aqua | `&b&lNEON` | `cyber` | Mid paid tier |
| `cyber` | 10 | `&a` green | `&a&lCYBER` | `default` | Entry paid tier |
| `default` | 1 | `&7` grey | `&7Member` | — | Everyone |

**Why staff ranks inherit the top donator rank.** Staff should never be worse
off than a paying player, and it means you never have to re-grant a perk twice.
`helper` → `overlord` → `neon` → `cyber` → `default`.

**Weight does two jobs in LuckPerms:** it sorts the Tab list (higher weight
sorts higher) and it decides which group's metadata wins when a player is in
several groups at once.

---

## 2. Setting it up

The entire ladder — groups, weights, inheritance, prefixes and ~180 permission
nodes including world contexts — is in **`setup/luckperms-setup.txt`**.

Paste the whole file into the server console. It is idempotent: `creategroup`
fails harmlessly if the group already exists, and every `permission set`
overwrites rather than duplicates.

```bash
# from the host, one line at a time:
while IFS= read -r line; do
  [[ -z "$line" || "$line" == \#* ]] && continue
  echo "$line"
done < setup/luckperms-setup.txt
```

…or just paste it into the console window.

---

## 3. World-specific permissions (the PerWorldPlugins replacement)

The brief asks for "PerWorldPlugins (or LuckPerms world contexts)". CyberCraft
uses **LuckPerms world contexts** — no extra plugin.

A world context is appended to any `permission set`:

```text
lp group <group> permission set <node> <true|false> world=<worldname>
```

### Example 1 — `/fly` in the lobby only

```text
lp group neon permission set essentials.fly true world=world
lp group neon permission set essentials.fly.silent true world=world
```

`neon` and everything above it (`overlord`, `helper`, `mod`, `admin`, `owner`)
can fly **in the Cyber-Lobby and nowhere else**. In Cyber-Survival the command
is denied. There is no second plugin, no extra event listener, and no extra
permission check — LuckPerms evaluates the world context inside its cached
context calculator, which is a HashMap lookup.

### Example 2 — claims only in survival

```text
lp group default permission set griefprevention.claims true world=cyber_survival
lp group default permission set griefprevention.claims true world=cyber_survival_nether
lp group default permission set griefprevention.claims true world=cyber_survival_the_end
```

Claims are meaningless in the lobby and in the arenas. Restricting the
permission to the survival worlds lets GriefPrevention's listener short-circuit
everywhere else instead of doing a claim lookup.

### Example 3 — world access

```text
lp group default permission set multiverse.access.world true
lp group default permission set multiverse.access.cyber_survival true
...
lp group default permission set multiverse.access.duels_arena1 true
lp group default permission set multiverse.access.pvp_mace true
lp group default permission set multiverse.access.pvp_spear true
lp group default permission set multiverse.access.pvp_elytra true
lp group default permission set multiverse.access.elemental_smp true
lp group default permission set multiverse.access.elemental_smp_nether true
lp group default permission set multiverse.access.elemental_smp_the_end true
```

With `mv conf enforceaccess true`, this is the whitelist of worlds a player may
enter. A world not listed here is unreachable no matter what command they try.

### When you would still want PerWorldPlugins

Only if you need to stop a *plugin from running at all* in a world (e.g. you
want Jobs' listeners completely absent from the arena worlds). LuckPerms
contexts make the permission checks cheap and denied, but the listeners still
fire. On 2 vCores that distinction is rarely worth an extra plugin — prefer
removing the plugin from the world by design (which CyberCraft does: minigame
worlds contain nothing Jobs cares about).

---

## 4. Chat format

`server/plugins/EssentialsChat/config.yml`. `{PREFIX}` and `{SUFFIX}` come from
Vault → LuckPerms.

**Global default:**

```yaml
chat:
  format: '&b&lCYBER&d&lCRAFT &8| {PREFIX}&f{DISPLAYNAME} &8» &7{MESSAGE}'
```

Renders as:

```
CYBERCRAFT | OVERLORD Notch » hello everyone
```

**Per-world formats** (the brand stays; the middle segment tells you where you are):

| World | Format |
|---|---|
| `world` | `&b&lCYBER&d&lCRAFT &8\| {PREFIX}&f{DISPLAYNAME} &8» &7{MESSAGE}` |
| `cyber_survival` | `&b&lCYBER&d&lCRAFT &8\| &a&lSMP &8\| {PREFIX}&f{DISPLAYNAME} &8» &7{MESSAGE}` |
| `cyber_survival_nether` | `&b&lCYBER&d&lCRAFT &8\| &c&lNETHER &8\| …` |
| `cyber_survival_the_end` | `&b&lCYBER&d&lCRAFT &8\| &5&lEND &8\| …` |
| `bedwars_arena1` | `&d&lBW &8\| {PREFIX}&f{DISPLAYNAME} &8» &7{MESSAGE}` |
| `skywars_arena1` | `&e&lSW &8\| …` |
| `duels_arena1` | `&9&lDUEL &8\| …` |
| `pvp_mace` | `&5&lMACE &8\| …` |
| `pvp_spear` | `&3&lSPEAR &8\| …` |
| `pvp_elytra` | `&b&lELYTRA &8\| …` |
| `elemental_smp` | `&b&lCYBER&d&lCRAFT &8\| &6&lELEMENTAL &8\| …` |

**Arena worlds get a shorter brand.** In a fast BedWars round, a long
`[CYBERCRAFT] | OVERLORD | Name »` tag eats half the chat line. `BW | NAME » `
keeps the identity and the readability.

Staff groups also get a `group-formats` override in the lobby so their tag is
rendered even if `{PREFIX}` is ever empty.

---

## 5. Where `&b&lCYBER&d&lCRAFT` appears

Everywhere the brief asks for, and a few places it does not:

| Surface | File | Form |
|---|---|---|
| **Chat** | `EssentialsChat/config.yml` → `format` | `&b&lCYBER&d&lCRAFT` (legacy `&`) |
| **Server list (MOTD)** | `server.properties` → `motd` | `\u00A7b\u00A7lCYBER\u00A7d\u00A7lCRAFT` (native §) + 2nd line |
| **Scoreboard title** | `TAB/config.yml` → `scoreboard.scoreboards.*.title` | `<gradient:#00FFFF:#FF00FF>CYBERCRAFT</gradient>` (MiniMessage) |
| **Tab header** | `TAB/config.yml` → `header-footer.designs.default` | `&b&l  C Y B E R &d&l C R A F T` (spaced) |
| **Tab footer** | same | `&b&lCYBER&d&lCRAFT &8» bdiscord.gg/cybercraft` |
| **GUI titles** | `DeluxeMenus/gui_menus/*.yml` → `menu_title` | `<gradient:#00FFFF:#FF00FF>…</gradient>` |
| **GUI item names** | `DeluxeMenus/gui_menus/gameselector.yml` | `&a&lCYBER-SURVIVAL` etc. |
| **Join/quit** | `Essentials/motd.txt`, `Essentials/config.yml` | see §6 |
| **Kick/deny messages** | `spigot.yml` → `messages.*` | `\u00A7b\u00A7lCYBER\u00A7d\u00A7lCRAFT \u00A77»` |
| **GriefPrevention** | `GriefPreventionData/config.yml` → `Messages` | `&b&lCYBER&d&lCRAFT &8»` |
| **Purpur bossbars** | `purpur.yml` → `settings.command.*.title` | MiniMessage gradient |
| **WorldGuard deny** | `setup/worldguard-setup.txt` | `&b&lCYBER&d&lCRAFT &8»` |
| **DeluxeMenus deny** | `gui_menus/rankshop.yml` | `&b&lCYBER&d&lCRAFT &8»` |

### Three colour-code dialects — and why

| Dialect | Where | Looks like |
|---|---|---|
| **Legacy `&`** | EssentialsChat, GriefPrevention, DeluxeMenus, WorldGuard, most plugins | `&b&lCYBER&d&lCRAFT` |
| **Native `§` (`\u00A7`)** | `server.properties`, `spigot.yml`, `bukkit.yml` — anything read by raw `Properties`/SnakeYAML before the plugin layer | `\u00A7b\u00A7lCYBER\u00A7d\u00A7lCRAFT` |
| **MiniMessage** | TAB v5, Purpur bossbar titles | `<gradient:#00FFFF:#FF00FF>CYBERCRAFT</gradient>` |

Mixing them up is the #1 cause of "my colours show as literal `&b`". The rules:

- **`server.properties`, `spigot.yml`, `bukkit.yml`** are parsed before any
  plugin touches them. `&` is **not** translated — you must use `\u00A7`.
- **EssentialsChat, GriefPrevention, DeluxeMenus, WorldGuard** do their own
  `&` → `§` translation. Use `&`.
- **TAB v5** has `components.minimessage-support: true` and also accepts `&`.
  Prefer MiniMessage for gradients — `&` codes cannot express a gradient.
- **PlaceholderAPI** placeholders return `&` codes; every consumer above
  translates them. That is why `%vault_prefix%` works everywhere.

---

## 6. In-game MOTD and join messages

Create `plugins/Essentials/motd.txt` ( EssentialsX shows this on join ):

```
&b&l  C Y B E R &d&l C R A F T
&7Welcome back, &f{PLAYER}&7!
&7Online: &f{ONLINE}&7/&f{MAX}
&7Your rank: &r{PREFIX}
&7Type &f/menu &7to pick a gamemode.
```

And `plugins/Essentials/joinmsg.txt` / `leavemsg.txt`:

```
&8[&a+&8] &7{PLAYER} &7joined the network
&8[&c-&8] &7{PLAYER} &7left the network
```

Or set them in `Essentials/config.yml`:

```yaml
# Essentials/config.yml
join-message: '&8[&a+&8] &7{DISPLAYNAME} &7joined &b&lCYBER&d&lCRAFT'
quit-message: '&8[&c-&8] &7{DISPLAYNAME} &7left &b&lCYBER&d&lCRAFT'
```

> **Note on join-message spam.** With `max-players: 40` on a cracked server,
> join/leave chat spam is constant. CyberCraft keeps it on (it is social proof)
> but formats it on one dim line so it never competes with real chat. Set both
> to `none` if you would rather not see them.

---

## 7. Selling ranks

`server/plugins/DeluxeMenus/gui_menus/rankshop.yml` is a complete in-game rank
shop that sells `cyber` → `neon` → `overlord` for in-game money through Vault.
On a cracked network this is how you monetise without a web store:

| Rank | Price | How the purchase works |
|---|---:|---|
| `cyber` | $250,000 | `click_requirement: has money 250000` → `[console] lp user %player_name% parent set cyber` → `[takemoney] 250000` |
| `neon` | $750,000 | same pattern |
| `overlord` | $2,000,000 | same pattern |

The player needs **no LuckPerms permission** — the promotion is a console
command, and the amount is gated by DeluxeMenus' own `has money` requirement
so nothing is taken if the click is denied.

The economy loop that feeds it: **Jobs Reborn** (earn) → **QuickShop-Hikari**
/ **CrazyAuctions** (`/ah`, trade) → **rank shop** (spend). All three prices are
calibrated against the job caps in `plugins/Jobs/config.yml`
(`MaxLevel: 100`, `MoneyLevelCurve: 0.5`) so a dedicated player reaches
`overlord` in weeks, not days.

---

## 8. Backing up and migrating your permission setup

LuckPerms can export and import its whole tree as JSON — far more reliable than
editing SQL by hand:

```text
lp export cybercraft-perms.json
lp import cybercraft-perms.json
```

Keep the export alongside `setup/backup.sh`'s output. `plugins/LuckPerms/`
itself is a SQLite/H2 file that the backup script already copies.

If you later move to MySQL (only worth it with a second server), the
`data:` block in `plugins/LuckPerms/config.yml` is already filled in with the
right shape — just change `storage-method` to `mysql` and the credentials.
