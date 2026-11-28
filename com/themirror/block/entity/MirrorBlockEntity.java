package com.themirror.block.entity;

import com.themirror.registry.ModBlockEntities;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Pure state holder. All the "is the player staring, how long, how close to midnight" logic
 * lives client-side in the renderer; this just gives the renderer a stable place to keep counters
 * per mirror instance across frames.
 */
public class MirrorBlockEntity extends BlockEntity {
	/** Ticks the local player has been roughly facing this mirror while it's night. Resets on look-away or day. */
	public int staringTicks;

	public MirrorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MIRROR_BLOCK_ENTITY, pos, state);
	}

	public static void clientTick(net.minecraft.world.World world, BlockPos pos, BlockState state, MirrorBlockEntity be) {
		// Decay happens in the renderer (it has the up-to-date "is player looking at me" check);
		// this hook just exists so the block entity ticks and stays loaded client-side.
	}
}
