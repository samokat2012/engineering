package dev.e404.engineering.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class Txt {
    private Txt() {}
    public static Component c(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s).decoration(TextDecoration.ITALIC, false);
    }
    public static List<Component> lore(List<String> l) {
        List<Component> r = new ArrayList<>();
        for (String s : l) r.add(c(s));
        return r;
    }
    public static ItemStack item(Material m, int amount, String name, String... lore) {
        ItemStack it = new ItemStack(m, Math.max(1, Math.min(amount, 64)));
        ItemMeta meta = it.getItemMeta();
        meta.displayName(c(name));
        if (lore.length > 0) meta.lore(lore(List.of(lore)));
        it.setItemMeta(meta);
        return it;
    }
    public static String bar(double frac, int len) {
        frac = Math.max(0, Math.min(1, frac));
        int f = (int) Math.round(frac * len);
        return "&a" + "▌".repeat(f) + "&8" + "▌".repeat(len - f);
    }
    public static String time(long seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
