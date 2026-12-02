package io.github.sefiraat.networks.utils;

import io.github.sefiraat.networks.BukkitTestSupport;
import io.github.sefiraat.networks.slimefun.network.NetworkAdvancedPusher;
import io.github.sefiraat.networks.slimefun.network.NetworkAutoCrafter;
import io.github.sefiraat.networks.slimefun.network.NetworkCell;
import io.github.sefiraat.networks.slimefun.network.NetworkQuantumWorkbench;
import io.github.sefiraat.networks.slimefun.network.NetworkVanillaGrabber;
import io.github.sefiraat.networks.slimefun.network.NetworkVanillaPusher;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import me.mrCookieSlime.Slimefun.api.inventory.DirtyChestMenu;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkTransportUtilsTest extends BukkitTestSupport {

    private static final int[] ALL_INPUT_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int[] ROLE_SLOTS = {10, 11, 12, 28, 29, 30};

    private static BlockMenu createMenu(BlockMenuPreset preset) {
        Location origin = MockBukkit.getMock().addSimpleWorld("transport_" + System.nanoTime()).getSpawnLocation();
        return new BlockMenu(preset, origin);
    }

    @Test
    void vanillaBridgeNodesAreValidExternalTransportTargets() {
        assertTrue(NetworkTransportUtils.isExternalInventoryType("NTW_VANILLA_GRABBER", NetworkVanillaGrabber.class));
        assertTrue(NetworkTransportUtils.isExternalInventoryType("NTW_VANILLA_PUSHER", NetworkVanillaPusher.class));
    }

    @Test
    void withholdingAutoCrafterIsAValidGrabberTarget() {
        assertTrue(NetworkTransportUtils.isExternalInventoryType("NTW_AUTO_CRAFTER_WITHHOLDING", NetworkAutoCrafter.class));
        assertTrue(NetworkTransportUtils.isExternalInventoryType("NTW_ADVANCED_AUTO_CRAFTER_WITHHOLDING", NetworkAutoCrafter.class));
        assertTrue(NetworkTransportUtils.isExternalInventoryType("NTW_QUANTUM_WORKBENCH", NetworkQuantumWorkbench.class));
    }

    @Test
    void internalNetworkStorageNodesStayBlockedAsExternalTargets() {
        assertFalse(NetworkTransportUtils.isExternalInventoryType("NTW_CELL", NetworkCell.class));
        assertFalse(NetworkTransportUtils.isExternalInventoryType("NTW_QUANTUM_STORAGE_1", Object.class));
        assertFalse(NetworkTransportUtils.isExternalInventoryType("NTW_ADVANCED_PUSHER", NetworkAdvancedPusher.class));
        assertFalse(NetworkTransportUtils.isExternalInventoryType("NTW_GRID", null));
    }

    @Test
    void nonNetworkInventoriesRemainExternalTargets() {
        assertTrue(NetworkTransportUtils.isExternalInventoryType(null, null));
        assertTrue(NetworkTransportUtils.isExternalInventoryType("SOME_OTHER_MACHINE", Object.class));
    }

    @Test
    void explicitEmptyArrayFromItemAwarePresetIsNotOverriddenByFallback() {
        BlockMenuPreset preset = new BlockMenuPreset("TEST_EMPTY_REJECTION_" + System.nanoTime(), "Test") {
            @Override
            public void init() {
                setSize(45);
            }

            @Override
            public boolean canOpen(Block b, Player p) {
                return true;
            }

            @Override
            public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
                return flow == ItemTransportFlow.INSERT ? ALL_INPUT_SLOTS : new int[0];
            }

            @Override
            public int[] getSlotsAccessedByItemTransport(DirtyChestMenu menu, ItemTransportFlow flow, ItemStack item) {
                // Simulates Supreme ElectricCoreFabricator / GenericMachine rejecting an item
                // when its role slots are full or the ingredient was already consumed.
                return new int[0];
            }
        };

        BlockMenu menu = createMenu(preset);
        int[] resolved = NetworkTransportUtils.getTransportSlots(menu, ItemTransportFlow.INSERT, new ItemStack(Material.STRING));
        assertArrayEquals(new int[0], resolved);
    }

    @Test
    void itemAwarePresetSlotsAreReturnedVerbatim() {
        BlockMenuPreset preset = new BlockMenuPreset("TEST_ROLE_SLOTS_" + System.nanoTime(), "Test") {
            @Override
            public void init() {
                setSize(45);
            }

            @Override
            public boolean canOpen(Block b, Player p) {
                return true;
            }

            @Override
            public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
                return ALL_INPUT_SLOTS;
            }

            @Override
            public int[] getSlotsAccessedByItemTransport(DirtyChestMenu menu, ItemTransportFlow flow, ItemStack item) {
                return ROLE_SLOTS;
            }
        };

        BlockMenu menu = createMenu(preset);
        int[] resolved = NetworkTransportUtils.getTransportSlots(menu, ItemTransportFlow.INSERT, new ItemStack(Material.STRING));
        assertArrayEquals(ROLE_SLOTS, resolved);
    }

    @Test
    void nullFromItemAwarePresetFallsBackToFlowOverload() {
        BlockMenuPreset preset = new BlockMenuPreset("TEST_NULL_FALLBACK_" + System.nanoTime(), "Test") {
            @Override
            public void init() {
                setSize(45);
            }

            @Override
            public boolean canOpen(Block b, Player p) {
                return true;
            }

            @Override
            public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
                return ALL_INPUT_SLOTS;
            }

            @Override
            public int[] getSlotsAccessedByItemTransport(DirtyChestMenu menu, ItemTransportFlow flow, ItemStack item) {
                return null;
            }
        };

        BlockMenu menu = createMenu(preset);
        int[] resolved = NetworkTransportUtils.getTransportSlots(menu, ItemTransportFlow.INSERT, new ItemStack(Material.STRING));
        assertArrayEquals(ALL_INPUT_SLOTS, resolved);
    }

    @Test
    void legacyPresetWithoutThreeArgOverrideUsesFlowOverload() {
        BlockMenuPreset preset = new BlockMenuPreset("TEST_LEGACY_PRESET_" + System.nanoTime(), "Test") {
            @Override
            public void init() {
                setSize(45);
            }

            @Override
            public boolean canOpen(Block b, Player p) {
                return true;
            }

            @Override
            public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
                return ALL_INPUT_SLOTS;
            }
        };

        BlockMenu menu = createMenu(preset);
        int[] resolved = NetworkTransportUtils.getTransportSlots(menu, ItemTransportFlow.INSERT, new ItemStack(Material.STRING));
        assertArrayEquals(ALL_INPUT_SLOTS, resolved);
    }
}
