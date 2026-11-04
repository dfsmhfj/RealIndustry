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

    public static final int DATA_REMAINING = 0;
    public static final int DATA_CAPACITY = 1;
    public static final int DATA_CHUNK_X = 2;
    public static final int DATA_CHUNK_Z = 3;
    public static final int DATA_COUNT = 4;

    private final OilPumpBlockEntity blockEntity;
    private final ContainerData data;
    private final ChunkPos chunkPos;

    /** 服务端构造：直接读取方块实体。 */
    public OilPumpMenu(int containerId, Inventory inventory, OilPumpBlockEntity blockEntity) {
        super(plasticcraft.OIL_PUMP_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.chunkPos = blockEntity.chunkPos();
        this.data = new ContainerData() {
            @Override
            public int get(int index) {
                OilField field = blockEntity.oilField();
                return switch (index) {
                    case DATA_REMAINING -> field.remaining();
                    case DATA_CAPACITY -> field.capacity();
                    case DATA_CHUNK_X -> chunkPos.x;
                    default -> chunkPos.z;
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
        super(plasticcraft.OIL_PUMP_MENU.get(), containerId);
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

    public int remaining() {
        return this.data.get(DATA_REMAINING);
    }

    public int capacity() {
        return this.data.get(DATA_CAPACITY);
    }

    public int chunkX() {
        return this.data.get(DATA_CHUNK_X);
    }

    public int chunkZ() {
        return this.data.get(DATA_CHUNK_Z);
    }
}
