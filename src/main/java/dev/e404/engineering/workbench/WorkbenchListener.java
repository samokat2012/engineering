package dev.e404.engineering.workbench;

import dev.e404.engineering.EngineeringPlugin;
import dev.e404.engineering.core.Txt;
import dev.e404.engineering.workbench.WorkbenchManager.Workbench;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;

public final class WorkbenchListener implements Listener {
    private final EngineeringPlugin plugin;
    public WorkbenchListener(EngineeringPlugin plugin) { this.plugin = plugin; }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!plugin.items().isWorkbench(e.getItemInHand())) return;
        Player p = e.getPlayer();
        int max = plugin.getConfig().getInt("workbench.max-per-player", 0);
        if (max > 0 && plugin.workbenches().countOf(p.getUniqueId()) >= max && !p.hasPermission("eng404.admin")) {
            e.setCancelled(true);
            p.sendMessage(Txt.c("&cЛимит столов конструкций: " + max));
            return;
        }
        // the block is placed by vanilla; we replace it with the configured base block + entities
        plugin.workbenches().place(p, e.getBlockPlaced(), p.getLocation().getYaw() + 180f);
        p.getWorld().playSound(e.getBlockPlaced().getLocation(), "block.anvil.place", 0.6f, 1.3f);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEntityEvent e) {
        Workbench w = plugin.workbenches().byEntity(e.getRightClicked());
        if (w == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        new WorkbenchGui(plugin, w, e.getPlayer()).open(e.getPlayer());
    }

    /** Left click on the table = pick it up (owner/admin, only without an active job). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        Workbench w = plugin.workbenches().byEntity(e.getAttacked());
        if (w == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!(p.getUniqueId().equals(w.owner) || p.hasPermission("eng404.admin"))) { p.sendMessage(Txt.c("&cЭто не ваш стол.")); return; }
        if (w.job != null) { p.sendMessage(Txt.c("&cСначала заберите результат или отмените сборку.")); return; }
        plugin.workbenches().remove(w);
        w.loc.getWorld().dropItemNaturally(w.loc.clone().add(0.5, 0.5, 0.5), plugin.items().workbenchItem());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent e) {
        Workbench w = plugin.workbenches().at(e.getBlock());
        if (w == null) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage(Txt.c("&7Ударьте по самому столу (ЛКМ), чтобы забрать его."));
    }

    @EventHandler(ignoreCancelled = true) public void onExplode(EntityExplodeEvent e) { protect(e.blockList()); }
    @EventHandler(ignoreCancelled = true) public void onBlockExplode(BlockExplodeEvent e) { protect(e.blockList()); }
    private void protect(List<Block> l) { l.removeIf(b -> plugin.workbenches().at(b) != null); }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        for (Block b : e.getBlocks()) if (plugin.workbenches().at(b) != null) { e.setCancelled(true); return; }
    }
    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        for (Block b : e.getBlocks()) if (plugin.workbenches().at(b) != null) { e.setCancelled(true); return; }
    }
}
