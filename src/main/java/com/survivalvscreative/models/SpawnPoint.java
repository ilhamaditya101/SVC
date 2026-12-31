package com.survivalvscreative.models;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/** Lokasi disimpan sebagai nama world agar aman walau world dimuat belakangan. */
public record SpawnPoint(String world, double x, double y, double z, float yaw, float pitch) {

    public static SpawnPoint of(Location l) {
        return new SpawnPoint(l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
    }

    /** @return null bila world tidak dimuat */
    public Location toLocation() {
        World w = Bukkit.getWorld(world);
        return w == null ? null : new Location(w, x, y, z, yaw, pitch);
    }
}
