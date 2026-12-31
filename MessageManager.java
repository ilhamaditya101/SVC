package com.survivalvscreative.managers;

import com.survivalvscreative.SurvivalVsCreative;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

public final class MessageManager {
    private static final Pattern HEX_TAG = Pattern.compile("<#([A-Fa-f0-9]{6})>");
    private static final LegacyComponentSerializer SERIALIZER =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private final SurvivalVsCreative plugin;
    private YamlConfiguration yaml;

    public MessageManager(SurvivalVsCreative plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) plugin.saveResource("messages.yml", false);
        yaml = YamlConfiguration.loadConfiguration(file);
        InputStream defaults = plugin.getResource("messages.yml");
        if (defaults != null) {
            yaml.setDefaults(YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaults, StandardCharsets.UTF_8)));
        }
    }

    /** Placeholder diberikan berpasangan: "player", "Steve". */
    public String text(String path, Object... pairs) {
        // getString(path, def) melewati default bawaan, jadi cek null secara manual
        String value = yaml.getString(path);
        return fill(value == null ? path : value, pairs);
    }

    public List<String> list(String path) {
        return yaml.getStringList(path);
    }

    public static String fill(String value, Object... pairs) {
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            value = value.replace("{" + pairs[i] + "}", String.valueOf(pairs[i + 1]));
        }
        return value;
    }

    public static Component color(String value) {
        return SERIALIZER.deserialize(HEX_TAG.matcher(value).replaceAll("&#$1"));
    }

    public Component component(String path, Object... pairs) {
        return color(text(path, pairs));
    }

    public void send(CommandSender to, String path, Object... pairs) {
        String message = text(path, pairs);
        if (!message.isEmpty()) to.sendMessage(color(text("prefix") + message));
    }

    public void sendList(CommandSender to, String path, Object... pairs) {
        for (String line : list(path)) to.sendMessage(color(fill(line, pairs)));
    }

    public void broadcast(String path, Object... pairs) {
        for (Player player : Bukkit.getOnlinePlayers()) send(player, path, pairs);
        send(Bukkit.getConsoleSender(), path, pairs);
    }
}
