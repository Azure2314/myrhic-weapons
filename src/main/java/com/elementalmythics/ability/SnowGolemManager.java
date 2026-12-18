package com.elementalmythics.ability;

import com.elementalmythics.ElementalMythicsPlugin;
import com.elementalmythics.item.WeaponManager;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowman;
import org.bukkit.entity.Snowball;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class SnowGolemManager {
    private final ElementalMythicsPlugin plugin;
    private final WeaponManager weapons;
    private final TrustManager trusts;
    private final Map<UUID, GuardianGroup> active = new HashMap<>();
    private BiConsumer<Player, UUID> frostbiteHandler = (player, owner) -> { };

    public SnowGolemManager(ElementalMythicsPlugin plugin, WeaponManager weapons, TrustManager trusts) {
        this.plugin = plugin;
        this.weapons = weapons;
        this.trusts = trusts;
    }

    public void setFrostbiteHandler(BiConsumer<Player, UUID> handler) {
        this.frostbiteHandler = handler;
    }

    public boolean spawn(Player owner) {
        UUID ownerId = owner.getUniqueId();
        if (active.containsKey(ownerId)) return false;
        int count = Math.max(1, Math.min(20, plugin.getConfig().getInt("abilities.frozen_guardians.count", 5)));
        int durationTicks = Math.max(20, plugin.getConfig().getInt("abilities.frozen_guardians.duration-seconds", 10) * 20);
        NamespacedKey ownerKey = weapons.guardianOwnerKey();
        NamespacedKey guardianKey = weapons.guardianKey();
        List<Snowman> golems = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / count;
            Location spawn = owner.getLocation().clone().add(Math.cos(angle) * 2.2, 0.0, Math.sin(angle) * 2.2);
            Snowman snowman = owner.getWorld().spawn(spawn, Snowman.class, entity -> {
                entity.setCustomName("§bFrost Guardian");
                entity.setCustomNameVisible(false);
                entity.setInvulnerable(true);
                entity.setCollidable(false);
                entity.setCanPickupItems(false);
                entity.setSilent(true);
                entity.setPersistent(true);
                entity.setAI(false);
                entity.getPersistentDataContainer().set(guardianKey, PersistentDataType.BYTE, (byte) 1);
                entity.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, ownerId.toString());
            });
            golems.add(snowman);
            owner.getWorld().spawnParticle(org.bukkit.Particle.SNOWFLAKE, spawn.clone().add(0, 1, 0), 18, 0.5, 0.7, 0.5, 0.03);
        }
        GuardianGroup group = new GuardianGroup(ownerId, golems);
        group.aiTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> updateTargets(group), 1L, 10L);
        group.expiryTask = plugin.getServer().getScheduler().runTaskLater(plugin, () -> removeGroup(group), durationTicks);
        active.put(ownerId, group);
        owner.sendMessage("§b" + count + " Frost Guardians have risen to defend you.");
        return true;
    }

    private void updateTargets(GuardianGroup group) {
        Player owner = plugin.getServer().getPlayer(group.ownerId);
        if (owner == null || !owner.isOnline()) {
            removeGroup(group);
            return;
        }
        double maxRange = plugin.getConfig().getDouble("abilities.frozen_guardians.target-range", 18.0);
        for (Snowman golem : new ArrayList<>(group.golems)) {
            if (!golem.isValid() || golem.isDead()) continue;
            Player nearest = null;
            double best = maxRange * maxRange;
            for (Player candidate : golem.getWorld().getPlayers()) {
                if (candidate.getUniqueId().equals(group.ownerId) || trusts.isTrusted(group.ownerId, candidate.getUniqueId())) continue;
                double distance = candidate.getLocation().distanceSquared(golem.getLocation());
                if (distance < best) {
                    best = distance;
                    nearest = candidate;
                }
            }
            golem.setTarget(nearest);
            if (nearest != null) {
                long now = System.currentTimeMillis();
                long interval = Math.max(5, plugin.getConfig().getInt("abilities.frozen_guardians.shoot-interval-ticks", 20)) * 50L;
                long nextShot = group.nextShotAt.getOrDefault(golem.getUniqueId(), 0L);
                if (now >= nextShot) {
                    org.bukkit.util.Vector direction = nearest.getEyeLocation().toVector()
                            .subtract(golem.getEyeLocation().toVector()).normalize().multiply(1.25);
                    Snowball snowball = golem.launchProjectile(Snowball.class);
                    snowball.setVelocity(direction);
                    group.nextShotAt.put(golem.getUniqueId(), now + interval);
                }
            }
            golem.getWorld().spawnParticle(org.bukkit.Particle.SNOWFLAKE, golem.getLocation().add(0, 1.1, 0), 2, 0.22, 0.3, 0.22, 0.01);
        }
    }

    public boolean isGuardian(Snowman snowman) {
        return snowman.getPersistentDataContainer().has(weapons.guardianKey(), PersistentDataType.BYTE);
    }

    public UUID guardianOwner(Snowman snowman) {
        String raw = snowman.getPersistentDataContainer().get(weapons.guardianOwnerKey(), PersistentDataType.STRING);
        try { return raw == null ? null : UUID.fromString(raw); } catch (IllegalArgumentException ignored) { return null; }
    }

    public boolean isGuardianSnowball(Snowball snowball) {
        return snowball.getPersistentDataContainer().has(weapons.guardianKey(), PersistentDataType.BYTE);
    }

    public UUID snowballOwner(Snowball snowball) {
        String raw = snowball.getPersistentDataContainer().get(weapons.guardianOwnerKey(), PersistentDataType.STRING);
        try { return raw == null ? null : UUID.fromString(raw); } catch (IllegalArgumentException ignored) { return null; }
    }

    public void tagSnowballIfGuardian(Snowball snowball) {
        if (!(snowball.getShooter() instanceof Snowman snowman) || !isGuardian(snowman)) return;
        UUID owner = guardianOwner(snowman);
        if (owner == null) return;
        snowball.getPersistentDataContainer().set(weapons.guardianKey(), PersistentDataType.BYTE, (byte) 1);
        snowball.getPersistentDataContainer().set(weapons.guardianOwnerKey(), PersistentDataType.STRING, owner.toString());
        snowball.setVelocity(snowball.getVelocity().multiply(1.12));
    }

    public void onGuardianSnowballHit(Snowball snowball, org.bukkit.entity.Entity hit) {
        UUID owner = snowballOwner(snowball);
        if (owner == null || !(hit instanceof Player target)) return;
        if (target.getUniqueId().equals(owner) || trusts.isTrusted(owner, target.getUniqueId())) {
            snowball.remove();
            return;
        }
        frostbiteHandler.accept(target, owner);
    }

    public boolean shouldProtectFromGuardian(UUID owner, Player target) {
        return owner != null && trusts.isTrusted(owner, target.getUniqueId());
    }

    private void removeGroup(GuardianGroup group) {
        if (group.aiTask != null) group.aiTask.cancel();
        if (group.expiryTask != null) group.expiryTask.cancel();
        for (Snowman snowman : group.golems) {
            if (snowman.isValid()) {
                snowman.getWorld().spawnParticle(org.bukkit.Particle.SNOWFLAKE, snowman.getLocation().add(0, 1, 0), 12, 0.35, 0.5, 0.35, 0.04);
                snowman.remove();
            }
        }
        active.remove(group.ownerId);
    }

    public void shutdown() {
        for (GuardianGroup group : new ArrayList<>(active.values())) removeGroup(group);
    }

    private static final class GuardianGroup {
        private final UUID ownerId;
        private final List<Snowman> golems;
        private final Map<UUID, Long> nextShotAt = new HashMap<>();
        private BukkitTask aiTask;
        private BukkitTask expiryTask;
        private GuardianGroup(UUID ownerId, List<Snowman> golems) {
            this.ownerId = ownerId;
            this.golems = golems;
        }
    }
}
