package com.elementalmythics.ability;

import com.elementalmythics.data.DataStore;

import java.util.UUID;

public final class CooldownManager {
    private final DataStore data;

    public CooldownManager(DataStore data) {
        this.data = data;
    }

    public long remainingMillis(UUID player, String key) {
        return Math.max(0L, data.cooldownEnd(player, key) - System.currentTimeMillis());
    }

    public boolean ready(UUID player, String key) {
        return remainingMillis(player, key) <= 0L;
    }

    public void start(UUID player, String key, long durationMillis) {
        data.setCooldownEnd(player, key, System.currentTimeMillis() + Math.max(0L, durationMillis));
    }

    public int counter(UUID player, String key, int fallback) {
        return data.counter(player, key, fallback);
    }

    public void counter(UUID player, String key, int value) {
        data.setCounter(player, key, value);
    }

    public String formatRemaining(UUID player, String key) {
        long seconds = Math.max(1, (remainingMillis(player, key) + 999) / 1000);
        return seconds >= 60 ? (seconds / 60) + "m " + (seconds % 60) + "s" : seconds + "s";
    }
}
