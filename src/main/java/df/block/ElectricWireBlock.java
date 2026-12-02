package df.block;

import df.registry.ModBlocks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/**
 * 工业输电导线方块（双变体共用）：
 * - insulated = true  ：「电线」（带黑色工业橡胶绝缘皮，4×4 粗细，安全防触电）
 * - insulated = false ：「裸导线」（裸露电解紫铜线，3×3 纤细，通电时偶发蓝白电火花，碰触或站立即受高压电击伤害！）
 * 两种导线互相连通组成同一张 FE 电网，自动连接全部支持 Capabilities.EnergyStorage.BLOCK 的机器、蓄电池与创造电池。
 */
public class ElectricWireBlock extends Block implements EntityBlock {

    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;
    public static final BooleanProperty UP = PipeBlock.UP;
    public static final BooleanProperty DOWN = PipeBlock.DOWN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    private final boolean insulated;
    private final VoxelShape coreShape;
    private final VoxelShape[] armShapes;

    public ElectricWireBlock(boolean insulated, Properties properties) {
        super(properties);
        this.insulated = insulated;

        // 带皮电线 4×4 (6..10)，裸导线更细 3×3 (6.5..9.5)
        double lo = insulated ? 6.0D : 6.5D;
        double hi = insulated ? 10.0D : 9.5D;
        this.coreShape = Block.box(lo, lo, lo, hi, hi, hi);
        this.armShapes = new VoxelShape[6];
        this.armShapes[Direction.DOWN.ordinal()]  = Block.box(lo, 0.0D, lo, hi, lo, hi);
        this.armShapes[Direction.UP.ordinal()]    = Block.box(lo, hi, lo, hi, 16.0D, hi);
        this.armShapes[Direction.NORTH.ordinal()] = Block.box(lo, lo, 0.0D, hi, hi, lo);
        this.armShapes[Direction.SOUTH.ordinal()] = Block.box(lo, lo, hi, hi, hi, 16.0D);
        this.armShapes[Direction.WEST.ordinal()]  = Block.box(0.0D, lo, lo, lo, hi, hi);
        this.armShapes[Direction.EAST.ordinal()]  = Block.box(hi, lo, lo, 16.0D, hi, hi);

        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, false)
                .setValue(EAST, false)
                .setValue(SOUTH, false)
                .setValue(WEST, false)
                .setValue(UP, false)
                .setValue(DOWN, false)
                .setValue(POWERED, false));
    }

    public boolean isInsulated() {
        return this.insulated;
    }

    public static BooleanProperty propertyFor(Direction dir) {
        return switch (dir) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return computeConnections(context.getLevel(), context.getClickedPos(), this.defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        boolean conn = canConnectTo(level, neighborPos, dir.getOpposite());
        return state.setValue(propertyFor(dir), conn);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                   BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide) {
            BlockState updated = computeConnections(level, pos, state);
            if (!updated.equals(state)) {
                level.setBlock(pos, updated, 3);
            }
        }
    }

    private BlockState computeConnections(BlockGetter level, BlockPos pos, BlockState base) {
        BlockState state = base;
        for (Direction dir : Direction.values()) {
            state = state.setValue(propertyFor(dir), canConnectTo(level, pos.relative(dir), dir.getOpposite()));
        }
        return state;
    }

    public static boolean canConnectTo(BlockGetter level, BlockPos neighborPos, Direction sideOnNeighbor) {
        BlockState ns = level.getBlockState(neighborPos);
        Block b = ns.getBlock();
        if (b instanceof ElectricWireBlock) {
            return true;
        }
        if (level instanceof Level realLevel) {
            return realLevel.getCapability(Capabilities.EnergyStorage.BLOCK, neighborPos, sideOnNeighbor) != null;
        }
        return b instanceof CreativeBatteryBlock
                || b instanceof BatteryBlock
                || b instanceof WaterPumpBlock
                || b instanceof df.OilPumpBlock;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = this.coreShape;
        for (Direction dir : Direction.values()) {
            if (state.getValue(propertyFor(dir))) {
                shape = Shapes.or(shape, this.armShapes[dir.ordinal()]);
            }
        }
        return shape;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && !this.insulated && state.getValue(POWERED)
                && entity instanceof LivingEntity living
                && level.getBlockEntity(pos) instanceof ElectricWireBlockEntity wire) {
            wire.tryElectrocuteEntity(level, pos, living);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        // 仅通电中的裸导线偶发细微高压电火花粒子提示危险，绝缘电线绝对安全无火花
        if (!this.insulated && state.getValue(POWERED) && random.nextInt(4) == 0) {
            double x = pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.28D;
            double y = pos.getY() + 0.5D + (random.nextDouble() - 0.5D) * 0.28D;
            double z = pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.28D;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, 0.0D, 0.02D, 0.0D);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (this.insulated) {
            tooltip.add(Component.translatable("tooltip.realindustry.insulated_wire")
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("tooltip.realindustry.bare_wire_warn")
                    .withStyle(ChatFormatting.RED));
        }
        tooltip.add(Component.translatable("tooltip.realindustry.wire_rate")
                .withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectricWireBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return type == ModBlocks.ELECTRIC_WIRE_BE.get()
                ? (BlockEntityTicker<T>) (BlockEntityTicker<ElectricWireBlockEntity>) ElectricWireBlockEntity::serverTick
                : null;
    }
}
