package io.github.sefiraat.networks.network;

import io.github.sefiraat.networks.BukkitTestSupport;
import io.github.sefiraat.networks.slimefun.network.camouflage.CableCamouflage;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CableCamouflageItemDataTest extends BukkitTestSupport {

    @Test
    void plainBlockCanCamouflage() {
        assertTrue(CableCamouflage.allowed(Material.LAPIS_BLOCK), "material rule");
        assertTrue(CableCamouflage.allowed(new ItemStack(Material.LAPIS_BLOCK)));
    }

    @Test
    void blockCarryingItemDataIsRejected() {
        ItemStack protection = new ItemStack(Material.LAPIS_BLOCK);
        ItemMeta meta = protection.getItemMeta();
        meta.setDisplayName("Mykonos");
        protection.setItemMeta(meta);

        assertFalse(CableCamouflage.allowed(protection));
    }
}
