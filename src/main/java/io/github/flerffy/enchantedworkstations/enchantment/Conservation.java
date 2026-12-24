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

public final class Conservation {
    public interface CraftingSession {
        int enchantedworkstations$getRefundPercent();
    }

    private static final ResourceKey<Enchantment> CONSERVATION = ResourceKey.create(Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(EnchantedWorkstations.MOD_ID, "conservation"));

    public static int refundPercent(ServerLevel level, BlockPos position, RecipeHolder<?> recipe) {
        if (recipe == null || !ServerConfig.CONSERVATION_ENABLED.get() || !level.isLoaded(position)
                || !level.getBlockState(position).is(Blocks.CRAFTING_TABLE)) {
            return 0;
        }

        var enchantments = TableEnchantments.get(level, position);
        if (enchantments.isEmpty() || !ServerConfig.ELIGIBLE_RECIPES.get().contains(recipe.id().toString())) {
            return 0;
        }

        int rank = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolder(CONSERVATION).map(enchantments::getLevel).orElse(0);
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
