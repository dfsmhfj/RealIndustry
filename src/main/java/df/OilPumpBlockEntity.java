package df;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

public class OilPumpBlockEntity extends BlockEntity implements MenuProvider {

    private static final int TICK_INTERVAL = 10;

    private int ticks;

    public OilPumpBlockEntity(BlockPos pos, BlockState state) {
        super(plasticcraft.OIL_PUMP_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OilPumpBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (++be.ticks % TICK_INTERVAL != 0) {
            return;
        }

        ChunkPos chunkPos = new ChunkPos(pos);
        if (!serverLevel.hasChunk(chunkPos.x, chunkPos.z)) {
            return;
        }

        LevelChunk chunk = serverLevel.getChunk(chunkPos.x, chunkPos.z);
        OilField field = chunk.getData(plasticcraft.OIL_FIELD);

        // 未扫描过，或缓存显示没有油（可能刚被放上油块），都重新统计一次
        if (!field.scanned() || field.capacity() == 0) {
            field = OilField.scan(chunk);
            chunk.setData(plasticcraft.OIL_FIELD.get(), field);
        }

        if (field.hasOil()) {
            int next = field.remaining() - OilField.PUMP_PER_SECOND / 2;
            chunk.setData(plasticcraft.OIL_FIELD.get(), field.withRemaining(next));
            if (next <= 0) {
                OilField.deplete(serverLevel, chunk);
            }
        }
    }

    /** 读取所在区块的油田数据，区块未加载时返回空值。 */
    public OilField oilField() {
        if (this.level == null) {
            return OilField.EMPTY;
        }
        ChunkPos chunkPos = new ChunkPos(this.worldPosition);
        if (!this.level.hasChunk(chunkPos.x, chunkPos.z)) {
            return OilField.EMPTY;
        }
        return this.level.getChunk(chunkPos.x, chunkPos.z).getData(plasticcraft.OIL_FIELD);
    }

    public ChunkPos chunkPos() {
        return new ChunkPos(this.worldPosition);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.plasticcraft.oil_pump");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new OilPumpMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Ticks", this.ticks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.ticks = tag.getInt("Ticks");
    }
}
