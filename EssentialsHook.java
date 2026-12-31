package com.survivalvscreative.integrations;

import com.earth2me.essentials.IEssentials;
import com.earth2me.essentials.User;
import com.survivalvscreative.SurvivalVsCreative;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;

import java.util.*;

/**
 * Akses gamemode diberikan lewat PermissionAttachment per pemain (sementara),
 * sehingga permission global EssentialsX tidak pernah diubah.
 */
public final class EssentialsHook {
    private static final String[] NODES = {
            "essentials.gamemode", "essentials.gamemode.all", "essentials.gamemode.survival",
            "essentials.gamemode.creative", "essentials.gamemode.adventure", "essentials.gamemode.spectator"
    };

    private final SurvivalVsCreative plugin;
    private final IEssentials essentials;
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();

    public EssentialsHook(SurvivalVsCreative plugin) {
        this.plugin = plugin;
        this.essentials = (IEssentials) Bukkit.getPluginManager().getPlugin("Essentials");
    }

    /** Mengenali /gmc, /gms, /gma, /gmsp, /gamemode, /gm, namespace, dan semua alias lain. */
    public boolean isGamemodeCommand(String label) {
        Command command = Bukkit.getCommandMap().getCommand(label);
        return command != null && command.getName().equalsIgnoreCase("gamemode");
    }

    public void setGamemodeAccess(Player player, boolean allowed) {
        boolean has = attachments.containsKey(player.getUniqueId());
        if (allowed == has) return;
        if (allowed) {
            PermissionAttachment attachment = player.addAttachment(plugin);
            for (String node : NODES) attachment.setPermission(node, true);
            attachments.put(player.getUniqueId(), attachment);
            player.updateCommands();
        } else {
            remove(player);
        }
    }

    public void remove(Player player) {
        PermissionAttachment attachment = attachments.remove(player.getUniqueId());
        if (attachment != null) {
            player.removeAttachment(attachment);
            player.updateCommands();
        }
    }

    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) remove(player);
        attachments.clear();
    }

    public boolean isVanished(Player player) {
        User user = essentials.getUser(player);
        return user != null && user.isVanished();
    }

    public void disableGodMode(Player player) {
        User user = essentials.getUser(player);
        if (user != null) user.setGodModeEnabled(false);
    }
}
