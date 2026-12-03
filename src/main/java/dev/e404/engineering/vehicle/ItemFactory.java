package dev.e404.engineering.vehicle;

import dev.e404.engineering.EngineeringPlugin;
import dev.e404.engineering.core.*;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public final class ItemFactory {
    private final EngineeringPlugin plugin;
    public ItemFactory(EngineeringPlugin p) { plugin = p; }

    public ItemStack workbenchItem() {
        ItemStack it = new ItemStack(Material.BARRIER);
        ItemMeta m = it.getItemMeta();
        m.displayName(Txt.c("&6Стол конструкций"));
        m.lore(Txt.lore(List.of("&7Поставьте на землю и откройте ПКМ,", "&7чтобы собирать транспорт по чертежам.")));
        m.setItemModel(NamespacedKey.fromString("eng404:construction_table"));
        m.setMaxStackSize(16);
        m.getPersistentDataContainer().set(Keys.KIND, PersistentDataType.STRING, "table");
        it.setItemMeta(m);
        return it;
    }

    public boolean isWorkbench(ItemStack it) {
        return it != null && it.hasItemMeta() && "table".equals(it.getItemMeta().getPersistentDataContainer().get(Keys.KIND, PersistentDataType.STRING));
    }

    public ItemStack vehicleItem(VehicleType t, VehicleData d) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.displayName(Txt.c(t.name));
        String owner = d.owner == null ? "-" : String.valueOf(plugin.getServer().getOfflinePlayer(d.owner).getName());
        m.lore(Txt.lore(List.of("&7Владелец: &f" + owner,
                "&7Топливо: &f" + (int) d.fuel + " с",
                "&8Нажмите ПКМ по земле, чтобы разместить")));
        m.setItemModel(NamespacedKey.fromString(t.itemModel));
        m.setMaxStackSize(1);
        m.getPersistentDataContainer().set(Keys.KIND, PersistentDataType.STRING, "vehicle");
        d.typeId = t.id;
        d.write(m.getPersistentDataContainer());
        it.setItemMeta(m);
        return it;
    }

    public VehicleData readVehicleItem(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        var c = it.getItemMeta().getPersistentDataContainer();
        if (!"vehicle".equals(c.get(Keys.KIND, PersistentDataType.STRING))) return null;
        return VehicleData.read(c);
    }
}
