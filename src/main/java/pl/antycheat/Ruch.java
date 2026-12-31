package pl.antycheat;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;

final class Ruch implements Listener {
    private final AntyCheat ac;

    Ruch(AntyCheat ac) {
        this.ac = ac;
    }

    @EventHandler
    public void teleport(PlayerTeleportEvent e) {
        var d = ac.dane(e.getPlayer());
        d.zwolnij(2000);
        d.bezpieczna = null;
    }

    @EventHandler
    public void odrzut(PlayerVelocityEvent e) {
        ac.dane(e.getPlayer()).zwolnij(2000);
    }

    @EventHandler
    public void obrazenia(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p) ac.dane(p).zwolnij(1000);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void ruch(PlayerMoveEvent e) {
        if (e instanceof PlayerTeleportEvent) return;
        Player p = e.getPlayer();
        Dane d = ac.dane(p);
        if (ac.pomijaj(p) || p.getAllowFlight() || p.isGliding() || p.isRiptiding() || p.isInsideVehicle()
                || p.hasPotionEffect(PotionEffectType.LEVITATION)
                || p.hasPotionEffect(PotionEffectType.SLOW_FALLING)) {
            d.zwolnij(2000);
            return;
        }
        Location z = e.getFrom(), doo = e.getTo();

        // timer: normalnie ok. 20 pakietow ruchu na sekunde
        if (ac.wlaczony("timer") && d.licz("ruch", 5000) > 130 && System.currentTimeMillis() > d.wolnyDo) {
            if (ac.flaga(p, "timer", "za duzo pakietow ruchu")) cofnij(e, d);
            d.liczniki.remove("ruch");
            return;
        }
        if (System.currentTimeMillis() < d.wolnyDo) {
            d.wPowietrzu = d.naWodzie = d.szybkieSekundy = d.nofall = 0;
            d.start = -1;
            return;
        }

        double dx = doo.getX() - z.getX(), dz = doo.getZ() - z.getZ(), dy = doo.getY() - z.getY();
        boolean podloga = cosPod(p, doo);
        boolean specjalne = p.isInWater() || p.isClimbing() || wOkolicy(p, doo);

        // speed: droga w oknach po 20 tickow
        int tick = Bukkit.getCurrentTick();
        if (d.start < 0 || tick - d.start > 40) {
            d.start = tick;
            d.droga = 0;
        }
        d.droga += Math.hypot(dx, dz);
        if (tick - d.start >= 20) {
            var atr = p.getAttribute(Attribute.MOVEMENT_SPEED);
            double mnoznik = atr == null ? 1 : Math.max(1, atr.getValue() / 0.13);
            boolean lod = Tag.ICE.isTagged(doo.clone().subtract(0, 1, 0).getBlock().getType())
                    || Tag.ICE.isTagged(doo.clone().subtract(0, 2, 0).getBlock().getType());
            double limit = (lod ? 17 : 9) * mnoznik;
            double naSekunde = d.droga * 20 / (tick - d.start);
            d.szybkieSekundy = naSekunde > limit ? d.szybkieSekundy + 1 : 0;
            d.start = tick;
            d.droga = 0;
            if (d.szybkieSekundy >= 2 && ac.wlaczony("speed")
                    && ac.flaga(p, "speed", String.format("%.1f kratek/s", naSekunde))) {
                cofnij(e, d);
                return;
            }
        }

        // fly: dlugo w powietrzu i nie spada
        if (podloga || specjalne) d.wPowietrzu = 0;
        else if (dy > -0.1) d.wPowietrzu++;
        if (d.wPowietrzu > 20 && ac.wlaczony("fly")) {
            d.wPowietrzu = 0;
            if (ac.flaga(p, "fly", "unosi sie w powietrzu")) {
                cofnij(e, d);
                return;
            }
        }

        // nofall: klient twierdzi, ze stoi na ziemi, a spada
        @SuppressWarnings("deprecation")
        boolean mowiZiemia = p.isOnGround();
        d.nofall = mowiZiemia && !podloga && !specjalne && dy < -0.5 ? d.nofall + 1 : 0;
        if (d.nofall >= 3 && ac.wlaczony("nofall")) {
            d.nofall = 0;
            if (ac.flaga(p, "nofall", "falszywe onGround")) p.setFallDistance(10);
        }

        // jesus: chodzenie po wodzie
        Block pod = doo.clone().subtract(0, 0.1, 0).getBlock();
        boolean poWodzie = pod.getType() == Material.WATER && !p.isInWater() && !podloga
                && !wOkolicy(p, doo) && Math.abs(dy) < 0.05 && Math.hypot(dx, dz) > 0.1;
        d.naWodzie = poWodzie ? d.naWodzie + 1 : 0;
        if (d.naWodzie > 15 && ac.wlaczony("jesus")) {
            d.naWodzie = 0;
            if (ac.flaga(p, "jesus", "chodzi po wodzie")) {
                cofnij(e, d);
                return;
            }
        }

        if (podloga) d.bezpieczna = doo.clone();
    }

    /** Czy pod hitboxem (z zapasem) jest cos, na czym da sie stac, albo lodka itp. */
    private boolean cosPod(Player p, Location l) {
        for (double x : new double[]{-0.35, 0, 0.35}) {
            for (double z : new double[]{-0.35, 0, 0.35}) {
                for (double y : new double[]{-0.05, -0.6, -1.0}) {
                    Block b = l.clone().add(x, y, z).getBlock();
                    if (!b.isPassable() || b.getType() == Material.LILY_PAD) return true;
                }
            }
        }
        BoundingBox pod = p.getBoundingBox().shift(0, -0.5, 0);
        return p.getNearbyEntities(2, 2, 2).stream().anyMatch(en -> en.getBoundingBox().overlaps(pod));
    }

    private boolean wOkolicy(Player p, Location l) {
        for (int y = 0; y <= 1; y++) {
            Block b = l.clone().add(0, y, 0).getBlock();
            Material m = b.getType();
            if (m == Material.COBWEB || m == Material.POWDER_SNOW || m == Material.BUBBLE_COLUMN
                    || m == Material.HONEY_BLOCK || m == Material.LAVA || Tag.CLIMBABLE.isTagged(m)) return true;
        }
        return false;
    }

    private void cofnij(PlayerMoveEvent e, Dane d) {
        e.setTo(d.bezpieczna != null && d.bezpieczna.getWorld() == e.getTo().getWorld()
                && d.bezpieczna.distanceSquared(e.getTo()) < 256 ? d.bezpieczna : e.getFrom());
    }
}
