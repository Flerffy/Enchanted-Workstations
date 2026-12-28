package io.github.flerffy.enchantedworkstations.mixin;

import io.github.flerffy.enchantedworkstations.data.StickyGrid;
import io.github.flerffy.enchantedworkstations.data.TableEnchantments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerListener;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

import static java.util.Objects.requireNonNull;

@Mixin(CraftingMenu.class)
abstract class StickyMenuMixin {
    @Shadow @Final @Mutable private CraftingContainer craftSlots;
    @Unique @Nullable private ContainerListener enchantedworkstations$listener;

    // Shares inputs by replacing the temporary grid before vanilla constructs the result and input slots.
    @Redirect(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
                    target = "Lnet/minecraft/world/inventory/CraftingMenu;craftSlots:Lnet/minecraft/world/inventory/CraftingContainer;"))
    private void attachGrid(CraftingMenu menu, CraftingContainer original, int id, Inventory inventory, ContainerLevelAccess access) {
        craftSlots = original;
        access.execute((level, position) -> {
            if (level instanceof ServerLevel server) {
                TableEnchantments.openGrid(server, requireNonNull(position)).ifPresent(grid -> craftSlots = grid);
            }
        });
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("RETURN"))
    private void openGrid(CallbackInfo callback) {
        if (craftSlots instanceof StickyGrid grid) {
            CraftingMenu menu = (CraftingMenu) (Object) this;
            ContainerListener listener = container -> menu.slotsChanged(grid);
            enchantedworkstations$listener = listener;
            grid.addListener(listener);
            menu.slotsChanged(grid);
        }
    }

    // Rejects a replacement table by checking the original grid because vanilla only checks block type and distance.
    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void checkGrid(Player player, CallbackInfoReturnable<Boolean> result) {
        if (craftSlots instanceof StickyGrid grid && (!grid.isAttached() || enchantedworkstations$listener == null)) {
            result.setReturnValue(false);
        }
    }

    // Keeps the cursor cleanup by skipping only the part of removal that returns the grid to the player.
    @Inject(method = "removed", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/inventory/CraftingMenu;access:Lnet/minecraft/world/inventory/ContainerLevelAccess;"),
            cancellable = true)
    private void closeGrid(Player player, CallbackInfo callback) {
        if (craftSlots instanceof StickyGrid grid) {
            ContainerListener listener = enchantedworkstations$listener;
            if (listener != null) {
                grid.removeListener(listener);
                enchantedworkstations$listener = null;
            }
            callback.cancel();
        }
    }
}
