package io.github.sefiraat.networks.network;

import io.github.sefiraat.networks.BukkitTestSupport;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SupportedRecipesTest extends BukkitTestSupport {

    @Test
    void rejectsNonGridRecipesBeforeMatching() {
        final ItemStack[] input = new ItemStack[8];
        final ItemStack[] recipe = new ItemStack[9];

        assertFalse(SupportedRecipes.testRecipe(input, recipe));
    }

    @Test
    void acceptsMatchingThreeByThreeRecipe() {
        final ItemStack[] input = new ItemStack[9];
        final ItemStack[] recipe = new ItemStack[9];
        input[4] = new ItemStack(Material.IRON_INGOT);
        recipe[4] = new ItemStack(Material.IRON_INGOT);

        assertTrue(SupportedRecipes.testRecipe(input, recipe));
    }

    @Test
    void findRecipesReturnsEveryIdenticalRecipeInRegistryOrder() {
        final ItemStack[] first = new ItemStack[9];
        final ItemStack[] second = new ItemStack[9];
        first[0] = new ItemStack(Material.BEDROCK);
        second[0] = new ItemStack(Material.BEDROCK);
        SupportedRecipes.addRecipe(first, new ItemStack(Material.DIAMOND));
        SupportedRecipes.addRecipe(second, new ItemStack(Material.EMERALD, 2));
        try {
            final ItemStack[] input = new ItemStack[9];
            input[0] = new ItemStack(Material.BEDROCK);

            final List<ItemStack> outputs = SupportedRecipes.findRecipes(input);

            assertEquals(List.of(new ItemStack(Material.DIAMOND), new ItemStack(Material.EMERALD, 2)), outputs);
            assertEquals(outputs.get(0), SupportedRecipes.findRecipe(input).orElseThrow());
        } finally {
            SupportedRecipes.getRecipes().remove(first);
            SupportedRecipes.getRecipes().remove(second);
        }
    }
}
