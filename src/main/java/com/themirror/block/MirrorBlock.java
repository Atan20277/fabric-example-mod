package com.themirror.block;

import com.mojang.serialization.MapCodec;
import com.themirror.block.entity.MirrorBlockEntity;
import com.themirror.registry.ModBlockEntities;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class MirrorBlock extends BlockWithEntity implements BlockEntityProvider {
	public static final MapCodec<MirrorBlock> CODEC = createCodec(MirrorBlock::new);
	public static final DirectionProperty FACING = HorizontalFacingBlock.FACING;

	private static final VoxelShape SHAPE_NORTH = Block.createCuboidShape(0.0, 0.0, 14.0, 16.0, 16.0, 16.0);
	private static final VoxelShape SHAPE_SOUTH = Block.createCuboidShape(0.0, 0.0, 0.0, 16.0, 16.0, 2.0);
	private static final VoxelShape SHAPE_WEST = Block.createCuboidShape(14.0, 0.0, 0.0, 16.0, 16.0, 16.0);
	private static final VoxelShape SHAPE_EAST = Block.createCuboidShape(0.0, 0.0, 0.0, 2.0, 16.0, 16.0);

	public MirrorBlock(Settings settings) {
		super(settings);
		this.setDefaultState(this.stateManager.getDefaultState().with(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return CODEC;
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	@Nullable
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		return this.getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
	}

	@Override
	public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		Direction dir = state.get(FACING);
		return switch (dir) {
			case SOUTH -> SHAPE_SOUTH;
			case WEST -> SHAPE_WEST;
			case EAST -> SHAPE_EAST;
			default -> SHAPE_NORTH;
		};
	}

	@Override
	@Nullable
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new MirrorBlockEntity(pos, state);
	}

	@Override
	@Nullable
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return validateTicker(type, ModBlockEntities.MIRROR_BLOCK_ENTITY,
				(w, p, s, be) -> MirrorBlockEntity.clientTick(w, p, s, be));
	}
}
