package io.github.sefiraat.networks.slimefun.network;

import io.github.sefiraat.networks.NetworkStorage;
import io.github.sefiraat.networks.network.NetworkRoot;
import io.github.sefiraat.networks.network.NodeDefinition;
import io.github.sefiraat.networks.network.NodeType;
import io.github.sefiraat.networks.network.SupportedRecipes;
import io.github.sefiraat.networks.slimefun.NetworkSlimefunItems;
import io.github.sefiraat.networks.slimefun.NetworksSlimefunItemStacks;
import io.github.sefiraat.networks.slimefun.tools.CraftingBlueprint;
import io.github.sefiraat.networks.utils.ItemCreator;
import io.github.sefiraat.networks.utils.NetworkTransportUtils;
import io.github.sefiraat.networks.utils.StackUtils;
import io.github.sefiraat.networks.utils.Theme;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun4.libraries.dough.protection.Interaction;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NetworkEncoder extends NetworkObject {

    private static final int[] BACKGROUND = new int[]{
        0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 15, 17, 18, 24, 26, 27, 28, 29, 33, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44
    };

    private static final int[] RECIPE_SLOTS = new int[]{
        12, 13, 14, 21, 22, 23, 30, 31, 32
    };

    private static final int[] BLUEPRINT_BACK = new int[]{
        10, 28
    };

    private static final int BLANK_BLUEPRINT_SLOT = 19;
    private static final int CLEAR_BUTTON_SLOT = 20;
    private static final int ENCODE_SLOT = 16;
    private static final int OUTPUT_SLOT = 34;
    private static final int SELECTOR_SLOT = 25;

    private static final int CHARGE_COST = 20000;

    public static final ItemStack BLUEPRINT_BACK_STACK = ItemCreator.create(
        Material.BLUE_STAINED_GLASS_PANE, Theme.PASSIVE + "Blank Blueprint"
    );

    public static final ItemStack ENCODE_STACK = ItemCreator.create(
        Material.BLUE_STAINED_GLASS_PANE, Theme.PASSIVE + "Click to encode when valid"
    );

    public static final ItemStack CLEAR_BUTTON_STACK = ItemCreator.create(
        Material.RED_STAINED_GLASS_PANE,
        Theme.CLICK_INFO + "Limpiar / Formatear Blueprint",
        Theme.PASSIVE + "Haz clic para borrar la receta",
        Theme.PASSIVE + "del blueprint colocado en el slot y",
        Theme.PASSIVE + "devolverlo a Blueprint en blanco."
    );

    public static final ItemStack SELECTOR_STACK = ItemCreator.create(
        Material.COMPASS,
        Theme.CLICK_INFO + "Selector de receta",
        Theme.PASSIVE + "Haz clic para ver qué receta se codificará.",
        Theme.PASSIVE + "Si varias recetas usan la misma matriz,",
        Theme.PASSIVE + "cada clic pasa a la siguiente."
    );

    // Selected output per encoder; only honoured while it still matches the current grid.
    // shortcut: entries are never evicted on block break, tiny leak; add cleanup if encoders churn a lot.
    private final Map<Location, ItemStack> selectedOutputs = new HashMap<>();

    public NetworkEncoder(ItemGroup itemGroup, SlimefunItemStack item, RecipeType recipeType, ItemStack[] recipe) {
        super(itemGroup, item, recipeType, recipe, NodeType.ENCODER);
        for (int recipeSlot : RECIPE_SLOTS) {
            this.getSlotsToDrop().add(recipeSlot);
        }
        this.getSlotsToDrop().add(BLANK_BLUEPRINT_SLOT);
        this.getSlotsToDrop().add(OUTPUT_SLOT);
    }


    @Override
    public void postRegister() {
        new BlockMenuPreset(this.getId(), this.getItemName()) {

            @Override
            public void init() {
                drawBackground(BACKGROUND);
                drawBackground(BLUEPRINT_BACK_STACK, BLUEPRINT_BACK);

                addItem(ENCODE_SLOT, ENCODE_STACK, (player, i, itemStack, clickAction) -> false);
                addItem(CLEAR_BUTTON_SLOT, CLEAR_BUTTON_STACK, (player, i, itemStack, clickAction) -> false);
                addItem(SELECTOR_SLOT, SELECTOR_STACK, (player, i, itemStack, clickAction) -> false);
            }

            @Override
            public void newInstance(@Nonnull BlockMenu menu, @Nonnull Block b) {
                // A persisted preview from before a restart would not match the (empty) selection.
                menu.replaceExistingItem(SELECTOR_SLOT, SELECTOR_STACK);
                menu.addMenuClickHandler(SELECTOR_SLOT, (player, i, itemStack, clickAction) -> {
                    cycleSelection(player, menu);
                    return false;
                });
                menu.addMenuClickHandler(ENCODE_SLOT, (player, i, itemStack, clickAction) -> {
                    tryEncode(player, menu);
                    return false;
                });
                menu.addMenuClickHandler(CLEAR_BUTTON_SLOT, (player, i, itemStack, clickAction) -> {
                    tryClear(player, menu);
                    return false;
                });
            }

            @Override
            public boolean canOpen(@Nonnull Block block, @Nonnull Player player) {
                return NetworkSlimefunItems.NETWORK_RECIPE_ENCODER.canUse(player, false)
                    && Slimefun.getProtectionManager().hasPermission(player, block.getLocation(), Interaction.INTERACT_BLOCK);
            }

            @Override
            public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
                return new int[0];
            }
        };
    }

    public void tryClear(@Nonnull Player player, @Nonnull BlockMenu blockMenu) {
        final ItemStack blueprint = blockMenu.getItemInSlot(BLANK_BLUEPRINT_SLOT);
        if (blueprint == null || blueprint.getType() == Material.AIR
            || !(SlimefunItem.getByItem(blueprint) instanceof CraftingBlueprint)) {
            player.sendMessage(Theme.WARNING + "No hay ningún blueprint en la ranura para formatear.");
            return;
        }

        ItemStack blank = NetworksSlimefunItemStacks.CRAFTING_BLUEPRINT.clone();
        blank.setAmount(blueprint.getAmount());
        blockMenu.replaceExistingItem(BLANK_BLUEPRINT_SLOT, blank);
        blockMenu.markDirty();
        player.sendMessage(Theme.SUCCESS + "Blueprint formateado a estado en blanco.");
    }

    public void tryEncode(@Nonnull Player player, @Nonnull BlockMenu blockMenu) {
        final NodeDefinition definition = NetworkStorage.getAllNetworkObjects().get(blockMenu.getLocation());

        if (definition == null || definition.getNode() == null) {
            return;
        }

        final NetworkRoot root = definition.getNode().getRoot();
        final long networkCharge = root.getRootPower();

        if (networkCharge < CHARGE_COST) {
            player.sendMessage(Theme.WARNING + "Not enough Network power to fulfill this task.");
            return;
        }

        final ItemStack outputStack = blockMenu.getItemInSlot(OUTPUT_SLOT);

        if (outputStack != null && outputStack.getType() != Material.AIR) {
            player.sendMessage(Theme.WARNING + "The output slot must be empty.");
            return;
        }

        ItemStack blueprint = blockMenu.getItemInSlot(BLANK_BLUEPRINT_SLOT);

        if (blueprint == null || blueprint.getType() == Material.AIR
            || !(SlimefunItem.getByItem(blueprint) instanceof CraftingBlueprint)) {
            player.sendMessage(Theme.WARNING + "You need to provide a crafting blueprint");
            return;
        }

        final ItemStack[] inputs = readInputs(blockMenu);
        final List<ItemStack> candidates = findCandidates(inputs, player);

        // If no item crafted OR result doesn't fit, escape
        if (candidates.isEmpty()) {
            player.sendMessage(Theme.WARNING + "Doesn't look like this is a valid recipe.");
            return;
        }

        // Use the player's selection if it still matches this grid, otherwise the first (registry-order) match.
        final int index = Math.max(0, findCandidateIndex(candidates, selectedOutputs.get(blockMenu.getLocation())));
        final ItemStack crafted = candidates.get(index);

        final ItemStack blueprintClone = StackUtils.getAsQuantity(blueprint, 1);
        CraftingBlueprint.setBlueprint(blueprintClone, inputs, crafted);

        // Re-chequeo estrecho de OUTPUT justo antes de escribir: cierra el doble-click
        // reentrante en el mismo tick (el primer push ya dejó el slot ocupado).
        final ItemStack outputNow = blockMenu.getItemInSlot(OUTPUT_SLOT);
        if (outputNow != null && outputNow.getType() != Material.AIR) {
            player.sendMessage(Theme.WARNING + "The output slot must be empty.");
            return;
        }

        // Entregar PRIMERO. Solo se consume la fuente si la salida se entregó completa.
        final ItemStack leftover = NetworkTransportUtils.pushIntoMenu(blockMenu, blueprintClone, OUTPUT_SLOT);
        if (leftover != null && leftover.getType() != Material.AIR && leftover.getAmount() > 0) {
            // No cupo: nada consumido, el blueprint no se pierde.
            player.sendMessage(Theme.WARNING + "The output slot must be empty.");
            return;
        }

        // Entrega confirmada: consumimos 1 blueprint de la ranura.
        blueprint.setAmount(blueprint.getAmount() - 1);
        if (blueprint.getAmount() <= 0) {
            blockMenu.replaceExistingItem(BLANK_BLUEPRINT_SLOT, null);
        }

        // Safe ghost encoding: los ítems de receta se conservan intactos en la matriz 3x3
        if (candidates.size() > 1) {
            showSelection(blockMenu, crafted, index, candidates.size());
        }
        blockMenu.markDirty();
        root.removeRootPower(CHARGE_COST);
    }

    public void cycleSelection(@Nonnull Player player, @Nonnull BlockMenu blockMenu) {
        final List<ItemStack> candidates = findCandidates(readInputs(blockMenu), player);
        if (candidates.isEmpty()) {
            selectedOutputs.remove(blockMenu.getLocation());
            blockMenu.replaceExistingItem(SELECTOR_SLOT, SELECTOR_STACK);
            player.sendMessage(Theme.WARNING + "La matriz no forma ninguna receta válida.");
            return;
        }

        // indexOf is -1 when nothing (or a stale, non-matching output) is selected, so the first click shows option 1.
        final int next = (findCandidateIndex(candidates, selectedOutputs.get(blockMenu.getLocation())) + 1) % candidates.size();
        final ItemStack selected = candidates.get(next);
        selectedOutputs.put(blockMenu.getLocation(), selected);
        showSelection(blockMenu, selected, next, candidates.size());
    }


    private static int findCandidateIndex(@Nonnull List<ItemStack> candidates, @Nullable ItemStack selected) {
        if (selected == null) {
            return -1;
        }
        for (int i = 0; i < candidates.size(); i++) {
            final ItemStack candidate = candidates.get(i);
            if (candidate != null
                    && candidate.getAmount() == selected.getAmount()
                    && StackUtils.itemsMatch(candidate, selected)) {
                return i;
            }
        }
        return -1;
    }

    private static void showSelection(@Nonnull BlockMenu blockMenu, @Nonnull ItemStack selected, int index, int total) {
        final ItemStack display = selected.clone();
        final ItemMeta meta = display.getItemMeta();
        if (meta != null) {
            final List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.add("");
            lore.add(Theme.CLICK_INFO + "Receta " + (index + 1) + "/" + total);
            if (total > 1) {
                lore.add(Theme.PASSIVE + "Haz clic para cambiar de receta.");
            }
            meta.setLore(lore);
            display.setItemMeta(meta);
        }
        blockMenu.replaceExistingItem(SELECTOR_SLOT, display);
    }

    @Nonnull
    private static ItemStack[] readInputs(@Nonnull BlockMenu blockMenu) {
        final ItemStack[] inputs = new ItemStack[RECIPE_SLOTS.length];
        int i = 0;
        for (int recipeSlot : RECIPE_SLOTS) {
            ItemStack stackInSlot = blockMenu.getItemInSlot(recipeSlot);
            if (stackInSlot != null) {
                inputs[i] = new ItemStack(stackInSlot);
                inputs[i].setAmount(1);
            }
            i++;
        }
        return inputs;
    }

    /**
     * Slimefun matches in registry order; vanilla is only a fallback when none match (unchanged behaviour).
     */
    @Nonnull
    private static List<ItemStack> findCandidates(@Nonnull ItemStack[] inputs, @Nonnull Player player) {
        final List<ItemStack> candidates = SupportedRecipes.findRecipes(inputs);
        if (candidates.isEmpty()) {
            final ItemStack vanilla = Bukkit.craftItem(inputs.clone(), player.getWorld(), player);
            if (vanilla != null && vanilla.getType() != Material.AIR) {
                candidates.add(vanilla);
            }
        }
        return candidates;
    }
}
