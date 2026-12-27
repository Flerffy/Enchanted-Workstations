package io.github.flerffy.enchantedworkstations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.flerffy.enchantedworkstations.config.ServerConfig;
import io.github.flerffy.enchantedworkstations.enchantment.Conservation;
import io.github.flerffy.enchantedworkstations.enchantment.CraftingSession;
import io.github.flerffy.enchantedworkstations.enchantment.Measured;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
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

import javax.annotation.ParametersAreNonnullByDefault;

import static java.util.Objects.requireNonNull;

@Mixin(CraftingMenu.class)
abstract class CraftingMenuMixin extends RecipeBookMenu<CraftingInput, CraftingRecipe> implements CraftingSession {
    @Shadow @Final private ContainerLevelAccess access;
    @Shadow @Final private ResultContainer resultSlots;
    @Unique private int enchantedworkstations$refundPercent;
    @Unique private int enchantedworkstations$remainingCrafts = -1;
    @Unique private ItemStack enchantedworkstations$overflow = ItemStack.EMPTY;
    @Unique private boolean enchantedworkstations$doubled;

    private CraftingMenuMixin(MenuType<?> type, int containerId) {
        super(type, containerId);
    }

    // Keeps the preview and pickup identical by changing the result before vanilla sends it to the client.
    @ModifyExpressionValue(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;assemble("
                    + "Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)"
                    + "Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack prepareTableResult(ItemStack output, AbstractContainerMenu menu) {
        return menu instanceof CraftingSession session ? session.enchantedworkstations$prepareResult(output) : output;
    }

    @Unique
    private boolean enchantedworkstations$canDouble() {
        return access.evaluate((level, position) -> level instanceof ServerLevel server
                && Measured.applies(server, requireNonNull(position), resultSlots.getRecipeUsed()), false);
    }

    @Override
    public ItemStack enchantedworkstations$prepareResult(ItemStack output) {
        enchantedworkstations$overflow = ItemStack.EMPTY;
        enchantedworkstations$doubled = !output.isEmpty() && output.isStackable() && enchantedworkstations$canDouble();
        if (!enchantedworkstations$doubled) {
            return output;
        }

        int total = output.getCount() * 2;
        int limit = output.getMaxStackSize();
        if (total > limit) {
            enchantedworkstations$overflow = output.copyWithCount(total - limit);
        }
        return output.copyWithCount(Math.min(total, limit));
    }

    @Override
    public ItemStack enchantedworkstations$takeOverflow() {
        ItemStack overflow = enchantedworkstations$overflow;
        enchantedworkstations$overflow = ItemStack.EMPTY;
        return overflow;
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
                ? Conservation.refundPercent(server, requireNonNull(position), resultSlots.getRecipeUsed()) : 0, 0);
    }

    @Override
    @ParametersAreNonnullByDefault
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId != CraftingMenu.RESULT_SLOT || !(player.level() instanceof ServerLevel server)) {
            super.clicked(slotId, button, clickType, player);
            return;
        }

        if (enchantedworkstations$blockTransfer(player, server)) {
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

    @Unique
    private boolean enchantedworkstations$blockTransfer(Player player, ServerLevel server) {
        if (!getSlot(CraftingMenu.RESULT_SLOT).hasItem()) {
            return false;
        }
        // Prevents partial payouts by checking the active menu because ResultSlot delivers overflow through it.
        if (enchantedworkstations$doubled && (player.containerMenu != this || !stillValid(player))) {
            return true;
        }
        if (!enchantedworkstations$needsRefresh(server)) {
            return false;
        }
        enchantedworkstations$overflow = ItemStack.EMPTY;
        enchantedworkstations$doubled = false;
        slotsChanged(requireNonNull(resultSlots));
        return true;
    }

    @Unique
    private boolean enchantedworkstations$needsRefresh(ServerLevel server) {
        ItemStack preview = requireNonNull(getSlot(CraftingMenu.RESULT_SLOT).getItem());
        ItemStack overflow = requireNonNull(enchantedworkstations$overflow);
        // Detects replaced results by comparing the full preview stack with the reserved excess.
        if (!overflow.isEmpty() && (preview.getCount() != overflow.getMaxStackSize()
                || !ItemStack.isSameItemSameComponents(preview, overflow))) {
            return true;
        }

        boolean canDouble = preview.isStackable() && enchantedworkstations$canDouble();
        if (canDouble != enchantedworkstations$doubled) {
            return true;
        }

        // Detects replaced recipes by comparing holders because a reload can reuse the ID with a different output.
        var recipe = resultSlots.getRecipeUsed();
        return canDouble && recipe != null && server.getRecipeManager().byKey(requireNonNull(recipe.id())).orElse(null) != recipe;
    }

    // Preserves recipe eligibility by checking before each transfer because vanilla clears the recipe on pickup.
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void prepareShiftCraft(Player player, int index, CallbackInfoReturnable<ItemStack> result) {
        if (index != CraftingMenu.RESULT_SLOT) {
            return;
        }
        // Protects direct transfers by validating the preview because other mods can bypass clicked.
        if (enchantedworkstations$remainingCrafts < 0) {
            if (player.level() instanceof ServerLevel server && enchantedworkstations$blockTransfer(player, server)) {
                result.setReturnValue(ItemStack.EMPTY);
            }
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
