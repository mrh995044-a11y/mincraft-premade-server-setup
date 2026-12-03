package gg.berrymc.core;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

public final class ScoreboardManager implements Listener {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private final BerryCorePlugin plugin;
    private final PerkManager perkManager;
    private BukkitTask task;

    public ScoreboardManager(BerryCorePlugin plugin, PerkManager perkManager) {
        this.plugin = plugin;
        this.perkManager = perkManager;
    }

    public void start() {
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                updateBoard(p);
                updateTab(p);
            }
        }, 20L, 30L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                updateBoard(event.getPlayer());
                updateTab(event.getPlayer());
            }
        }, 5L);
    }

    private void updateTab(Player p) {
        String rank = perkManager.getRankPrefix(p);
        String server = plugin.getConfig().getString("server-display-name", "Lobby #1");
        String header = plugin.getConfig().getString("scoreboard.header", "&6&lBERRY&e&lMC\n")
                .replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()));
        String footer = plugin.getConfig().getString("scoreboard.footer", "\n&eplay.berrymc.net")
                .replace("%server%", server)
                .replace("%rank%", rank);
        p.sendPlayerListHeaderAndFooter(AMP.deserialize(header), AMP.deserialize(footer));
        p.playerListName(AMP.deserialize(rank + p.getName()));
    }

    private void updateBoard(Player p) {
        var mgr = Bukkit.getScoreboardManager();
        if (mgr == null) return;
        Scoreboard board = p.getScoreboard();
        if (board.equals(mgr.getMainScoreboard())) {
            board = mgr.getNewScoreboard();
            p.setScoreboard(board);
        }
        Objective obj = board.getObjective("berryhud");
        if (obj == null) {
            obj = board.registerNewObjective("berryhud", Criteria.DUMMY,
                    AMP.deserialize(plugin.getConfig().getString("scoreboard.title", "&6&lBERRY&e&lMC")));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        }
        for (String entry : board.getEntries()) {
            board.resetScores(entry);
        }

        String rank = ChatColor.translateAlternateColorCodes('&', perkManager.getRankPrefix(p));
        double bal = plugin.getEconomy() != null ? plugin.getEconomy().getBalance(p) : 0.0;
        int kills = p.getStatistic(Statistic.PLAYER_KILLS);
        int deaths = p.getStatistic(Statistic.DEATHS);
        String server = plugin.getConfig().getString("server-display-name", "Lobby #1");

        String[] lines = {
                ChatColor.GRAY + "§m----------------",
                ChatColor.WHITE + "Rank: " + rank,
                ChatColor.WHITE + "Coins: " + ChatColor.GOLD + String.format("%,.0f", bal),
                ChatColor.WHITE + "K/D: " + ChatColor.GREEN + kills + ChatColor.GRAY + "/" + ChatColor.RED + deaths,
                ChatColor.BLACK + " ",
                ChatColor.WHITE + "Server: " + ChatColor.AQUA + server,
                ChatColor.WHITE + "Online: " + ChatColor.GREEN + Bukkit.getOnlinePlayers().size(),
                ChatColor.GRAY + " ",
                ChatColor.YELLOW + "play.berrymc.net"
        };
        int score = lines.length;
        for (String line : lines) {
            obj.getScore(line).setScore(score--);
        }
    }
}
