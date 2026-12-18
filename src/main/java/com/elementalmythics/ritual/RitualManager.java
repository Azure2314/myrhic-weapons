package com.elementalmythics.ritual;

import com.elementalmythics.ElementalMythicsPlugin;
import com.elementalmythics.data.DataStore;
import com.elementalmythics.item.WeaponManager;
import com.elementalmythics.weapon.WeaponType;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class RitualManager {
    private final ElementalMythicsPlugin plugin;
    private final DataStore data;
    private final WeaponManager weapons;
    private final Map<UUID, Ritual> byPlayer = new HashMap<>();
    private final Set<WeaponType> reservedTypes = EnumSet.noneOf(WeaponType.class);

    public RitualManager(ElementalMythicsPlugin plugin, DataStore data, WeaponManager weapons) {
        this.plugin = plugin;
        this.data = data;
        this.weapons = weapons;
    }

    public boolean start(Player player, WeaponType type, ItemStack[] consumedItems) {
        if (byPlayer.containsKey(player.getUniqueId())) {
            player.sendMessage("§cYou are already performing a mythic ritual.");
            return false;
        }
        if (data.isClaimed(type) || reservedTypes.contains(type)) {
            player.sendMessage("§c" + type.displayName() + " has already been claimed on this server.");
            return false;
        }
        long duration = Math.max(1, plugin.getConfig().getLong("ritual.duration-seconds", 1200L)) * 1000L;
        Location anchor = player.getLocation().getBlock().getLocation();
        List<ItemStack> refund = new ArrayList<>();
        for (ItemStack item : consumedItems) {
            if (item != null && !item.getType().isAir()) refund.add(item.clone());
        }
        BarColor color = type == WeaponType.INFERNAL_AXE ? BarColor.RED : BarColor.BLUE;
        BossBar bossBar = Bukkit.createBossBar("§bMythic ritual: " + type.displayName(), color, BarStyle.SOLID);
        bossBar.addPlayer(player);
        bossBar.setProgress(0.0);
        Ritual ritual = new Ritual(player.getUniqueId(), type, anchor, System.currentTimeMillis(), duration, refund, bossBar);
        ritual.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> tick(ritual), 0L, 20L);
        byPlayer.put(player.getUniqueId(), ritual);
        reservedTypes.add(type);
        player.sendMessage("§bThe " + type.displayName() + " ritual has begun. Stay on this exact block for 20 minutes.");
        return true;
    }

    private void tick(Ritual ritual) {
        Player player = Bukkit.getPlayer(ritual.playerId);
        if (player == null || !player.isOnline()) {
            cancel(ritual, true, "The ritual was cancelled because you disconnected.");
            return;
        }
        Location current = player.getLocation().getBlock().getLocation();
        if (!sameBlock(current, ritual.anchor)) {
            cancel(ritual, true, "The ritual was cancelled because you left its starting block. Your ingredients were refunded.");
            return;
        }
        long elapsed = System.currentTimeMillis() - ritual.startedAt;
        double progress = Math.min(1.0, elapsed / (double) ritual.durationMillis);
        ritual.bossBar.setProgress(progress);
        long remainingSeconds = Math.max(0L, (ritual.durationMillis - elapsed + 999) / 1000L);
        ritual.bossBar.setTitle("§b" + ritual.type.displayName() + " §7— §f" + (remainingSeconds / 60) + "m " + (remainingSeconds % 60) + "s");
        Location center = player.getLocation().add(0, 1.0, 0);
        player.getWorld().spawnParticle(Particle.SNOWFLAKE, center, 9, 0.8, 0.8, 0.8, 0.02);
        if (elapsed >= ritual.durationMillis) complete(ritual, player);
    }

    private boolean sameBlock(Location first, Location second) {
        return first.getWorld() != null && second.getWorld() != null
                && first.getWorld().getUID().equals(second.getWorld().getUID())
                && first.getBlockX() == second.getBlockX()
                && first.getBlockY() == second.getBlockY()
                && first.getBlockZ() == second.getBlockZ();
    }

    private void complete(Ritual ritual, Player player) {
        if (data.isClaimed(ritual.type)) {
            cancel(ritual, true, "Another player claimed this mythic weapon first. Your ingredients were refunded.");
            return;
        }
        data.claim(ritual.type, player.getUniqueId());
        ItemStack result = weapons.create(ritual.type, player.getUniqueId());
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(result);
        leftovers.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        player.sendMessage("§aThe ritual is complete. You have forged " + ritual.type.displayName() + "!");
        player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1, 0), 80, 1.2, 1.0, 1.2, 0.08);
        player.playSound(player.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.8f);
        finish(ritual);
    }

    private void cancel(Ritual ritual, boolean refund, String message) {
        Player player = Bukkit.getPlayer(ritual.playerId);
        if (refund && !ritual.refundItems.isEmpty()) {
            if (player != null && player.isOnline()) {
                Map<Integer, ItemStack> leftovers = player.getInventory().addItem(clones(ritual.refundItems));
                leftovers.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
            } else {
                data.addRefund(ritual.playerId, ritual.refundItems);
            }
        }
        if (player != null && player.isOnline() && message != null) player.sendMessage("§c" + message);
        finish(ritual);
    }

    private ItemStack[] clones(List<ItemStack> items) {
        return items.stream().map(ItemStack::clone).toArray(ItemStack[]::new);
    }

    private void finish(Ritual ritual) {
        if (ritual.task != null) ritual.task.cancel();
        ritual.bossBar.removeAll();
        byPlayer.remove(ritual.playerId);
        reservedTypes.remove(ritual.type);
    }

    public void cancelAllAndRefund() {
        for (Ritual ritual : new ArrayList<>(byPlayer.values())) {
            cancel(ritual, true, "The server is stopping. Your ritual ingredients were refunded.");
        }
    }

    public boolean isReserved(WeaponType type) {
        return reservedTypes.contains(type);
    }

    public void handleMovement(Player player, Location destination) {
        Ritual ritual = byPlayer.get(player.getUniqueId());
        if (ritual == null || destination == null) return;
        if (!sameBlock(destination.getBlock().getLocation(), ritual.anchor)) {
            cancel(ritual, true, "The ritual was cancelled because you left its starting block. Your ingredients were refunded.");
        }
    }

    public void cancelForPlayer(Player player) {
        Ritual ritual = byPlayer.get(player.getUniqueId());
        if (ritual != null) cancel(ritual, true, "The ritual was cancelled because you disconnected. Your ingredients were refunded.");
    }

    public void deliverRefunds(Player player) {
        List<ItemStack> refunds = data.takeRefunds(player.getUniqueId());
        if (refunds.isEmpty()) return;
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(clones(refunds));
        leftovers.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        player.sendMessage("§eYour cancelled ritual ingredients have been returned.");
    }

    private static final class Ritual {
        private final UUID playerId;
        private final WeaponType type;
        private final Location anchor;
        private final long startedAt;
        private final long durationMillis;
        private final List<ItemStack> refundItems;
        private final BossBar bossBar;
        private BukkitTask task;

        private Ritual(UUID playerId, WeaponType type, Location anchor, long startedAt, long durationMillis,
                       List<ItemStack> refundItems, BossBar bossBar) {
            this.playerId = playerId;
            this.type = type;
            this.anchor = anchor;
            this.startedAt = startedAt;
            this.durationMillis = durationMillis;
            this.refundItems = refundItems;
            this.bossBar = bossBar;
        }
    }
}
