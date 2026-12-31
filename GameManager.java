package com.survivalvscreative.managers;

import com.survivalvscreative.SurvivalVsCreative;
import com.survivalvscreative.models.*;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class GameManager {
    private final SurvivalVsCreative plugin;
    private final Random random = new Random();
    private BukkitTask countdown;
    private BukkitTask autoEnd;

    public GameManager(SurvivalVsCreative plugin) {
        this.plugin = plugin;
    }

    public GameState state() {
        return plugin.store().state;
    }

    public boolean isRunning() {
        return state() == GameState.RUNNING;
    }

    /** Dipanggil saat plugin aktif, sesudah data dimuat. */
    public void restore() {
        if (state() == GameState.STARTING) plugin.store().state = GameState.WAITING;
        if (isRunning() && !plugin.getConfig().getBoolean("game.resume-after-restart", true)) endMatch();
        plugin.store().save();
    }

    public void start(CommandSender sender) {
        if (state() == GameState.STARTING) {
            plugin.messages().send(sender, "start.already-starting");
            return;
        }
        if (isRunning()) {
            plugin.messages().send(sender, "start.already-running");
            return;
        }
        int count = eligible().size();
        if (count < minPlayers()) {
            plugin.messages().send(sender, "start.not-enough", "min", minPlayers(), "count", count);
            return;
        }
        plugin.store().state = GameState.STARTING;
        plugin.store().save();
        plugin.scoreboard().updateAll();

        int total = Math.max(0, plugin.getConfig().getInt("game.countdown-seconds", 10));
        List<Integer> announce = plugin.getConfig().getIntegerList("game.announce-at");
        int[] left = {total};
        countdown = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (left[0] <= 0) {
                cancelCountdown();
                launch();
                return;
            }
            if (left[0] == total || announce.contains(left[0])) announceCountdown(left[0]);
            left[0]--;
        }, 0L, 20L);
    }

    private void announceCountdown(int seconds) {
        plugin.messages().broadcast("countdown.chat", "seconds", seconds);
        for (Player p : Bukkit.getOnlinePlayers()) {
            title(p, plugin.messages().text("countdown.title", "seconds", seconds),
                    plugin.messages().text("countdown.subtitle"));
            sound(p, "countdown");
        }
    }

    private void launch() {
        List<Player> participants = eligible();
        if (participants.size() < minPlayers()) {
            plugin.store().state = GameState.WAITING;
            plugin.store().save();
            plugin.messages().broadcast("start.aborted");
            plugin.scoreboard().updateAll();
            return;
        }
        TeamManager teams = plugin.teams();
        teams.clearMatchData();
        List<UUID> ids = participants.stream().map(Player::getUniqueId).toList();
        Map<UUID, Team> assignment = TeamBalancer.assign(ids, plugin.store().presets(), random);
        for (Player p : participants) {
            PlayerData d = plugin.playerManager().data(p);
            d.team = assignment.get(p.getUniqueId());
            d.needsReset = true;
            d.spectator = false;
            d.savedMode = d.team.gameMode();
        }
        plugin.store().presets().clear();
        plugin.store().matchId = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        plugin.store().startedAt = System.currentTimeMillis();
        plugin.store().state = GameState.RUNNING;

        for (Player p : participants) prepare(p, plugin.playerManager().data(p));
        // Pemain online yang bukan peserta menjadi spectator
        plugin.playerManager().enforceAll();
        plugin.store().save();

        plugin.messages().broadcast("match.started");
        for (Team team : Team.values()) {
            plugin.messages().broadcast("match.team-list",
                    "team", teams.displayName(team), "members", teams.memberNames(team));
        }
        plugin.scoreboard().updateAll();
    }

    private void prepare(Player p, PlayerData d) {
        if (p.isDead()) p.spigot().respawn();
        if (plugin.getConfig().getBoolean("game.teleport-to-team-spawn", true)) {
            plugin.playerManager().teleport(p, SpawnType.of(d.team));
        }
        if (plugin.getConfig().getBoolean("essentials.disable-god-on-start", true)) {
            plugin.essentials().disableGodMode(p);
        }
        if (plugin.getConfig().getBoolean("game.heal-on-start", true)) {
            p.setHealth(p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue());
            p.setFoodLevel(20);
            p.setFireTicks(0);
        }
        String name = plugin.teams().displayName(d.team);
        plugin.messages().send(p, "match.your-team", "team", name);
        title(p, plugin.messages().text("match.team-title", "team", name),
                plugin.messages().text("match.team-subtitle"));
        sound(p, "start");
    }

    public void stop(CommandSender sender) {
        if (state() == GameState.STARTING) {
            cancelCountdown();
            plugin.store().state = GameState.STOPPED;
            plugin.store().save();
            plugin.messages().broadcast("match.cancelled");
            plugin.scoreboard().updateAll();
        } else if (isRunning()) {
            endMatch();
        } else {
            plugin.messages().send(sender, "match.nothing-to-stop");
        }
    }

    private void endMatch() {
        cancelAutoEnd();
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("started-at", plugin.store().startedAt);
        entry.put("ended-at", System.currentTimeMillis());
        for (Team team : Team.values()) entry.put(team.key(), plugin.teams().memberNames(team));
        entry.put("eliminated", plugin.store().players().stream()
                .filter(d -> d.eliminated).map(d -> d.name).toList());
        plugin.store().addHistory(plugin.store().matchId, entry);

        plugin.store().state = GameState.STOPPED;
        plugin.teams().clearMatchData();
        plugin.playerManager().enforceAll();
        plugin.store().save();
        plugin.messages().broadcast("match.stopped");
        plugin.scoreboard().updateAll();
    }

    public void restart(CommandSender sender) {
        if (state() == GameState.STARTING || isRunning()) stop(sender);
        start(sender);
    }

    public void setWarMode(CommandSender sender, boolean enabled) {
        if (plugin.store().warMode == enabled) {
            plugin.messages().send(sender, enabled ? "war.already-enabled" : "war.already-disabled");
            return;
        }
        boolean wasForced = plugin.playerManager().creativeForcedSurvival();
        plugin.store().warMode = enabled;
        if (!enabled) {
            cancelAutoEnd();
            if (wasForced && isRunning()) {
                for (PlayerData d : plugin.store().players()) {
                    if (d.team == Team.CREATIVE && !d.eliminated) d.savedMode = Team.CREATIVE.gameMode();
                }
            }
        }
        if (isRunning()) plugin.playerManager().enforceAll();
        plugin.store().save();
        plugin.messages().broadcast(enabled ? "war.enabled" : "war.disabled");
        plugin.scoreboard().updateAll();
    }

    public void eliminate(Player player, PlayerData d) {
        d.eliminated = true;
        plugin.essentials().setGamemodeAccess(player, false);
        plugin.messages().broadcast("elimination.broadcast",
                "player", player.getName(), "team", plugin.teams().displayName(d.team));
        plugin.messages().send(player, "elimination.self");
        for (Player p : Bukkit.getOnlinePlayers()) sound(p, "eliminated");
        plugin.scoreboard().updateAll();
        checkWipe(d.team);
    }

    private void checkWipe(Team loser) {
        if (plugin.teams().alive(loser) > 0) return;
        Team winner = loser == Team.SURVIVAL ? Team.CREATIVE : Team.SURVIVAL;
        if (plugin.teams().alive(winner) == 0) return;
        plugin.messages().broadcast("match.winner", "team", plugin.teams().displayName(winner));
        if (!plugin.getConfig().getBoolean("war.auto-end-on-wipe", false)) return;
        cancelAutoEnd();
        String match = plugin.store().matchId;
        autoEnd = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            autoEnd = null;
            if (isRunning() && match.equals(plugin.store().matchId)) endMatch();
        }, 100L);
    }

    public void shutdown() {
        cancelCountdown();
        cancelAutoEnd();
        if (state() == GameState.STARTING) plugin.store().state = GameState.WAITING;
        for (Player p : Bukkit.getOnlinePlayers()) rememberMode(p);
    }

    /** Menyimpan pilihan gamemode tim Creative agar pulih setelah reconnect. */
    public void rememberMode(Player p) {
        PlayerData d = plugin.playerManager().data(p);
        if (plugin.playerManager().mayChangeGamemode(d) && !p.isDead()) d.savedMode = p.getGameMode();
    }

    public List<Player> eligible() {
        boolean lobbyOnly = "lobby-world".equalsIgnoreCase(
                plugin.getConfig().getString("game.participants", "lobby-world"));
        SpawnPoint lobby = plugin.store().spawns().get(SpawnType.LOBBY);
        boolean skipVanished = plugin.getConfig().getBoolean("essentials.exclude-vanished", true);
        List<Player> result = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (lobbyOnly && lobby != null && !p.getWorld().getName().equals(lobby.world())) continue;
            if (skipVanished && plugin.essentials().isVanished(p)) continue;
            result.add(p);
        }
        return result;
    }

    public int minPlayers() {
        return Math.max(1, plugin.getConfig().getInt("game.min-players", 2));
    }

    private void cancelCountdown() {
        if (countdown != null) countdown.cancel();
        countdown = null;
    }

    private void cancelAutoEnd() {
        if (autoEnd != null) autoEnd.cancel();
        autoEnd = null;
    }

    private void title(Player p, String title, String subtitle) {
        p.showTitle(Title.title(MessageManager.color(title), MessageManager.color(subtitle),
                Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(1200), Duration.ofMillis(300))));
    }

    private void sound(Player p, String key) {
        String sound = plugin.getConfig().getString("sounds." + key, "");
        if (!sound.isEmpty()) p.playSound(p.getLocation(), sound, 1f, 1f);
    }
}
