package pl.antycheat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.block.Block;

final class Dane {
    final Map<String, Integer> punkty = new HashMap<>();
    final Map<String, Long> ostatniAlert = new HashMap<>();
    final Map<String, Licznik> liczniki = new HashMap<>();
    boolean wyrzucany;
    // ruch
    Location bezpieczna;
    long wolnyDo;
    int wPowietrzu, naWodzie, szybkieSekundy, nofall, start = -1;
    double droga;
    // walka
    UUID ostatniCel;
    int tickAtaku;
    // kopanie
    Block kopany;
    int startKopania;
    double postepNaTick;

    void zwolnij(long ms) {
        wolnyDo = Math.max(wolnyDo, System.currentTimeMillis() + ms);
    }

    /** Ile zdarzen w ostatniej sekundzie (liczac to). */
    int licz(String nazwa) {
        return liczniki.computeIfAbsent(nazwa, k -> new Licznik()).dodaj(1000);
    }

    int licz(String nazwa, long okno) {
        return liczniki.computeIfAbsent(nazwa, k -> new Licznik()).dodaj(okno);
    }
}
