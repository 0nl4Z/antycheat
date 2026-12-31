package pl.antycheat;

import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

final class Walka implements Listener {
    private final AntyCheat ac;

    Walka(AntyCheat ac) {
        this.ac = ac;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void atak(EntityDamageByEntityEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity cel)) return;
        if (ac.pomijaj(p)) return;
        Dane d = ac.dane(p);
        boolean blokuj = false;

        Vector oko = p.getEyeLocation().toVector();
        BoundingBox b = cel.getBoundingBox();
        Vector najblizszy = new Vector(
                Math.clamp(oko.getX(), b.getMinX(), b.getMaxX()),
                Math.clamp(oko.getY(), b.getMinY(), b.getMaxY()),
                Math.clamp(oko.getZ(), b.getMinZ(), b.getMaxZ()));
        double dystans = oko.distance(najblizszy);
        var atr = p.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        double zasieg = atr == null ? 3 : atr.getValue();
        boolean wlocznia = p.getInventory().getItemInMainHand().getType().name().endsWith("_SPEAR");
        double zapas = 0.5 + Math.min(p.getPing(), 300) / 500.0;
        if (ac.wlaczony("reach") && !wlocznia && dystans > zasieg + zapas) {
            blokuj |= ac.flaga(p, "reach", String.format("%.2f kratki", dystans));
        }

        if (ac.wlaczony("killaura")) {
            Vector doCelu = b.getCenter().subtract(oko);
            if (dystans > 1.2 && p.getEyeLocation().getDirection().angle(doCelu) > Math.toRadians(75)) {
                blokuj |= ac.flaga(p, "killaura", "bije nie patrzac na cel");
            }
            if (!p.hasLineOfSight(cel)) blokuj |= ac.flaga(p, "killaura", "bije przez sciane");
            int tick = Bukkit.getCurrentTick();
            if (tick == d.tickAtaku && !cel.getUniqueId().equals(d.ostatniCel)) {
                blokuj |= ac.flaga(p, "killaura", "kilka celow naraz");
            }
            d.tickAtaku = tick;
            d.ostatniCel = cel.getUniqueId();
        }

        int cps = d.licz("ataki");
        if (ac.wlaczony("autoclicker") && cps > 18) blokuj |= ac.flaga(p, "autoclicker", cps + " atakow/s");

        if (blokuj) e.setCancelled(true);
    }
}
