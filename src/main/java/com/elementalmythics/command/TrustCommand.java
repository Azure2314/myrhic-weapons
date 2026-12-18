package com.elementalmythics.command;

import com.elementalmythics.ability.TrustManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

public final class TrustCommand implements CommandExecutor {
    private final TrustManager trusts;
    public TrustCommand(TrustManager trusts) { this.trusts = trusts; }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("These commands can only be used in-game.");
            return true;
        }
        String name = command.getName().toLowerCase();
        if (name.equals("trustlist")) {
            List<UUID> list = trusts.list(player.getUniqueId());
            if (list.isEmpty()) {
                player.sendMessage("§7You have not trusted anyone.");
                return true;
            }
            player.sendMessage("§bTrusted players:");
            for (UUID uuid : list) {
                OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
                player.sendMessage("§7- §f" + (offline.getName() == null ? uuid.toString() : offline.getName()));
            }
            return true;
        }
        if (args.length != 1) {
            player.sendMessage("§cUsage: /" + name + " <player>");
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            player.sendMessage("§cThat player has not joined this server before.");
            return true;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage("§cYou cannot trust or untrust yourself.");
            return true;
        }
        if (name.equals("trust")) {
            boolean added = trusts.trust(player.getUniqueId(), target.getUniqueId());
            player.sendMessage(added ? "§aYou now trust " + safeName(target) + ". Your mythic abilities will not affect them."
                    : "§eThat player is already trusted.");
        } else {
            boolean removed = trusts.untrust(player.getUniqueId(), target.getUniqueId());
            player.sendMessage(removed ? "§aYou no longer trust " + safeName(target) + "."
                    : "§eThat player was not on your trust list.");
        }
        return true;
    }

    private String safeName(OfflinePlayer player) {
        return player.getName() == null ? player.getUniqueId().toString() : player.getName();
    }
}
