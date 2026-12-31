package com.survivalvscreative.managers;

import com.survivalvscreative.SurvivalVsCreative;
import com.survivalvscreative.models.*;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.stream.Collectors;

public final class TeamManager {
    private final SurvivalVsCreative plugin;

    public TeamManager(SurvivalVsCreative plugin) {
        this.plugin = plugin;
    }

    public long count(Team team) {
        return plugin.store().players().stream().filter(d -> d.team == team).count();
    }

    public long alive(Team team) {
        return plugin.store().players().stream().filter(d -> d.team == team && !d.eliminated).count();
    }

    public long eliminated() {
        return plugin.store().players().stream().filter(d -> d.eliminated).count();
    }

    public String displayName(Team team) {
        return plugin.messages().text("team-names." + (team == null ? "none" : team.key()));
    }

    public String memberNames(Team team) {
        String names = plugin.store().players().stream().filter(d -> d.team == team)
                .map(d -> d.name).collect(Collectors.joining(", "));
        return names.isEmpty() ? "-" : names;
    }

    public void clearMatchData() {
        for (PlayerData d : plugin.store().players()) {
            d.team = null;
            d.eliminated = false;
            d.pendingRespawn = false;
            d.savedMode = null;
        }
    }

    public void forceTeam(CommandSender sender, String name, Team team) {
        UUID id = null;
        String realName = name;
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            id = online.getUniqueId();
            realName = online.getName();
        } else {
            for (PlayerData d : plugin.store().players()) {
                if (d.name.equalsIgnoreCase(name)) {
                    id = d.uuid;
                    realName = d.name;
                }
            }
            if (id == null) {
                OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
                if (cached != null) id = cached.getUniqueId();
            }
        }
        if (id == null) {
            plugin.messages().send(sender, "errors.player-not-found", "player", name);
            return;
        }

        if (!plugin.game().isRunning()) {
            plugin.store().presets().put(id, team);
            plugin.store().save();
            plugin.messages().send(sender, "forceteam.preset", "player", realName, "team", displayName(team));
            return;
        }

        PlayerData d = plugin.store().data(id, realName);
        d.team = team;
        d.needsReset = true;
        if (!d.eliminated) d.savedMode = team.gameMode();
        plugin.messages().send(sender, "forceteam.changed", "player", realName, "team", displayName(team));
        if (d.eliminated) plugin.messages().send(sender, "forceteam.eliminated-note");
        if (online != null) {
            if (!d.eliminated && plugin.getConfig().getBoolean("game.teleport-to-team-spawn", true)) {
                plugin.playerManager().teleport(online, SpawnType.of(team));
            }
            plugin.playerManager().enforce(online);
            plugin.messages().send(online, "forceteam.notify", "team", displayName(team));
        }
        plugin.store().save();
        plugin.scoreboard().updateAll();
    }
}
