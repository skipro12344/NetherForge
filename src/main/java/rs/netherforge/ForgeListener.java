package rs.netherforge;

import io.papermc.paper.event.player.PlayerInsertLecternBookEvent;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.Lectern;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.meta.WritableBookMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class ForgeListener implements Listener {
    private final NetherForge plugin;
    private final ForgeBuilder builder;

    public ForgeListener(NetherForge plugin, ForgeBuilder builder) {
        this.plugin = plugin;
        this.builder = builder;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInsert(PlayerInsertLecternBookEvent e) {
        Block block = e.getBlock();
        if (!block.getLocation().equals(builder.lectern())) return;
        if (!(e.getBook().getItemMeta() instanceof WritableBookMeta meta)) return;
        if (!meta.getPersistentDataContainer().has(builder.bookKey, PersistentDataType.BYTE)) return;

        String name = meta.getPageCount() > 0 ? meta.getPage(1).trim() : "";
        Player p = e.getPlayer();

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!name.matches("[A-Za-z0-9_]{3,16}")) {
                p.sendMessage("Upisi samo username na prvu stranu.");
            } else if (!plugin.revive(name)) {
                p.sendMessage("Forge cuti. Taj igrac nije medju mrtvima.");
            }
            // Na lectern se uvek vraca prazna knjiga
            if (block.getState() instanceof Lectern state) {
                state.getInventory().setItem(0, builder.forgeBook());
            }
        });
    }

    private boolean isProtected(Block b) {
        Location l = builder.lectern();
        int r = plugin.getConfig().getInt("forge.protection-radius");
        return l != null && b.getWorld().equals(l.getWorld())
                && Math.abs(b.getX() - l.getBlockX()) <= r
                && Math.abs(b.getZ() - l.getBlockZ()) <= r;
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (isProtected(e.getBlock()) && !e.getPlayer().hasPermission("netherforge.admin")) e.setCancelled(true);
    }

    @EventHandler
    public void onEntityExplode(EntityExplodeEvent e) {
        protect(e.blockList());
    }

    @EventHandler
    public void onBlockExplode(BlockExplodeEvent e) {
        protect(e.blockList());
    }

    private void protect(List<Block> blocks) {
        blocks.removeIf(this::isProtected);
    }
}
