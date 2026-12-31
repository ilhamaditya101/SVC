package com.survivalvscreative;

import com.survivalvscreative.commands.SvCommand;
import com.survivalvscreative.integrations.EssentialsHook;
import com.survivalvscreative.listeners.ConnectionListener;
import com.survivalvscreative.listeners.DeathListener;
import com.survivalvscreative.listeners.GamemodeListener;
import com.survivalvscreative.managers.GameManager;
import com.survivalvscreative.managers.MessageManager;
import com.survivalvscreative.managers.PlayerManager;
import com.survivalvscreative.managers.TeamManager;
import com.survivalvscreative.scoreboard.ScoreboardService;
import com.survivalvscreative.storage.DataStore;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class SurvivalVsCreative extends JavaPlugin {
    private MessageManager messages;
    private DataStore store;
    private EssentialsHook essentials;
    private PlayerManager playerManager;
    private TeamManager teams;
    private GameManager game;
    private ScoreboardService scoreboard;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        messages = new MessageManager(this);
        messages.load();
        store = new DataStore(this);
        store.load();
        essentials = new EssentialsHook(this);
        playerManager = new PlayerManager(this);
        teams = new TeamManager(this);
        game = new GameManager(this);
        scoreboard = new ScoreboardService(this);

        PluginManager manager = getServer().getPluginManager();
        manager.registerEvents(new ConnectionListener(this), this);
        manager.registerEvents(new DeathListener(this), this);
        manager.registerEvents(new GamemodeListener(this), this);

        PluginCommand command = getCommand("sv");
        SvCommand executor = new SvCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(executor);

        game.restore();
        playerManager.enforceAll();
        scoreboard.start();
    }

    @Override
    public void onDisable() {
        if (game == null) return;
        game.shutdown();
        scoreboard.shutdown();
        essentials.shutdown();
        store.save();
    }

    public void reloadAll() {
        reloadConfig();
        messages.load();
        scoreboard.start();
        playerManager.enforceAll();
    }

    public MessageManager messages() {
        return messages;
    }

    public DataStore store() {
        return store;
    }

    public EssentialsHook essentials() {
        return essentials;
    }

    public PlayerManager playerManager() {
        return playerManager;
    }

    public TeamManager teams() {
        return teams;
    }

    public GameManager game() {
        return game;
    }

    public ScoreboardService scoreboard() {
        return scoreboard;
    }
}
