package df;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 抽油机的菜单。没有物品槽，只负责把区块油田数据同步到客户端。
 */
public class OilPumpMenu extends AbstractContainerMenu {

    // ContainerData 每个槽位仅同步 16-bit short，将每个 32-bit int 拆分为高/低 16 位避免溢出
    public static final int DATA_REMAINING_HI = 0;
    public static final int DATA_REMAINING_LO = 1;
    public static final int DATA_CAPACITY_HI = 2;
    public static final int DATA_CAPACITY_LO = 3;
    public static final int DATA_CHUNK_X_HI = 4;
    public static final int DATA_CHUNK_X_LO = 5;
    public static final int DATA_CHUNK_Z_HI = 6;
    public static final int DATA_CHUNK_Z_LO = 7;
    public static final int DATA_COUNT = 8;

    private final OilPumpBlockEntity blockEntity;
    private final ContainerData data;
    private final ChunkPos chunkPos;

    /** 服务端构造：直接读取方块实体。 */
    public OilPumpMenu(int containerId, Inventory inventory, OilPumpBlockEntity blockEntity) {
        super(RealIndustry.OIL_PUMP_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.chunkPos = blockEntity.chunkPos();
        this.data = new ContainerData() {
            @Override
            public int get(int index) {
                OilField field = blockEntity.oilField();
                return switch (index) {
                    case DATA_REMAINING_HI -> (field.remaining() >>> 16) & 0xFFFF;
                    case DATA_REMAINING_LO -> field.remaining() & 0xFFFF;
                    case DATA_CAPACITY_HI -> (field.capacity() >>> 16) & 0xFFFF;
                    case DATA_CAPACITY_LO -> field.capacity() & 0xFFFF;
                    case DATA_CHUNK_X_HI -> (chunkPos.x >>> 16) & 0xFFFF;
                    case DATA_CHUNK_X_LO -> chunkPos.x & 0xFFFF;
                    case DATA_CHUNK_Z_HI -> (chunkPos.z >>> 16) & 0xFFFF;
                    default -> chunkPos.z & 0xFFFF;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
        this.addDataSlots(this.data);
    }

    /** 客户端构造：数值由服务端同步过来。 */
    public OilPumpMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        super(RealIndustry.OIL_PUMP_MENU.get(), containerId);
        this.blockEntity = null;
        this.chunkPos = ChunkPos.ZERO;
        this.data = new SimpleContainerData(DATA_COUNT);
        this.addDataSlots(this.data);
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.blockEntity == null) {
            // 客户端不做校验，交给服务端
            return true;
        }
        if (this.blockEntity.getLevel() == null) {
            return false;
        }
        return player.distanceToSqr(Vec3.atCenterOf(this.blockEntity.getBlockPos())) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // 没有物品槽，无需搬运
        return ItemStack.EMPTY;
    }

    private int readInt32(int hiIndex, int loIndex) {
        return ((this.data.get(hiIndex) & 0xFFFF) << 16) | (this.data.get(loIndex) & 0xFFFF);
    }

    public int remaining() {
        return readInt32(DATA_REMAINING_HI, DATA_REMAINING_LO);
    }

    public int capacity() {
        return readInt32(DATA_CAPACITY_HI, DATA_CAPACITY_LO);
    }

    public int chunkX() {
        return readInt32(DATA_CHUNK_X_HI, DATA_CHUNK_X_LO);
    }

    public int chunkZ() {
        return readInt32(DATA_CHUNK_Z_HI, DATA_CHUNK_Z_LO);
    }
}
