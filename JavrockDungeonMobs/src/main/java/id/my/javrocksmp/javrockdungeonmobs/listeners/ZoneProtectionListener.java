package id.my.javrocksmp.javrockdungeonmobs.listeners;

import id.my.javrocksmp.javrockdungeonmobs.JavrockDungeonMobs;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.Map;

public class ZoneProtectionListener implements Listener {

    private final JavrockDungeonMobs plugin;

    public ZoneProtectionListener(JavrockDungeonMobs plugin) {
        this.plugin = plugin;
    }

    // Blokir SEMUA command dari plugin manapun saat player non-OP berada di dalam zona dungeon
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (player.isOp() || player.hasPermission("javrockdungeon.admin")) {
            return;
        }
        int dgLvl = plugin.getZoneManager().getDungeonLevelAt(player.getLocation());
        if (dgLvl != -1) {
            event.setCancelled(true);
            player.sendMessage(plugin.msg("command-blocked"));
        }
    }

    // Safezone: Tidak boleh ada monster alami yang spawn
    @EventHandler(priority = EventPriority.HIGH)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM) return;
        if (plugin.getZoneManager().isInSafeZone(event.getLocation())) {
            event.setCancelled(true);
        }
    }

    // Jika player disconnect saat di dalam zona, kembalikan inventory luar terlebih dahulu
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        if (plugin.getInventoryManager().isInDungeonMode(p.getUniqueId())) {
            plugin.getInventoryManager().switchToOutsideInventory(p);
        }
    }

    // Pengaman ekstra: Custom enchant di atas batas vanilla (> level vanilla max) dinetralkan jika dipakai di luar zona dungeon
    @EventHandler(priority = EventPriority.HIGH)
    public void onDamageOutsideZone(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (plugin.getZoneManager().isInAnyProtectedZone(player.getLocation())) return;

        ItemStack weapon = player.getInventory().getItemInMainHand();
        if (plugin.getItemManager().isDungeonGear(weapon)) {
            stripOverleveledEnchants(weapon);
            player.sendMessage(plugin.msg("outside-enchant-nerf"));
        }
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            if (plugin.getItemManager().isDungeonGear(armor)) {
                stripOverleveledEnchants(armor);
            }
        }
    }

    @EventHandler
    public void onDropOutside(PlayerDropItemEvent event) {
        Player p = event.getPlayer();
        if (!plugin.getZoneManager().isInAnyProtectedZone(p.getLocation())) {
            ItemStack item = event.getItemDrop().getItemStack();
            if (plugin.getItemManager().isDungeonGear(item)) {
                stripOverleveledEnchants(item);
            }
        }
    }

    private void stripOverleveledEnchants(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        Map<Enchantment, Integer> copy = new HashMap<>(meta.getEnchants());
        for (Map.Entry<Enchantment, Integer> e : copy.entrySet()) {
            int vanillaMax = e.getKey().getMaxLevel();
            if (e.getValue() > vanillaMax) {
                meta.removeEnchant(e.getKey());
                meta.addEnchant(e.getKey(), vanillaMax, true);
            }
        }
        item.setItemMeta(meta);
    }
}
