package io.github.flerffy.enchantedworkstations.enchantment;

import io.github.flerffy.enchantedworkstations.EnchantedWorkstations;
import io.github.flerffy.enchantedworkstations.config.ServerConfig;
import io.github.flerffy.enchantedworkstations.data.TableEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;

public final class Measured {
    private static final ResourceKey<Enchantment> MEASURED = ResourceKey.create(Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(EnchantedWorkstations.MOD_ID, "measured"));

    public static boolean applies(ServerLevel level, BlockPos position, RecipeHolder<?> recipe) {
        if (recipe == null || !ServerConfig.MEASURED_ENABLED.get() || !level.isLoaded(position)
                || !level.getBlockState(position).is(Blocks.CRAFTING_TABLE)) {
            return false;
        }

        var enchantments = TableEnchantments.get(level, position);
        return !enchantments.isEmpty() && CraftingRecipes.allowsMeasured(recipe.id())
                && level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                        .getHolder(MEASURED).map(enchantments::getLevel).orElse(0) > 0;
    }
}
