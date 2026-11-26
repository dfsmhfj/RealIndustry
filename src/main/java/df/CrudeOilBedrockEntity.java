package df;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;

public class CrudeOilBedrockEntity extends BlockEntity {
    private int oilAmount = 3000000; // 暂时定为3000000

    public int getOilAmount() {
        return this.oilAmount;
    }

    public CrudeOilBedrockEntity(BlockPos pos, BlockState state) {
        super(RealIndustry.CRUDE_OIL_BE.get(), pos, state);
    }

    public int extractOil(int amount) {
        int extracted = Math.min(oilAmount, amount); // 避免抽超
        if (extracted > 0) {
            this.oilAmount -= extracted;
            this.setChanged();

            //抽干后，把方块变成普通基岩
            if (this.oilAmount <= 0 && this.level != null) {
                this.level.setBlockAndUpdate(this.worldPosition, net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState());
            }
            return extracted;
        }
        return 0;
    }


    @Override
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("OilAmount", oilAmount);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("OilAmount")) {
            this.oilAmount = tag.getInt("OilAmount");
        }
    }
}