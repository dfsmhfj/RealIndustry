package df.block;

import df.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 储罐 5×3×3 体积内的实体占位方块：
 * - 中心主体与 6 个物理流体接口格保留完整碰撞箱，确保管道严丝合缝连接；
 * - 外围一圈（左右封头外缘、前后非接口外排及顶层非接口外沿）自动收束为贴合罐体内侧的 8px 半砖碰撞箱，
 *   彻底消除罐体四周与圆头外侧多余的空气墙与突出选框。
 */
public class IndustrialTankPartBlock extends Block {

    /** 沿世界 X 轴切片：0 = 整格 (0..16)，1 = 靠西半砖 (0..8)，2 = 靠东半砖 (8..16)。 */
    public static final IntegerProperty X_SLICE = IntegerProperty.create("x_slice", 0, 2);
    /** 沿世界 Z 轴切片：0 = 整格 (0..16)，1 = 靠北半砖 (0..8)，2 = 靠南半砖 (8..16)。 */
    public static final IntegerProperty Z_SLICE = IntegerProperty.create("z_slice", 0, 2);
    /** 顶层外沿高度切片：false = 整高 (0..16)，true = 下半砖 (0..8)。 */
    public static final BooleanProperty Y_HALF = BooleanProperty.create("y_half");

    private static final VoxelShape[][][] SHAPES = buildShapes();

    private static VoxelShape[][][] buildShapes() {
        VoxelShape[][][] table = new VoxelShape[3][3][2];
        double[] minCoords = {0.0D, 0.0D, 8.0D};
        double[] maxCoords = {16.0D, 8.0D, 16.0D};
        for (int xs = 0; xs < 3; xs++) {
            for (int zs = 0; zs < 3; zs++) {
                for (int yh = 0; yh < 2; yh++) {
                    table[xs][zs][yh] = Block.box(
                            minCoords[xs], 0.0D, minCoords[zs],
                            maxCoords[xs], yh == 1 ? 8.0D : 16.0D, maxCoords[zs]
                    );
                }
            }
        }
        return table;
    }

    public IndustrialTankPartBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(X_SLICE, 0)
                .setValue(Z_SLICE, 0)
                .setValue(Y_HALF, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(X_SLICE, Z_SLICE, Y_HALF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(X_SLICE)][state.getValue(Z_SLICE)][state.getValue(Y_HALF) ? 1 : 0];
    }

    /** 根据储罐朝向与局部坐标 (rx∈[-2..2], ry∈[0..2], rz∈[-1..1]) 计算该格精确的半砖占位状态。 */
    public static BlockState stateForOffset(Direction facing, int rx, int ry, int rz) {
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();

        int xSlice = 0;
        int zSlice = 0;
        boolean yHalf = false;

        // 1. 左右封头最外圈 (rx = ±2)：收束至朝向罐体中心的内侧半砖
        if (rx == -2) {
            int[] xz = applyInwardHalf(right, xSlice, zSlice);
            xSlice = xz[0];
            zSlice = xz[1];
        } else if (rx == 2) {
            int[] xz = applyInwardHalf(right.getOpposite(), xSlice, zSlice);
            xSlice = xz[0];
            zSlice = xz[1];
        }

        // 2. 前后最外排 (rz = ±1)：保留底层 4 个物理接口格为整格，其余全部收束至贴近罐腹的内侧半砖
        boolean isHorizontalPort = (ry == 0 && (rx == -1 || rx == 1) && (rz == -1 || rz == 1));
        if (!isHorizontalPort) {
            if (rz == -1) {
                int[] xz = applyInwardHalf(back, xSlice, zSlice);
                xSlice = xz[0];
                zSlice = xz[1];
            } else if (rz == 1) {
                int[] xz = applyInwardHalf(facing, xSlice, zSlice);
                xSlice = xz[0];
                zSlice = xz[1];
            }
        }

        // 3. 顶层 (ry = 2)：除正中央顶部接口格 (0, 2, 0) 外全部改为下半砖，齐平罐顶与封头弧高
        if (ry == 2 && !(rx == 0 && rz == 0)) {
            yHalf = true;
        }

        return ModBlocks.INDUSTRIAL_TANK_PART.get().defaultBlockState()
                .setValue(X_SLICE, xSlice)
                .setValue(Z_SLICE, zSlice)
                .setValue(Y_HALF, yHalf);
    }

    private static int[] applyInwardHalf(Direction inwardDir, int xSlice, int zSlice) {
        return switch (inwardDir) {
            case WEST -> new int[]{1, zSlice};
            case EAST -> new int[]{2, zSlice};
            case NORTH -> new int[]{xSlice, 1};
            case SOUTH -> new int[]{xSlice, 2};
            default -> new int[]{xSlice, zSlice};
        };
    }

    /** 储罐占据的全部 45 个方块坐标（锚点为底面中心格）。 */
    public static List<BlockPos> footprint(BlockPos anchor, Direction facing) {
        List<BlockPos> positions = new ArrayList<>(45);
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 2; y++) {
                for (int z = -1; z <= 1; z++) {
                    positions.add(anchor.relative(right, x).above(y).relative(back, z));
                }
            }
        }
        return positions;
    }

    /** 用占位方块填满体积，并自动将老存档整格占位升级为精确半砖状态。返回实际填充/更新格数。 */
    public static int fill(Level level, BlockPos anchor, BlockState tankState) {
        Direction facing = tankState.getValue(IndustrialTankBlock.FACING);
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        int placed = 0;
        for (int rx = -2; rx <= 2; rx++) {
            for (int ry = 0; ry <= 2; ry++) {
                for (int rz = -1; rz <= 1; rz++) {
                    if (rx == 0 && ry == 0 && rz == 0) {
                        continue;
                    }
                    BlockPos pos = anchor.relative(right, rx).above(ry).relative(back, rz);
                    BlockState desired = stateForOffset(facing, rx, ry, rz);
                    BlockState existing = level.getBlockState(pos);
                    if (existing.is(ModBlocks.INDUSTRIAL_TANK_PART.get())) {
                        if (!existing.equals(desired)) {
                            level.setBlock(pos, desired, 3);
                            placed++;
                        }
                        continue;
                    }
                    if (!existing.isAir() && !existing.canBeReplaced()) {
                        continue;
                    }
                    // 不要把人或生物直接封进罐体：留出它们所在的格子，等它们离开后由周期校验补上
                    if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                            new net.minecraft.world.phys.AABB(pos)).isEmpty()) {
                        continue;
                    }
                    level.setBlock(pos, desired, 3);
                    placed++;
                }
            }
        }
        return placed;
    }

    /** 按旧朝向清掉体积内的占位方块（旋转、拆除时使用）。 */
    public static void clear(Level level, BlockPos anchor, BlockState tankState) {
        for (BlockPos pos : footprint(anchor, tankState.getValue(IndustrialTankBlock.FACING))) {
            if (pos.equals(anchor)) {
                continue;
            }
            if (level.getBlockState(pos).is(ModBlocks.INDUSTRIAL_TANK_PART.get())) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    /** 在本格附近找到所属储罐主控方块；用实际占据范围校验，避免相邻储罐误判。 */
    @Nullable
    public static BlockPos findController(BlockGetter level, BlockPos partPos) {
        for (BlockPos pos : BlockPos.betweenClosed(partPos.offset(-2, -2, -2), partPos.offset(2, 2, 2))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.INDUSTRIAL_TANK.get())
                    && footprint(pos, state.getValue(IndustrialTankBlock.FACING)).contains(partPos)) {
                return pos.immutable();
            }
        }
        return null;
    }

    @Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.INVISIBLE;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(ModBlocks.INDUSTRIAL_TANK.get());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos controller = findController(level, pos);
        if (controller == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (IndustrialTankBlock.isWrench(player) && player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                IndustrialTankBlock.rotate(level, controller, level.getBlockState(controller));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player.isShiftKeyDown()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && level.getBlockEntity(controller) instanceof IndustrialTankBlockEntity tank) {
            player.openMenu(tank);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockPos controller = findController(level, pos);
            if (controller != null && level.getBlockEntity(controller) instanceof IndustrialTankBlockEntity tank) {
                player.openMenu(tank);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            BlockPos controller = findController(level, pos);
            if (controller != null) {
                if (!player.isCreative()) {
                    Block.popResource(level, pos, new ItemStack(ModBlocks.INDUSTRIAL_TANK.get()));
                }
                // 主控方块的 onRemove 会连带清理其余占位格
                level.removeBlock(controller, false);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
