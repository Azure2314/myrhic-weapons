package com.elementalmythics.ability;

import com.elementalmythics.data.DataStore;

import java.util.List;
import java.util.UUID;

public final class TrustManager {
    private final DataStore data;

    public TrustManager(DataStore data) {
        this.data = data;
    }

    public boolean isTrusted(UUID owner, UUID target) {
        return owner.equals(target) || data.isTrusted(owner, target);
    }

    public boolean trust(UUID owner, UUID target) {
        return data.addTrust(owner, target);
    }

    public boolean untrust(UUID owner, UUID target) {
        return data.removeTrust(owner, target);
    }

    public List<UUID> list(UUID owner) {
        return data.trustList(owner);
    }
}
