package gg.cybercraft.elementalsmp.manager;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClanManager {

    public static final class Clan {
        private final String key;
        private final String name;
        private final String tag;
        private UUID leader;
        private final Set<UUID> members = Collections.synchronizedSet(new HashSet<>());
        private final Set<String> allies = Collections.synchronizedSet(new HashSet<>());
        private final Set<String> wars = Collections.synchronizedSet(new HashSet<>());

        public Clan(String key, String name, String tag, UUID leader) {
            this.key = key;
            this.name = name;
            this.tag = tag;
            this.leader = leader;
            this.members.add(leader);
        }

        public String getKey() { return key; }
        public String getName() { return name; }
        public String getTag() { return tag; }
        public UUID getLeader() { return leader; }
        public void setLeader(UUID leader) { this.leader = leader; }
        public Set<UUID> getMembers() { return members; }
        public Set<String> getAllies() { return allies; }
        public Set<String> getWars() { return wars; }
    }

    private final ElementalSmpPlugin plugin;
    private final File file;
    private final Map<String, Clan> clans = new ConcurrentHashMap<>();
    private final Map<UUID, String> playerClanMap = new ConcurrentHashMap<>();
    private final Map<UUID, String> pendingInvites = new ConcurrentHashMap<>();

    public ClanManager(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "clans.yml");
    }

    public void load() {
        clans.clear();
        playerClanMap.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = yaml.getConfigurationSection("clans");
        if (sec == null) {
            return;
        }
        for (String key : sec.getKeys(false)) {
            ConfigurationSection c = sec.getConfigurationSection(key);
            if (c == null) continue;
            String name = c.getString("name", key);
            String tag = c.getString("tag", key.toUpperCase(Locale.ROOT));
            String leaderStr = c.getString("leader");
            if (leaderStr == null) continue;
            try {
                UUID leader = UUID.fromString(leaderStr);
                Clan clan = new Clan(key, name, tag, leader);
                for (String m : c.getStringList("members")) {
                    UUID id = UUID.fromString(m);
                    clan.getMembers().add(id);
                    playerClanMap.put(id, key);
                }
                playerClanMap.put(leader, key);
                clan.getAllies().addAll(c.getStringList("allies"));
                clan.getWars().addAll(c.getStringList("wars"));
                clans.put(key, clan);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    public void saveSync() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Clan clan : clans.values()) {
            String base = "clans." + clan.getKey();
            yaml.set(base + ".name", clan.getName());
            yaml.set(base + ".tag", clan.getTag());
            yaml.set(base + ".leader", clan.getLeader().toString());
            List<String> members = new ArrayList<>();
            synchronized (clan.getMembers()) {
                for (UUID u : clan.getMembers()) {
                    members.add(u.toString());
                }
            }
            yaml.set(base + ".members", members);
            yaml.set(base + ".allies", new ArrayList<>(clan.getAllies()));
            yaml.set(base + ".wars", new ArrayList<>(clan.getWars()));
        }
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save clans.yml: " + ex.getMessage());
        }
    }

    public @Nullable Clan getClanOf(UUID uuid) {
        String key = playerClanMap.get(uuid);
        return key != null ? clans.get(key) : null;
    }

    public @Nullable Clan getClanByName(String raw) {
        return clans.get(raw.trim().toLowerCase(Locale.ROOT));
    }

    public Collection<Clan> getAllClans() {
        return clans.values();
    }

    public boolean areAlliedOrSameClan(UUID a, UUID b) {
        if (a.equals(b)) return true;
        Clan ca = getClanOf(a);
        Clan cb = getClanOf(b);
        if (ca == null || cb == null) return false;
        if (ca.getKey().equals(cb.getKey())) return true;
        return ca.getAllies().contains(cb.getKey()) && cb.getAllies().contains(ca.getKey());
    }

    public boolean createClan(UUID leader, String name, String tag) {
        String key = name.trim().toLowerCase(Locale.ROOT);
        if (playerClanMap.containsKey(leader) || clans.containsKey(key)) {
            return false;
        }
        Clan clan = new Clan(key, name.trim(), tag.trim().toUpperCase(Locale.ROOT), leader);
        clans.put(key, clan);
        playerClanMap.put(leader, key);
        saveSync();
        return true;
    }

    public void invite(UUID target, Clan clan) {
        pendingInvites.put(target, clan.getKey());
    }

    public @Nullable Clan acceptInvite(UUID player) {
        String key = pendingInvites.remove(player);
        if (key == null || playerClanMap.containsKey(player)) {
            return null;
        }
        Clan clan = clans.get(key);
        if (clan == null || clan.getMembers().size() >= plugin.getConfig().getInt("clans.max-members", 8)) {
            return null;
        }
        clan.getMembers().add(player);
        playerClanMap.put(player, key);
        saveSync();
        return clan;
    }

    public boolean leaveClan(UUID player) {
        Clan clan = getClanOf(player);
        if (clan == null) return false;
        clan.getMembers().remove(player);
        playerClanMap.remove(player);
        if (clan.getMembers().isEmpty()) {
            clans.remove(clan.getKey());
        } else if (clan.getLeader().equals(player)) {
            clan.setLeader(clan.getMembers().iterator().next());
        }
        saveSync();
        return true;
    }
}
