package rs.netherforge;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Lectern;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.WritableBookMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Random;

public class ForgeBuilder {
    private final NetherForge plugin;
    final NamespacedKey bookKey;

    public ForgeBuilder(NetherForge plugin) {
        this.plugin = plugin;
        this.bookKey = new NamespacedKey(plugin, "forge_book");
    }

    private World nether() {
        return Bukkit.getWorlds().stream()
                .filter(w -> w.getEnvironment() == World.Environment.NETHER)
                .findFirst().orElse(null);
    }

    public Location lectern() {
        World w = nether();
        if (w == null) return null;
        return new Location(w, plugin.getConfig().getInt("forge.x"), 71, plugin.getConfig().getInt("forge.z"));
    }

    public boolean build() {
        World w = nether();
        if (w == null) return false;
        int fx = plugin.getConfig().getInt("forge.x");
        int fz = plugin.getConfig().getInt("forge.z");

        farlands(w, fx, fz);

        // Platforma i prostorija
        room(w, fx, 70, fz, 8, Material.POLISHED_BLACKSTONE_BRICKS);
        for (int dx : new int[]{-6, 6}) {
            for (int dz : new int[]{-6, 6}) {
                for (int y = 71; y <= 76; y++) set(w, fx + dx, y, fz + dz, Material.CRYING_OBSIDIAN);
                set(w, fx + dx, 77, fz + dz, Material.SHROOMLIGHT);
            }
        }
        set(w, fx - 2, 71, fz, Material.BLAST_FURNACE);
        set(w, fx + 2, 71, fz, Material.ANVIL);
        set(w, fx, 70, fz, Material.GILDED_BLACKSTONE);
        set(w, fx, 71, fz, Material.LECTERN);
        resetBook();

        // Tri rusevine sa tragovima na putu od (0,0) do Forge-a
        for (int i = 1; i <= 3; i++) {
            int x = fx * i / 4, z = fz * i / 4;
            int nx = i == 3 ? fx : fx * (i + 1) / 4;
            int nz = i == 3 ? fz : fz * (i + 1) / 4;
            ruin(w, x, z, nx, nz, i);
        }
        return true;
    }

    public boolean resetBook() {
        Location l = lectern();
        if (l == null || !(l.getBlock().getState() instanceof Lectern state)) return false;
        state.getInventory().setItem(0, forgeBook());
        return true;
    }

    ItemStack forgeBook() {
        ItemStack book = new ItemStack(Material.WRITABLE_BOOK);
        WritableBookMeta meta = (WritableBookMeta) book.getItemMeta();
        meta.addPage("");
        meta.displayName(Component.text("Knjiga povratka"));
        meta.lore(java.util.List.of(
                Component.text("Upisi username na prvu stranu (bez potpisa)"),
                Component.text("i vrati knjigu na lectern.")));
        meta.getPersistentDataContainer().set(bookKey, PersistentDataType.BYTE, (byte) 1);
        book.setItemMeta(meta);
        return book;
    }

    private void ruin(World w, int x, int z, int nx, int nz, int number) {
        room(w, x, 70, z, 3, Material.CRACKED_POLISHED_BLACKSTONE_BRICKS);
        Random r = new Random(number);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.abs(dx) != 3 && Math.abs(dz) != 3) continue;
                for (int y = 71; y < 71 + r.nextInt(4); y++) set(w, x + dx, y, z + dz, Material.BLACKSTONE);
            }
        }
        set(w, x, 70, z, Material.SHROOMLIGHT);
        set(w, x, 71, z, Material.LECTERN);

        ItemStack clue = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) clue.getItemMeta();
        meta.title(Component.text("Trag " + number));
        meta.author(Component.text("???"));
        meta.addPages(Component.text("Mrtvi nisu izgubljeni.\n\nKovacnica ih pamti. Trazi dalje, ka:\n\nX: "
                + nx + "\nZ: " + nz));
        clue.setItemMeta(meta);
        if (w.getBlockAt(x, 71, z).getState() instanceof Lectern state) state.getInventory().setItem(0, clue);
    }

    /** Pod na visini y i prazan prostor iznad njega. */
    private void room(World w, int cx, int y, int cz, int radius, Material floor) {
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                set(w, x, y, z, floor);
                for (int h = 1; h <= 8; h++) set(w, x, y + h, z, Material.AIR);
            }
        }
    }

    /** Tanki, izbuseni zidovi od netherracka koji lice na Far Lands. */
    private void farlands(World w, int cx, int cz) {
        Random r = new Random(w.getSeed());
        for (int dx = -60; dx <= 60; dx++) {
            if (Math.floorMod(dx, 5) > 1) continue;
            for (int dz = -60; dz <= 60; dz++) {
                double d = Math.hypot(dx, dz);
                if (d < 30 || d > 60 || Math.abs(dz) < 4) continue; // prolaz kroz sredinu
                for (int y = 32; y <= 110; y++) {
                    double hole = Math.sin(y / 4.0 + dx) + Math.sin(dz / 6.0 + y / 9.0);
                    if (hole > -0.4 && r.nextInt(12) != 0) set(w, cx + dx, y, cz + dz, Material.NETHERRACK);
                }
            }
        }
    }

    private void set(World w, int x, int y, int z, Material m) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(m, false);
    }
}
