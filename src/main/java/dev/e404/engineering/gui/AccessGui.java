package dev.e404.engineering.gui;

import dev.e404.engineering.EngineeringPlugin;
import dev.e404.engineering.core.Txt;
import dev.e404.engineering.core.VehicleData;
import dev.e404.engineering.core.VehicleData.Access;
import dev.e404.engineering.core.VehicleData.Right;
import dev.e404.engineering.vehicle.VehicleInstance;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Owner-only: click a head to cycle none -> passenger -> pilot -> none. */
public final class AccessGui extends Gui {
    private final EngineeringPlugin plugin;
    private final VehicleInstance v;
    private final Player p;
    private final List<UUID> shown = new ArrayList<>();

    public AccessGui(EngineeringPlugin plugin, VehicleInstance v, Player p) {
        super(54, "&8Доступ");
        this.plugin = plugin; this.v = v; this.p = p;
        render();
    }

    private void render() {
        filler(Material.BLACK_STAINED_GLASS_PANE);
        shown.clear();
        Set<UUID> ids = new LinkedHashSet<>(v.data.members.keySet());
        for (Player o : Bukkit.getOnlinePlayers()) if (!o.getUniqueId().equals(v.data.owner)) ids.add(o.getUniqueId());
        int slot = 0;
        for (UUID id : ids) {
            if (slot >= 45) break;
            OfflinePlayer op = Bukkit.getOfflinePlayer(id);
            Right r = v.data.members.get(id);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta m = (SkullMeta) head.getItemMeta();
            m.setOwningPlayer(op);
            m.displayName(Txt.c("&f" + op.getName()));
            m.lore(Txt.lore(List.of(r == null ? "&7Нет доступа" : r == Right.PILOT ? "&aПилот (управление + места)" : "&eПассажир",
                    "&8Нажмите, чтобы сменить")));
            head.setItemMeta(m);
            inv.setItem(slot++, head);
            shown.add(id);
        }
        inv.setItem(45, Txt.item(Material.ARROW, 1, "&cНазад"));
        inv.setItem(49, Txt.item(Material.COMPARATOR, 1, "&bРежим: &f" + VehicleMenu.mode(v.data.mode),
                "&7Только владелец / игроки из списка / пассажиры — все", "&8Нажмите, чтобы сменить"));
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        int s = e.getRawSlot();
        if (s == 45) { new VehicleMenu(plugin, v, p).open(p); return; }
        if (s == 49) {
            v.data.mode = switch (v.data.mode) { case OWNER -> Access.TRUSTED; case TRUSTED -> Access.PUBLIC; case PUBLIC -> Access.OWNER; };
        } else if (s >= 0 && s < shown.size()) {
            UUID id = shown.get(s);
            Right r = v.data.members.get(id);
            if (r == null) v.data.members.put(id, Right.PASSENGER);
            else if (r == Right.PASSENGER) v.data.members.put(id, Right.PILOT);
            else v.data.members.remove(id);
        } else return;
        v.save();
        render();
    }
}
