package com.survivalvscreative.models;

import java.util.Locale;

public enum SpawnType {
    LOBBY, SURVIVAL, CREATIVE;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SpawnType of(Team team) {
        return team == Team.SURVIVAL ? SURVIVAL : CREATIVE;
    }
}
