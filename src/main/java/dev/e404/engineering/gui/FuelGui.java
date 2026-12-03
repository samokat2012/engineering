package dev.e404.engineering.gui;

import dev.e404.engineering.EngineeringPlugin;
import dev.e404.engineering.core.Txt;
import dev.e404.engineering.vehicle.VehicleInstance;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Fuel tank. The tank is NOT a real item container: the authoritative state is VehicleData.fuel (seconds).
 * Every click is cancelled and handled manually, so foreign items, over-capacity and duplication are impossible.
 */
public final class FuelGui extends Gui {
    private static final int FIRST = 10;
    private final EngineeringPlugin plugin;
    private final VehicleInstance v;
    private final Material primary;
    private final double secPer;
    private final int stacks;

    public FuelGui(EngineeringPlugin plugin, VehicleInstance v) {
        super(27, "&8Топливный бак");
        this.plugin = plugin; this.v = v;
        primary = v.type.accepted.isEmpty() ? Material.COAL : v.type.accepted.get(0);
        secPer = v.type.primaryFuelSeconds(plugin.fuels());
        int capItems = (int) Math.floor(v.type.capacity / secPer + 1e-9);
        stacks = Math.max(1, Math.min(7, (capItems + 63) / 64));
        refresh();
    }

    private int stored() { return (int) Math.floor(v.data.fuel / secPer + 1e-9); }

    public void refresh() {
        filler(Material.BLACK_STAINED_GLASS_PANE);
        int left = stored();
        for (int i = 0; i < stacks; i++) {
            int n = Math.min(64, left); left -= n;
            inv.setItem(FIRST + i, n > 0 ? new ItemStack(primary, n)
                    : Txt.item(Material.GRAY_STAINED_GLASS_PANE, 1, "&7Пустой отсек", "&8Кладите топливо курсором или Shift-кликом"));
        }
        inv.setItem(4, Txt.item(Material.PAPER, 1, "&6Топливо", Txt.bar(v.data.fuel / v.type.capacity, 20),
                "&7Осталось: &f" + (int) v.data.fuel + " / " + (int) v.type.capacity + " с",
                "&7Это &f" + stored() + " &7шт. (1 шт. = " + (int) secPer + " с)", "&8Принимается только топливо"));
        inv.setItem(22, Txt.item(Material.ARROW, 1, "&cНазад"));
    }

    /** returns accepted amount */
    private int deposit(ItemStack s, int amount) {
        if (s == null || s.getType().isAir()) return 0;
        if (!s.isSimilar(new ItemStack(s.getType()))) return 0;          // only plain items
        if (!v.type.accepted.contains(s.getType())) return 0;            // only configured fuel
        double sec = plugin.fuels().seconds(s.getType());
        if (sec <= 0) return 0;
        int n = (int) Math.min(Math.min(amount, s.getAmount()), Math.floor((v.type.capacity - v.data.fuel) / sec + 1e-9));
        if (n <= 0) return 0;
        v.addFuelSeconds(n * sec);
        return n;
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        Player p = (Player) e.getWhoClicked();
        ClickType ct = e.getClick();
        if (!(ct == ClickType.LEFT || ct == ClickType.RIGHT || ct == ClickType.SHIFT_LEFT || ct == ClickType.SHIFT_RIGHT)) return;
        int raw = e.getRawSlot();
        if (raw >= inv.getSize()) {                                       // player's own inventory
            if (ct.isShiftClick() && e.getCurrentItem() != null && e.getClickedInventory() != null) {
                ItemStack cur = e.getCurrentItem();
                int n = deposit(cur, cur.getAmount());
                if (n > 0) {
                    ItemStack rest = cur.clone(); rest.setAmount(cur.getAmount() - n);
                    e.getClickedInventory().setItem(e.getSlot(), rest.getAmount() > 0 ? rest : null);
                    p.playSound(p.getLocation(), "item.bucket.fill", 0.5f, 1.4f);
                }
            }
        } else if (raw == 22) {
            new VehicleMenu(plugin, v, p).open(p);
            return;
        } else if (raw >= FIRST && raw < FIRST + stacks) {
            ItemStack cursor = e.getCursor();
            if (cursor != null && !cursor.getType().isAir()) {            // put
                int n = deposit(cursor, ct == ClickType.RIGHT ? 1 : cursor.getAmount());
                if (n > 0) {
                    ItemStack rest = cursor.clone(); rest.setAmount(cursor.getAmount() - n);
                    p.setItemOnCursor(rest.getAmount() > 0 ? rest : null);
                }
            } else {                                                      // take
                int n = Math.min(64, stored());
                if (ct == ClickType.RIGHT) n = (n + 1) / 2;
                if (n > 0) {
                    v.removeFuelSeconds(n * secPer);
                    ItemStack out = new ItemStack(primary, n);
                    if (ct.isShiftClick()) {
                        int back = p.getInventory().addItem(out).values().stream().mapToInt(ItemStack::getAmount).sum();
                        if (back > 0) v.addFuelSeconds(back * secPer);    // nothing is ever lost
                    } else p.setItemOnCursor(out);
                }
            }
        }
        v.markDirty();
        refresh();
    }
}
