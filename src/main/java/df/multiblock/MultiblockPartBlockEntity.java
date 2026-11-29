package df.multiblock;

import df.io.MachinePortSlot;
import df.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 零 tick 轻量级多方块部件实体：
 * 仅持久化保存所属主控块坐标与成型前的原始建筑方块 ID，
 * 实现 O(1) 点击转发主控 GUI、相邻多方块零串台解体、以及 100% 精准原材料掉落。
 */
public class MultiblockPartBlockEntity extends BlockEntity {

    @Nullable
    private BlockPos controllerPos;
    private String originalBlockId = "";
    @Nullable
    private MachinePortSlot portSlot;

    public MultiblockPartBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MULTIBLOCK_PART_BE.get(), pos, state);
    }

    public void configure(BlockPos controllerPos, Block originalBlock) {
        configure(controllerPos, originalBlock, null);
    }

    public void configure(BlockPos controllerPos, Block originalBlock, @Nullable MachinePortSlot portSlot) {
        this.controllerPos = controllerPos.immutable();
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(originalBlock);
        this.originalBlockId = key != null ? key.toString() : "";
        this.portSlot = portSlot;
        this.setChanged();
    }

    @Nullable
    public BlockPos getControllerPos() {
        return this.controllerPos;
    }

    @Nullable
    public MachinePortSlot getPortSlot() {
        return this.portSlot;
    }

    public Block getOriginalBlock() {
        if (this.originalBlockId == null || this.originalBlockId.isEmpty()) {
            return Blocks.AIR;
        }
        ResourceLocation id = ResourceLocation.tryParse(this.originalBlockId);
        if (id == null) {
            return Blocks.AIR;
        }
        return BuiltInRegistries.BLOCK.get(id);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.controllerPos != null) {
            tag.putInt("CtrlX", this.controllerPos.getX());
            tag.putInt("CtrlY", this.controllerPos.getY());
            tag.putInt("CtrlZ", this.controllerPos.getZ());
            tag.putBoolean("HasCtrl", true);
        }
        if (this.originalBlockId != null && !this.originalBlockId.isEmpty()) {
            tag.putString("OrigBlock", this.originalBlockId);
        }
        if (this.portSlot != null) {
            tag.putString("PortSlot", this.portSlot.getSerializedName());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.getBoolean("HasCtrl")) {
            this.controllerPos = new BlockPos(tag.getInt("CtrlX"), tag.getInt("CtrlY"), tag.getInt("CtrlZ"));
        } else {
            this.controllerPos = null;
        }
        this.originalBlockId = tag.getString("OrigBlock");
        this.portSlot = tag.contains("PortSlot") ? MachinePortSlot.byName(tag.getString("PortSlot")) : null;
    }
}
