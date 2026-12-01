package io.github.sefiraat.networks.utils;

import io.github.sefiraat.networks.BukkitTestSupport;
import io.github.sefiraat.networks.Networks;
import io.github.sefiraat.networks.slimefun.network.NetworkCell;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * La red metia cada item en el primer hueco de la celda aunque mas adelante (o en otra celda)
 * hubiera un stack parcial igual, asi que estrellas, slime, etc. quedaban en stacks sueltos.
 */
class PushIntoCellsTest extends BukkitTestSupport {

    private static final int[] SLOTS = NetworkCell.SLOTS;
    private BlockMenu first;
    private BlockMenu second;

    public static class TestNetworks extends Networks {
        @Override
        public void onEnable() {
        }

        @Override
        public void onDisable() {
        }
    }

    @BeforeAll
    static void initializeNamespace() throws Exception {
        var instance = Networks.class.getDeclaredField("instance");
        instance.setAccessible(true);
        instance.set(null, MockBukkit.loadSimple(TestNetworks.class));
    }

    @AfterAll
    static void clearNamespace() throws Exception {
        var instance = Networks.class.getDeclaredField("instance");
        instance.setAccessible(true);
        instance.set(null, null);
    }

    @BeforeEach
    void createCells() {
        ItemGroup group = new ItemGroup(Keys.newKey("test_cell_group"), new ItemStack(Material.CHEST));
        new NetworkCell(group, new SlimefunItemStack("TEST_CELL", new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS)),
            RecipeType.ENHANCED_CRAFTING_TABLE, new ItemStack[9]).postRegister();
        Location origin = MockBukkit.getMock().addSimpleWorld("cells_" + System.nanoTime()).getSpawnLocation();
        first = new BlockMenu(Slimefun.getRegistry().getMenuPresets().get("TEST_CELL"), origin);
        second = new BlockMenu(Slimefun.getRegistry().getMenuPresets().get("TEST_CELL"), origin.clone().add(1, 0, 0));
    }

    @Test
    void fillsLaterPartialStackBeforeEarlierEmptySlot() {
        first.replaceExistingItem(5, new ItemStack(Material.NETHER_STAR, 60));
        ItemStack incoming = new ItemStack(Material.NETHER_STAR, 4);

        NetworkTransportUtils.pushIntoCells(List.of(first), incoming, SLOTS);

        assertEquals(64, first.getItemInSlot(5).getAmount());
        assertNull(first.getItemInSlot(0));
        assertEquals(0, incoming.getAmount());
    }

    @Test
    void fillsPartialStackInAnotherCellBeforeEmptySlot() {
        second.replaceExistingItem(0, new ItemStack(Material.SLIME_BALL, 10));
        ItemStack incoming = new ItemStack(Material.SLIME_BALL, 5);

        NetworkTransportUtils.pushIntoCells(List.of(first, second), incoming, SLOTS);

        assertEquals(15, second.getItemInSlot(0).getAmount());
        assertNull(first.getItemInSlot(0));
    }

    @Test
    void overflowGoesToFirstEmptySlotsCappedAtMaxStack() {
        first.replaceExistingItem(3, new ItemStack(Material.NETHER_STAR, 60));
        ItemStack incoming = new ItemStack(Material.NETHER_STAR, 70);

        NetworkTransportUtils.pushIntoCells(List.of(first), incoming, SLOTS);

        assertEquals(64, first.getItemInSlot(3).getAmount());
        assertEquals(64, first.getItemInSlot(0).getAmount());
        assertEquals(2, first.getItemInSlot(1).getAmount());
        assertEquals(0, incoming.getAmount());
    }

    @Test
    void differentItemDataIsNotMerged() {
        ItemStack tagged = new ItemStack(Material.NETHER_STAR, 10);
        ItemMeta meta = tagged.getItemMeta();
        meta.getPersistentDataContainer().set(Keys.newKey("owner"), PersistentDataType.STRING, "other");
        tagged.setItemMeta(meta);
        first.replaceExistingItem(5, tagged);

        NetworkTransportUtils.pushIntoCells(List.of(first), new ItemStack(Material.NETHER_STAR, 3), SLOTS);

        assertEquals(10, first.getItemInSlot(5).getAmount());
        assertEquals(3, first.getItemInSlot(0).getAmount());
    }

    @Test
    void fullCellsLeaveTheRestInTheIncomingStack() {
        for (int slot : SLOTS) {
            first.replaceExistingItem(slot, new ItemStack(Material.STONE, 64));
        }
        first.replaceExistingItem(7, new ItemStack(Material.SLIME_BALL, 62));
        ItemStack incoming = new ItemStack(Material.SLIME_BALL, 5);

        NetworkTransportUtils.pushIntoCells(List.of(first), incoming, SLOTS);

        assertEquals(64, first.getItemInSlot(7).getAmount());
        assertEquals(3, incoming.getAmount());
    }
}
