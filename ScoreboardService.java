package com.survivalvscreative.scoreboard;

import com.survivalvscreative.SurvivalVsCreative;
import com.survivalvscreative.managers.MessageManager;
import com.survivalvscreative.models.PlayerData;
import com.survivalvscreative.models.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.*;

public final class ScoreboardService {
    private static final int MAX_LINES = 15;

    private final SurvivalVsCreative plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private BukkitTask task;

    public ScoreboardService(SurvivalVsCreative plugin) {
        this.plugin = plugin;
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("scoreboard.enabled", true);
    }

    public void start() {
        shutdown();
        if (!enabled()) return;
        long interval = Math.max(10, plugin.getConfig().getInt("scoreboard.update-interval-ticks", 20));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, 1L, interval);
    }

    public void updateAll() {
        Bukkit.getOnlinePlayers().forEach(this::update);
    }

    public void update(Player player) {
        if (!enabled()) return;
        Scoreboard board = boards.computeIfAbsent(player.getUniqueId(),
                id -> Bukkit.getScoreboardManager().getNewScoreboard());
        Objective objective = board.getObjective("svc");
        if (objective == null) {
            objective = board.registerNewObjective("svc", Criteria.DUMMY,
                    plugin.messages().component("scoreboard.title"));
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        }
        objective.displayName(plugin.messages().component("scoreboard.title"));

        PlayerData d = plugin.playerManager().data(player);
        Object[] values = {
                "player", player.getName(),
                "state", plugin.messages().text("state-names." + plugin.game().state().name().toLowerCase(Locale.ROOT)),
                "team", plugin.teams().displayName(d.team),
                "survival", plugin.teams().count(Team.SURVIVAL),
                "creative", plugin.teams().count(Team.CREATIVE),
                "war", plugin.messages().text("war-names." + (plugin.store().warMode ? "on" : "off")),
                "eliminated", plugin.teams().eliminated()
        };
        List<String> lines = plugin.messages().list("scoreboard.lines");
        int size = Math.min(MAX_LINES, lines.size());
        for (int i = 0; i < MAX_LINES; i++) {
            String entry = ChatColor.values()[i].toString();
            if (i >= size) {
                board.resetScores(entry);
                continue;
            }
            org.bukkit.scoreboard.Team row = board.getTeam("line" + i);
            if (row == null) {
                row = board.registerNewTeam("line" + i);
                row.addEntry(entry);
            }
            row.prefix(MessageManager.color(MessageManager.fill(lines.get(i), values)));
            objective.getScore(entry).setScore(size - i);
        }
        if (player.getScoreboard() != board) player.setScoreboard(board);
    }

    public void remove(Player player) {
        Scoreboard board = boards.remove(player.getUniqueId());
        if (board != null && player.getScoreboard() == board) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    public void shutdown() {
        if (task != null) task.cancel();
        task = null;
        Bukkit.getOnlinePlayers().forEach(this::remove);
        boards.clear();
    }
}
