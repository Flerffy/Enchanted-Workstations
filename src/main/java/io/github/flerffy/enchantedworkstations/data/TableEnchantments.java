package io.github.flerffy.enchantedworkstations.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.flerffy.enchantedworkstations.EnchantedWorkstations;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public final class TableEnchantments {
    public record Entry(BlockPos position, ItemEnchantments enchantments) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("position").forGetter(Entry::position),
                ItemEnchantments.CODEC.fieldOf("enchantments").forGetter(Entry::enchantments)
        ).apply(instance, Entry::new));
    }

    private static final Codec<TableEnchantments> CODEC = Entry.CODEC.listOf().xmap(entries -> {
        TableEnchantments tables = new TableEnchantments();
        entries.forEach(entry -> tables.byPosition.put(entry.position(), entry.enchantments()));
        return tables;
    }, tables -> tables.byPosition.entrySet().stream()
            .map(entry -> new Entry(entry.getKey(), entry.getValue())).toList());

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, EnchantedWorkstations.MOD_ID);

    private static final Supplier<AttachmentType<TableEnchantments>> PLACED = ATTACHMENTS.register(
            "crafting_tables_v1", () -> AttachmentType.builder(TableEnchantments::new)
                    .serialize(CODEC).sync(new GlintSync()).build());

    public static final Supplier<AttachmentType<Entry>> HARVEST = ATTACHMENTS.register(
            "table_harvest", () -> AttachmentType.builder(() -> new Entry(BlockPos.ZERO, ItemEnchantments.EMPTY)).build());

    private final Map<BlockPos, ItemEnchantments> byPosition = new HashMap<>();
    private BlockPos changedPosition;

    public static Set<BlockPos> glintPositions(LevelChunk chunk) {
        TableEnchantments tables = chunk.getExistingDataOrNull(PLACED);
        return tables == null ? Set.of() : Collections.unmodifiableSet(tables.byPosition.keySet());
    }

    private static final class GlintSync implements AttachmentSyncHandler<TableEnchantments> {
        @Override
        public void write(RegistryFriendlyByteBuf buffer, TableEnchantments tables, boolean initialSync) {
            initialSync = initialSync || tables.changedPosition == null;
            buffer.writeBoolean(initialSync);
            if (initialSync) {
                buffer.writeCollection(tables.byPosition.keySet(), RegistryFriendlyByteBuf::writeBlockPos);
            } else {
                buffer.writeBlockPos(tables.changedPosition);
                buffer.writeBoolean(tables.byPosition.containsKey(tables.changedPosition));
            }
        }

        @Override
        public TableEnchantments read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, TableEnchantments previous) {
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

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    public static ItemEnchantments get(ServerLevel level, BlockPos position) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
        TableEnchantments tables = chunk == null ? null : chunk.getExistingDataOrNull(PLACED);
        return tables == null ? ItemEnchantments.EMPTY : tables.byPosition.getOrDefault(position, ItemEnchantments.EMPTY);
    }

    public static void set(ServerLevel level, BlockPos position, ItemEnchantments enchantments) {
        LevelChunk chunk = level.getChunkAt(position);
        TableEnchantments tables = chunk.getExistingDataOrNull(PLACED);
        if (enchantments.isEmpty()) {
            if (tables == null || tables.byPosition.remove(position) == null) {
                return;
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
