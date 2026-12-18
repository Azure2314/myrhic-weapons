package com.elementalmythics.ability;

import com.elementalmythics.ElementalMythicsPlugin;
import com.elementalmythics.item.WeaponManager;
import com.elementalmythics.weapon.WeaponType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class AbilityManager {
    private final ElementalMythicsPlugin plugin;
    private final WeaponManager weapons;
    private final CooldownManager cooldowns;
    private final TrustManager trusts;
    private final SnowGolemManager golems;
    private final Map<UUID, BukkitTask> auraTasks = new HashMap<>();
    private final Map<UUID, BukkitTask> dashTasks = new HashMap<>();
    private final Map<UUID, InfernalZone> infernalZones = new HashMap<>();
    private final Map<UUID, ActiveIgloo> igloos = new HashMap<>();
    private final Map<UUID, StatusState> statuses = new HashMap<>();
    private final Map<UUID, Map<PotionEffectType, PassiveEffect>> passiveEffects = new HashMap<>();
    private final Map<UUID, Map<PotionEffectType, TimedEffect>> timedEffects = new HashMap<>();
    private final Set<BlockKey> protectedIglooBlocks = new HashSet<>();
    private final BukkitTask passiveTask;
    private final BukkitTask statusTask;

    public AbilityManager(ElementalMythicsPlugin plugin, WeaponManager weapons, CooldownManager cooldowns,
                          TrustManager trusts, SnowGolemManager golems) {
        this.plugin = plugin;
        this.weapons = weapons;
        this.cooldowns = cooldowns;
        this.trusts = trusts;
        this.golems = golems;
        this.passiveTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updatePassives, 1L, 10L);
        this.statusTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateStatuses, 1L, 2L);
    }

    public boolean activateFrostAura(Player player) {
        String key = "sword.frost_aura";
        if (!cooldownReady(player, key)) return false;
        if (auraTasks.containsKey(player.getUniqueId())) return false;
        int durationTicks = Math.max(20, plugin.getConfig().getInt("abilities.frost_aura.duration-seconds", 5) * 20);
        double range = Math.max(0.5, plugin.getConfig().getDouble("abilities.frost_aura.range", 5.0));
        int effectDuration = Math.max(1, plugin.getConfig().getInt("abilities.frost_aura.effect-duration-seconds", 5)) * 20;
        cooldowns.start(player.getUniqueId(), key, plugin.getConfig().getLong("abilities.frost_aura.cooldown-seconds", 45) * 1000L);
        long end = System.currentTimeMillis() + durationTicks * 50L;
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline() || System.currentTimeMillis() >= end) {
                stopAura(player.getUniqueId());
                return;
            }
            World world = player.getWorld();
            Location center = player.getLocation().add(0, 1.0, 0);
            for (Player target : world.getPlayers()) {
                if (target.getUniqueId().equals(player.getUniqueId()) || trusts.isTrusted(player.getUniqueId(), target.getUniqueId())) continue;
                if (target.getLocation().distanceSquared(player.getLocation()) > range * range) continue;
                for (Map.Entry<PotionEffectType, Integer> effect : auraEffects().entrySet()) {
                    target.addPotionEffect(new PotionEffect(effect.getKey(), effectDuration, effect.getValue(), false, true, true), true);
                }
            }
            snowstormRing(world, center, range, 44);
        }, 0L, 5L);
        auraTasks.put(player.getUniqueId(), task);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.7f, 0.7f);
        player.sendMessage("§bFrost Aura surrounds you in a snowstorm.");
        return true;
    }

    private Map<PotionEffectType, Integer> auraEffects() {
        Map<PotionEffectType, Integer> effects = new HashMap<>();
        var section = plugin.getConfig().getConfigurationSection("abilities.frost_aura.effects");
        if (section != null) {
            for (String name : section.getKeys(false)) {
                PotionEffectType type = parseEffect(name);
                if (type == null) continue;
                int level = Math.max(1, section.getInt(name, 1));
                effects.put(type, level - 1);
            }
        }
        if (effects.isEmpty()) {
            effects.put(PotionEffectType.SLOWNESS, 1);
            effects.put(PotionEffectType.WEAKNESS, 0);
            effects.put(PotionEffectType.BLINDNESS, 0);
        }
        return effects;
    }

    private PotionEffectType parseEffect(String name) {
        return switch (name.toUpperCase()) {
            case "SLOWNESS" -> PotionEffectType.SLOWNESS;
            case "WEAKNESS" -> PotionEffectType.WEAKNESS;
            case "BLINDNESS" -> PotionEffectType.BLINDNESS;
            default -> null;
        };
    }

    private void snowstormRing(World world, Location center, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0 * i / points;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            Location particle = center.clone().add(x, ThreadLocalRandom.current().nextDouble(-0.35, 1.1), z);
            world.spawnParticle(Particle.SNOWFLAKE, particle, 2, 0.16, 0.25, 0.16, 0.02);
            if (i % 3 == 0) world.spawnParticle(Particle.CLOUD, particle, 1, 0.08, 0.1, 0.08, 0.01);
        }
        world.spawnParticle(Particle.SNOWFLAKE, center, 20, radius * 0.55, 0.8, radius * 0.55, 0.025);
    }

    private void stopAura(UUID player) {
        BukkitTask task = auraTasks.remove(player);
        if (task != null) task.cancel();
    }

    public boolean activateFrozenGuardians(Player player) {
        String key = "sword.frozen_guardians";
        if (!cooldownReady(player, key)) return false;
        int duration = Math.max(1, plugin.getConfig().getInt("abilities.frozen_guardians.duration-seconds", 10));
        if (!golems.spawn(player)) {
            player.sendMessage("§cYour Frost Guardians are already active.");
            return false;
        }
        cooldowns.start(player.getUniqueId(), key, plugin.getConfig().getLong("abilities.frozen_guardians.cooldown-seconds", 120) * 1000L);
        int blessingDuration = Math.max(1, plugin.getConfig().getInt("abilities.guardian_blessing.duration-seconds", duration));
        applyTimedEffect(player, PotionEffectType.SPEED, 2, blessingDuration * 20, "Guardian's Blessing");
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_POWDER_SNOW_PLACE, 1.0f, 0.65f);
        player.sendMessage("§bGuardian's Blessing grants Speed III for " + blessingDuration + " seconds.");
        return true;
    }

    public boolean activateInfernalCircle(Player player) {
        String key = "axe.infernal_circle";
        if (!cooldownReady(player, key)) return false;
        if (infernalZones.containsKey(player.getUniqueId())) return false;
        UUID worldId = player.getWorld().getUID();
        if (infernalZones.values().stream().anyMatch(zone -> zone.worldId.equals(worldId))
                || igloos.values().stream().anyMatch(trap -> trap.worldId.equals(worldId))) {
            player.sendMessage("§cAnother temporary terrain ability is active in this world.");
            return false;
        }
        double radius = Math.max(1.0, plugin.getConfig().getDouble("abilities.infernal_circle.range", 6.0));
        double duration = Math.max(0.5, plugin.getConfig().getDouble("abilities.infernal_circle.duration-seconds", 5.5));
        long cooldown = plugin.getConfig().getLong("abilities.infernal_circle.cooldown-seconds", 65) * 1000L;
        InfernalZone zone = new InfernalZone(player.getUniqueId(), player.getWorld().getUID(),
                player.getLocation().getBlockX(), player.getLocation().getBlockZ(), player.getLocation().getY() - 0.5, radius);
        buildInfernalTerrain(player, zone);
        infernalZones.put(player.getUniqueId(), zone);
        cooldowns.start(player.getUniqueId(), key, cooldown);
        zone.particleTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline() || !infernalZones.containsKey(player.getUniqueId())) return;
            for (int i = 0; i < 28; i++) {
                double angle = Math.PI * 2 * i / 28.0;
                World circleWorld = Bukkit.getWorld(zone.worldId);
                if (circleWorld == null) return;
                Location p = new Location(circleWorld, zone.centerX + 0.5 + Math.cos(angle) * radius,
                        zone.particleY, zone.centerZ + 0.5 + Math.sin(angle) * radius);
                circleWorld.spawnParticle(Particle.FLAME, p, 2, 0.12, 0.12, 0.12, 0.005);
                circleWorld.spawnParticle(Particle.ASH, p, 1, 0.08, 0.2, 0.08, 0.01);
            }
        }, 0L, 4L);
        zone.expiryTask = Bukkit.getScheduler().runTaskLater(plugin, () -> endInfernalZone(player.getUniqueId()), Math.max(1L, Math.round(duration * 20.0)));
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.8f, 0.7f);
        player.sendMessage("§cThe Infernal Circle has formed. Water placed inside by enemies becomes lava.");
        return true;
    }

    private void buildInfernalTerrain(Player player, InfernalZone zone) {
        World world = player.getWorld();
        int baseY = player.getLocation().getBlockY() - 1;
        Material[] nether = {Material.NETHERRACK, Material.SOUL_SAND, Material.SOUL_SOIL, Material.BASALT,
                Material.BLACKSTONE, Material.CRIMSON_NYLIUM, Material.WARPED_NYLIUM, Material.MAGMA_BLOCK,
                Material.NETHER_WART_BLOCK, Material.SHROOMLIGHT};
        int r = (int) Math.ceil(zone.radius);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > zone.radius * zone.radius) continue;
                int x = zone.centerX + dx;
                int z = zone.centerZ + dz;
                int surface = world.getHighestBlockYAt(x, z);
                int y = Math.abs(surface - baseY) <= 3 ? surface : baseY;
                Block block = world.getBlockAt(x, y, z);
                BlockKey key = new BlockKey(world.getUID(), x, y, z);
                zone.originals.putIfAbsent(key, block.getBlockData().clone());
                Material selected = nether[ThreadLocalRandom.current().nextInt(nether.length)];
                block.setType(selected, false);
            }
        }
    }

    public boolean isInsideInfernalZone(Location location) {
        if (location.getWorld() == null) return false;
        for (InfernalZone zone : infernalZones.values()) {
            if (!zone.worldId.equals(location.getWorld().getUID())) continue;
            double dx = location.getBlockX() + 0.5 - (zone.centerX + 0.5);
            double dz = location.getBlockZ() + 0.5 - (zone.centerZ + 0.5);
            if (dx * dx + dz * dz <= zone.radius * zone.radius) return true;
        }
        return false;
    }

    public boolean turnPlacedWaterIntoLava(Block block, UUID placer) {
        if (block.getWorld() == null) return false;
        for (InfernalZone zone : infernalZones.values()) {
            if (!zone.worldId.equals(block.getWorld().getUID())) continue;
            if (trusts.isTrusted(zone.ownerId, placer)) continue;
            double dx = block.getX() + 0.5 - (zone.centerX + 0.5);
            double dz = block.getZ() + 0.5 - (zone.centerZ + 0.5);
            if (dx * dx + dz * dz > zone.radius * zone.radius) continue;
            BlockKey key = new BlockKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
            zone.originals.putIfAbsent(key, block.getBlockData().clone());
            block.setType(Material.LAVA, false);
            block.getWorld().spawnParticle(Particle.LAVA, block.getLocation().add(0.5, 0.5, 0.5), 12, 0.25, 0.3, 0.25, 0.01);
            return true;
        }
        return false;
    }

    public void onWaterFlow(Block source, Block destination) {
        for (InfernalZone zone : infernalZones.values()) {
            if (!zone.worldId.equals(destination.getWorld().getUID())) continue;
            double dx = destination.getX() + 0.5 - (zone.centerX + 0.5);
            double dz = destination.getZ() + 0.5 - (zone.centerZ + 0.5);
            if (dx * dx + dz * dz > zone.radius * zone.radius) continue;
            BlockKey key = new BlockKey(destination.getWorld().getUID(), destination.getX(), destination.getY(), destination.getZ());
            zone.originals.putIfAbsent(key, destination.getBlockData().clone());
            destination.setType(Material.LAVA, false);
            destination.getWorld().spawnParticle(Particle.LAVA, destination.getLocation().add(0.5, 0.5, 0.5), 10, 0.2, 0.2, 0.2, 0.01);
        }
    }

    private void endInfernalZone(UUID owner) {
        InfernalZone zone = infernalZones.remove(owner);
        if (zone == null) return;
        if (zone.expiryTask != null) zone.expiryTask.cancel();
        if (zone.particleTask != null) zone.particleTask.cancel();
        restoreBlocks(zone.worldId, zone.originals);
    }

    public boolean activateAxeDash(Player player) {
        String key = "axe.ember_dash";
        if (!cooldownReady(player, key)) return false;
        if (dashTasks.containsKey(player.getUniqueId())) return false;
        cooldowns.start(player.getUniqueId(), key, plugin.getConfig().getLong("abilities.ember_dash.cooldown-seconds", 80) * 1000L);
        double range = plugin.getConfig().getDouble("abilities.ember_dash.range", 5.0);
        startDash(player, range, true, true);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.8f, 1.15f);
        player.sendMessage("§cYou surge forward in a burst of flame.");
        return true;
    }

    public boolean activateMaceDash(Player player) {
        String key = "mace.gale_dash";
        if (!cooldownReady(player, key)) return false;
        if (dashTasks.containsKey(player.getUniqueId())) return false;
        int charges = cooldowns.counter(player.getUniqueId(), key, 2);
        if (charges <= 0) charges = 2;
        charges--;
        cooldowns.counter(player.getUniqueId(), key, charges);
        if (charges == 0) cooldowns.start(player.getUniqueId(), key, plugin.getConfig().getLong("abilities.gale_dash.cooldown-seconds", 100) * 1000L);
        double range = plugin.getConfig().getDouble("abilities.gale_dash.range", 11.0);
        startDash(player, range, false, false);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 0.9f, 1.0f);
        player.sendMessage("§bGale Dash used. §f" + charges + " dash charge(s) remain.");
        return true;
    }

    private void startDash(Player player, double range, boolean phaseWebs, boolean damagePlayers) {
        UUID id = player.getUniqueId();
        Location origin = player.getLocation().clone();
        Vector direction = player.getEyeLocation().getDirection().normalize();
        int steps = Math.max(5, (int) Math.ceil(range * 2.0));
        double stepSize = range / steps;
        int[] step = {0};
        Set<UUID> hitPlayers = new HashSet<>();
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline() || !player.isValid() || step[0] >= steps) {
                stopDash(id);
                return;
            }
            step[0]++;
            Location next = origin.clone().add(direction.clone().multiply(stepSize * step[0]));
            next.setYaw(origin.getYaw());
            next.setPitch(origin.getPitch());
            if (!dashPositionPassable(next, phaseWebs)) {
                stopDash(id);
                return;
            }
            player.teleport(next, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN);
            Particle particle = damagePlayers ? Particle.FLAME : Particle.SNOWFLAKE;
            player.getWorld().spawnParticle(particle, next.clone().add(0, 0.8, 0), 12, 0.35, 0.45, 0.35, 0.025);
            if (damagePlayers) {
                for (Player target : player.getWorld().getPlayers()) {
                    if (target.equals(player) || hitPlayers.contains(target.getUniqueId()) || trusts.isTrusted(id, target.getUniqueId())) continue;
                    if (target.getLocation().distanceSquared(next) <= 1.25) {
                        target.damage(plugin.getConfig().getDouble("abilities.ember_dash.damage", 5.0), player);
                        hitPlayers.add(target.getUniqueId());
                        target.getWorld().spawnParticle(Particle.FLAME, target.getLocation().add(0, 1, 0), 18, 0.35, 0.5, 0.35, 0.02);
                    }
                }
            }
            if (step[0] >= steps) stopDash(id);
        }, 1L, 1L);
        dashTasks.put(id, task);
    }

    private boolean dashPositionPassable(Location location, boolean phaseWebs) {
        World world = location.getWorld();
        if (world == null) return false;
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        for (int dy = 0; dy <= 1; dy++) {
            Material type = world.getBlockAt(x, y + dy, z).getType();
            if (phaseWebs && (type == Material.COBWEB || type == Material.BUBBLE_COLUMN)) continue;
            if (type == Material.WATER || type == Material.LAVA) continue;
            if (!world.getBlockAt(x, y + dy, z).isPassable()) return false;
        }
        return true;
    }

    private void stopDash(UUID player) {
        BukkitTask task = dashTasks.remove(player);
        if (task != null) task.cancel();
    }

    public boolean armMaceSlam(Player player) {
        String key = "mace.igloo_slam";
        if (!cooldownReady(player, key)) return false;
        if (igloos.containsKey(player.getUniqueId())) return false;
        ItemStack mace = player.getInventory().getItemInMainHand();
        if (weapons.typeOf(mace) != WeaponType.FROST_MACE) return false;
        UUID itemId = weapons.itemId(mace);
        cooldowns.start(player.getUniqueId(), key, plugin.getConfig().getLong("abilities.igloo_slam.cooldown-seconds", 120) * 1000L);
        weapons.setMaceBreachMode(mace, true);
        player.getInventory().setItemInMainHand(mace);
        PendingSlam pending = new PendingSlam(itemId, System.currentTimeMillis());
        pendingSlams.put(player.getUniqueId(), pending);
        player.sendMessage("§bIgloo Slam armed. Your next falling smash against an enemy player will raise the trap.");
        player.getWorld().spawnParticle(Particle.SNOWFLAKE, player.getLocation().add(0, 1.2, 0), 28, 0.4, 0.6, 0.4, 0.03);
        return true;
    }

    private final Map<UUID, PendingSlam> pendingSlams = new HashMap<>();

    public boolean handleMaceSmash(Player attacker, Player target) {
        PendingSlam pending = pendingSlams.get(attacker.getUniqueId());
        if (pending == null || trusts.isTrusted(attacker.getUniqueId(), target.getUniqueId())) return false;
        pendingSlams.remove(attacker.getUniqueId());
        startIgloo(attacker, target, pending.itemId);
        return true;
    }

    private void startIgloo(Player owner, Player target, UUID maceItemId) {
        UUID ownerId = owner.getUniqueId();
        if (igloos.containsKey(ownerId)) return;
        UUID worldId = owner.getWorld().getUID();
        if (infernalZones.values().stream().anyMatch(zone -> zone.worldId.equals(worldId))
                || igloos.values().stream().anyMatch(trap -> trap.worldId.equals(worldId))) {
            weapons.setMaceBreachMode(maceItemId, false);
            owner.sendMessage("§cAnother temporary terrain ability is active in this world; Igloo Slam was not placed.");
            return;
        }
        double separation = owner.getLocation().distance(target.getLocation());
        int radius = Math.max(4, (int) Math.ceil(separation / 2.0 + 2.4));
        int baseY = Math.min(owner.getLocation().getBlockY(), target.getLocation().getBlockY());
        Location mid = owner.getLocation().clone().add(target.getLocation().toVector()).multiply(0.5);
        World world = owner.getWorld();
        Map<BlockKey, BlockData> originals = new HashMap<>();
        Set<BlockKey> keys = new HashSet<>();
        Material[] shell = {Material.PACKED_ICE, Material.SNOW_BLOCK, Material.BLUE_ICE};
        for (int layer = 0; layer <= 3; layer++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double distance = Math.sqrt(dx * dx + dz * dz);
                    if (distance < radius - 0.55 || distance > radius + 0.45) continue;
                    placeIglooBlock(world, (int) Math.floor(mid.getX()) + dx, baseY + layer,
                            (int) Math.floor(mid.getZ()) + dz, shell[Math.floorMod(dx * 31 + dz * 17 + layer, 3)], originals, keys);
                }
            }
        }
        for (int layer = 0; layer <= 3; layer++) {
            double ring = Math.max(0.5, radius - 0.7 - layer * 0.95);
            int ringInt = (int) Math.ceil(ring);
            for (int dx = -ringInt; dx <= ringInt; dx++) {
                for (int dz = -ringInt; dz <= ringInt; dz++) {
                    double distance = Math.sqrt(dx * dx + dz * dz);
                    if (Math.abs(distance - ring) > 0.65) continue;
                    placeIglooBlock(world, (int) Math.floor(mid.getX()) + dx, baseY + 4 + layer,
                            (int) Math.floor(mid.getZ()) + dz, layer % 2 == 0 ? Material.SNOW_BLOCK : Material.PACKED_ICE, originals, keys);
                }
            }
        }
        int durationTicks = Math.max(20, plugin.getConfig().getInt("abilities.igloo_slam.duration-seconds", 10) * 20);
        ActiveIgloo trap = new ActiveIgloo(ownerId, world.getUID(), target.getUniqueId(), maceItemId, originals, keys);
        trap.particleTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Location center = new Location(world, mid.getX(), baseY + 1.0, mid.getZ());
            snowstormRing(world, center, radius, 24);
        }, 0L, 10L);
        trap.expiryTask = Bukkit.getScheduler().runTaskLater(plugin, () -> endIgloo(ownerId), durationTicks);
        igloos.put(ownerId, trap);
        protectedIglooBlocks.addAll(keys);
        applyTimedEffect(owner, PotionEffectType.RESISTANCE, 1, durationTicks, "Igloo Shelter");
        applyTimedEffect(target, PotionEffectType.RESISTANCE, 1, durationTicks, "Igloo Shelter");
        owner.sendMessage("§bAn icy igloo has trapped you and your target for 10 seconds.");
        target.sendMessage("§bYou have been trapped inside an icy igloo!");
        world.playSound(mid, Sound.BLOCK_POWDER_SNOW_PLACE, 1.0f, 0.8f);
    }

    private void placeIglooBlock(World world, int x, int y, int z, Material material,
                                 Map<BlockKey, BlockData> originals, Set<BlockKey> keys) {
        Block block = world.getBlockAt(x, y, z);
        BlockState state = block.getState();
        if (state instanceof org.bukkit.block.Container) return;
        BlockKey key = new BlockKey(world.getUID(), x, y, z);
        originals.putIfAbsent(key, block.getBlockData().clone());
        keys.add(key);
        block.setType(material, false);
    }

    public boolean isIglooProtected(Block block) {
        if (block.getWorld() == null) return false;
        return protectedIglooBlocks.contains(new BlockKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ()));
    }

    private void endIgloo(UUID owner) {
        ActiveIgloo trap = igloos.remove(owner);
        if (trap == null) return;
        if (trap.expiryTask != null) trap.expiryTask.cancel();
        if (trap.particleTask != null) trap.particleTask.cancel();
        protectedIglooBlocks.removeAll(trap.keys);
        restoreBlocksForKeys(trap.originals);
        weapons.setMaceBreachMode(trap.maceItemId, false);
        clearTimedEffect(trap.ownerId, PotionEffectType.RESISTANCE);
        clearTimedEffect(trap.targetId, PotionEffectType.RESISTANCE);
        Player ownerPlayer = Bukkit.getPlayer(owner);
        if (ownerPlayer != null) ownerPlayer.sendMessage("§7The igloo has melted away. Density II is restored.");
        Player target = Bukkit.getPlayer(trap.targetId);
        if (target != null) target.sendMessage("§7The icy igloo has melted away.");
    }

    private void restoreBlocks(UUID worldId, Map<BlockKey, BlockData> originals) {
        World world = Bukkit.getWorld(worldId);
        if (world == null) return;
        for (Map.Entry<BlockKey, BlockData> entry : originals.entrySet()) {
            BlockKey key = entry.getKey();
            org.bukkit.Chunk chunk = world.getChunkAt(key.x >> 4, key.z >> 4);
            if (!chunk.isLoaded()) chunk.load();
            world.getBlockAt(key.x, key.y, key.z).setBlockData(entry.getValue(), false);
        }
    }

    private void restoreBlocksForKeys(Map<BlockKey, BlockData> originals) {
        for (Map.Entry<BlockKey, BlockData> entry : originals.entrySet()) {
            BlockKey key = entry.getKey();
            World world = Bukkit.getWorld(key.worldId);
            if (world != null) {
                org.bukkit.Chunk chunk = world.getChunkAt(key.x >> 4, key.z >> 4);
                if (!chunk.isLoaded()) chunk.load();
                world.getBlockAt(key.x, key.y, key.z).setBlockData(entry.getValue(), false);
            }
        }
    }

    public void onSwordHit(Player attacker, Player target) {
        if (trusts.isTrusted(attacker.getUniqueId(), target.getUniqueId())) return;
        String key = "sword.frozen_touch";
        if (!cooldowns.ready(attacker.getUniqueId(), key)) return;
        cooldowns.start(attacker.getUniqueId(), key, plugin.getConfig().getLong("passives.frozen_touch.cooldown-seconds", 35) * 1000L);
        int duration = Math.max(1, plugin.getConfig().getInt("passives.frozen_touch.duration-seconds", 3));
        applyFrozen(target, duration * 20);
        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.65f, 0.55f);
        attacker.sendMessage("§bFrozen Touch triggered.");
    }

    public void onAxeHit(Player attacker, Player target) {
        if (trusts.isTrusted(attacker.getUniqueId(), target.getUniqueId())) return;
        String key = "axe.wither_touch";
        if (!cooldowns.ready(attacker.getUniqueId(), key)) return;
        cooldowns.start(attacker.getUniqueId(), key, plugin.getConfig().getLong("passives.wither_touch.cooldown-seconds", 20) * 1000L);
        int durationTicks = Math.max(1, plugin.getConfig().getInt("passives.wither_touch.duration-ticks", 50));
        target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, durationTicks, 0, false, true, true), true);
        target.getWorld().spawnParticle(Particle.SMOKE, target.getLocation().add(0, 1, 0), 16, 0.3, 0.5, 0.3, 0.02);
    }

    public void onMaceHit(Player attacker, Player target) {
        if (trusts.isTrusted(attacker.getUniqueId(), target.getUniqueId())) return;
        String key = "mace.spike_passive";
        if (!cooldowns.ready(attacker.getUniqueId(), key)) return;
        int hits = cooldowns.counter(attacker.getUniqueId(), "mace.spike_hits", 0);
        if (hits < 3) {
            cooldowns.counter(attacker.getUniqueId(), "mace.spike_hits", hits + 1);
            attacker.sendActionBar(net.kyori.adventure.text.Component.text("§bSpiky Traps charge: " + (hits + 1) + "/3"));
            return;
        }
        cooldowns.counter(attacker.getUniqueId(), "mace.spike_hits", 0);
        cooldowns.start(attacker.getUniqueId(), key, plugin.getConfig().getLong("passives.spiky_traps.cooldown-seconds", 40) * 1000L);
        int ticks = Math.max(1, plugin.getConfig().getInt("passives.spiky_traps.duration-seconds", 3)) * 20;
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 2, false, true, true), true);
        Location center = target.getLocation().add(0, 0.1, 0);
        BlockData spikes = Bukkit.createBlockData(Material.POINTED_DRIPSTONE);
        target.getWorld().spawnParticle(Particle.BLOCK, center, 38, 0.55, 0.2, 0.55, 0.1, spikes);
        target.getWorld().spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 1, 0), 25, 0.5, 0.6, 0.5, 0.04);
        attacker.sendMessage("§bSpiky Traps triggered!");
    }

    public boolean isFrozen(Player player) {
        StatusState state = statuses.get(player.getUniqueId());
        return state != null && state.freezeUntil > System.currentTimeMillis();
    }

    public boolean isFrostbitten(Player player) {
        StatusState state = statuses.get(player.getUniqueId());
        return state != null && state.frostbiteUntil > System.currentTimeMillis();
    }

    public boolean shouldBlockMovement(Player player, Location from, Location to) {
        return isFrozen(player);
    }

    public void applyFrostbite(Player target, UUID ownerId) {
        if (trusts.isTrusted(ownerId, target.getUniqueId())) return;
        int duration = Math.max(1, plugin.getConfig().getInt("effects.frostbite.duration-seconds", 5));
        int slownessLevel = Math.max(1, plugin.getConfig().getInt("effects.frostbite.slowness-level", 4));
        StatusState state = status(target);
        state.frostbiteUntil = Math.max(state.frostbiteUntil, System.currentTimeMillis() + duration * 1000L);
        state.frostbiteAmplifier = slownessLevel - 1;
        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_POWDER_SNOW_STEP, 0.8f, 0.7f);
    }

    private void applyFrozen(Player target, int durationTicks) {
        StatusState state = status(target);
        state.freezeUntil = Math.max(state.freezeUntil, System.currentTimeMillis() + durationTicks * 50L);
        state.freezeAmplifier = 10;
    }

    private StatusState status(Player player) {
        return statuses.computeIfAbsent(player.getUniqueId(), ignored -> {
            PotionEffect previous = player.getPotionEffect(PotionEffectType.SLOWNESS);
            return new StatusState(previous, System.currentTimeMillis());
        });
    }

    private void updateStatuses() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, StatusState> entry : new ArrayList<>(statuses.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            StatusState state = entry.getValue();
            boolean frozen = state.freezeUntil > now;
            boolean frostbite = state.frostbiteUntil > now;
            if (!frozen && !frostbite) {
                if (player != null && player.isOnline()) restorePotion(player, PotionEffectType.SLOWNESS, state.previousSlowness,
                        (int) ((now - state.startedAt) / 50L));
                statuses.remove(entry.getKey());
                continue;
            }
            if (player == null || !player.isOnline()) continue;
            int amplifier = frozen ? state.freezeAmplifier : state.frostbiteAmplifier;
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 8, amplifier, true, false, false), true);
            if (now % 150L < 45L) {
                Location loc = player.getLocation().add(0, 1, 0);
                player.getWorld().spawnParticle(Particle.SNOWFLAKE, loc, frozen ? 9 : 5, 0.35, 0.55, 0.35, 0.025);
                player.getWorld().spawnParticle(Particle.BLOCK, loc, 4, 0.28, 0.42, 0.28, 0.03, Bukkit.createBlockData(Material.POWDER_SNOW));
            }
        }
    }

    private void restorePotion(Player player, PotionEffectType type, PotionEffect previous, int elapsedTicks) {
        player.removePotionEffect(type);
        if (previous == null) return;
        int remaining = previous.isInfinite() ? PotionEffect.INFINITE_DURATION : previous.getDuration() - elapsedTicks;
        if (remaining > 0 || previous.isInfinite()) {
            player.addPotionEffect(new PotionEffect(type, remaining, previous.getAmplifier(), previous.isAmbient(),
                    previous.hasParticles(), previous.hasIcon()));
        }
    }

    private void applyTimedEffect(Player player, PotionEffectType type, int amplifier, int durationTicks, String label) {
        UUID playerId = player.getUniqueId();
        Map<PotionEffectType, TimedEffect> effects = timedEffects.computeIfAbsent(playerId, ignored -> new HashMap<>());
        TimedEffect old = effects.remove(type);
        PotionEffect previous = old == null ? player.getPotionEffect(type) : old.previous;
        if (old != null && old.task != null) old.task.cancel();
        TimedEffect timed = new TimedEffect(previous, amplifier, System.currentTimeMillis());
        effects.put(type, timed);
        player.addPotionEffect(new PotionEffect(type, durationTicks, amplifier, true, false, true), true);
        timed.task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Map<PotionEffectType, TimedEffect> current = timedEffects.get(playerId);
            if (current == null || current.get(type) != timed) return;
            current.remove(type);
            if (current.isEmpty()) timedEffects.remove(playerId);
            Player online = Bukkit.getPlayer(playerId);
            if (online != null) restorePotion(online, type, timed.previous, (int) ((System.currentTimeMillis() - timed.startedAt) / 50L));
        }, durationTicks);
    }

    private void clearTimedEffect(UUID playerId, PotionEffectType type) {
        Map<PotionEffectType, TimedEffect> effects = timedEffects.get(playerId);
        if (effects == null) return;
        TimedEffect effect = effects.remove(type);
        if (effect != null) {
            if (effect.task != null) effect.task.cancel();
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) restorePotion(player, type, effect.previous,
                    (int) ((System.currentTimeMillis() - effect.startedAt) / 50L));
        }
        if (effects.isEmpty()) timedEffects.remove(playerId);
    }

    private void updatePassives() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            boolean frostSword = weapons.isInInventory(player, WeaponType.FROST_MOURNE);
            boolean frostMace = weapons.isInInventory(player, WeaponType.FROST_MACE);
            boolean infernalAxe = weapons.isInInventory(player, WeaponType.INFERNAL_AXE);
            maintainPassive(player, PotionEffectType.SPEED, frostSword || frostMace, 0);
            maintainPassive(player, PotionEffectType.FIRE_RESISTANCE, infernalAxe, 0);
            boolean inLava = touchingLava(player);
            boolean onFire = infernalAxe && (inLava || player.getFireTicks() > 0 || touchingFire(player));
            maintainPassive(player, PotionEffectType.REGENERATION, infernalAxe && onFire, inLava ? 1 : 0);
            maintainPassive(player, PotionEffectType.STRENGTH, infernalAxe && inLava, 1);
        }
    }

    private void maintainPassive(Player player, PotionEffectType type, boolean needed, int amplifier) {
        UUID id = player.getUniqueId();
        Map<PotionEffectType, PassiveEffect> effects = passiveEffects.computeIfAbsent(id, ignored -> new HashMap<>());
        PassiveEffect state = effects.get(type);
        PotionEffect current = player.getPotionEffect(type);
        if (needed) {
            if (state == null) {
                if (current != null && current.getAmplifier() > amplifier) return;
                state = new PassiveEffect(current, amplifier, System.currentTimeMillis());
                effects.put(type, state);
            }
            if (current == null || current.getAmplifier() < amplifier
                    || (current.getAmplifier() == amplifier && !current.isInfinite() && current.getDuration() < 25)) {
                player.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, amplifier, true, false, true), true);
            }
        } else if (state != null) {
            if (current != null && current.getAmplifier() == state.amplifier && current.getDuration() <= 55) {
                restorePotion(player, type, state.previous, (int) ((System.currentTimeMillis() - state.startedAt) / 50L));
            }
            effects.remove(type);
            if (effects.isEmpty()) passiveEffects.remove(id);
        }
    }

    private boolean touchingLava(Player player) {
        Location loc = player.getLocation();
        return loc.getBlock().getType() == Material.LAVA
                || loc.clone().add(0, 1, 0).getBlock().getType() == Material.LAVA
                || loc.clone().subtract(0, 1, 0).getBlock().getType() == Material.LAVA;
    }

    private boolean touchingFire(Player player) {
        Location loc = player.getLocation();
        Material feet = loc.getBlock().getType();
        Material below = loc.clone().subtract(0, 1, 0).getBlock().getType();
        return fireLike(feet) || fireLike(below);
    }

    private boolean fireLike(Material material) {
        return material == Material.FIRE || material == Material.SOUL_FIRE || material == Material.MAGMA_BLOCK
                || material == Material.CAMPFIRE || material == Material.SOUL_CAMPFIRE;
    }

    private boolean cooldownReady(Player player, String key) {
        if (cooldowns.ready(player.getUniqueId(), key)) return true;
        player.sendMessage("§cAbility is on cooldown for " + cooldowns.formatRemaining(player.getUniqueId(), key) + ".");
        return false;
    }

    public void cleanupPlayer(Player player) {
        UUID id = player.getUniqueId();
        stopAura(id);
        stopDash(id);
        PendingSlam pending = pendingSlams.remove(id);
        if (pending != null) weapons.setMaceBreachMode(pending.itemId, false);
        if (igloos.containsKey(id)) endIgloo(id);

        StatusState status = statuses.remove(id);
        if (status != null) restorePotion(player, PotionEffectType.SLOWNESS, status.previousSlowness,
                (int) ((System.currentTimeMillis() - status.startedAt) / 50L));
        Map<PotionEffectType, PassiveEffect> passive = passiveEffects.remove(id);
        if (passive != null) {
            for (Map.Entry<PotionEffectType, PassiveEffect> entry : passive.entrySet()) {
                restorePotion(player, entry.getKey(), entry.getValue().previous,
                        (int) ((System.currentTimeMillis() - entry.getValue().startedAt) / 50L));
            }
        }
        Map<PotionEffectType, TimedEffect> timed = timedEffects.remove(id);
        if (timed != null) {
            for (Map.Entry<PotionEffectType, TimedEffect> entry : timed.entrySet()) {
                TimedEffect effect = entry.getValue();
                if (effect.task != null) effect.task.cancel();
                restorePotion(player, entry.getKey(), effect.previous,
                        (int) ((System.currentTimeMillis() - effect.startedAt) / 50L));
            }
        }
    }

    public void shutdown() {
        if (passiveTask != null) passiveTask.cancel();
        if (statusTask != null) statusTask.cancel();
        for (UUID id : new ArrayList<>(auraTasks.keySet())) stopAura(id);
        for (UUID id : new ArrayList<>(dashTasks.keySet())) stopDash(id);
        for (UUID id : new ArrayList<>(infernalZones.keySet())) endInfernalZone(id);
        for (UUID id : new ArrayList<>(igloos.keySet())) endIgloo(id);
        for (Map.Entry<UUID, Map<PotionEffectType, TimedEffect>> entry : timedEffects.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            for (Map.Entry<PotionEffectType, TimedEffect> effectEntry : entry.getValue().entrySet()) {
                TimedEffect effect = effectEntry.getValue();
                if (effect.task != null) effect.task.cancel();
                if (player != null) restorePotion(player, effectEntry.getKey(), effect.previous,
                        (int) ((System.currentTimeMillis() - effect.startedAt) / 50L));
            }
        }
        timedEffects.clear();
        for (PendingSlam pending : pendingSlams.values()) weapons.setMaceBreachMode(pending.itemId, false);
        for (Player player : Bukkit.getOnlinePlayers()) {
            StatusState status = statuses.get(player.getUniqueId());
            if (status != null) restorePotion(player, PotionEffectType.SLOWNESS, status.previousSlowness,
                    (int) ((System.currentTimeMillis() - status.startedAt) / 50L));
            Map<PotionEffectType, PassiveEffect> effects = passiveEffects.get(player.getUniqueId());
            if (effects != null) {
                for (Map.Entry<PotionEffectType, PassiveEffect> entry : effects.entrySet()) {
                    restorePotion(player, entry.getKey(), entry.getValue().previous,
                            (int) ((System.currentTimeMillis() - entry.getValue().startedAt) / 50L));
                }
            }
        }
        statuses.clear();
        passiveEffects.clear();
        pendingSlams.clear();
    }

    private record BlockKey(UUID worldId, int x, int y, int z) { }

    private static final class InfernalZone {
        private final UUID ownerId;
        private final UUID worldId;
        private final int centerX;
        private final int centerZ;
        private final double particleY;
        private final double radius;
        private final Map<BlockKey, BlockData> originals = new HashMap<>();
        private BukkitTask expiryTask;
        private BukkitTask particleTask;
        private InfernalZone(UUID ownerId, UUID worldId, int centerX, int centerZ, double particleY, double radius) {
            this.ownerId = ownerId; this.worldId = worldId; this.centerX = centerX; this.centerZ = centerZ;
            this.particleY = particleY; this.radius = radius;
        }
    }

    private static final class ActiveIgloo {
        private final UUID ownerId;
        private final UUID worldId;
        private final UUID targetId;
        private final UUID maceItemId;
        private final Map<BlockKey, BlockData> originals;
        private final Set<BlockKey> keys;
        private BukkitTask expiryTask;
        private BukkitTask particleTask;
        private ActiveIgloo(UUID ownerId, UUID worldId, UUID targetId, UUID maceItemId, Map<BlockKey, BlockData> originals, Set<BlockKey> keys) {
            this.ownerId = ownerId; this.worldId = worldId; this.targetId = targetId; this.maceItemId = maceItemId; this.originals = originals; this.keys = keys;
        }
    }

    private static final class StatusState {
        private final PotionEffect previousSlowness;
        private final long startedAt;
        private long freezeUntil;
        private long frostbiteUntil;
        private int freezeAmplifier = 10;
        private int frostbiteAmplifier = 3;
        private StatusState(PotionEffect previousSlowness, long startedAt) {
            this.previousSlowness = previousSlowness; this.startedAt = startedAt;
        }
    }

    private static final class PassiveEffect {
        private final PotionEffect previous;
        private final int amplifier;
        private final long startedAt;
        private PassiveEffect(PotionEffect previous, int amplifier, long startedAt) {
            this.previous = previous; this.amplifier = amplifier; this.startedAt = startedAt;
        }
    }

    private static final class TimedEffect {
        private final PotionEffect previous;
        private final int amplifier;
        private final long startedAt;
        private BukkitTask task;
        private TimedEffect(PotionEffect previous, int amplifier, long startedAt) {
            this.previous = previous; this.amplifier = amplifier; this.startedAt = startedAt;
        }
    }

    private record PendingSlam(UUID itemId, long armedAt) { }
}
