package gg.cybercraft.bootstrap;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;
import java.util.Set;

/**
 * Keeps gamemode-specific external plugins (Bending, MagicSpells,
 * MysticHorror) strictly scoped to their dedicated SMP worlds so Lobby,
 * BedWars, SkyWars, Duels, Survival, God SMP, and Unstable SMP remain clean.
 */
public final class WorldIsolationListener implements Listener {

    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private static final Set<String> ELEMENTAL_COMMANDS = Set.of(
            "es", "elementalstones", "stone", "stones",
            "bending", "b", "bend", "mtla", "tla", "korra", "pk", "projectkorra",
            "cast", "magicspells", "ms", "magic"
    );

    private static final Set<String> HORROR_COMMANDS = Set.of(
            "mh", "mystichorror", "noctyss", "hb", "herobrine"
    );

    private static boolean isElementalWorld(String worldName) {
        return worldName != null && worldName.startsWith("elemental_smp");
    }

    private static boolean isHorrorWorld(String worldName) {
        return worldName != null && worldName.startsWith("horror_smp");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (player.isOp() || player.hasPermission("cyberbootstrap.admin")) {
            return;
        }
        String raw = event.getMessage().trim();
        if (!raw.startsWith("/")) {
            return;
        }
        String cmd = raw.substring(1).split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        int colon = cmd.indexOf(':');
        if (colon >= 0 && colon + 1 < cmd.length()) {
            cmd = cmd.substring(colon + 1);
        }

        String world = player.getWorld().getName();
        if (ELEMENTAL_COMMANDS.contains(cmd) && !isElementalWorld(world)) {
            event.setCancelled(true);
            player.sendMessage(AMP.deserialize(
                    "&6&lELEMENTAL SMP &8» &7That ability command only works inside &eElemental SMP&7! "
                            + "Join via &b/cyberwarp elemental_smp&7."));
        } else if (HORROR_COMMANDS.contains(cmd) && !isHorrorWorld(world)) {
            event.setCancelled(true);
            player.sendMessage(AMP.deserialize(
                    "&4&lHORROR SMP &8» &7Horror rituals & commands only work inside &cHorror SMP&7! "
                            + "Enter via &b/cyberwarp horror_smp&7."));
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        String from = event.getFrom().getName();
        String to = player.getWorld().getName();
        if (isHorrorWorld(from) && !isHorrorWorld(to)) {
            player.removePotionEffect(PotionEffectType.DARKNESS);
            player.removePotionEffect(PotionEffectType.BLINDNESS);
            player.removePotionEffect(PotionEffectType.WITHER);
            player.removePotionEffect(PotionEffectType.MINING_FATIGUE);
        }
    }
}
