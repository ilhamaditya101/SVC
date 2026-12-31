package com.survivalvscreative.listeners;

import com.survivalvscreative.SurvivalVsCreative;
import com.survivalvscreative.managers.PlayerManager;
import com.survivalvscreative.models.PlayerData;
import com.survivalvscreative.models.Team;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;

import java.util.Locale;
import java.util.Set;

public final class GamemodeListener implements Listener {
    /** Perintah yang argumen pertamanya adalah mode, bukan nama pemain. */
    private static final Set<String> GENERIC = Set.of("gamemode", "gm", "egamemode", "egm", "gmt", "egmt");

    private final SurvivalVsCreative plugin;

    public GamemodeListener(SurvivalVsCreative plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!plugin.game().isRunning()) return;
        String[] parts = event.getMessage().substring(1).trim().split("\\s+");
        String label = parts[0].toLowerCase(Locale.ROOT);
        if (!plugin.essentials().isGamemodeCommand(label)) return;

        Player player = event.getPlayer();
        if (player.hasPermission(PlayerManager.BYPASS)) return;
        PlayerData d = plugin.playerManager().data(player);

        String blocked = null;
        if (plugin.playerManager().isSpectating(d)) blocked = "gamemode.blocked-spectator";
        else if (d.team == Team.SURVIVAL) blocked = "gamemode.blocked-survival";
        else if (plugin.playerManager().creativeForcedSurvival()) blocked = "gamemode.blocked-war";
        else if (targetsOther(player, label.substring(label.indexOf(':') + 1), parts)) {
            blocked = "gamemode.blocked-others";
        }
        if (blocked != null) {
            event.setCancelled(true);
            plugin.messages().send(player, blocked);
        }
    }

    private boolean targetsOther(Player player, String label, String[] parts) {
        if (GENERIC.contains(label)) {
            if (parts.length > 2) return !parts[2].equalsIgnoreCase(player.getName());
            if (parts.length == 2) {
                Player named = Bukkit.getPlayerExact(parts[1]);
                return named != null && !named.equals(player);
            }
            return false;
        }
        return parts.length > 1 && !parts[1].equalsIgnoreCase(player.getName());
    }

    /** Spectator tetap spectator sampai pertandingan selesai. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        if (!plugin.game().isRunning() || event.getNewGameMode() == GameMode.SPECTATOR) return;
        Player player = event.getPlayer();
        if (player.hasPermission(PlayerManager.BYPASS)) return;
        if (plugin.playerManager().isSpectating(plugin.playerManager().data(player))) {
            event.setCancelled(true);
        }
    }
}
