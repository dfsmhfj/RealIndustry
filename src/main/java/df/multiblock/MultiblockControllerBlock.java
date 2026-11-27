package df.multiblock;

import df.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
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
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 通用多方块工业机器主控方块（8 台真实比例多方块机器共用此实现，各自以不同方块 ID 渲染专属控制面板纹理）。
 */
public class MultiblockControllerBlock extends Block implements EntityBlock {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final MultiblockType machineType;

    public MultiblockControllerBlock(MultiblockType machineType, Properties properties) {
        super(properties);
        this.machineType = machineType;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false));
    }

    public MultiblockType getMachineType() {
        return this.machineType;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IndustrialMachineBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return type == ModBlocks.INDUSTRIAL_MACHINE_BE.get()
                ? (BlockEntityTicker<T>) (BlockEntityTicker<IndustrialMachineBlockEntity>) IndustrialMachineBlockEntity::serverTick
                : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.WATER_BUCKET) && level.getBlockEntity(pos) instanceof IndustrialMachineBlockEntity machine) {
            if (machine.tryFillWaterBucket(player, hand, stack)) {
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof IndustrialMachineBlockEntity machine) {
            player.openMenu(machine, buf -> {
                buf.writeBlockPos(pos);
                buf.writeUtf(this.machineType.id());
            });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        Block orig = this.machineType.anchorRequiredBlock();
        return orig != null ? new ItemStack(orig) : ItemStack.EMPTY;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative()) {
            Block orig = this.machineType.anchorRequiredBlock();
            if (orig != null) {
                Block.popResource(level, pos, new ItemStack(orig));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof IndustrialMachineBlockEntity machine) {
                BlockPos dropPos = newState.isAir() ? pos : pos.relative(state.getValue(FACING));
                Containers.dropContents(level, dropPos, machine);
                machine.clearContent();
                if (level instanceof ServerLevel serverLevel && !MultiblockPattern.isDisassembling()) {
                    MultiblockPattern.disassembleUsingMachine(serverLevel, pos, state.getValue(FACING), this.machineType, pos);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        Direction facing = state.getValue(FACING);
        double x = pos.getX() + 0.5 + facing.getStepX() * 0.55;
        double y = pos.getY() + 0.35 + random.nextDouble() * 0.3;
        double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.55;
        if (this.machineType.usesWater()) {
            if (random.nextFloat() < 0.35F) {
                level.addParticle(ParticleTypes.SPLASH, x, y, z, 0, 0.04, 0);
            }
        } else {
            if (random.nextFloat() < 0.5F) {
                level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0.01, 0);
                level.addParticle(ParticleTypes.FLAME, x, y, z, 0, 0.005, 0);
            }
        }
    }
}
