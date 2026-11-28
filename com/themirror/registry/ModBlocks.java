package com.themirror.registry;

import com.themirror.TheMirrorMod;
import com.themirror.block.MirrorBlock;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.Registries;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorCode;

public final class ModBlocks {
	private ModBlocks() {}

	public static final RegistryKey<Block> MIRROR_KEY = keyOf("mirror");

	public static final Block MIRROR = new MirrorBlock(
			AbstractBlock.Settings.create()
					.strength(0.3f)
					.sounds(BlockSoundGroup.GLASS)
					.nonOpaque()
	);

	private static RegistryKey<Block> keyOf(String path) {
		return RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(TheMirrorMod.MOD_ID, path));
	}

	public static void register() {
		Registry.register(Registries.BLOCK, MIRROR_KEY, MIRROR);
		RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(TheMirrorMod.MOD_ID, "mirror"));
		Item mirrorItem = new BlockItem(MIRROR, new Item.Settings().registryKey(itemKey));
		Registry.register(Registries.ITEM, itemKey, mirrorItem);
	}
}
