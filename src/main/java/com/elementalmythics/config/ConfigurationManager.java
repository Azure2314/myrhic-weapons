package com.elementalmythics.config;

import com.elementalmythics.ElementalMythicsPlugin;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

public final class ConfigurationManager {
    private final ElementalMythicsPlugin plugin;

    public ConfigurationManager(ElementalMythicsPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        plugin.reloadConfig();
    }

    public FileConfiguration config() {
        return plugin.getConfig();
    }

    public String string(String path, String fallback) {
        return config().getString(path, fallback);
    }

    public int integer(String path, int fallback) {
        return config().getInt(path, fallback);
    }

    public double decimal(String path, double fallback) {
        return config().getDouble(path, fallback);
    }

    public boolean bool(String path, boolean fallback) {
        return config().getBoolean(path, fallback);
    }

    public List<String> strings(String path) {
        return config().getStringList(path);
    }
}
