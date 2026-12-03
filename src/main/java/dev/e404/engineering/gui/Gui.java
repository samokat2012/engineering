package dev.e404.engineering.gui;

import dev.e404.engineering.core.Txt;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** Base class of every plugin menu. All clicks are cancelled by GuiListener; menus act on them manually (dupe-safe). */
public abstract class Gui implements InventoryHolder {
    protected Inventory inv;
    protected Gui(int size, String title) { inv = Bukkit.createInventory(this, size, Txt.c(title)); }
    @Override public Inventory getInventory() { return inv; }
    public abstract void onClick(InventoryClickEvent e);
    public void open(Player p) { p.openInventory(inv); }
    protected void filler(Material m) {
        ItemStack f = Txt.item(m, 1, " ");
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, f);
    }
}
