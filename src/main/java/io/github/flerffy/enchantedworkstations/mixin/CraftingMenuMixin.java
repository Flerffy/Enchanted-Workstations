package io.github.flerffy.enchantedworkstations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.flerffy.enchantedworkstations.config.ServerConfig;
import io.github.flerffy.enchantedworkstations.data.StickyGrid;
import io.github.flerffy.enchantedworkstations.enchantment.Conservation;
import io.github.flerffy.enchantedworkstations.enchantment.CraftingSession;
import io.github.flerffy.enchantedworkstations.enchantment.Measured;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.item.crafting.RecipeHolder;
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
    @Unique private ItemStack enchantedworkstations$expectedPreview = ItemStack.EMPTY;
    @Unique private int enchantedworkstations$overflowCount;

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
        enchantedworkstations$expectedPreview = ItemStack.EMPTY;
        enchantedworkstations$overflowCount = 0;
        if (output.isEmpty() || !output.isStackable() || !enchantedworkstations$canDouble()) {
            return output;
        }

        int total = output.getCount() * 2;
        int visibleCount = Math.min(total, output.getMaxStackSize());
        enchantedworkstations$overflowCount = total - visibleCount;
        // Preserves the expected result by giving the slot a copy because transfers mutate its stack.
        enchantedworkstations$expectedPreview = output.copyWithCount(visibleCount);
        return enchantedworkstations$expectedPreview.copy();
    }

    @Override
    public ItemStack enchantedworkstations$takeOverflow() {
        int count = enchantedworkstations$overflowCount;
        enchantedworkstations$overflowCount = 0;
        return count > 0 ? enchantedworkstations$expectedPreview.copyWithCount(count) : ItemStack.EMPTY;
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

    // Protects shared ingredients by checking the active viewer because closed menus still reference the table's grid.
    @Unique
    private boolean enchantedworkstations$inactiveViewer(Player player) {
        return player instanceof ServerPlayer viewer && getSlot(CraftingMenu.RESULT_SLOT + 1).container instanceof StickyGrid
                && (viewer.containerMenu != this || viewer.hasDisconnected() || !stillValid(viewer));
    }

    @Override
    @ParametersAreNonnullByDefault
    public void handlePlacement(boolean placeAll, RecipeHolder<?> recipe, ServerPlayer player) {
        if (!enchantedworkstations$inactiveViewer(player)) {
            super.handlePlacement(placeAll, recipe, player);
        }
    }

    @Override
    @ParametersAreNonnullByDefault
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (enchantedworkstations$inactiveViewer(player)) {
            return;
        }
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
        if (!enchantedworkstations$expectedPreview.isEmpty() && (player.containerMenu != this || !stillValid(player))) {
            return true;
        }
        if (!enchantedworkstations$needsRefresh(server)) {
            return false;
        }
        enchantedworkstations$expectedPreview = ItemStack.EMPTY;
        enchantedworkstations$overflowCount = 0;
        slotsChanged(requireNonNull(resultSlots));
        return true;
    }

    @Unique
    private boolean enchantedworkstations$needsRefresh(ServerLevel server) {
        ItemStack preview = requireNonNull(getSlot(CraftingMenu.RESULT_SLOT).getItem());
        ItemStack expected = requireNonNull(enchantedworkstations$expectedPreview);
        boolean wasDoubled = !expected.isEmpty();
        if (wasDoubled && !ItemStack.matches(preview, expected)) {
            return true;
        }

        boolean canDouble = preview.isStackable() && enchantedworkstations$canDouble();
        if (canDouble != wasDoubled) {
            return true;
        }

        // Detects replaced recipes by comparing holders because a reload can reuse the ID with a different output.
        var recipe = resultSlots.getRecipeUsed();
        return canDouble && recipe != null && server.getRecipeManager().byKey(requireNonNull(recipe.id())).orElse(null) != recipe;
    }

    @Unique
    private boolean enchantedworkstations$hasRoomForResult(Player player) {
        ItemStack output = requireNonNull(enchantedworkstations$expectedPreview);
        if (output.isEmpty()) {
            return true;
        }

        // Prevents partial transfers by counting space for both the visible stack and its overflow.
        var inventory = player.getInventory();
        int remaining = output.getCount() + enchantedworkstations$overflowCount;
        int limit = inventory.getMaxStackSize(output);
        for (ItemStack stack : inventory.items) {
            if (stack.isEmpty()) {
                remaining -= limit;
            } else if (ItemStack.isSameItemSameComponents(output, requireNonNull(stack))) {
                remaining -= Math.max(0, limit - stack.getCount());
            }
            if (remaining <= 0) {
                return true;
            }
        }
        return false;
    }

    // Preserves recipe eligibility by checking before each transfer because vanilla clears the recipe on pickup.
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void prepareShiftCraft(Player player, int index, CallbackInfoReturnable<ItemStack> result) {
        if (enchantedworkstations$inactiveViewer(player)) {
            result.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (index != CraftingMenu.RESULT_SLOT) {
            return;
        }
        boolean directTransfer = enchantedworkstations$remainingCrafts < 0;
        if (directTransfer && player.level() instanceof ServerLevel server && enchantedworkstations$blockTransfer(player, server)) {
            result.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (enchantedworkstations$remainingCrafts == 0 || !enchantedworkstations$hasRoomForResult(player)) {
            result.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (directTransfer) {
            return;
        }
        enchantedworkstations$refundPercent = enchantedworkstations$calculateRefund(player);
        if (enchantedworkstations$refundPercent > 0) {
            enchantedworkstations$remainingCrafts--;
        }
    }
}
