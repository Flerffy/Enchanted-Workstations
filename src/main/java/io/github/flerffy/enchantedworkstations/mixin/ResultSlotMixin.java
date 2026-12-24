package io.github.flerffy.enchantedworkstations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.flerffy.enchantedworkstations.enchantment.Conservation;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ResultSlot.class)
abstract class ResultSlotMixin {
    // Returns refunds to their original slots by including them in the recipe's remainders.
    @ModifyExpressionValue(method = "onTake", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRemainingItemsFor("
                    + "Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;"
                    + "Lnet/minecraft/world/level/Level;)Lnet/minecraft/core/NonNullList;"))
    private NonNullList<ItemStack> refundIngredients(NonNullList<ItemStack> remainders, Player player,
                                                     ItemStack output, @Local CraftingInput input) {
        if (player instanceof ServerPlayer serverPlayer && player.containerMenu instanceof Conservation.CraftingSession session
                && player.containerMenu.getSlot(CraftingMenu.RESULT_SLOT) == (Object) this) {
            int percent = session.enchantedworkstations$getRefundPercent();
            if (percent > 0) {
                Conservation.refundIngredients(input, remainders, percent, serverPlayer.serverLevel().random);
            }
        }
        return remainders;
    }
}
