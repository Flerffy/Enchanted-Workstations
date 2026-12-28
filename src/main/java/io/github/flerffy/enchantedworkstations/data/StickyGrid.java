package io.github.flerffy.enchantedworkstations.data;

import com.mojang.serialization.Codec;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.List;

import static java.util.Objects.requireNonNull;

public final class StickyGrid extends SimpleContainer implements CraftingContainer {
    private static final int WIDTH = 3;
    private static final int SIZE = WIDTH * WIDTH;
    // Preserves empty slots by encoding all nine positions because recipe layout matters.
    static final Codec<StickyGrid> CODEC = ItemStack.OPTIONAL_CODEC.listOf(SIZE, SIZE)
            .xmap(StickyGrid::new, grid -> grid.getItems());

    private boolean attached;

    void bind(LevelChunk chunk) {
        if (!attached) {
            addListener(container -> chunk.setUnsaved(true));
            attached = true;
        }
    }

    public boolean isAttached() {
        return attached;
    }

    void detach() {
        attached = false;
        clearContent();
    }

    // Leaves viewers at the old position by moving only the stacks into a fresh grid.
    StickyGrid move() {
        StickyGrid destination = new StickyGrid();
        for (int index = 0; index < SIZE; index++) {
            destination.setItem(index, requireNonNull(removeItemNoUpdate(index)));
        }
        detach();
        return destination;
    }

    StickyGrid() {
        super(SIZE);
    }

    private StickyGrid(List<ItemStack> items) {
        this();
        for (int index = 0; index < SIZE; index++) {
            setItem(index, requireNonNull(items.get(index)));
        }
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return WIDTH;
    }
}
