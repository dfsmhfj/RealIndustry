package df.multiblock;

import df.io.MachinePortSlot;
import df.io.PortMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 5 台电动多方块工业机器的专属可配置 I/O 接口方块：
 * - FACING 指向接口外露面，按 MODE 在外表面实时呈现禁用/物品输入/物品输出/能源输入工业法兰色环；
 * - STYLE 匹配所属机器单一漆面配色（粉碎机/洗矿机/电弧炉/轧钢机/冲压机），5 个非接口面与机身无缝一体；
 * - 共享 MultiblockPartBlockEntity 保存主控坐标、原建筑方块与接口方位槽。
 */
public class MultiblockPortBlock extends Block implements EntityBlock {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<PortMode> MODE = EnumProperty.create("mode", PortMode.class);
    public static final EnumProperty<PortStyle> STYLE = EnumProperty.create("style", PortStyle.class);

    public enum PortStyle implements StringRepresentable {
        CRUSHER("crusher"),
        WASHER("washer"),
        ARC_FURNACE("arc_furnace"),
        ROLLING("rolling"),
        PRESS("press");

        private final String serializedName;

        PortStyle(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }

        public static PortStyle forMachine(MultiblockType type) {
            return switch (type) {
                case JAW_CRUSHER -> CRUSHER;
                case ORE_WASHER -> WASHER;
                case ARC_FURNACE -> ARC_FURNACE;
                case ROLLING_MILL -> ROLLING;
                case HYDRAULIC_PRESS -> PRESS;
            };
        }
    }

    public MultiblockPortBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(MODE, PortMode.NONE)
                .setValue(STYLE, PortStyle.CRUSHER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MODE, STYLE);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultiblockPartBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.WATER_BUCKET) && level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            BlockPos ctrlPos = partBe.getControllerPos();
            if (ctrlPos != null && level.getBlockEntity(ctrlPos) instanceof IndustrialMachineBlockEntity machine) {
                if (machine.tryFillWaterBucket(player, hand, stack)) {
                    return ItemInteractionResult.sidedSuccess(level.isClientSide);
                }
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            BlockPos ctrlPos = partBe.getControllerPos();
            if (ctrlPos != null && level.getBlockEntity(ctrlPos) instanceof IndustrialMachineBlockEntity machine) {
                if (!level.isClientSide) {
                    player.openMenu(machine, buf -> {
                        buf.writeBlockPos(ctrlPos);
                        buf.writeUtf(machine.getMachineType().id());
                    });
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            Block orig = partBe.getOriginalBlock();
            if (orig != Blocks.AIR) {
                return new ItemStack(orig);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative()
                && level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            Block orig = partBe.getOriginalBlock();
            if (orig != Blocks.AIR) {
                Block.popResource(level, pos, new ItemStack(orig));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        BlockPos ctrlPos = null;
        if (!state.is(newState.getBlock())
                && !MultiblockPattern.isMultiblockBlock(newState)
                && level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            ctrlPos = partBe.getControllerPos();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (ctrlPos != null && level instanceof ServerLevel serverLevel && !MultiblockPattern.isDisassembling()) {
            MultiblockPattern.disassembleByController(serverLevel, ctrlPos, pos);
        }
    }

    @Nullable
    public static MachinePortSlot resolvePortSlot(Level level, BlockPos pos, MultiblockPartBlockEntity partBe) {
        if (partBe.getPortSlot() != null) {
            return partBe.getPortSlot();
        }
        BlockPos ctrlPos = partBe.getControllerPos();
        if (ctrlPos == null || !(level.getBlockState(ctrlPos).getBlock() instanceof MultiblockControllerBlock ctrl)) {
            return null;
        }
        Direction facing = level.getBlockState(ctrlPos).getValue(MultiblockControllerBlock.FACING);
        MultiblockType type = ctrl.getMachineType();
        for (MachinePortSlot slot : MachinePortSlot.values()) {
            BlockPos expected = type.portWorldPos(ctrlPos, facing, slot);
            if (pos.equals(expected)) {
                return slot;
            }
        }
        return null;
    }
}
