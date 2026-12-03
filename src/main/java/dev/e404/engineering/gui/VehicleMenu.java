package dev.e404.engineering.gui;

import dev.e404.engineering.EngineeringPlugin;
import dev.e404.engineering.core.Txt;
import dev.e404.engineering.core.VehicleData;
import dev.e404.engineering.vehicle.VehicleInstance;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class VehicleMenu extends Gui {
    private final EngineeringPlugin plugin;
    private final VehicleInstance v;
    private final Player p;
    private final boolean manager;

    public VehicleMenu(EngineeringPlugin plugin, VehicleInstance v, Player p) {
        super(27, "&8" + v.type.name.replaceAll("&.", ""));
        this.plugin = plugin; this.v = v; this.p = p;
        manager = p.getUniqueId().equals(v.data.owner) || p.hasPermission("eng404.admin");
        filler(Material.BLACK_STAINED_GLASS_PANE);
        inv.setItem(10, Txt.item(Material.COAL, 1, "&6Топливный бак", "&7Топлива: &f" + (int) v.data.fuel + " с", "&eНажмите, чтобы открыть"));
        String owner = String.valueOf(Bukkit.getOfflinePlayer(v.data.owner == null ? new java.util.UUID(0, 0) : v.data.owner).getName());
        inv.setItem(12, Txt.item(Material.PAPER, 1, v.type.name, "&7Владелец: &f" + owner, "&7Доступ: &f" + mode(v.data.mode),
                "&7Игроков с правами: &f" + v.data.members.size()));
        inv.setItem(14, manager ? Txt.item(Material.PLAYER_HEAD, 1, "&bУправление доступом", "&7Добавить/убрать игроков,", "&7ограничить использование")
                                : Txt.item(Material.BARRIER, 1, "&8Только владелец"));
        inv.setItem(16, manager ? Txt.item(Material.CHEST_MINECART, 1, "&aЗабрать в предмет", "&7Только на земле, без пассажиров.", "&7Топливо сохраняется.")
                                : Txt.item(Material.BARRIER, 1, "&8Только владелец"));
    }

    static String mode(VehicleData.Access a) {
        return switch (a) { case OWNER -> "только владелец"; case TRUSTED -> "игроки из списка"; case PUBLIC -> "пассажиры — все"; };
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        switch (e.getRawSlot()) {
            case 10 -> v.fuelGui(plugin).open(p);
            case 14 -> { if (manager) new AccessGui(plugin, v, p).open(p); }
            case 16 -> { if (manager) pickUp(); }
            default -> {}
        }
    }

    private void pickUp() {
        boolean occupied = false;
        for (Entity s : v.seats()) if (!s.getPassengers().isEmpty()) occupied = true;
        if (occupied || !v.grounded || Math.abs(v.speed) > 0.02) { p.sendMessage(Txt.c("&cТранспорт должен стоять на земле без пассажиров.")); return; }
        v.save();
        var item = plugin.items().vehicleItem(v.type, v.data);
        p.closeInventory();
        plugin.vehicles().forget(v);                  // сначала убираем сущность,
        v.destroy();
        for (var left : p.getInventory().addItem(item).values())   // потом выдаём предмет
            p.getWorld().dropItemNaturally(p.getLocation(), left);
        p.sendMessage(Txt.c("&aТранспорт убран в инвентарь."));
    }
}
