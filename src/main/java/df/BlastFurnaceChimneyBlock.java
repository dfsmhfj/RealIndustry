package df;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 多方块高炉烟囱砖：水平方向缩小为约 2/3 宽度（10x16x10 居中柱体）；
 * 工作态（LIT=true）时顶部渲染熊熊动态火焰并喷出火星与浓烟。
 */
public class BlastFurnaceChimneyBlock extends BlastFurnacePartBlock {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Block.box(3.0D, 0.0D, 3.0D, 13.0D, 16.0D, 13.0D);

    public BlastFurnaceChimneyBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 1.05D;
        double cz = pos.getZ() + 0.5D;

        // 熊熊火焰火星与上升黑烟
        for (int i = 0; i < 2; i++) {
            double ox = (random.nextDouble() - 0.5D) * 0.36D;
            double oz = (random.nextDouble() - 0.5D) * 0.36D;
            level.addParticle(ParticleTypes.FLAME, cx + ox, cy + random.nextDouble() * 0.35D, cz + oz, 0.0D, 0.05D + random.nextDouble() * 0.05D, 0.0D);
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.LAVA, cx + (random.nextDouble() - 0.5D) * 0.25D, cy + 0.15D, cz + (random.nextDouble() - 0.5D) * 0.25D, 0.0D, 0.08D, 0.0D);
        }
        level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx + (random.nextDouble() - 0.5D) * 0.2D, cy + 0.65D, cz + (random.nextDouble() - 0.5D) * 0.2D, 0.0D, 0.07D, 0.0D);
    }
}
