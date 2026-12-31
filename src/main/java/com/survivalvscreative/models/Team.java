package com.survivalvscreative.models;

import org.bukkit.GameMode;

import java.util.Locale;

public enum Team {
    SURVIVAL(GameMode.SURVIVAL),
    CREATIVE(GameMode.CREATIVE);

    private final GameMode gameMode;

    Team(GameMode gameMode) {
        this.gameMode = gameMode;
    }

    public GameMode gameMode() {
        return gameMode;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
