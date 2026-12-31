package com.survivalvscreative.managers;

import com.survivalvscreative.SurvivalVsCreative;
import com.survivalvscreative.models.*;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Satu-satunya tempat yang menerapkan gamemode sesuai keadaan pertandingan. */
public final class PlayerManager {
    public static final String BYPASS = "survivalvscreative.bypass";

    private final SurvivalVsCreative plugin;

    public PlayerManager(SurvivalVsCreative plugin) {
        this.plugin = plugin;
    }

    public PlayerData data(Player player) {
        return plugin.store().data(player.getUniqueId(), player.getName());
    }

    public boolean isSpectating(PlayerData d) {
        return d.team == null || d.eliminated;
    }

    public boolean creativeForcedSurvival() {
        return plugin.store().warMode
                && "SURVIVAL".equalsIgnoreCase(plugin.getConfig().getString("war.creative-team-gamemode", "KEEP"));
    }

    public boolean mayChangeGamemode(PlayerData d) {
        return plugin.game().isRunning() && d.team == Team.CREATIVE && !d.eliminated && !creativeForcedSurvival();
    }

    public void enforce(Player player) {
        PlayerData d = data(player);
        if (plugin.game().isRunning()) {
            if (!player.isDead()) {
                if (isSpectating(d)) {
                    d.spectator = true;
                    d.needsReset = true;
                    player.setGameMode(GameMode.SPECTATOR);
                } else {
                    if (d.team == Team.CREATIVE && creativeForcedSurvival() && player.isFlying()) {
                        // Cegah mati jatuh saat dipaksa keluar dari creative
                        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 600, 0));
                    }
                    if (d.team == Team.SURVIVAL || creativeForcedSurvival()) player.setGameMode(GameMode.SURVIVAL);
                    else if (d.savedMode != null) player.setGameMode(d.savedMode);
                    else if (d.spectator) player.setGameMode(GameMode.CREATIVE);
                    d.spectator = false;
                    d.savedMode = null;
                }
            }
        } else if (d.needsReset && !player.isDead()) {
            reset(player, d);
        }
        plugin.essentials().setGamemodeAccess(player, mayChangeGamemode(d));
    }

    public void enforceAll() {
        Bukkit.getOnlinePlayers().forEach(this::enforce);
    }

    public void enforceLater(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                enforce(player);
                plugin.scoreboard().update(player);
                plugin.store().save();
            }
        });
    }

    private void reset(Player player, PlayerData d) {
        GameMode mode = GameMode.SURVIVAL;
        String configured = plugin.getConfig().getString("game.lobby-gamemode", "SURVIVAL");
        for (GameMode candidate : GameMode.values()) {
            if (candidate.name().equalsIgnoreCase(configured)) mode = candidate;
        }
        player.setGameMode(mode);
        if (plugin.getConfig().getBoolean("game.teleport-to-lobby-on-stop", true)) teleport(player, SpawnType.LOBBY);
        d.needsReset = false;
        d.spectator = false;
        d.savedMode = null;
    }

    public Location spawn(SpawnType type) {
        SpawnPoint point = plugin.store().spawns().get(type);
        return point == null ? null : point.toLocation();
    }

    public void teleport(Player player, SpawnType type) {
        Location location = spawn(type);
        if (location != null) player.teleport(location);
    }
}
