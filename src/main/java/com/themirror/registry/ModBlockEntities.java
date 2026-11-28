package com.themirror.registry;

import com.themirror.TheMirrorMod;
import com.themirror.block.entity.MirrorBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModBlockEntities {
	private ModBlockEntities() {}

	public static BlockEntityType<MirrorBlockEntity> MIRROR_BLOCK_ENTITY;

	public static void register() {
		MIRROR_BLOCK_ENTITY = Registry.register(
				Registries.BLOCK_ENTITY_TYPE,
				Identifier.of(TheMirrorMod.MOD_ID, "mirror"),
				FabricBlockEntityTypeBuilder.create(MirrorBlockEntity::new, ModBlocks.MIRROR).build()
		);
	}
}
