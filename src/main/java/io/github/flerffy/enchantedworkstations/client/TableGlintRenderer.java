package io.github.flerffy.enchantedworkstations.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.flerffy.enchantedworkstations.EnchantedWorkstations;
import io.github.flerffy.enchantedworkstations.data.TableEnchantments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

@EventBusSubscriber(modid = EnchantedWorkstations.MOD_ID, value = Dist.CLIENT)
public final class TableGlintRenderer {
    private static final int RANGE = 64;
    private static final RandomSource RANDOM = RandomSource.create();

    // Prevents flicker by offsetting the glint because terrain and overlay vertices round differently.
    private static final RenderType GLINT = RenderType.create(
            "enchantedworkstations_table_glint", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 1536,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_GLINT_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(ItemRenderer.ENCHANTED_GLINT_ITEM, true, false))
                    .setTexturingState(RenderStateShard.GLINT_TEXTURING)
                    .setTransparencyState(RenderStateShard.GLINT_TRANSPARENCY)
                    .setLayeringState(RenderStateShard.POLYGON_OFFSET_LAYERING)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        PoseStack poses = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        int centerX = SectionPos.blockToSectionCoord(camera.x);
        int centerZ = SectionPos.blockToSectionCoord(camera.z);
        int radius = SectionPos.blockToSectionCoord(RANGE);

        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockPos position : TableEnchantments.glintPositions(chunk)) {
                    if (!position.closerToCenterThan(camera, RANGE) || !event.getFrustum().isVisible(new AABB(position))) {
                        continue;
                    }
                    BlockState state = chunk.getBlockState(position);
                    if (!state.is(Blocks.CRAFTING_TABLE)) {
                        continue;
                    }
                    poses.pushPose();
                    poses.translate(position.getX() - camera.x, position.getY() - camera.y, position.getZ() - camera.z);
                    minecraft.getBlockRenderer().renderBatched(state, position, level, poses, buffers.getBuffer(GLINT),
                            true, RANDOM, ModelData.EMPTY, RenderType.solid());
                    poses.popPose();
                }
            }
        }
        buffers.endBatch(GLINT);
    }
}
