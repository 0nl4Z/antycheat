package pl.antycheat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class AntyCheat extends JavaPlugin implements Listener {
    private final Map<UUID, Dane> dane = new HashMap<>();
    private Webhook webhook;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        String url = getConfig().getString("webhook", "").trim();
        if (url.startsWith("https://")) {
            try {
                webhook = new Webhook(url, getLogger());
            } catch (IllegalArgumentException e) {
                getLogger().warning("Zly adres webhooka w config.yml");
            }
        }
        var pm = getServer().getPluginManager();
        pm.registerEvents(this, this);
        pm.registerEvents(new Ruch(this), this);
        pm.registerEvents(new Walka(this), this);
        pm.registerEvents(new Swiat(this), this);
        // co minute punkty spadaja, zeby pojedyncze falszywe alarmy znikaly
        getServer().getScheduler().runTaskTimer(this,
                () -> dane.values().forEach(d -> d.punkty.replaceAll((k, v) -> Math.max(0, v - 2))), 1200L, 1200L);
    }

    @Override
    public void onDisable() {
        if (webhook != null) webhook.zamknij();
    }

    Dane dane(Player p) {
        return dane.computeIfAbsent(p.getUniqueId(), k -> new Dane());
    }

    boolean pomijaj(Player p) {
        return p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR
                || p.hasPermission("antycheat.bypass");
    }

    boolean wlaczony(String check) {
        return getConfig().getBoolean("checki." + check, true);
    }

    /** Dodaje punkt; zwraca true, gdy akcje nalezy zablokowac. */
    boolean flaga(Player p, String check, String szczegoly) {
        Dane d = dane(p);
        int vl = d.punkty.merge(check, 1, Integer::sum);
        long teraz = System.currentTimeMillis();
        if (teraz - d.ostatniAlert.getOrDefault(check, 0L) > 2000) {
            d.ostatniAlert.put(check, teraz);
            String t = p.getName() + " | " + check + " x" + vl + " | " + szczegoly + " | ping " + p.getPing();
            getLogger().info(t);
            for (Player a : Bukkit.getOnlinePlayers()) {
                if (a.hasPermission("antycheat.admin")) a.sendMessage(Component.text("[AC] " + t, NamedTextColor.RED));
            }
            if (webhook != null) webhook.dodaj(t);
        }
        int kick = getConfig().getInt("kick-od", 0);
        if (kick > 0 && vl >= kick && !d.wyrzucany && !check.equals("xray")) {
            d.wyrzucany = true;
            // w nastepnym ticku, nie w srodku eventu
            getServer().getScheduler().runTask(this,
                    () -> p.kick(Component.text("Wykryto niedozwolone modyfikacje (" + check + ")")));
        }
        return getConfig().getBoolean("blokuj", true);
    }

    @EventHandler
    public void wyjscie(PlayerQuitEvent e) {
        dane.remove(e.getPlayer().getUniqueId());
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] args) {
        if (args.length != 1) return false;
        Player p = Bukkit.getPlayerExact(args[0]);
        if (p == null) s.sendMessage("Gracz nie jest online.");
        else s.sendMessage(p.getName() + ": " + dane(p).punkty);
        return true;
    }
}
