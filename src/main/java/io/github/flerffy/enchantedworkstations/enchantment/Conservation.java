package io.github.flerffy.enchantedworkstations.enchantment;

import io.github.flerffy.enchantedworkstations.EnchantedWorkstations;
import io.github.flerffy.enchantedworkstations.config.ServerConfig;
import io.github.flerffy.enchantedworkstations.data.TableEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import static java.util.Objects.requireNonNull;

public final class Conservation {
    private static final ResourceKey<Enchantment> CONSERVATION = ResourceKey.create(requireNonNull(Registries.ENCHANTMENT),
            requireNonNull(ResourceLocation.fromNamespaceAndPath(EnchantedWorkstations.MOD_ID, "conservation")));

    public static int refundPercent(ServerLevel level, @Nonnull BlockPos position, @Nullable RecipeHolder<?> recipe) {
        if (recipe == null || !ServerConfig.CONSERVATION_ENABLED.get() || !level.isLoaded(position)
                || level.getBlockState(position).getBlock() != Blocks.CRAFTING_TABLE) {
            return 0;
        }

        var enchantments = TableEnchantments.get(level, position);
        if (enchantments.isEmpty() || !CraftingRecipes.allowsConservation(recipe.id())) {
            return 0;
        }

        int rank = level.registryAccess().registryOrThrow(requireNonNull(Registries.ENCHANTMENT))
                .getHolder(requireNonNull(CONSERVATION)).map(enchantments::getLevel).orElse(0);
        int effectiveRank = Math.min(rank, ServerConfig.MAX_LEVEL.get());
        return Math.min(100, effectiveRank * ServerConfig.REFUND_PERCENT_PER_LEVEL.get());
    }

    public static void refundIngredients(CraftingInput input, NonNullList<ItemStack> remainders,
                                         int percent, RandomSource random) {
        for (int index = 0; index < input.size(); index++) {
            ItemStack ingredient = input.getItem(index);
            if (ingredient.isEmpty() || !remainders.get(index).isEmpty()) {
                continue;
            }
            if (random.nextInt(100) < percent) {
                remainders.set(index, ingredient.copyWithCount(1));
            }
        }
    }
}
