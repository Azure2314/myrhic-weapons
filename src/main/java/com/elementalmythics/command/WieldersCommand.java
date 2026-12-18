package com.elementalmythics.command;

import com.elementalmythics.data.DataStore;
import com.elementalmythics.item.WeaponManager;
import com.elementalmythics.weapon.WeaponType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class WieldersCommand implements CommandExecutor {
    private final WeaponManager weapons;
    private final DataStore data;
    public WieldersCommand(WeaponManager weapons, DataStore data) { this.weapons = weapons; this.data = data; }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("elementalmythics.command.wielders")) {
            sender.sendMessage("§cYou do not have permission.");
            return true;
        }
        sender.sendMessage("§bMythic Weapon Wielders:");
        for (WeaponType type : WeaponType.values()) {
            List<String> holders = new ArrayList<>();
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (weapons.isInInventory(player, type)) holders.add(player.getName());
            }
            UUID registeredOwner = data.claimOwner(type);
            if (holders.isEmpty() && registeredOwner != null) {
                OfflinePlayer owner = Bukkit.getOfflinePlayer(registeredOwner);
                holders.add((owner.getName() == null ? registeredOwner.toString() : owner.getName()) + " (registered owner; not online with item)");
            }
            if (holders.isEmpty()) holders.add("Nobody currently");
            sender.sendMessage("§f" + type.displayName() + "§7: §b" + String.join(", ", holders));
        }
        return true;
    }
}
