package pl.antycheat;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;

final class Swiat implements Listener {
    private final AntyCheat ac;

    Swiat(AntyCheat ac) {
        this.ac = ac;
    }

    // liczymy tylko bloki, ktore gracz sam zaczal kopac, wiec kilof 3x3 nie daje falszywych alarmow
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void zaczyna(BlockDamageEvent e) {
        Player p = e.getPlayer();
        if (ac.pomijaj(p)) return;
        Dane d = ac.dane(p);
        d.kopany = e.getBlock();
        d.startKopania = Bukkit.getCurrentTick();
        d.postepNaTick = e.getBlock().getBreakSpeed(p);
        if (ac.wlaczony("nuker") && d.postepNaTick < 1 && d.licz("kopanie") > 15
                && ac.flaga(p, "nuker", "kopie za duzo blokow naraz")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void niszczy(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (ac.pomijaj(p)) return;
        Dane d = ac.dane(p);
        Block b = e.getBlock();
        if (!b.equals(d.kopany)) return;
        d.kopany = null;

        double postep = Math.max(d.postepNaTick, b.getBreakSpeed(p));
        if (ac.wlaczony("fastbreak") && postep > 0 && postep < 1) {
            int potrzeba = (int) Math.ceil(1 / postep);
            int minelo = Bukkit.getCurrentTick() - d.startKopania;
            if (potrzeba > 5 && minelo < potrzeba * 0.6
                    && ac.flaga(p, "fastbreak", minelo + " tickow zamiast " + potrzeba)) {
                e.setCancelled(true);
                return;
            }
        }

        Material m = b.getType();
        if (ac.wlaczony("xray") && (m == Material.DIAMOND_ORE || m == Material.DEEPSLATE_DIAMOND_ORE
                || m == Material.ANCIENT_DEBRIS)) {
            int ile = d.licz("rudy", 600_000);
            if (ile > 24) ac.flaga(p, "xray", ile + " cennych rud w 10 min (sprawdz recznie)");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void stawia(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (ac.pomijaj(p)) return;
        Dane d = ac.dane(p);
        boolean blokuj = false;
        int ile = d.licz("stawianie");
        if (ac.wlaczony("fastplace") && ile > 14) blokuj |= ac.flaga(p, "fastplace", ile + " blokow/s");

        // scaffold: dostawia blok pod nogami z boku, patrzac przed siebie lub w gore
        Block b = e.getBlockPlaced();
        BlockFace sciana = e.getBlockAgainst().getFace(b);
        if (ac.wlaczony("scaffold") && sciana != null && sciana.getModY() == 0
                && b.getY() < p.getLocation().getY() - 0.5 && p.getLocation().getPitch() < 25) {
            blokuj |= ac.flaga(p, "scaffold", "stawia pod soba nie patrzac w dol");
        }
        if (blokuj) e.setCancelled(true);
    }
}
