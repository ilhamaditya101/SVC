package com.survivalvscreative.commands;

import com.survivalvscreative.SurvivalVsCreative;
import com.survivalvscreative.models.*;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.*;

public final class SvCommand implements TabExecutor {
    private static final String USE = "survivalvscreative.use";
    private static final String ADMIN = "survivalvscreative.admin";
    private static final List<String> PLAYER_SUBS = List.of("help", "status", "info", "team", "war");
    private static final List<String> ADMIN_SUBS =
            List.of("start", "stop", "restart", "reload", "forceteam", "setspawn");

    private final SurvivalVsCreative plugin;

    public SvCommand(SurvivalVsCreative plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        if (!PLAYER_SUBS.contains(sub) && !ADMIN_SUBS.contains(sub)) {
            plugin.messages().send(sender, "errors.unknown-command");
            return true;
        }
        if (!sender.hasPermission(ADMIN_SUBS.contains(sub) ? ADMIN : USE)) {
            plugin.messages().send(sender, "errors.no-permission");
            return true;
        }
        switch (sub) {
            case "help" -> plugin.messages().sendList(sender, "help.lines");
            case "status" -> status(sender);
            case "info" -> info(sender);
            case "team" -> team(sender);
            case "start" -> plugin.game().start(sender);
            case "stop" -> plugin.game().stop(sender);
            case "restart" -> plugin.game().restart(sender);
            case "reload" -> {
                plugin.reloadAll();
                plugin.messages().send(sender, "reload.done");
            }
            case "war" -> war(sender, args);
            case "forceteam" -> forceTeam(sender, args);
            case "setspawn" -> setSpawn(sender, args);
            default -> plugin.messages().send(sender, "errors.unknown-command");
        }
        return true;
    }

    private String warName() {
        return plugin.messages().text("war-names." + (plugin.store().warMode ? "on" : "off"));
    }

    private void status(CommandSender sender) {
        plugin.messages().sendList(sender, "status.lines",
                "state", plugin.messages().text("state-names." + plugin.game().state().name().toLowerCase(Locale.ROOT)),
                "war", warName(),
                "survival", plugin.teams().count(Team.SURVIVAL),
                "survival_alive", plugin.teams().alive(Team.SURVIVAL),
                "creative", plugin.teams().count(Team.CREATIVE),
                "creative_alive", plugin.teams().alive(Team.CREATIVE),
                "eliminated", plugin.teams().eliminated());
    }

    private void info(CommandSender sender) {
        long seconds = plugin.game().isRunning()
                ? (System.currentTimeMillis() - plugin.store().startedAt) / 1000 : 0;
        List<String> spawns = plugin.store().spawns().keySet().stream().map(SpawnType::key).toList();
        plugin.messages().sendList(sender, "info.lines",
                "version", plugin.getDescription().getVersion(),
                "match", plugin.store().matchId,
                "duration", String.format("%02d:%02d", seconds / 60, seconds % 60),
                "online", Bukkit.getOnlinePlayers().size(),
                "min", plugin.game().minPlayers(),
                "spawns", spawns.isEmpty() ? plugin.messages().text("spawn-names.none") : String.join(", ", spawns));
    }

    private void team(CommandSender sender) {
        if (sender instanceof Player player) {
            PlayerData d = plugin.playerManager().data(player);
            plugin.messages().send(sender, "team.yours", "team", plugin.teams().displayName(d.team));
        }
        for (Team team : Team.values()) {
            plugin.messages().send(sender, "match.team-list",
                    "team", plugin.teams().displayName(team), "members", plugin.teams().memberNames(team));
        }
    }

    private void war(CommandSender sender, String[] args) {
        String action = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
        if (action.equals("status")) {
            plugin.messages().send(sender, "war.status", "war", warName());
        } else if (action.equals("enable") || action.equals("disable")) {
            if (!sender.hasPermission(ADMIN)) plugin.messages().send(sender, "errors.no-permission");
            else plugin.game().setWarMode(sender, action.equals("enable"));
        } else {
            plugin.messages().send(sender, "errors.usage-war");
        }
    }

    private void forceTeam(CommandSender sender, String[] args) {
        if (args.length == 3) {
            for (Team team : Team.values()) {
                if (team.key().equalsIgnoreCase(args[2])) {
                    plugin.teams().forceTeam(sender, args[1], team);
                    return;
                }
            }
        }
        plugin.messages().send(sender, "errors.usage-forceteam");
    }

    private void setSpawn(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "errors.players-only");
            return;
        }
        if (args.length == 2) {
            for (SpawnType type : SpawnType.values()) {
                if (type.key().equalsIgnoreCase(args[1])) {
                    plugin.store().spawns().put(type, SpawnPoint.of(player.getLocation()));
                    plugin.store().save();
                    plugin.messages().send(sender, "spawn.set", "type", type.key());
                    return;
                }
            }
        }
        plugin.messages().send(sender, "errors.usage-setspawn");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        boolean admin = sender.hasPermission(ADMIN);
        if (args.length == 1) {
            if (sender.hasPermission(USE)) options.addAll(PLAYER_SUBS);
            if (admin) options.addAll(ADMIN_SUBS);
        } else if (args.length == 2) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "war" -> {
                    options.add("status");
                    if (admin) options.addAll(List.of("enable", "disable"));
                }
                case "forceteam" -> {
                    if (admin) Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
                }
                case "setspawn" -> {
                    if (admin) for (SpawnType type : SpawnType.values()) options.add(type.key());
                }
                default -> {
                }
            }
        } else if (args.length == 3 && admin && args[0].equalsIgnoreCase("forceteam")) {
            for (Team team : Team.values()) options.add(team.key());
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
