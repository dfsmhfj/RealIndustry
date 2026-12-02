package df.block;

import df.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 创造电池方块：
 * - 六面均自动无限高速向相邻电线、蓄电池、抽油机、抽水泵、多方块机器能源接口及第三方 FE 设备供电；
 * - 其对应的 BlockItem 同时实现无限放电 Capabilities.EnergyStorage.ITEM，亦可直接装入任意机器电池槽永不断电。
 */
public class CreativeBatteryBlock extends Block implements EntityBlock {

    public CreativeBatteryBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CreativeBatteryBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return type == ModBlocks.CREATIVE_BATTERY_BE.get()
                ? (BlockEntityTicker<T>) (BlockEntityTicker<CreativeBatteryBlockEntity>) CreativeBatteryBlockEntity::serverTick
                : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !oldState.is(state.getBlock())) {
            for (Direction dir : Direction.values()) {
                level.neighborChanged(pos.relative(dir), this, pos);
            }
        }
    }
}
