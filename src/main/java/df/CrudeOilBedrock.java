package df;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class CrudeOilBedrock extends Block implements EntityBlock {
    public CrudeOilBedrock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {

        return new CrudeOilBedrockEntity(pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        invalidateOilField(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock())) {
            invalidateOilField(level, pos);
        }
    }

    /** 油块增减后，让所在区块的油田缓存失效，下次抽油机读取时重新统计。 */
    private static void invalidateOilField(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        ChunkPos chunkPos = new ChunkPos(pos);
        if (!serverLevel.hasChunk(chunkPos.x, chunkPos.z)) {
            return;
        }
        serverLevel.getChunk(chunkPos.x, chunkPos.z).setData(plasticcraft.OIL_FIELD.get(), OilField.EMPTY);
    }
}
