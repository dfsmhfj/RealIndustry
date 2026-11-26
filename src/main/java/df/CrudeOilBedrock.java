package df;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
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
        if (!state.is(oldState.getBlock())) {
            // 确保当前位置的 BlockEntity 已实例化后再统计区块总储量
            level.getBlockEntity(pos);
            syncOilField(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock())) {
            syncOilField(level, pos);
        }
    }

    /** 油块增减后，按容量差值同步所在区块的油田储量，保留已抽取进度。 */
    private static void syncOilField(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        ChunkPos chunkPos = new ChunkPos(pos);
        if (!serverLevel.hasChunk(chunkPos.x, chunkPos.z)) {
            return;
        }
        LevelChunk chunk = serverLevel.getChunk(chunkPos.x, chunkPos.z);
        OilField previous = chunk.getData(RealIndustry.OIL_FIELD);
        chunk.setData(RealIndustry.OIL_FIELD.get(), OilField.syncWithChunk(chunk, previous));
    }
}
