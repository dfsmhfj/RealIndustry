package df.block;

import com.mojang.serialization.MapCodec;
import df.item.BatteryBlockItem;
import df.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 10M FE 重型工业蓄电池方块：
 * - 正面自带 5 档实时电量灯带（0..4），无需开界面也能直观读取储电状态；
 * - 右键打开三栏控制台，支持 6 面输入/输出/禁用自定义配置及双电池充放电槽；
 * - 挖掘或潜行 + 扳手右键拆卸均完整保留 10M FE 电量至物品 DataComponent。
 */
public class BatteryBlock extends HorizontalDirectionalBlock implements EntityBlock {

    public static final MapCodec<BatteryBlock> CODEC = simpleCodec(BatteryBlock::new);
    public static final IntegerProperty CHARGE_LEVEL = IntegerProperty.create("charge_level", 0, 4);

    public BatteryBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(CHARGE_LEVEL, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CHARGE_LEVEL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        int stored = BatteryBlockItem.getEnergy(context.getItemInHand());
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(CHARGE_LEVEL, computeChargeLevel(stored));
    }

    public static int computeChargeLevel(int stored) {
        if (stored <= 0) {
            return 0;
        }
        if (stored >= BatteryBlockEntity.CAPACITY * 9 / 10) {
            return 4;
        }
        if (stored >= BatteryBlockEntity.CAPACITY * 6 / 10) {
            return 3;
        }
        if (stored >= BatteryBlockEntity.CAPACITY * 3 / 10) {
            return 2;
        }
        return 1;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BatteryBlockEntity be) {
            int stored = BatteryBlockItem.getEnergy(stack);
            if (stored > 0) {
                be.setEnergyStored(stored);
            }
            be.syncChargeLevelState();
            for (Direction dir : Direction.values()) {
                level.neighborChanged(pos.relative(dir), this, pos);
            }
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BatteryBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return type == ModBlocks.BATTERY_BLOCK_BE.get()
                ? (BlockEntityTicker<T>) (BlockEntityTicker<BatteryBlockEntity>) BatteryBlockEntity::serverTick
                : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BatteryBlockEntity be) {
            player.openMenu(be);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = super.getDrops(state, builder);
        BlockEntity be = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (be instanceof BatteryBlockEntity battery && battery.getEnergyStored() > 0) {
            for (ItemStack drop : drops) {
                if (drop.getItem() instanceof BatteryBlockItem) {
                    BatteryBlockItem.setEnergy(drop, battery.getEnergyStored());
                }
            }
        }
        return drops;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BatteryBlockEntity be) {
            Containers.dropContents(level, pos, be);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
