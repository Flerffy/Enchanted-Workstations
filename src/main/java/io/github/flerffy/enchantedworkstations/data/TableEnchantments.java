package io.github.flerffy.enchantedworkstations.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.flerffy.enchantedworkstations.EnchantedWorkstations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import static java.util.Objects.requireNonNull;

public final class TableEnchantments {
    public record Entry(BlockPos position, ItemEnchantments enchantments) {}

    private record SavedTable(BlockPos position, ItemEnchantments enchantments, Optional<StickyGrid> grid) {
        private static final Codec<SavedTable> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("position").forGetter(entry -> entry.position()),
                ItemEnchantments.CODEC.fieldOf("enchantments").forGetter(entry -> entry.enchantments()),
                StickyGrid.CODEC.optionalFieldOf("grid").forGetter(entry -> entry.grid())
        ).apply(instance, SavedTable::new));
    }

    private static final ResourceLocation STICKY = ResourceLocation.fromNamespaceAndPath(EnchantedWorkstations.MOD_ID, "sticky");
    private static final Codec<TableEnchantments> CODEC = SavedTable.CODEC.listOf().xmap(entries -> {
        TableEnchantments tables = new TableEnchantments();
        entries.forEach(entry -> {
            tables.byPosition.put(entry.position(), entry.enchantments());
            entry.grid().ifPresent(grid -> tables.grids.put(entry.position(), grid));
        });
        return tables;
    }, tables -> tables.byPosition.entrySet().stream()
            .map(entry -> new SavedTable(entry.getKey(), entry.getValue(),
                    Optional.ofNullable(tables.grids.get(entry.getKey())).filter(grid -> !grid.isEmpty()))).toList());

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(requireNonNull(NeoForgeRegistries.ATTACHMENT_TYPES), EnchantedWorkstations.MOD_ID);

    @Nonnull private static final Supplier<AttachmentType<TableEnchantments>> PLACED = requireNonNull(ATTACHMENTS.register(
            "crafting_tables_v1", () -> AttachmentType.builder(TableEnchantments::new)
                    .serialize(requireNonNull(CODEC)).sync(new GlintSync()).build()));

    @Nonnull public static final Supplier<AttachmentType<Entry>> HARVEST = requireNonNull(ATTACHMENTS.register(
            "table_harvest", () -> AttachmentType.builder(() -> new Entry(BlockPos.ZERO, ItemEnchantments.EMPTY)).build()));

    private final Map<BlockPos, ItemEnchantments> byPosition = new HashMap<>();
    private final Map<BlockPos, StickyGrid> grids = new HashMap<>();
    @Nullable private BlockPos changedPosition;

    public static Set<BlockPos> glintPositions(LevelChunk chunk) {
        TableEnchantments tables = chunk.getExistingDataOrNull(PLACED);
        return tables == null ? Set.of() : Collections.unmodifiableSet(tables.byPosition.keySet());
    }

    @ParametersAreNonnullByDefault
    private static final class GlintSync implements AttachmentSyncHandler<TableEnchantments> {
        @Override
        public void write(RegistryFriendlyByteBuf buffer, TableEnchantments tables, boolean initialSync) {
            BlockPos changedPosition = tables.changedPosition;
            if (initialSync || changedPosition == null) {
                buffer.writeBoolean(true);
                buffer.writeCollection(requireNonNull(tables.byPosition.keySet()),
                        RegistryFriendlyByteBuf::writeBlockPos);
            } else {
                buffer.writeBoolean(false);
                buffer.writeBlockPos(changedPosition);
                buffer.writeBoolean(tables.byPosition.containsKey(changedPosition));
            }
        }

        @Override
        public TableEnchantments read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, @Nullable TableEnchantments previous) {
            boolean snapshot = buffer.readBoolean();
            TableEnchantments tables = snapshot || previous == null ? new TableEnchantments() : previous;
            // Keeps levels server-side by using only the map keys for client rendering.
            if (snapshot) {
                int count = buffer.readVarInt();
                for (int i = 0; i < count; i++) {
                    tables.byPosition.put(buffer.readBlockPos(), ItemEnchantments.EMPTY);
                }
            } else {
                BlockPos position = buffer.readBlockPos();
                if (buffer.readBoolean()) {
                    tables.byPosition.put(position, ItemEnchantments.EMPTY);
                } else {
                    tables.byPosition.remove(position);
                }
            }
            return tables;
        }
    }

    public static void register(@Nonnull IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    public static ItemEnchantments get(ServerLevel level, BlockPos position) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
        TableEnchantments tables = chunk == null ? null : chunk.getExistingDataOrNull(PLACED);
        return tables == null ? ItemEnchantments.EMPTY : tables.byPosition.getOrDefault(position, ItemEnchantments.EMPTY);
    }

    public static Optional<StickyGrid> openGrid(ServerLevel level, @Nonnull BlockPos position) {
        LevelChunk chunk = level.getChunkAt(position);
        TableEnchantments tables = chunk.getExistingDataOrNull(PLACED);
        if (tables == null || !tables.byPosition.containsKey(position)) {
            return Optional.empty();
        }
        var registry = level.registryAccess().registryOrThrow(requireNonNull(Registries.ENCHANTMENT));
        var sticky = registry.getHolder(requireNonNull(STICKY));
        if (sticky.isEmpty() || tables.byPosition.get(position).getLevel(requireNonNull(sticky.get())) == 0) {
            return Optional.empty();
        }
        StickyGrid grid = tables.grids.computeIfAbsent(position.immutable(), key -> new StickyGrid());
        grid.bind(chunk);
        return Optional.of(grid);
    }

    public static void move(ServerLevel level, @Nonnull BlockPos source, @Nonnull BlockPos destination) {
        TableEnchantments tables = level.getChunkAt(source).getExistingDataOrNull(PLACED);
        if (tables == null || !tables.byPosition.containsKey(source)) {
            return;
        }

        // Prevents ingredient drops by removing the grid before clearing the source table.
        ItemEnchantments enchantments = tables.byPosition.get(source);
        StickyGrid grid = tables.grids.remove(source);
        set(level, source, ItemEnchantments.EMPTY);
        set(level, destination, enchantments);
        if (grid != null) {
            TableEnchantments target = level.getChunkAt(destination).getData(PLACED);
            target.grids.put(destination.immutable(), grid.move());
        }
    }

    public static void set(ServerLevel level, @Nonnull BlockPos position, ItemEnchantments enchantments) {
        LevelChunk chunk = level.getChunkAt(position);
        TableEnchantments tables = chunk.getExistingDataOrNull(PLACED);
        if (enchantments.isEmpty()) {
            if (tables == null || tables.byPosition.remove(position) == null) {
                return;
            }
            StickyGrid grid = tables.grids.remove(position);
            if (grid != null) {
                Containers.dropContents(level, position, grid);
                grid.detach();
            }
            if (tables.byPosition.isEmpty()) {
                chunk.removeData(PLACED);
                return;
            }
        } else {
            if (tables == null) {
                tables = new TableEnchantments();
            }
            if (tables.byPosition.put(position.immutable(), enchantments) != null) {
                chunk.setUnsaved(true);
                return;
            }
        }
        tables.changedPosition = position.immutable();
        chunk.setData(PLACED, tables);
    }
}
