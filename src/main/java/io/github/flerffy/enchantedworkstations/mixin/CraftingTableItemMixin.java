package io.github.flerffy.enchantedworkstations.mixin;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
abstract class CraftingTableItemMixin {
    private static final int CRAFTING_TABLE_ENCHANTABILITY = 15;

    // Preserves the check for existing enchantments by changing only the item's eligibility.
    @Inject(method = "isEnchantable", at = @At("HEAD"), cancellable = true)
    private void allowCraftingTableEnchanting(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (stack.getItem() == Items.CRAFTING_TABLE) {
            result.setReturnValue(true);
        }
    }

    @Inject(method = "getEnchantmentValue()I", at = @At("HEAD"), cancellable = true)
    private void setCraftingTableEnchantability(CallbackInfoReturnable<Integer> result) {
        if ((Object) this == Items.CRAFTING_TABLE) {
            result.setReturnValue(CRAFTING_TABLE_ENCHANTABILITY);
        }
    }
}
