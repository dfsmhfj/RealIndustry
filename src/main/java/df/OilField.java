package df;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * 区块级油田数据，挂在 LevelChunk 的 Data Attachment 上。
 * capacity 是该区块被扫描时的原油总量，remaining 是剩余量，scanned 用于避免重复扫描空区块。
 */
public record OilField(int capacity, int remaining, boolean scanned) {

    /** 单个原油基岩方块含有的油量，与 CrudeOilBedrockEntity 的默认值保持一致。 */
    public static final int UNITS_PER_BLOCK = 3_000_000;

    /** 抽油机每秒抽取量。 */
    public static final int PUMP_PER_SECOND = 200;

    public static final OilField EMPTY = new OilField(0, 0, false);

    public static final Codec<OilField> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("capacity").forGetter(OilField::capacity),
            Codec.INT.fieldOf("remaining").forGetter(OilField::remaining),
            Codec.BOOL.optionalFieldOf("scanned", true).forGetter(OilField::scanned)
    ).apply(instance, OilField::new));

    /** 首次访问时统计区块内所有原油基岩方块。 */
    public static OilField scan(LevelChunk chunk) {
        int total = countTotalOil(chunk);
        return new OilField(total, total, true);
    }

    /**
     * 油块增减时按容量差值增量更新油田储量，避免重置已抽取进度导致回满。
     */
    public static OilField syncWithChunk(LevelChunk chunk, OilField previous) {
        int newCapacity = countTotalOil(chunk);
        if (!previous.scanned()) {
            return new OilField(newCapacity, newCapacity, true);
        }
        int delta = newCapacity - previous.capacity();
        int newRemaining = Math.max(0, Math.min(newCapacity, previous.remaining() + delta));
        return new OilField(newCapacity, newRemaining, true);
    }

    private static int countTotalOil(LevelChunk chunk) {
        int total = 0;
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            if (be instanceof CrudeOilBedrockEntity oil) {
                total += oil.getOilAmount();
            }
        }
        return total;
    }

    public OilField withRemaining(int value) {
        return new OilField(capacity, Math.max(0, Math.min(value, capacity)), true);
    }

    public boolean hasOil() {
        return remaining > 0;
    }

    public float fillRatio() {
        return capacity <= 0 ? 0.0F : (float) remaining / (float) capacity;
    }

    /** 抽干后把区块内所有原油基岩还原成普通基岩。 */
    public static void deplete(ServerLevel level, LevelChunk chunk) {
        List<BlockPos> targets = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
            if (entry.getValue() instanceof CrudeOilBedrockEntity) {
                targets.add(entry.getKey());
            }
        }
        for (BlockPos pos : targets) {
            level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 3);
        }
    }
}
