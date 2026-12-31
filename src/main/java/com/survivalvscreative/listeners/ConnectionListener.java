package com.survivalvscreative.listeners;

import com.survivalvscreative.SurvivalVsCreative;
import com.survivalvscreative.managers.PlayerManager;
import com.survivalvscreative.models.PlayerData;
import com.survivalvscreative.models.Team;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ConnectionListener implements Listener {
    private final SurvivalVsCreative plugin;

    public ConnectionListener(SurvivalVsCreative plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PlayerData d = plugin.playerManager().data(player);
        if (plugin.game().isRunning()) {
            if (d.team == null) plugin.messages().send(player, "join.spectator");
            else if (d.eliminated) plugin.messages().send(player, "join.eliminated");
            else plugin.messages().send(player, "join.rejoin", "team", plugin.teams().displayName(d.team));
        }
        plugin.playerManager().enforceLater(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.game().rememberMode(player);
        plugin.essentials().remove(player);
        plugin.scoreboard().remove(player);
        plugin.store().save();
    }

    /** Mencegah plugin per-world mengubah gamemode Survival atau spectator. */
    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (!plugin.game().isRunning() || player.hasPermission(PlayerManager.BYPASS)) return;
        PlayerData d = plugin.playerManager().data(player);
        if (plugin.playerManager().isSpectating(d) || d.team == Team.SURVIVAL) {
            plugin.playerManager().enforceLater(player);
        }
    }
}
