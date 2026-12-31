package com.survivalvscreative.storage;

import com.survivalvscreative.SurvivalVsCreative;
import com.survivalvscreative.models.*;
import org.bukkit.GameMode;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

public final class DataStore {
    private final SurvivalVsCreative plugin;
    private final File file;
    private final Map<UUID, PlayerData> players = new LinkedHashMap<>();
    private final Map<UUID, Team> presets = new LinkedHashMap<>();
    private final Map<SpawnType, SpawnPoint> spawns = new EnumMap<>(SpawnType.class);
    private final Map<String, Map<String, Object>> history = new LinkedHashMap<>();

    public GameState state = GameState.WAITING;
    public boolean warMode;
    public String matchId = "-";
    public long startedAt;

    public DataStore(SurvivalVsCreative plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public PlayerData data(UUID uuid, String name) {
        PlayerData d = players.computeIfAbsent(uuid, id -> new PlayerData(id, name));
        d.name = name;
        return d;
    }

    public PlayerData find(UUID uuid) {
        return players.get(uuid);
    }

    public Collection<PlayerData> players() {
        return players.values();
    }

    public Map<UUID, Team> presets() {
        return presets;
    }

    public Map<SpawnType, SpawnPoint> spawns() {
        return spawns;
    }

    public void addHistory(String id, Map<String, Object> entry) {
        history.put(id, entry);
        int limit = Math.max(1, plugin.getConfig().getInt("data.history-limit", 20));
        Iterator<String> it = history.keySet().iterator();
        while (history.size() > limit && it.hasNext()) {
            it.next();
            it.remove();
        }
    }

    public void load() {
        if (!file.exists()) {
            warMode = plugin.getConfig().getBoolean("war.enabled-by-default", false);
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException ex) {
            File backup = new File(file.getParentFile(), "data-rusak-" + System.currentTimeMillis() + ".yml");
            plugin.getLogger().severe("data.yml rusak, dicadangkan ke " + backup.getName() + ": " + ex.getMessage());
            if (!file.renameTo(backup)) plugin.getLogger().severe("Gagal mencadangkan data.yml");
            return;
        }
        state = parse(GameState.class, yaml.getString("state"), GameState.WAITING);
        warMode = yaml.getBoolean("war-mode");
        matchId = yaml.getString("match.id", "-");
        startedAt = yaml.getLong("match.started-at");

        for (SpawnType type : SpawnType.values()) {
            ConfigurationSection s = yaml.getConfigurationSection("spawns." + type.key());
            if (s != null && s.getString("world") != null) {
                spawns.put(type, new SpawnPoint(s.getString("world"), s.getDouble("x"), s.getDouble("y"),
                        s.getDouble("z"), (float) s.getDouble("yaw"), (float) s.getDouble("pitch")));
            }
        }
        ConfigurationSection pre = yaml.getConfigurationSection("presets");
        if (pre != null) {
            for (String key : pre.getKeys(false)) {
                UUID id = uuid(key);
                Team team = parse(Team.class, pre.getString(key), null);
                if (id != null && team != null) presets.put(id, team);
            }
        }
        ConfigurationSection all = yaml.getConfigurationSection("players");
        if (all != null) {
            for (String key : all.getKeys(false)) {
                UUID id = uuid(key);
                ConfigurationSection s = all.getConfigurationSection(key);
                if (id == null || s == null) continue;
                PlayerData d = new PlayerData(id, s.getString("name", "?"));
                d.team = parse(Team.class, s.getString("team"), null);
                d.eliminated = s.getBoolean("eliminated");
                d.spectator = s.getBoolean("spectator");
                d.needsReset = s.getBoolean("needs-reset");
                d.pendingRespawn = s.getBoolean("pending-respawn");
                d.savedMode = parse(GameMode.class, s.getString("saved-mode"), null);
                players.put(id, d);
            }
        }
        ConfigurationSection past = yaml.getConfigurationSection("history");
        if (past != null) {
            for (String key : past.getKeys(false)) {
                ConfigurationSection s = past.getConfigurationSection(key);
                if (s != null) history.put(key, s.getValues(false));
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("state", state.name());
        yaml.set("war-mode", warMode);
        yaml.set("match.id", matchId);
        yaml.set("match.started-at", startedAt);
        spawns.forEach((type, p) -> {
            String path = "spawns." + type.key() + ".";
            yaml.set(path + "world", p.world());
            yaml.set(path + "x", p.x());
            yaml.set(path + "y", p.y());
            yaml.set(path + "z", p.z());
            yaml.set(path + "yaw", (double) p.yaw());
            yaml.set(path + "pitch", (double) p.pitch());
        });
        presets.forEach((id, team) -> yaml.set("presets." + id, team.name()));
        for (PlayerData d : players.values()) {
            String path = "players." + d.uuid + ".";
            yaml.set(path + "name", d.name);
            yaml.set(path + "team", d.team == null ? null : d.team.name());
            yaml.set(path + "eliminated", d.eliminated);
            yaml.set(path + "spectator", d.spectator);
            yaml.set(path + "needs-reset", d.needsReset);
            yaml.set(path + "pending-respawn", d.pendingRespawn);
            yaml.set(path + "saved-mode", d.savedMode == null ? null : d.savedMode.name());
        }
        history.forEach((id, entry) -> yaml.createSection("history." + id, entry));

        File tmp = new File(file.getParentFile(), "data.yml.tmp");
        try {
            yaml.save(tmp);
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            plugin.getLogger().severe("Gagal menyimpan data.yml: " + ex.getMessage());
        }
    }

    private static UUID uuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, E fallback) {
        if (value == null) return fallback;
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }
}
