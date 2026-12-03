package dev.e404.engineering.vehicle;

import dev.e404.engineering.EngineeringPlugin;
import dev.e404.engineering.core.*;
import dev.e404.engineering.core.VehicleData.Right;
import dev.e404.engineering.gui.VehicleMenu;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.entity.EntityDismountEvent;

public final class VehicleListener implements Listener {
    private final EngineeringPlugin plugin;
    public VehicleListener(EngineeringPlugin plugin) { this.plugin = plugin; }

    // ---- place from item ----
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        ItemStack item = e.getItem();
        VehicleData d = plugin.items().readVehicleItem(item);
        if (d == null) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        e.setUseItemInHand(Event.Result.DENY);
        Player p = e.getPlayer();
        VehicleType t = plugin.vehicleTypes().get(d.typeId);
        if (t == null) { p.sendMessage(Txt.c("&cНеизвестный тип транспорта: " + d.typeId)); return; }
        Block target = e.getClickedBlock().getRelative(e.getBlockFace());
        Location l = target.getLocation().add(0.5, 0.0, 0.5);
        if (e.getBlockFace() == BlockFace.DOWN) l.add(0, -t.colH, 0);
        l.setYaw(p.getLocation().getYaw() + 180f);
        if (Collisions.hit(l.getWorld(), Collisions.box(l.getX(), l.getY() + 0.05, l.getZ(), t.colHW, t.colH))) {
            p.sendMessage(Txt.c("&cЗдесь недостаточно места."));
            return;
        }
        if (p.getGameMode() != GameMode.CREATIVE) item.setAmount(item.getAmount() - 1); // consume first
        plugin.vehicles().spawn(t, d, l);
        p.getWorld().playSound(l, "block.anvil.place", 0.7f, 1.0f);
    }

    // ---- enter / menu ----
    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEntityEvent e) {
        VehicleInstance v = plugin.vehicles().byRoot(e.getRightClicked());
        if (v == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (p.isSneaking()) { openMenu(p, v); return; }
        board(p, v);
    }

    /** Left click (also "tap and hold" on Bedrock) opens the vehicle menu. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        VehicleInstance v = plugin.vehicles().byRoot(e.getAttacked());
        if (v == null) return;
        e.setCancelled(true);
        openMenu(e.getPlayer(), v);
    }

    public void openMenu(Player p, VehicleInstance v) {
        if (v.data.rightOf(p.getUniqueId()) == null && !p.hasPermission("eng404.admin")) { p.sendMessage(Txt.c("&cУ вас нет доступа к этому транспорту.")); return; }
        new VehicleMenu(plugin, v, p).open(p);
    }

    public void board(Player p, VehicleInstance v) {
        Right r = v.data.rightOf(p.getUniqueId());
        if (r == null) { p.sendMessage(Txt.c("&cВладелец не дал вам доступ к этому транспорту.")); return; }
        if (p.getVehicle() != null) return;
        boolean noPilotRight = false;
        for (int i = 0; i < v.seats().size(); i++) {
            Entity seat = v.seats().get(i);
            if (!seat.getPassengers().isEmpty()) continue;
            if (v.type.seats.get(i).pilot() && r != Right.PILOT) { noPilotRight = true; continue; }
            seat.addPassenger(p);
            return;
        }
        p.sendMessage(Txt.c(noPilotRight ? "&cСвободно только место пилота — у вас нет прав пилота." : "&cСвободных мест нет."));
    }

    // ---- dismount rules: no leaving a flying plane ----
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        VehicleInstance v = plugin.vehicles().bySeat(e.getDismounted());
        if (v == null || v.closing || !e.isCancellable()) return;
        boolean air = !v.grounded && !plugin.getConfig().getBoolean("vehicles.allow-air-exit", false);
        if (air || (v.grounded && Math.abs(v.speed) > 0.08)) {
            e.setCancelled(true);
            p.sendActionBar(Txt.c("&cСначала посадите самолёт и остановитесь"));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { plugin.vehicles().forgetPlayer(e.getPlayer().getUniqueId()); }

    // ---- persistence across chunk load/unload ----
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) if (en instanceof Interaction i)
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> { if (i.isValid()) plugin.vehicles().adopt(i); });
    }
    @EventHandler
    public void onEntitiesUnload(EntitiesUnloadEvent e) {
        for (Entity en : e.getEntities()) if (en instanceof Interaction i) plugin.vehicles().release(i);
    }
}
