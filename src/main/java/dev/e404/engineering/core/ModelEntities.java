package dev.e404.engineering.core;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Spawns the visual entity of a model. Non persistent: rebuilt from data on chunk load. */
public final class ModelEntities {
    private ModelEntities() {}

    public static ItemStack modelItem(String model) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setItemModel(NamespacedKey.fromString(model));
        it.setItemMeta(m);
        return it;
    }

    /** center = location of the model centre. For armor stands the stand origin sits 1.75 blocks lower. */
    public static Entity spawn(Carrier c, Location center, String model) {
        ItemStack item = modelItem(model);
        if (c == Carrier.ARMOR_STAND) {
            Location l = center.clone().subtract(0, 1.75, 0);
            return l.getWorld().spawn(l, ArmorStand.class, s -> {
                s.setInvisible(true);
                s.setMarker(true);
                s.setGravity(false);
                s.setBasePlate(false);
                s.setArms(false);
                s.setSilent(true);
                s.setInvulnerable(true);
                s.setPersistent(false);
                for (EquipmentSlot sl : EquipmentSlot.values()) s.addDisabledSlots(sl);
                s.getEquipment().setHelmet(item);
            });
        }
        return center.getWorld().spawn(center, ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.FIXED);
            d.setPersistent(false);
            d.setTeleportDuration(1);
            d.setViewRange(1.5f);
        });
    }
}
