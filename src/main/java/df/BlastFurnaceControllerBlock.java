package df;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 多方块高炉主控块（组装后替换最底层正面正中间的原版熔炉）：右键打开高炉 GUI。
 */
public class BlastFurnaceControllerBlock extends Block implements EntityBlock {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public BlastFurnaceControllerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlastFurnaceBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return type == RealIndustry.BLAST_FURNACE_BE.get()
                ? (BlockEntityTicker<T>) (BlockEntityTicker<BlastFurnaceBlockEntity>) BlastFurnaceBlockEntity::serverTick
                : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BlastFurnaceBlockEntity blastFurnace) {
            player.openMenu(blastFurnace);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof BlastFurnaceBlockEntity blastFurnace) {
                // 若主控块是被解体还原为实心熔炉，则把物品掉在炉门正前方空地，避免被挤进炉膛中空腔
                BlockPos dropPos = newState.isAir() ? pos : pos.relative(state.getValue(FACING));
                Containers.dropContents(level, dropPos, blastFurnace);
                blastFurnace.clearContent();
            }
            BlastFurnaceBlockEntity.syncChimneyLit(level, pos, state.getValue(FACING), false);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock()) && !BlastFurnaceMultiblock.isBlastFurnacePart(newState)) {
            BlastFurnaceMultiblock.disassembleAround(level, pos);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        double x = pos.getX() + 0.5D;
        double y = pos.getY();
        double z = pos.getZ() + 0.5D;
        Direction facing = state.getValue(FACING);
        Direction.Axis axis = facing.getAxis();
        double spread = random.nextDouble() * 0.5D - 0.25D;
        double dx = axis == Direction.Axis.X ? facing.getStepX() * 0.52D : spread;
        double dy = random.nextDouble() * 6.0D / 16.0D + 0.12D;
        double dz = axis == Direction.Axis.Z ? facing.getStepZ() * 0.52D : spread;
        level.addParticle(ParticleTypes.SMOKE, x + dx, y + dy, z + dz, 0.0D, 0.0D, 0.0D);
        level.addParticle(ParticleTypes.FLAME, x + dx, y + dy, z + dz, 0.0D, 0.0D, 0.0D);
    }
}
