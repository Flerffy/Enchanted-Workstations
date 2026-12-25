package io.github.flerffy.enchantedworkstations.enchantment;

import io.github.flerffy.enchantedworkstations.EnchantedWorkstations;
import io.github.flerffy.enchantedworkstations.config.ServerConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.util.Objects.requireNonNull;

@EventBusSubscriber(modid = EnchantedWorkstations.MOD_ID)
public final class CraftingRecipes {
    private static final List<String> ORIGINAL_DEFAULTS = List.of(
            "minecraft:stick", "minecraft:torch", "minecraft:crafting_table", "minecraft:chest",
            "minecraft:furnace", "minecraft:wooden_pickaxe", "minecraft:bread", "minecraft:cake");

    private static Set<ResourceLocation> automaticRecipes = Set.of();

    private record Conversion(Item output, Set<Item> inputs) {}

    public static boolean allowsConservation(ResourceLocation recipeId) {
        List<? extends String> eligible = ServerConfig.ELIGIBLE_RECIPES.get();
        if (eligible.equals(ORIGINAL_DEFAULTS)) {
            eligible = List.of("*");
        }
        return isEligible(recipeId, eligible, ServerConfig.EXCLUDED_RECIPES.get());
    }

    public static boolean allowsMeasured(ResourceLocation recipeId) {
        return isEligible(recipeId, ServerConfig.MEASURED_RECIPES.get(), ServerConfig.MEASURED_EXCLUSIONS.get());
    }

    private static boolean isEligible(ResourceLocation recipeId, List<? extends String> eligible,
                                      List<? extends String> excluded) {
        String id = recipeId.toString();
        return !excluded.contains(id)
                && (eligible.contains(id) || (eligible.contains("*") && automaticRecipes.contains(recipeId)));
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        rebuild(event.getServer());
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            rebuild(event.getPlayerList().getServer());
        }
    }

    // Keeps shift-clicks inexpensive by checking the active recipes once per data reload.
    private static void rebuild(MinecraftServer server) {
        Map<Item, Set<Item>> outputsByInput = new HashMap<>();
        Map<ResourceLocation, Conversion> candidates = new HashMap<>();

        for (var holder : server.getRecipeManager().getAllRecipesFor(requireNonNull(RecipeType.CRAFTING))) {
            var recipe = holder.value();
            if (recipe.isSpecial() || !(recipe instanceof ShapedRecipe || recipe instanceof ShapelessRecipe)) {
                continue;
            }

            ItemStack result = recipe.getResultItem(requireNonNull(server.registryAccess()));
            if (result.isEmpty()) {
                continue;
            }

            Set<Item> inputs = new HashSet<>();
            for (Ingredient ingredient : recipe.getIngredients()) {
                for (ItemStack option : ingredient.getItems()) {
                    if (!option.isEmpty()) {
                        inputs.add(option.getItem());
                    }
                }
            }
            for (Item input : inputs) {
                outputsByInput.computeIfAbsent(input, key -> new HashSet<>()).add(result.getItem());
            }
            if (!inputs.isEmpty()) {
                candidates.put(holder.id(), new Conversion(result.getItem(), inputs));
            }
        }

        Set<ResourceLocation> eligible = new HashSet<>();
        candidates.forEach((id, conversion) -> {
            if (!canRecoverInput(conversion, outputsByInput)) {
                eligible.add(id);
            }
        });
        automaticRecipes = Set.copyOf(eligible);
    }

    // Detects multi-step loops by following each output until it reaches an original ingredient.
    private static boolean canRecoverInput(Conversion conversion, Map<Item, Set<Item>> outputsByInput) {
        Set<Item> visited = new HashSet<>();
        ArrayDeque<Item> pending = new ArrayDeque<>();
        pending.add(conversion.output());
        while (!pending.isEmpty()) {
            Item item = pending.removeFirst();
            if (conversion.inputs().contains(item)) {
                return true;
            }
            if (visited.add(item)) {
                pending.addAll(outputsByInput.getOrDefault(item, Set.of()));
            }
        }
        return false;
    }
}
