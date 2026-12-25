package io.github.flerffy.enchantedworkstations.enchantment;

import net.minecraft.world.item.ItemStack;

public interface CraftingSession {
    int enchantedworkstations$getRefundPercent();

    ItemStack enchantedworkstations$prepareResult(ItemStack output);

    ItemStack enchantedworkstations$takeOverflow();
}
