package df.block;

import df.BlastFurnaceBlockEntity;
import df.BlastFurnaceControllerBlock;
import df.BlastFurnaceMultiblock;
import df.CokeOvenBlockEntity;
import df.CokeOvenControllerBlock;
import df.CokeOvenMultiblock;
import df.RealIndustry;
import df.io.MachinePortSlot;
import df.io.PortMode;
import df.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 焦炉与高炉专属耐火砖物品接口方块（仅支持禁用 / 物品输入 / 物品输出，不支持能源）：
 * - 零 BlockEntity 轻量实现，通过 FACING 反向 1 格定位炉体中心并 O(1) 查找主控；
 * - 右键直接打开对应焦炉或高炉控制台 GUI；
 * - 破坏时触发所属焦炉/高炉完整解体，且无损掉落耐火砖块。
 */
public class KilnPortBlock extends Block {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<KilnMode> MODE = EnumProperty.create("mode", KilnMode.class);
    public static final EnumProperty<KilnKind> KIND = EnumProperty.create("kind", KilnKind.class);

    public enum KilnMode implements StringRepresentable {
        NONE("none"),
        ITEM_INPUT("item_input"),
        ITEM_OUTPUT("item_output");

        private final String serializedName;

        KilnMode(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }

        public static KilnMode fromPortMode(PortMode mode) {
            return switch (mode) {
                case ITEM_INPUT -> ITEM_INPUT;
                case ITEM_OUTPUT -> ITEM_OUTPUT;
                default -> NONE;
            };
        }

        public PortMode toPortMode() {
            return switch (this) {
                case ITEM_INPUT -> PortMode.ITEM_INPUT;
                case ITEM_OUTPUT -> PortMode.ITEM_OUTPUT;
                default -> PortMode.NONE;
            };
        }
    }

    public enum KilnKind implements StringRepresentable {
        COKE_OVEN("coke_oven"),
        BLAST_FURNACE("blast_furnace");

        private final String serializedName;

        KilnKind(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }
    }

    public KilnPortBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(MODE, KilnMode.NONE)
                .setValue(KIND, KilnKind.COKE_OVEN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MODE, KIND);
    }

    public static boolean isCokeOvenPort(BlockState state) {
        return state.is(ModBlocks.KILN_PORT.get()) && state.getValue(KIND) == KilnKind.COKE_OVEN;
    }

    public static boolean isBlastFurnacePort(BlockState state) {
        return state.is(ModBlocks.KILN_PORT.get()) && state.getValue(KIND) == KilnKind.BLAST_FURNACE;
    }

    @Nullable
    public static CokeOvenBlockEntity findCokeOvenController(Level level, BlockPos portPos, BlockState state) {
        if (!isCokeOvenPort(state)) {
            return null;
        }
        Direction outDir = state.getValue(FACING);
        BlockPos center = portPos.relative(outDir.getOpposite());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos cand = center.relative(d);
            BlockState cs = level.getBlockState(cand);
            if (cs.is(RealIndustry.COKE_OVEN_CONTROLLER.get())
                    && cs.getValue(CokeOvenControllerBlock.FACING) == d
                    && level.getBlockEntity(cand) instanceof CokeOvenBlockEntity be) {
                return be;
            }
        }
        return null;
    }

    @Nullable
    public static BlastFurnaceBlockEntity findBlastFurnaceController(Level level, BlockPos portPos, BlockState state) {
        if (!isBlastFurnacePort(state)) {
            return null;
        }
        Direction outDir = state.getValue(FACING);
        BlockPos baseCenter = portPos.relative(outDir.getOpposite());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos cand = baseCenter.relative(d);
            BlockState cs = level.getBlockState(cand);
            if (cs.is(RealIndustry.BLAST_FURNACE_CONTROLLER.get())
                    && cs.getValue(BlastFurnaceControllerBlock.FACING) == d
                    && level.getBlockEntity(cand) instanceof BlastFurnaceBlockEntity be) {
                return be;
            }
        }
        return null;
    }

    @Nullable
    public static MachinePortSlot resolveSlot(Direction machineFacing, Direction portOutward) {
        for (MachinePortSlot slot : MachinePortSlot.values()) {
            if (slot.outwardDirection(machineFacing) == portOutward) {
                return slot;
            }
        }
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (isCokeOvenPort(state)) {
            CokeOvenBlockEntity coke = findCokeOvenController(level, pos, state);
            if (coke != null) {
                if (!level.isClientSide) {
                    player.openMenu(coke);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        } else if (isBlastFurnacePort(state)) {
            BlastFurnaceBlockEntity bf = findBlastFurnaceController(level, pos, state);
            if (bf != null) {
                if (!level.isClientSide) {
                    player.openMenu(bf);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(RealIndustry.FIREBRICK_BLOCK.get());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock())) {
            if (state.getValue(KIND) == KilnKind.COKE_OVEN && !CokeOvenMultiblock.isCokeOvenPart(newState)) {
                CokeOvenMultiblock.disassembleAround(level, pos);
            } else if (state.getValue(KIND) == KilnKind.BLAST_FURNACE && !BlastFurnaceMultiblock.isBlastFurnacePart(newState)) {
                BlastFurnaceMultiblock.disassembleAround(level, pos);
            }
        }
    }
}
