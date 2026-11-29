package df.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 聚集地石圈篝火方块：自带柔和光照、贴合石圈与柴堆的复合碰撞箱，以及客户端营火烟雾与木柴噼啪氛围效果。
 */
public class GatheringPlaceBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1.0, 0.0, 1.0, 15.0, 2.5, 15.0),
            Block.box(3.5, 0.0, 3.5, 12.5, 8.5, 12.5)
    );

    public GatheringPlaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(10) == 0) {
            level.playLocalSound(
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    SoundEvents.CAMPFIRE_CRACKLE,
                    SoundSource.BLOCKS,
                    0.5F + random.nextFloat(),
                    random.nextFloat() * 0.7F + 0.6F,
                    false
            );
        }
        if (random.nextInt(3) == 0) {
            level.addAlwaysVisibleParticle(
                    ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    true,
                    pos.getX() + 0.5 + random.nextDouble() / 4.0 * (random.nextBoolean() ? 1 : -1),
                    pos.getY() + 0.65 + random.nextDouble() * 0.25,
                    pos.getZ() + 0.5 + random.nextDouble() / 4.0 * (random.nextBoolean() ? 1 : -1),
                    0.0,
                    0.06,
                    0.0
            );
        }
        if (random.nextInt(6) == 0) {
            level.addParticle(
                    ParticleTypes.LAVA,
                    pos.getX() + 0.5,
                    pos.getY() + 0.55,
                    pos.getZ() + 0.5,
                    random.nextFloat() / 2.5F,
                    5.0E-5,
                    random.nextFloat() / 2.5F
            );
        }
    }
}
