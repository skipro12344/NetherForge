package rs.netherforge;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

/** Pukotine nastaju u svakom chunku kad se ucita, pa pokrivaju ceo svet. */
public class Cracks implements Listener {
    // Menjaju se samo prirodni blokovi, da ne unistimo necije baze
    private static final Set<Material> NATURAL = EnumSet.of(
            Material.STONE, Material.DEEPSLATE, Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
            Material.PODZOL, Material.MYCELIUM, Material.MUD, Material.MOSS_BLOCK, Material.SAND,
            Material.RED_SAND, Material.GRAVEL, Material.CLAY, Material.SANDSTONE, Material.RED_SANDSTONE,
            Material.TERRACOTTA, Material.ANDESITE, Material.DIORITE, Material.GRANITE, Material.TUFF,
            Material.SNOW_BLOCK, Material.PACKED_ICE, Material.ICE, Material.NETHERRACK, Material.SOUL_SAND,
            Material.SOUL_SOIL, Material.BASALT, Material.BLACKSTONE, Material.CRIMSON_NYLIUM,
            Material.WARPED_NYLIUM, Material.MAGMA_BLOCK, Material.END_STONE);

    private final NetherForge plugin;
    private final NamespacedKey done;
    private final ArrayDeque<Chunk> queue = new ArrayDeque<>();

    public Cracks(NetherForge plugin) {
        this.plugin = plugin;
        this.done = new NamespacedKey(plugin, "crack_layers");
    }

    public void addLayer() {
        plugin.getConfig().set("layers", plugin.getConfig().getInt("layers") + 1);
        plugin.saveConfig();
        for (World w : Bukkit.getWorlds()) {
            for (Chunk c : w.getLoadedChunks()) queue.add(c);
        }
    }

    @EventHandler
    public void onLoad(ChunkLoadEvent e) {
        if (plugin.getConfig().getInt("layers") > 0) queue.add(e.getChunk());
    }

    public void tick() {
        for (int i = 0; i < 4 && !queue.isEmpty(); i++) {
            Chunk c = queue.poll();
            if (c.isLoaded()) apply(c);
        }
    }

    private void apply(Chunk c) {
        int target = plugin.getConfig().getInt("layers");
        int from = c.getPersistentDataContainer().getOrDefault(done, PersistentDataType.INTEGER, 0);
        if (from >= target) return;
        for (int layer = from; layer < target; layer++) {
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    int x = (c.getX() << 4) + lx, z = (c.getZ() << 4) + lz;
                    if (isCrack(x, z, layer)) carve(c.getWorld(), x, z);
                }
            }
            if (c.getWorld().getEnvironment() == World.Environment.NETHER) destroy(c, layer);
        }
        c.getPersistentDataContainer().set(done, PersistentDataType.INTEGER, target);
    }

    /** Krateri i vatra u Netheru. Ostaju unutar chunka; okolina Forge-a se ne dira. */
    private void destroy(Chunk c, int layer) {
        int bx = c.getX() << 4, bz = c.getZ() << 4;
        int fx = plugin.getConfig().getInt("forge.x"), fz = plugin.getConfig().getInt("forge.z");
        if (Math.hypot(bx + 8 - fx, bz + 8 - fz) < 80) return;

        World w = c.getWorld();
        Random r = new Random(w.getSeed() ^ (c.getX() * 341873128712L + c.getZ() * 132897987541L + layer));
        for (int i = 0; i < 3; i++) {
            int radius = 4 + r.nextInt(4); // najvise 7
            int cy = 35 + r.nextInt(70);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
                        Block b = w.getBlockAt(bx + 8 + dx, cy + dy, bz + 8 + dz);
                        if (NATURAL.contains(b.getType()) || b.getType() == Material.OBSIDIAN) {
                            b.setType(Material.AIR, false);
                        }
                    }
                }
            }
            // Vatra na dnu kratera
            Block bottom = w.getBlockAt(bx + 8, cy - radius - 1, bz + 8);
            if (bottom.getType() == Material.NETHERRACK && bottom.getRelative(0, 1, 0).isEmpty()) {
                bottom.getRelative(0, 1, 0).setType(Material.FIRE, false);
            }
        }
    }

    private boolean isCrack(int x, int z, int n) {
        return Math.floorMod(x + wobble(z, n) + n * 67, 192) < 2
                || Math.floorMod(z + wobble(x, n + 3) + n * 101, 256) < 2;
    }

    private int wobble(int t, int n) {
        return (int) Math.round(12 * Math.sin(t / 23.0 + n) + 5 * Math.sin(t / 7.0));
    }

    private void carve(World w, int x, int z) {
        int y;
        if (w.getEnvironment() == World.Environment.NETHER) {
            // Trazimo pod ispod bedrock plafona
            y = 110;
            while (y > 5 && !(w.getBlockAt(x, y, z).isSolid() && w.getBlockAt(x, y + 1, z).isEmpty())) y--;
        } else {
            y = w.getHighestBlockYAt(x, z, HeightMap.OCEAN_FLOOR);
        }
        for (int d = 0; d < 4 && y - d > w.getMinHeight(); d++) {
            Block b = w.getBlockAt(x, y - d, z);
            if (!NATURAL.contains(b.getType())) break;
            b.setType(Material.OBSIDIAN, false);
        }
    }
}
