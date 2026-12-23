package rs.netherforge;

import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NetherForge extends JavaPlugin implements Listener {
    private ForgeBuilder builder;
    private Cracks cracks;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        builder = new ForgeBuilder(this);
        cracks = new Cracks(this);
        var pm = getServer().getPluginManager();
        pm.registerEvents(this, this);
        pm.registerEvents(new ForgeListener(this, builder), this);
        pm.registerEvents(cracks, this);
        getServer().getScheduler().runTaskTimer(this, cracks::tick, 1L, 1L);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (!e.getPlayer().getWorld().isHardcore()) return;
        addTo("dead", e.getPlayer().getName());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        getServer().getScheduler().runTask(this, () -> {
            if (getConfig().getStringList("pending").contains(key(p.getName()))) restore(p);
        });
    }

    /** Vraca false ako taj igrac nije ni banovan ni mrtav. */
    public boolean revive(String name) {
        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(name);
        if (target == null) return false;
        boolean dead = getConfig().getStringList("dead").contains(key(name));
        if (!target.isBanned() && !dead) return false;

        // name je vec proveren regexom u ForgeListener-u
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "pardon " + name);
        removeFrom("dead", name);
        addTo("pending", name);

        Player online = Bukkit.getPlayerExact(name);
        if (online != null) restore(online);

        cracks.addLayer();
        Bukkit.broadcast(net.kyori.adventure.text.Component.text(
                "Forge se probudio... " + name + " se vraca medju zive. Svet puca!"));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1f, 0.5f);
        }
        return true;
    }

    private void restore(Player p) {
        if (p.isDead()) p.spigot().respawn();
        Location book = builder.lectern();
        boolean built = book != null && book.getBlock().getType() == Material.LECTERN;
        // Dva bloka od lecterna; ako Forge nije izgradjen, ide na obican spawn
        p.teleport(built ? book.clone().add(0.5, 0, 2.5).setDirection(new org.bukkit.util.Vector(0, 0, -1))
                : Bukkit.getWorlds().get(0).getSpawnLocation());
        p.setGameMode(GameMode.SURVIVAL);
        p.setFireTicks(0);
        p.setFallDistance(0);
        removeFrom("pending", p.getName());
        lightning(p);
    }

    /** Osam gromova oko igraca, samo efekat, bez stete i vatre. */
    private void lightning(Player p) {
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            getServer().getScheduler().runTaskLater(this, () -> {
                if (!p.isOnline()) return;
                Location l = p.getLocation().add(Math.cos(angle) * 4, 0, Math.sin(angle) * 4);
                l.getWorld().strikeLightningEffect(l);
            }, 20L + i * 6L);
        }
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private void addTo(String path, String name) {
        List<String> list = new ArrayList<>(getConfig().getStringList(path));
        if (!list.contains(key(name))) list.add(key(name));
        getConfig().set(path, list);
        saveConfig();
    }

    private void removeFrom(String path, String name) {
        List<String> list = new ArrayList<>(getConfig().getStringList(path));
        list.remove(key(name));
        getConfig().set(path, list);
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] args) {
        if (args.length != 1) return false;
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "setup" -> {
                s.sendMessage("Gradim Forge (server moze kratko da zakoci)...");
                s.sendMessage(builder.build() ? "Gotovo. Koordinate su u config.yml." : "Nether svet ne postoji.");
            }
            case "book" -> s.sendMessage(builder.resetBook() ? "Knjiga je vracena na lectern." : "Prvo /forge setup.");
            case "status" -> s.sendMessage("Mrtvi: " + getConfig().getStringList("dead")
                    + " | slojevi pukotina: " + getConfig().getInt("layers"));
            default -> { return false; }
        }
        return true;
    }
}
