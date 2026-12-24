package io.github.flerffy.enchantedworkstations.mixin;

import io.github.flerffy.enchantedworkstations.enchantment.Conservation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CraftingMenu.class)
abstract class CraftingMenuMixin extends RecipeBookMenu<CraftingInput, CraftingRecipe> implements Conservation.CraftingSession {
    @Shadow @Final private ContainerLevelAccess access;
    @Shadow @Final private ResultContainer resultSlots;
    @Unique private int enchantedworkstations$refundPercent;

    private CraftingMenuMixin(MenuType<?> type, int containerId) {
        super(type, containerId);
    }

    @Override
    public int enchantedworkstations$getRefundPercent() {
        return enchantedworkstations$refundPercent;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        // Preserves the recipe decision by checking before pickup because vanilla clears it when awarding the craft.
        if (slotId == CraftingMenu.RESULT_SLOT && clickType == ClickType.PICKUP
                && player.level() instanceof ServerLevel server && player.containerMenu == this && stillValid(player)) {
            enchantedworkstations$refundPercent = access.evaluate((level, position) -> level == server
                    ? Conservation.refundPercent(server, position, resultSlots.getRecipeUsed()) : 0, 0);
        }
        try {
            super.clicked(slotId, button, clickType, player);
        } finally {
            enchantedworkstations$refundPercent = 0;
        }
    }
}
