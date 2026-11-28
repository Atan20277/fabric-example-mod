package com.themirror.client;

import com.themirror.registry.ModBlockEntities;
import com.themirror.registry.ModBlocks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;

public class TheMirrorClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.MIRROR, RenderLayer.getCutout());
		BlockEntityRendererFactories.register(ModBlockEntities.MIRROR_BLOCK_ENTITY, MirrorBlockEntityRenderer::new);

		// Draws the distorted "you" inside the mirror pass (night, after staring).
		WorldRenderEvents.AFTER_ENTITIES.register(MirrorReflection::renderDemon);
	}
}
