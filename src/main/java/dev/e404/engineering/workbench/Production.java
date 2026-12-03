package dev.e404.engineering.workbench;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/** Inventory helpers used by production. Only plain (meta-less) items count as materials. */
final class Production {
    private Production() {}

    static int count(Player p, Material m) {
        ItemStack ref = new ItemStack(m);
        int n = 0;
        for (ItemStack s : p.getInventory().getStorageContents()) if (s != null && s.isSimilar(ref)) n += s.getAmount();
        return n;
    }

    static boolean hasAll(Player p, Map<Material, Integer> mats) {
        for (var e : mats.entrySet()) if (count(p, e.getKey()) < e.getValue()) return false;
        return true;
    }

    /** Call only after hasAll() succeeded in the same tick. */
    static void take(Player p, Map<Material, Integer> mats) {
        ItemStack[] c = p.getInventory().getStorageContents();
        for (var e : mats.entrySet()) {
            ItemStack ref = new ItemStack(e.getKey());
            int need = e.getValue();
            for (int i = 0; i < c.length && need > 0; i++) {
                ItemStack s = c[i];
                if (s == null || !s.isSimilar(ref)) continue;
                int t = Math.min(need, s.getAmount());
                need -= t;
                if (s.getAmount() == t) c[i] = null; else s.setAmount(s.getAmount() - t);
            }
        }
        p.getInventory().setStorageContents(c);
    }

    static void give(Player p, ItemStack it) {
        for (ItemStack left : p.getInventory().addItem(it).values())
            p.getWorld().dropItemNaturally(p.getLocation(), left);
    }

    static void giveMaterial(Player p, Material m, int amount) {
        int max = m.getMaxStackSize();
        while (amount > 0) {
            int n = Math.min(amount, max);
            give(p, new ItemStack(m, n));
            amount -= n;
        }
    }
}
