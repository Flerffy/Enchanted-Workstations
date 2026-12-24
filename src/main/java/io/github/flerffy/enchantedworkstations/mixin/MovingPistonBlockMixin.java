package io.github.flerffy.enchantedworkstations.mixin;

import io.github.flerffy.enchantedworkstations.data.TableEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MovingPistonBlock.class)
abstract class MovingPistonBlockMixin {
    @Inject(method = "onRemove", at = @At("HEAD"))
    private void clearInterruptedMove(BlockState state, Level level, BlockPos position, BlockState replacement,
                                      boolean moving, CallbackInfo callback) {
        if (level instanceof ServerLevel server && !replacement.is(Blocks.CRAFTING_TABLE)
                && !replacement.is(Blocks.MOVING_PISTON)) {
            TableEnchantments.set(server, position, ItemEnchantments.EMPTY);
        }
    }
}
