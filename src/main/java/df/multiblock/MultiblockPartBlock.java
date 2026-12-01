package df.multiblock;

import df.RealIndustry;
import df.block.SteelScaffoldingBlock;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 成型多方块外壳部件方块：
 * - 通过 ROLE + FACING + LIT 渲染多种定制工业 3D 部位造型；
 * - 右键任意部件直接打开所属机器 GUI，手持水桶右键需水机器直接注水；
 * - 破坏任意部件自动无损还原整台多方块其余部分，且掉落该格原本对应的建筑材料方块；
 * - 粉碎机颚板（CRUSHER_JAW）对掉入其中的生物造成机械绞碎伤害并解锁专属安全进度。
 */
public class MultiblockPartBlock extends Block implements EntityBlock {

    private static final ResourceKey<DamageType> CRUSHER_JAW_DAMAGE = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "crusher_jaw")
    );
    private static final ResourceLocation CRUSHER_ACCIDENT_ADVANCEMENT =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "crusher_accident");

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final EnumProperty<MultiblockPartRole> ROLE = EnumProperty.create("role", MultiblockPartRole.class);

    private static final VoxelShape SHAPE_ROLLER = Block.box(0, 0, 0, 16, 7.5, 16);
    private static final VoxelShape SHAPE_ROLLING_TUNNEL_X = Shapes.or(
            Block.box(0, 0, 0, 16, 6.5, 16),
            Block.box(0, 6.5, 0, 16, 16, 2),
            Block.box(0, 6.5, 14, 16, 16, 16),
            Block.box(0, 14, 2, 16, 16, 14)
    );
    private static final VoxelShape SHAPE_ROLLING_TUNNEL_Z = Shapes.or(
            Block.box(0, 0, 0, 16, 6.5, 16),
            Block.box(0, 6.5, 0, 2, 16, 16),
            Block.box(14, 6.5, 0, 16, 16, 16),
            Block.box(2, 14, 0, 14, 16, 16)
    );
    private static final VoxelShape SHAPE_CRUSHER_JAW = Block.box(0, 0, 0, 16, 6.0, 16);
    private static final VoxelShape SHAPE_HOPPER_N = Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 8, 0, 16, 16, 8)
    );
    private static final VoxelShape SHAPE_HOPPER_E = Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(8, 8, 0, 16, 16, 16)
    );
    private static final VoxelShape SHAPE_HOPPER_S = Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 8, 8, 16, 16, 16)
    );
    private static final VoxelShape SHAPE_HOPPER_W = Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 8, 0, 8, 16, 16)
    );
    private static final VoxelShape SHAPE_HOPPER_CORNER_N = Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 8, 0, 16, 16, 8),
            Block.box(0, 8, 8, 8, 16, 16)
    );
    private static final VoxelShape SHAPE_HOPPER_CORNER_E = Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 8, 0, 16, 16, 8),
            Block.box(8, 8, 8, 16, 16, 16)
    );
    private static final VoxelShape SHAPE_HOPPER_CORNER_S = Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 8, 8, 16, 16, 16),
            Block.box(8, 8, 0, 16, 16, 8)
    );
    private static final VoxelShape SHAPE_HOPPER_CORNER_W = Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 8, 8, 16, 16, 16),
            Block.box(0, 8, 0, 8, 16, 8)
    );
    private static final VoxelShape SHAPE_PILLAR = Block.box(3, 0, 3, 13, 16, 13);
    private static final VoxelShape SHAPE_PRESS_HEAD = Block.box(2, 4, 2, 14, 16, 14);
    private static final VoxelShape SHAPE_ARC_ELECTRODE = Shapes.or(
            Block.box(0.5, 0, 0.5, 15.5, 4.5, 15.5),
            Block.box(2.5, 4.5, 2.5, 13.5, 16, 13.5)
    );
    private static final VoxelShape SHAPE_ARC_GANTRY_N = Shapes.or(
            Block.box(2, 0, 5, 8, 15, 11),
            Block.box(8, 9, 6, 16, 13, 10)
    );
    private static final VoxelShape SHAPE_ARC_GANTRY_E = Shapes.or(
            Block.box(5, 0, 2, 11, 15, 8),
            Block.box(6, 9, 8, 10, 13, 16)
    );
    private static final VoxelShape SHAPE_ARC_GANTRY_S = Shapes.or(
            Block.box(8, 0, 5, 14, 15, 11),
            Block.box(0, 9, 6, 8, 13, 10)
    );
    private static final VoxelShape SHAPE_ARC_GANTRY_W = Shapes.or(
            Block.box(5, 0, 8, 11, 15, 14),
            Block.box(6, 9, 0, 10, 13, 8)
    );

    public MultiblockPartBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false)
                .setValue(ROLE, MultiblockPartRole.SHEETMETAL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, ROLE);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultiblockPartBlockEntity(pos, state);
    }

    private static boolean isOpenIndustrialPart(MultiblockPartRole role) {
        return role == MultiblockPartRole.SCAFFOLD_BASE
                || role == MultiblockPartRole.ROLLER_BED
                || role == MultiblockPartRole.DRUM_RING
                || role == MultiblockPartRole.HOPPER_TOP
                || role == MultiblockPartRole.HOPPER_CORNER
                || role == MultiblockPartRole.CRUSHER_JAW
                || role == MultiblockPartRole.WATER_BASIN
                || role == MultiblockPartRole.ARC_FURNACE_ELECTRODE
                || role == MultiblockPartRole.ARC_FURNACE_GANTRY;
    }

    private static boolean isConveyorLineRole(MultiblockPartRole role) {
        return role == MultiblockPartRole.ROLLER_BED || role == MultiblockPartRole.DRUM_RING;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(ROLE)) {
            case ROLLER_BED -> SHAPE_ROLLER;
            case DRUM_RING -> (state.getValue(FACING).getAxis() == Direction.Axis.Z)
                    ? SHAPE_ROLLING_TUNNEL_X
                    : SHAPE_ROLLING_TUNNEL_Z;
            case CRUSHER_JAW -> SHAPE_CRUSHER_JAW;
            case HOPPER_TOP -> switch (state.getValue(FACING)) {
                case EAST -> SHAPE_HOPPER_E;
                case SOUTH -> SHAPE_HOPPER_S;
                case WEST -> SHAPE_HOPPER_W;
                default -> SHAPE_HOPPER_N;
            };
            case HOPPER_CORNER -> switch (state.getValue(FACING)) {
                case EAST -> SHAPE_HOPPER_CORNER_E;
                case SOUTH -> SHAPE_HOPPER_CORNER_S;
                case WEST -> SHAPE_HOPPER_CORNER_W;
                default -> SHAPE_HOPPER_CORNER_N;
            };
            case PRESS_PILLAR -> SHAPE_PILLAR;
            case PRESS_HEAD -> SHAPE_PRESS_HEAD;
            case ARC_FURNACE_ELECTRODE -> SHAPE_ARC_ELECTRODE;
            case ARC_FURNACE_GANTRY -> switch (state.getValue(FACING)) {
                case EAST -> SHAPE_ARC_GANTRY_E;
                case SOUTH -> SHAPE_ARC_GANTRY_S;
                case WEST -> SHAPE_ARC_GANTRY_W;
                default -> SHAPE_ARC_GANTRY_N;
            };
            default -> Shapes.block();
        };
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (isOpenIndustrialPart(state.getValue(ROLE))) {
            return Shapes.empty();
        }
        return super.getVisualShape(state, level, pos, context);
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        if (isOpenIndustrialPart(state.getValue(ROLE))) {
            return 1.0F;
        }
        return super.getShadeBrightness(state, level, pos);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        if (isOpenIndustrialPart(state.getValue(ROLE))) {
            return true;
        }
        return super.propagatesSkylightDown(state, level, pos);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentState, Direction direction) {
        MultiblockPartRole role = state.getValue(ROLE);
        if (role == MultiblockPartRole.SCAFFOLD_BASE
                && direction.getAxis().isHorizontal()
                && SteelScaffoldingBlock.isScaffoldingLike(adjacentState)) {
            return true;
        }
        if (isConveyorLineRole(role)
                && adjacentState.is(this)
                && isConveyorLineRole(adjacentState.getValue(ROLE))) {
            Direction facing = state.getValue(FACING);
            if (adjacentState.getValue(FACING) == facing
                    && (direction == facing.getClockWise() || direction == facing.getCounterClockWise())) {
                return true;
            }
        }
        return super.skipRendering(state, adjacentState, direction);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.WATER_BUCKET) && level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            BlockPos ctrlPos = partBe.getControllerPos();
            if (ctrlPos != null && level.getBlockEntity(ctrlPos) instanceof IndustrialMachineBlockEntity machine) {
                if (machine.tryFillWaterBucket(player, hand, stack)) {
                    return ItemInteractionResult.sidedSuccess(level.isClientSide);
                }
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            BlockPos ctrlPos = partBe.getControllerPos();
            if (ctrlPos != null && level.getBlockEntity(ctrlPos) instanceof IndustrialMachineBlockEntity machine) {
                if (!level.isClientSide) {
                    player.openMenu(machine, buf -> {
                        buf.writeBlockPos(ctrlPos);
                        buf.writeUtf(machine.getMachineType().id());
                    });
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            Block orig = partBe.getOriginalBlock();
            if (orig != Blocks.AIR) {
                return new ItemStack(orig);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative()
                && level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            Block orig = partBe.getOriginalBlock();
            if (orig != Blocks.AIR) {
                Block.popResource(level, pos, new ItemStack(orig));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (state.getValue(ROLE) == MultiblockPartRole.CRUSHER_JAW) {
            if (entity instanceof LivingEntity) {
                entity.makeStuckInBlock(state, new Vec3(0.45D, 0.25D, 0.45D));
            }
            applyCrusherJawDamage(level, pos, state, entity);
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (state.getValue(ROLE) == MultiblockPartRole.CRUSHER_JAW) {
            applyCrusherJawDamage(level, pos, state, entity);
        }
    }

    private static void applyCrusherJawDamage(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level.isClientSide || !(entity instanceof LivingEntity living) || !living.isAlive()) {
            return;
        }
        boolean running = state.getValue(LIT);
        int interval = running ? 8 : 12;
        if ((living.tickCount % interval) != 0) {
            return;
        }

        if (living instanceof ServerPlayer player) {
            AdvancementHolder adv = player.server.getAdvancements().get(CRUSHER_ACCIDENT_ADVANCEMENT);
            if (adv != null) {
                AdvancementProgress progress = player.getAdvancements().getOrStartProgress(adv);
                if (!progress.isDone()) {
                    for (String criterion : progress.getRemainingCriteria()) {
                        player.getAdvancements().award(adv, criterion);
                    }
                }
            }
        }

        DamageSource source = level.registryAccess().registry(Registries.DAMAGE_TYPE)
                .flatMap(reg -> reg.getHolder(CRUSHER_JAW_DAMAGE))
                .map(DamageSource::new)
                .orElseGet(() -> level.damageSources().cramming());
        float damage = running ? 6.0F : 2.5F;
        if (living.hurt(source, damage) && level instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS,
                    running ? 0.85F : 0.45F, running ? 0.8F : 1.1F);
            serverLevel.sendParticles(ParticleTypes.CRIT,
                    living.getX(), pos.getY() + 0.45D, living.getZ(),
                    running ? 8 : 4, 0.25D, 0.1D, 0.25D, 0.08D);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        BlockPos ctrlPos = null;
        if (!state.is(newState.getBlock())
                && !MultiblockPattern.isMultiblockBlock(newState)
                && level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity partBe) {
            ctrlPos = partBe.getControllerPos();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (ctrlPos != null && level instanceof ServerLevel serverLevel && !MultiblockPattern.isDisassembling()) {
            MultiblockPattern.disassembleByController(serverLevel, ctrlPos, pos);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        MultiblockPartRole role = state.getValue(ROLE);
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;

        if (role == MultiblockPartRole.ARC_FURNACE_ELECTRODE) {
            for (int i = 0; i < 4; i++) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                        cx + (random.nextDouble() - 0.5) * 0.55,
                        pos.getY() + 0.35 + random.nextDouble() * 0.55,
                        cz + (random.nextDouble() - 0.5) * 0.55,
                        (random.nextDouble() - 0.5) * 0.08,
                        0.05 + random.nextDouble() * 0.06,
                        (random.nextDouble() - 0.5) * 0.08);
            }
            if (random.nextFloat() < 0.55F) {
                level.addParticle(ParticleTypes.END_ROD,
                        cx + (random.nextDouble() - 0.5) * 0.32,
                        pos.getY() + 0.45,
                        cz + (random.nextDouble() - 0.5) * 0.32,
                        (random.nextDouble() - 0.5) * 0.02,
                        0.03 + random.nextDouble() * 0.03,
                        (random.nextDouble() - 0.5) * 0.02);
            }
            if (random.nextFloat() < 0.35F) {
                level.addParticle(ParticleTypes.SMOKE, cx, pos.getY() + 1.05, cz, 0, 0.045, 0);
            }
        } else if (role == MultiblockPartRole.ARC_FURNACE_DOOR && random.nextFloat() < 0.5F) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                    cx + (random.nextDouble() - 0.5) * 0.6,
                    cy + (random.nextDouble() - 0.5) * 0.35,
                    cz + (random.nextDouble() - 0.5) * 0.6,
                    (random.nextDouble() - 0.5) * 0.05,
                    0.02,
                    (random.nextDouble() - 0.5) * 0.05);
            if (random.nextFloat() < 0.4F) {
                level.addParticle(ParticleTypes.LAVA, cx, cy, cz, 0, 0.04, 0);
            }
        } else if (role == MultiblockPartRole.KILN_BURNER && random.nextFloat() < 0.35F) {
            level.addParticle(ParticleTypes.SMOKE, cx, pos.getY() + 1.05, cz, 0, 0.04, 0);
            level.addParticle(ParticleTypes.FLAME,
                    cx + (random.nextDouble() - 0.5) * 0.5,
                    cy,
                    cz + (random.nextDouble() - 0.5) * 0.5,
                    0, 0.01, 0);
        } else if (role == MultiblockPartRole.WATER_BASIN && random.nextFloat() < 0.4F) {
            level.addParticle(ParticleTypes.SPLASH,
                    cx + (random.nextDouble() - 0.5) * 0.6,
                    pos.getY() + 0.95,
                    cz + (random.nextDouble() - 0.5) * 0.6,
                    0, 0.08, 0);
        } else if ((role == MultiblockPartRole.HOPPER_TOP || role == MultiblockPartRole.CRUSHER_JAW) && random.nextFloat() < 0.25F) {
            level.addParticle(ParticleTypes.SMOKE, cx, pos.getY() + (role == MultiblockPartRole.CRUSHER_JAW ? 0.65 : 1.02), cz, 0, 0.025, 0);
        }
    }
}
