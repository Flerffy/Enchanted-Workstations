package io.github.flerffy.enchantedworkstations.mixin;

import io.github.flerffy.enchantedworkstations.data.TableEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

import static java.util.Objects.requireNonNull;

@ParametersAreNonnullByDefault
@Mixin(CraftingTableBlock.class)
abstract class CraftingTableBlockMixin extends Block {
    private CraftingTableBlockMixin(Properties properties) {
        super(properties);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos position, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, position, state, placer, stack);
        if (level instanceof ServerLevel server && state.getBlock() == Blocks.CRAFTING_TABLE && stack.getItem() == Items.CRAFTING_TABLE) {
            TableEnchantments.set(server, position, stack.getTagEnchantments());
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos position, BlockState replacement, boolean moving) {
        if (level instanceof ServerLevel server && state.getBlock() == Blocks.CRAFTING_TABLE && replacement.getBlock() != Blocks.CRAFTING_TABLE) {
            TableEnchantments.set(server, position, ItemEnchantments.EMPTY);
        }
        super.onRemove(state, level, position, replacement, moving);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos position, Player player,
                                       boolean willHarvest, FluidState fluid) {
        if (!(level instanceof ServerLevel server) || !willHarvest || state.getBlock() != Blocks.CRAFTING_TABLE) {
            return super.onDestroyedByPlayer(state, level, position, player, willHarvest, fluid);
        }

        // Keeps the levels through mining by saving them on the player because removal precedes loot generation.
        ItemEnchantments enchantments = TableEnchantments.get(server, position);
        boolean removed = super.onDestroyedByPlayer(state, level, position, player, true, fluid);
        if (removed && !enchantments.isEmpty()) {
            player.setData(TableEnchantments.HARVEST, new TableEnchantments.Entry(position.immutable(), enchantments));
        }
        return removed;
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos position, BlockState state,
                              @Nullable BlockEntity blockEntity, ItemStack tool) {
        try {
            super.playerDestroy(level, player, position, state, blockEntity, tool);
        } finally {
            player.removeData(TableEnchantments.HARVEST);
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (state.getBlock() != Blocks.CRAFTING_TABLE || drops.isEmpty()) {
            return drops;
        }

        var origin = params.getParameter(requireNonNull(LootContextParams.ORIGIN));
        BlockPos position = BlockPos.containing(requireNonNull(origin));
        ItemEnchantments enchantments = TableEnchantments.get(params.getLevel(), position);
        if (params.getOptionalParameter(requireNonNull(LootContextParams.THIS_ENTITY)) instanceof Player player) {
            TableEnchantments.Entry harvest = player.getExistingDataOrNull(TableEnchantments.HARVEST);
            if (harvest != null && harvest.position().equals(position)) {
                enchantments = harvest.enchantments();
            }
        }

        if (!enchantments.isEmpty()) {
            for (ItemStack drop : drops) {
                if (drop.getItem() == Items.CRAFTING_TABLE && drop.getCount() == 1) {
                    drop.set(requireNonNull(DataComponents.ENCHANTMENTS), enchantments);
                    break;
                }
            }
        }
        return drops;
    }
}
