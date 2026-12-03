package io.github.sefiraat.networks.network;

import io.github.sefiraat.networks.BukkitTestSupport;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkTransportThrottleTest extends BukkitTestSupport {

    private NetworkRoot root;
    private Location pusherLocation;

    @BeforeEach
    void setUp() {
        NetworkRoot.clearRuntimeHistory();
        root = new NetworkRoot(new Location(null, 0, 64, 0), NodeType.CONTROLLER, 64);
        pusherLocation = new Location(null, 5, 64, 5);
    }

    @AfterEach
    void tearDown() {
        NetworkRoot.clearRuntimeHistory();
    }

    @Test
    void outputMissThrottleOnOneTemplateDoesNotStarveOtherItemsAtSamePusher() {
        final ItemStack missingItem = new ItemStack(Material.ROTTEN_FLESH);
        final ItemStack netherStar = new ItemStack(Material.NETHER_STAR);
        final ItemStack bone = new ItemStack(Material.BONE);

        for (int i = 0; i <= NetworkRoot.transportMissThreshold; i++) {
            root.addTransportOutputMiss(pusherLocation, missingItem);
        }

        assertFalse(root.allowAccessOutput(pusherLocation, missingItem),
                "Repeatedly missing template item should be throttled");
        assertTrue(root.allowAccessOutput(pusherLocation, netherStar),
                "Other template items on the same pusher must not be starved");
        assertTrue(root.allowAccessOutput(pusherLocation, bone),
                "Independent items on the same pusher must remain allowed");
    }

    @Test
    void inputMissThrottleOnOneItemDoesNotBlockOtherItemsOrUncontrolledReturns() {
        final ItemStack fullItem = new ItemStack(Material.COBBLESTONE);
        final ItemStack netherStar = new ItemStack(Material.NETHER_STAR);

        for (int i = 0; i <= NetworkRoot.transportMissThreshold; i++) {
            root.addTransportInputMiss(pusherLocation, fullItem);
        }

        assertFalse(root.allowAccessInput(pusherLocation, fullItem));
        assertTrue(root.allowAccessInput(pusherLocation, netherStar));

        root.uncontrolAccessInput(pusherLocation, fullItem);
        assertTrue(root.allowAccessInput(pusherLocation, fullItem),
                "Returning leftovers after uncontrolAccessInput must be allowed immediately");
    }

    @Test
    void locationWideUncontrolClearsPerItemThrottles() {
        final ItemStack stone = new ItemStack(Material.STONE);
        for (int i = 0; i <= NetworkRoot.transportMissThreshold; i++) {
            root.addTransportInputMiss(pusherLocation, stone);
            root.addTransportOutputMiss(pusherLocation, stone);
        }

        assertFalse(root.allowAccessInput(pusherLocation, stone));
        assertFalse(root.allowAccessOutput(pusherLocation, stone));

        root.uncontrolAccessInput(pusherLocation);
        root.uncontrolAccessOutput(pusherLocation);

        assertTrue(root.allowAccessInput(pusherLocation, stone));
        assertTrue(root.allowAccessOutput(pusherLocation, stone));
    }

    @Test
    void distinctNamedItemsOfSameMaterialHaveDistinctThrottleKeys() {
        final ItemStack first = new ItemStack(Material.PAPER);
        final ItemMeta firstMeta = first.getItemMeta();
        firstMeta.setDisplayName("First Custom Item");
        first.setItemMeta(firstMeta);

        final ItemStack second = new ItemStack(Material.PAPER);
        final ItemMeta secondMeta = second.getItemMeta();
        secondMeta.setDisplayName("Second Custom Item");
        second.setItemMeta(secondMeta);

        assertNotEquals(NetworkRoot.transportItemKey(first), NetworkRoot.transportItemKey(second));

        for (int i = 0; i <= NetworkRoot.transportMissThreshold; i++) {
            root.addTransportOutputMiss(pusherLocation, first);
        }

        assertFalse(root.allowAccessOutput(pusherLocation, first));
        assertTrue(root.allowAccessOutput(pusherLocation, second));
    }
}
