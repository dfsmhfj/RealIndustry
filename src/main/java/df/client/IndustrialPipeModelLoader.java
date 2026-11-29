package df.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import df.RealIndustry;
import df.block.IndustrialPipeBlock;
import df.block.IndustrialPipeBlockEntity;
import df.block.PipeConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;

/**
 * 3D 六向 MEK 风格动态工业管道模型加载器：
 * 在零 BlockState 状态爆炸前提下，依据 IndustrialPipeBlockEntity.CONNECTIONS_PROPERTY
 * 实时组合标准连接臂 (6×6)、抽取大接头 (10×10 变大)、注入小接头 (4×4 变小) 或删除断开方向。
 */
public final class IndustrialPipeModelLoader implements IGeometryLoader<IndustrialPipeModelLoader.PipeGeometry> {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "industrial_pipe");

    @Override
    public PipeGeometry read(JsonObject json, JsonDeserializationContext context) throws JsonParseException {
        String material = GsonHelper.getAsString(json, "material");
        return new PipeGeometry(material);
    }

    public static final class PipeGeometry implements IUnbakedGeometry<PipeGeometry> {
        private final ResourceLocation coreLoc;
        private final ResourceLocation junctionLoc;
        private final ResourceLocation endFlangeLoc;
        private final ResourceLocation armLoc;
        private final ResourceLocation armPullLoc;
        private final ResourceLocation armPushLoc;

        public PipeGeometry(String material) {
            String prefix = "block/" + material + "_pipe_";
            this.coreLoc = ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, prefix + "core");
            this.junctionLoc = ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, prefix + "junction");
            this.endFlangeLoc = ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, prefix + "end_flange");
            this.armLoc = ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, prefix + "arm");
            this.armPullLoc = ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, prefix + "arm_pull");
            this.armPushLoc = ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, prefix + "arm_push");
        }

        @Override
        public void resolveParents(Function<ResourceLocation, UnbakedModel> modelGetter, IGeometryBakingContext context) {
            for (ResourceLocation loc : List.of(coreLoc, junctionLoc, endFlangeLoc, armLoc, armPullLoc, armPushLoc)) {
                UnbakedModel model = modelGetter.apply(loc);
                if (model != null) {
                    model.resolveParents(modelGetter);
                }
            }
        }

        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                               Function<Material, TextureAtlasSprite> spriteGetter,
                               ModelState modelState, ItemOverrides overrides) {
            BakedModel junction = baker.bake(junctionLoc, BlockModelRotation.X0_Y0, spriteGetter);
            BakedModel coreZ = baker.bake(coreLoc, BlockModelRotation.X0_Y0, spriteGetter);
            BakedModel coreX = baker.bake(coreLoc, BlockModelRotation.X0_Y90, spriteGetter);
            BakedModel coreY = baker.bake(coreLoc, BlockModelRotation.X90_Y0, spriteGetter);

            BakedModel[] armNormal = new BakedModel[6];
            BakedModel[] armPull = new BakedModel[6];
            BakedModel[] armPush = new BakedModel[6];
            BakedModel[] endFlange = new BakedModel[6];

            for (Direction dir : Direction.values()) {
                int i = dir.ordinal();
                BlockModelRotation armRot = armRotation(dir);
                armNormal[i] = baker.bake(armLoc, armRot, spriteGetter);
                armPull[i] = baker.bake(armPullLoc, armRot, spriteGetter);
                armPush[i] = baker.bake(armPushLoc, armRot, spriteGetter);
                endFlange[i] = baker.bake(endFlangeLoc, endFlangeRotation(dir), spriteGetter);
            }

            TextureAtlasSprite particle = spriteGetter.apply(context.getMaterial("particle"));
            return new PipeBakedModel(
                    junction, coreZ, coreX, coreY,
                    armNormal, armPull, armPush, endFlange,
                    particle, context.getTransforms(), overrides
            );
        }

        private static BlockModelRotation armRotation(Direction dir) {
            return switch (dir) {
                case NORTH -> BlockModelRotation.X0_Y0;
                case EAST -> BlockModelRotation.X0_Y90;
                case SOUTH -> BlockModelRotation.X0_Y180;
                case WEST -> BlockModelRotation.X0_Y270;
                case UP -> BlockModelRotation.X270_Y0;
                case DOWN -> BlockModelRotation.X90_Y0;
            };
        }

        /** 单端连接时，在另一侧裸露端口封上端头小法兰。 */
        private static BlockModelRotation endFlangeRotation(Direction connectedDir) {
            return switch (connectedDir) {
                case SOUTH -> BlockModelRotation.X0_Y0;
                case WEST -> BlockModelRotation.X0_Y90;
                case NORTH -> BlockModelRotation.X0_Y180;
                case EAST -> BlockModelRotation.X0_Y270;
                case DOWN -> BlockModelRotation.X270_Y0;
                case UP -> BlockModelRotation.X90_Y0;
            };
        }
    }

    private static final class PipeBakedModel implements IDynamicBakedModel {
        private static final ChunkRenderTypeSet CUTOUT = ChunkRenderTypeSet.of(RenderType.cutout());

        private final BakedModel junction;
        private final BakedModel coreZ;
        private final BakedModel coreX;
        private final BakedModel coreY;
        private final BakedModel[] armNormal;
        private final BakedModel[] armPull;
        private final BakedModel[] armPush;
        private final BakedModel[] endFlange;
        private final TextureAtlasSprite particle;
        private final ItemTransforms transforms;
        private final ItemOverrides overrides;

        private PipeBakedModel(BakedModel junction, BakedModel coreZ, BakedModel coreX, BakedModel coreY,
                               BakedModel[] armNormal, BakedModel[] armPull, BakedModel[] armPush, BakedModel[] endFlange,
                               TextureAtlasSprite particle, ItemTransforms transforms, ItemOverrides overrides) {
            this.junction = junction;
            this.coreZ = coreZ;
            this.coreX = coreX;
            this.coreY = coreY;
            this.armNormal = armNormal;
            this.armPull = armPull;
            this.armPush = armPush;
            this.endFlange = endFlange;
            this.particle = particle;
            this.transforms = transforms;
            this.overrides = overrides;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                                        ModelData extraData, @Nullable RenderType renderType) {
            PipeConnection[] conns = extraData.get(IndustrialPipeBlockEntity.CONNECTIONS_PROPERTY);
            if (conns == null || conns.length != 6) {
                conns = new PipeConnection[6];
                for (Direction d : Direction.values()) {
                    boolean c = state != null && state.hasProperty(IndustrialPipeBlock.propertyFor(d))
                            && state.getValue(IndustrialPipeBlock.propertyFor(d));
                    conns[d.ordinal()] = c ? PipeConnection.NORMAL : PipeConnection.NONE;
                }
            }

            boolean n = conns[Direction.NORTH.ordinal()].isConnected();
            boolean s = conns[Direction.SOUTH.ordinal()].isConnected();
            boolean e = conns[Direction.EAST.ordinal()].isConnected();
            boolean w = conns[Direction.WEST.ordinal()].isConnected();
            boolean u = conns[Direction.UP.ordinal()].isConnected();
            boolean d = conns[Direction.DOWN.ordinal()].isConnected();
            int count = (n ? 1 : 0) + (s ? 1 : 0) + (e ? 1 : 0) + (w ? 1 : 0) + (u ? 1 : 0) + (d ? 1 : 0);
            boolean straight = (count == 2) && ((n && s) || (e && w) || (u && d));
            boolean isJunction = (state != null && state.hasProperty(IndustrialPipeBlock.JUNCTION)
                    && state.getValue(IndustrialPipeBlock.JUNCTION))
                    || count == 0
                    || (!straight && count >= 2);

            List<BakedQuad> quads = new ArrayList<>();
            if (isJunction) {
                addQuads(quads, junction, state, side, rand, extraData, renderType);
            } else if (e || w) {
                addQuads(quads, coreX, state, side, rand, extraData, renderType);
            } else if (u || d) {
                addQuads(quads, coreY, state, side, rand, extraData, renderType);
            } else {
                addQuads(quads, coreZ, state, side, rand, extraData, renderType);
            }

            if (!isJunction && count == 1) {
                for (Direction dir : Direction.values()) {
                    if (conns[dir.ordinal()].isConnected()) {
                        addQuads(quads, endFlange[dir.ordinal()], state, side, rand, extraData, renderType);
                        break;
                    }
                }
            }

            for (Direction dir : Direction.values()) {
                int i = dir.ordinal();
                PipeConnection mode = conns[i];
                BakedModel part = switch (mode) {
                    case NORMAL -> armNormal[i];
                    case PULL -> armPull[i];
                    case PUSH -> armPush[i];
                    case NONE -> null;
                };
                if (part != null) {
                    addQuads(quads, part, state, side, rand, extraData, renderType);
                }
            }
            return quads;
        }

        private static void addQuads(List<BakedQuad> out, @Nullable BakedModel part, @Nullable BlockState state,
                                     @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType rt) {
            if (part != null) {
                out.addAll(part.getQuads(state, side, rand, data, rt));
            }
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
            return CUTOUT;
        }

        @Override
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return this.particle;
        }

        @Override
        public ItemTransforms getTransforms() {
            return this.transforms;
        }

        @Override
        public ItemOverrides getOverrides() {
            return this.overrides;
        }
    }
}
