package dev.e404.engineering;

import dev.e404.engineering.core.Txt;
import dev.e404.engineering.core.VehicleData;
import dev.e404.engineering.core.VehicleData.Access;
import dev.e404.engineering.core.VehicleData.Right;
import dev.e404.engineering.core.VehicleType;
import dev.e404.engineering.gui.VehicleMenu;
import dev.e404.engineering.vehicle.VehicleInstance;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class EngCommand implements CommandExecutor, TabCompleter {
    private final EngineeringPlugin plugin;
    public EngCommand(EngineeringPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 0) { s.sendMessage(Txt.c("&6/eng give <table|vehicle> ... &7| &6/eng menu &7| &6/eng trust|untrust|mode &7| &6/eng reload")); return true; }
        switch (a[0].toLowerCase()) {
            case "reload" -> {
                if (!s.hasPermission("eng404.admin")) return no(s);
                plugin.loadConfigs();
                s.sendMessage(Txt.c("&aКонфигурация перезагружена."));
            }
            case "give" -> {
                if (!s.hasPermission("eng404.admin")) return no(s);
                if (a.length < 2) return true;
                int next;
                ItemStack it;
                if (a[1].equalsIgnoreCase("table")) { it = plugin.items().workbenchItem(); next = 2; }
                else if (a[1].equalsIgnoreCase("vehicle") && a.length >= 3) {
                    VehicleType t = plugin.vehicleTypes().get(a[2]);
                    if (t == null) { s.sendMessage(Txt.c("&cНет такого транспорта.")); return true; }
                    VehicleData d = new VehicleData();
                    d.typeId = t.id;
                    d.owner = s instanceof Player pl ? pl.getUniqueId() : null;
                    it = plugin.items().vehicleItem(t, d); next = 3;
                } else return true;
                Player target = a.length > next ? Bukkit.getPlayerExact(a[next]) : (s instanceof Player pl ? pl : null);
                if (target == null) { s.sendMessage(Txt.c("&cИгрок не найден.")); return true; }
                target.getInventory().addItem(it).values().forEach(l -> target.getWorld().dropItemNaturally(target.getLocation(), l));
                s.sendMessage(Txt.c("&aВыдано."));
            }
            case "menu" -> {
                if (!(s instanceof Player p)) return true;
                VehicleInstance v = plugin.vehicles().ofPlayer(p);
                if (v == null) { p.sendMessage(Txt.c("&cРядом нет транспорта (6 блоков).")); return true; }
                if (v.data.rightOf(p.getUniqueId()) == null && !p.hasPermission("eng404.admin")) return no(s);
                new VehicleMenu(plugin, v, p).open(p);
            }
            case "trust", "untrust", "mode" -> access(s, a);
            default -> s.sendMessage(Txt.c("&cНеизвестная подкоманда."));
        }
        return true;
    }

    private void access(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) return;
        VehicleInstance v = plugin.vehicles().ofPlayer(p);
        if (v == null) { p.sendMessage(Txt.c("&cРядом нет транспорта (6 блоков).")); return; }
        if (!p.getUniqueId().equals(v.data.owner) && !p.hasPermission("eng404.admin")) { p.sendMessage(Txt.c("&cТолько владелец.")); return; }
        switch (a[0].toLowerCase()) {
            case "mode" -> {
                if (a.length < 2) return;
                try { v.data.mode = Access.valueOf(a[1].toUpperCase()); }
                catch (Exception e) { p.sendMessage(Txt.c("&cowner | trusted | public")); return; }
            }
            case "trust" -> {
                if (a.length < 2) return;
                OfflinePlayer t = target(a[1]);
                if (t == null) { p.sendMessage(Txt.c("&cИгрок не найден.")); return; }
                Right r = a.length > 2 && a[2].equalsIgnoreCase("pilot") ? Right.PILOT : Right.PASSENGER;
                v.data.members.put(t.getUniqueId(), r);
            }
            default -> {
                if (a.length < 2) return;
                OfflinePlayer t = target(a[1]);
                if (t == null) { p.sendMessage(Txt.c("&cИгрок не найден.")); return; }
                v.data.members.remove(t.getUniqueId());
            }
        }
        v.save();
        p.sendMessage(Txt.c("&aДоступ обновлён."));
    }

    private OfflinePlayer target(String name) {
        Player on = Bukkit.getPlayerExact(name);
        if (on != null) return on;
        OfflinePlayer op = Bukkit.getOfflinePlayer(name);
        return op.hasPlayedBefore() ? op : null;
    }

    private boolean no(CommandSender s) { s.sendMessage(Txt.c("&cНет прав.")); return true; }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        List<String> r = new ArrayList<>();
        if (a.length == 1) r.addAll(Arrays.asList("give", "menu", "trust", "untrust", "mode", "reload"));
        else if (a.length == 2 && a[0].equalsIgnoreCase("give")) r.addAll(Arrays.asList("table", "vehicle"));
        else if (a.length == 3 && a[0].equalsIgnoreCase("give") && a[1].equalsIgnoreCase("vehicle")) r.addAll(plugin.vehicleTypes().keySet());
        else if (a.length == 2 && a[0].equalsIgnoreCase("mode")) r.addAll(Arrays.asList("owner", "trusted", "public"));
        else if (a.length == 2) Bukkit.getOnlinePlayers().forEach(p -> r.add(p.getName()));
        else if (a.length == 3 && a[0].equalsIgnoreCase("trust")) r.addAll(Arrays.asList("passenger", "pilot"));
        String pre = a[a.length - 1].toLowerCase();
        r.removeIf(x -> !x.toLowerCase().startsWith(pre));
        return r;
    }
}
