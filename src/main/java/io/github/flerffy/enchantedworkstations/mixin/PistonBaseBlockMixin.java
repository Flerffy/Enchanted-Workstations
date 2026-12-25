package io.github.flerffy.enchantedworkstations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.flerffy.enchantedworkstations.data.TableEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import static java.util.Objects.requireNonNull;

@Mixin(PistonBaseBlock.class)
abstract class PistonBaseBlockMixin {
    // Preserves adjacent tables by transferring each record before the piston overwrites its source.
    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlockEntity(Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private void moveTableEnchantments(Level level, BlockEntity entity, Operation<Void> install) {
        install.call(level, entity);
        if (level instanceof ServerLevel server && entity instanceof PistonMovingBlockEntity piston
                && piston.getMovedState().getBlock() == Blocks.CRAFTING_TABLE) {
            BlockPos destination = piston.getBlockPos();
            var reverseDirection = requireNonNull(piston.getMovementDirection().getOpposite());
            BlockPos source = requireNonNull(destination.relative(reverseDirection));
            ItemEnchantments enchantments = TableEnchantments.get(server, source);
            if (!enchantments.isEmpty()) {
                TableEnchantments.set(server, source, ItemEnchantments.EMPTY);
                TableEnchantments.set(server, destination, enchantments);
            }
        }
    }
}
