package com.survivalvscreative.models;

import org.bukkit.GameMode;

import java.util.UUID;

public final class PlayerData {
    public final UUID uuid;
    public String name;
    public Team team;
    public boolean eliminated;
    /** Dijadikan spectator oleh plugin. */
    public boolean spectator;
    /** Perlu dikembalikan ke kondisi lobby setelah match berakhir. */
    public boolean needsReset;
    public boolean pendingRespawn;
    /** Gamemode yang harus dipulihkan satu kali (join/respawn). */
    public GameMode savedMode;

    public PlayerData(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }
}
