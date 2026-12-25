package io.github.flerffy.enchantedworkstations.mixin;

import io.github.flerffy.enchantedworkstations.config.ServerConfig;
import io.github.flerffy.enchantedworkstations.enchantment.Conservation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CraftingMenu.class)
abstract class CraftingMenuMixin extends RecipeBookMenu<CraftingInput, CraftingRecipe> implements Conservation.CraftingSession {
    @Shadow @Final private ContainerLevelAccess access;
    @Shadow @Final private ResultContainer resultSlots;
    @Unique private int enchantedworkstations$refundPercent;
    @Unique private int enchantedworkstations$remainingCrafts = -1;

    private CraftingMenuMixin(MenuType<?> type, int containerId) {
        super(type, containerId);
    }

    @Override
    public int enchantedworkstations$getRefundPercent() {
        return enchantedworkstations$refundPercent;
    }

    @Unique
    private int enchantedworkstations$calculateRefund(Player player) {
        if (!(player.level() instanceof ServerLevel server) || player.containerMenu != this || !stillValid(player)) {
            return 0;
        }
        return access.evaluate((level, position) -> level == server
                ? Conservation.refundPercent(server, position, resultSlots.getRecipeUsed()) : 0, 0);
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId != CraftingMenu.RESULT_SLOT || !(player.level() instanceof ServerLevel)) {
            super.clicked(slotId, button, clickType, player);
            return;
        }

        try {
            if (clickType == ClickType.QUICK_MOVE) {
                enchantedworkstations$remainingCrafts = ServerConfig.MAX_CRAFTS_PER_SHIFT_CLICK.get();
            } else if (clickType == ClickType.PICKUP || clickType == ClickType.SWAP || clickType == ClickType.THROW) {
                enchantedworkstations$refundPercent = enchantedworkstations$calculateRefund(player);
            }
            super.clicked(slotId, button, clickType, player);
        } finally {
            enchantedworkstations$refundPercent = 0;
            enchantedworkstations$remainingCrafts = -1;
        }
    }

    // Preserves recipe eligibility by checking before each transfer because vanilla clears the recipe on pickup.
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void prepareShiftCraft(Player player, int index, CallbackInfoReturnable<ItemStack> result) {
        if (index != CraftingMenu.RESULT_SLOT || enchantedworkstations$remainingCrafts < 0) {
            return;
        }
        if (enchantedworkstations$remainingCrafts == 0) {
            result.setReturnValue(ItemStack.EMPTY);
            return;
        }
        enchantedworkstations$refundPercent = enchantedworkstations$calculateRefund(player);
        if (enchantedworkstations$refundPercent > 0) {
            enchantedworkstations$remainingCrafts--;
        }
    }
}
