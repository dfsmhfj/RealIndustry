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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * 储罐 5×3×3 体积内的实体占位方块。
 *
 * <p>储罐外观仍由 {@link IndustrialTankBlockEntity} 的专用渲染器绘制，这里只负责把体积填实：
 * 一格一个真实方块，碰撞、射线检测都在本格内完成，因此不会再出现“超范围碰撞体只锚点生效、
 * 玩家能走进罐体、点击罐体上部被服务端判定距离过远而打不开界面”的问题。</p>
 *
 * <p>点击任意一格都会转发到主控方块（开界面 / 桶装流体），破坏任意一格等同于拆掉整台储罐。</p>
 */
public class IndustrialTankPartBlock extends Block {

    public IndustrialTankPartBlock(Properties properties) {
        super(properties);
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

    /** 用占位方块填满体积；只覆盖空气或可替换方块，不会破坏已有的建筑。返回实际填充的格数。 */
    public static int fill(Level level, BlockPos anchor, BlockState tankState) {
        BlockState part = ModBlocks.INDUSTRIAL_TANK_PART.get().defaultBlockState();
        int placed = 0;
        for (BlockPos pos : footprint(anchor, tankState.getValue(IndustrialTankBlock.FACING))) {
            if (pos.equals(anchor)) {
                continue;
            }
            BlockState existing = level.getBlockState(pos);
            if (!existing.isAir() && !existing.canBeReplaced()) {
                continue;
            }
            // 不要把人或生物直接封进罐体：留出它们所在的格子，等它们离开后由周期校验补上
            if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                    new net.minecraft.world.phys.AABB(pos)).isEmpty()) {
                continue;
            }
            level.setBlock(pos, part, 3);
            placed++;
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos controller = findController(level, pos);
        if (controller == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            // 手持流体容器时由服务端统一处理，客户端不要继续走放置流程
            return !stack.isEmpty() && FluidUtil.getFluidHandler(stack).isPresent()
                    ? ItemInteractionResult.SUCCESS
                    : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, controller, null)) {
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockPos controller = findController(level, pos);
            if (controller != null) {
                BlockState tankState = level.getBlockState(controller);
                if (IndustrialTankBlock.isWrench(player) && player.isShiftKeyDown()) {
                    IndustrialTankBlock.rotate(level, controller, tankState);
                } else if (level.getBlockEntity(controller) instanceof IndustrialTankBlockEntity tank) {
                    player.openMenu(tank);
                }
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
