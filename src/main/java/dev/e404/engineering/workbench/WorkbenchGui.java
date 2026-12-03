package dev.e404.engineering.workbench;

import dev.e404.engineering.EngineeringPlugin;
import dev.e404.engineering.core.Blueprints.Blueprint;
import dev.e404.engineering.core.Blueprints.Category;
import dev.e404.engineering.core.Txt;
import dev.e404.engineering.gui.Gui;
import dev.e404.engineering.workbench.WorkbenchManager.Job;
import dev.e404.engineering.workbench.WorkbenchManager.Workbench;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public final class WorkbenchGui extends Gui {
    private enum View { CATEGORIES, LIST, DETAIL, JOB }
    private static final int[] MAT_SLOTS = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    private final EngineeringPlugin plugin;
    private final Workbench w;
    private final Player p;
    private View view = View.CATEGORIES;
    private String category, blueprint;

    public WorkbenchGui(EngineeringPlugin plugin, Workbench w, Player p) {
        super(54, "&8Стол конструкций");
        this.plugin = plugin; this.w = w; this.p = p;
        render();
    }

    private void render() {
        if (w.job != null) view = View.JOB;
        else if (view == View.JOB) view = View.CATEGORIES;
        filler(Material.BLACK_STAINED_GLASS_PANE);
        switch (view) {
            case CATEGORIES -> renderCategories();
            case LIST -> renderList();
            case DETAIL -> renderDetail();
            case JOB -> renderJob();
        }
    }

    private void renderCategories() {
        int i = 10;
        for (Category c : plugin.blueprints().categories.values()) {
            List<String> lore = new ArrayList<>(c.description());
            lore.add("&8Чертежей: " + plugin.blueprints().in(c.id()).size());
            inv.setItem(i++, icon(c.icon(), c.name(), lore));
        }
        inv.setItem(4, Txt.item(Material.BOOK, 1, "&6Выберите категорию"));
    }

    private void renderList() {
        int i = 10;
        for (Blueprint b : plugin.blueprints().in(category)) {
            List<String> lore = new ArrayList<>(b.description());
            lore.add("");
            lore.add("&7Время сборки: &f" + Txt.time(b.seconds()));
            lore.add("&eНажмите, чтобы открыть чертёж");
            inv.setItem(i++, icon(b.icon(), b.name(), lore));
        }
        inv.setItem(49, Txt.item(Material.ARROW, 1, "&cНазад"));
    }

    private void renderDetail() {
        Blueprint b = plugin.blueprints().blueprints.get(blueprint);
        if (b == null) { view = View.CATEGORIES; renderCategories(); return; }
        List<String> lore = new ArrayList<>(b.description());
        lore.add("");
        lore.add("&7Время сборки: &f" + Txt.time(b.seconds()));
        inv.setItem(13, icon(b.icon(), b.name(), lore));
        int i = 0;
        boolean all = true;
        for (var e : b.materials().entrySet()) {
            if (i >= MAT_SLOTS.length) break;
            int have = Production.count(p, e.getKey());
            boolean ok = have >= e.getValue();
            all &= ok;
            inv.setItem(MAT_SLOTS[i++], Txt.item(e.getKey(), e.getValue(), (ok ? "&a" : "&c") + pretty(e.getKey()),
                    "&7Нужно: &f" + e.getValue(), "&7Есть: " + (ok ? "&a" : "&c") + have));
        }
        inv.setItem(49, all
                ? Txt.item(Material.LIME_CONCRETE, 1, "&a&lНачать сборку", "&7Материалы будут списаны сразу.", "&7Время: &f" + Txt.time(b.seconds()))
                : Txt.item(Material.RED_CONCRETE, 1, "&cНе хватает материалов", "&7Соберите всё необходимое."));
        inv.setItem(45, Txt.item(Material.ARROW, 1, "&cНазад"));
    }

    private void renderJob() {
        Job j = w.job;
        Blueprint b = plugin.blueprints().blueprints.get(j.blueprint);
        String name = b == null ? j.blueprint : b.name();
        boolean mine = j.owner.equals(p.getUniqueId());
        double frac = j.totalMs == 0 ? 1 : Math.min(1.0, (double) j.elapsedMs / j.totalMs);
        long left = Math.max(0, (j.totalMs - j.elapsedMs + 999) / 1000);
        String who = String.valueOf(Bukkit.getOfflinePlayer(j.owner).getName());
        if (j.done()) {
            inv.setItem(22, Txt.item(Material.EMERALD, 1, name, "&aСборка завершена!", "&7Владелец заказа: &f" + who));
            inv.setItem(31, mine ? Txt.item(Material.LIME_CONCRETE, 1, "&a&lЗабрать", "&7Результат выдаётся один раз.")
                                 : Txt.item(Material.BARRIER, 1, "&cЭто чужой заказ"));
        } else {
            inv.setItem(22, Txt.item(Material.CLOCK, 1, name, Txt.bar(frac, 20), "&7Готово: &f" + (int) (frac * 100) + "%",
                    "&7Осталось: &f" + Txt.time(left), "&7Владелец заказа: &f" + who, "&8Нажмите, чтобы обновить"));
            inv.setItem(31, mine ? Txt.item(Material.RED_CONCRETE, 1, "&c&lОтменить сборку", "&7Материалы вернутся (" + plugin.getConfig().getInt("workbench.cancel-refund-percent", 100) + "%).")
                                 : Txt.item(Material.BARRIER, 1, "&cСтол занят"));
        }
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        int s = e.getRawSlot();
        if (s < 0 || s >= inv.getSize()) return;
        switch (view) {
            case CATEGORIES -> {
                int idx = s - 10;
                List<Category> l = new ArrayList<>(plugin.blueprints().categories.values());
                if (idx >= 0 && idx < l.size() && inv.getItem(s) != null && inv.getItem(s).getType() != Material.BLACK_STAINED_GLASS_PANE) {
                    category = l.get(idx).id(); view = View.LIST;
                }
            }
            case LIST -> {
                if (s == 49) view = View.CATEGORIES;
                else {
                    int idx = s - 10;
                    List<Blueprint> l = plugin.blueprints().in(category);
                    if (idx >= 0 && idx < l.size()) { blueprint = l.get(idx).id(); view = View.DETAIL; }
                }
            }
            case DETAIL -> {
                if (s == 45) view = View.LIST;
                else if (s == 49) start();
            }
            case JOB -> {
                if (s == 31) jobAction();
            }
        }
        render();
    }

    private void start() {
        Blueprint b = plugin.blueprints().blueprints.get(blueprint);
        if (b == null) return;
        if (w.job != null) { p.sendMessage(Txt.c("&cСтол уже занят.")); return; }
        if (!Production.hasAll(p, b.materials())) { p.sendMessage(Txt.c("&cНе хватает материалов.")); return; }
        Production.take(p, b.materials());            // 1) списали
        Job j = new Job();                             // 2) записали задание
        j.blueprint = b.id(); j.owner = p.getUniqueId();
        j.totalMs = b.seconds() * 1000L; j.elapsedMs = 0;
        j.spent.putAll(b.materials());
        w.job = j;
        plugin.workbenches().save();                   // 3) сохранили до любых других действий
        p.sendMessage(Txt.c("&aСборка запущена: " + b.name() + " &7(" + Txt.time(b.seconds()) + ")"));
    }

    private void jobAction() {
        Job j = w.job;
        if (j == null || !j.owner.equals(p.getUniqueId())) return;
        if (j.done()) {
            Blueprint b = plugin.blueprints().blueprints.get(j.blueprint);
            ItemStack result = b == null ? null : plugin.createResult(b, j.owner);
            if (result == null) { p.sendMessage(Txt.c("&cЧертёж больше не существует. Обратитесь к администратору.")); return; }
            w.job = null;                              // сначала удаляем задание и сохраняем,
            plugin.workbenches().save();
            Production.give(p, result);                // затем выдаём результат: повторно получить нельзя
            p.sendMessage(Txt.c("&aВы получили: " + b.name()));
        } else {
            int pct = Math.max(0, Math.min(100, plugin.getConfig().getInt("workbench.cancel-refund-percent", 100)));
            Map<Material, Integer> refund = new LinkedHashMap<>(j.spent);
            w.job = null;                              // сначала удаляем задание и сохраняем,
            plugin.workbenches().save();
            for (var en : refund.entrySet()) {         // затем возвращаем материалы
                int n = en.getValue() * pct / 100;
                if (n > 0) Production.giveMaterial(p, en.getKey(), n);
            }
            p.sendMessage(Txt.c("&eСборка отменена, материалы возвращены."));
        }
    }

    private static ItemStack icon(Material m, String name, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Txt.c(name));
        meta.lore(Txt.lore(lore));
        it.setItemMeta(meta);
        return it;
    }

    private static String pretty(Material m) {
        String s = m.name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
