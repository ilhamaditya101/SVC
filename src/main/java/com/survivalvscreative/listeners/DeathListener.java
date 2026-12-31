package com.survivalvscreative.listeners;

import com.survivalvscreative.SurvivalVsCreative;
import com.survivalvscreative.models.PlayerData;
import com.survivalvscreative.models.SpawnType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class DeathListener implements Listener {
    private final SurvivalVsCreative plugin;

    public DeathListener(SurvivalVsCreative plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.game().isRunning()) return;
        Player player = event.getEntity();
        PlayerData d = plugin.playerManager().data(player);
        if (plugin.playerManager().isSpectating(d)) return;

        d.pendingRespawn = true;
        d.savedMode = null;
        if (plugin.store().warMode) {
            plugin.game().eliminate(player, d);
            if (plugin.getConfig().getBoolean("war.auto-respawn", true)) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline() && player.isDead()) player.spigot().respawn();
                }, 2L);
            }
        }
        plugin.store().save();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        PlayerData d = plugin.playerManager().data(player);

        if (plugin.game().isRunning()) {
            // Respawn non-peserta, atau bukan karena kematian (mis. keluar dari End)
            if (!d.pendingRespawn) {
                if (plugin.playerManager().isSpectating(d)) plugin.playerManager().enforceLater(player);
                return;
            }
            if (d.eliminated) {
                Location death = player.getLocation();
                if (death.getY() > death.getWorld().getMinHeight()) event.setRespawnLocation(death);
                else useSpawn(event, SpawnType.of(d.team));
            } else if (d.team != null) {
                d.savedMode = d.team.gameMode();
                if (plugin.getConfig().getBoolean("respawn.use-team-spawn", true)) {
                    useSpawn(event, SpawnType.of(d.team));
                }
            }
        } else if (d.needsReset) {
            useSpawn(event, SpawnType.LOBBY);
        }
        d.pendingRespawn = false;
        plugin.playerManager().enforceLater(player);
    }

    private void useSpawn(PlayerRespawnEvent event, SpawnType type) {
        Location location = plugin.playerManager().spawn(type);
        if (location != null) event.setRespawnLocation(location);
    }
}
