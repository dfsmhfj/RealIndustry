package df.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import df.RealIndustry;
import df.block.IndustrialTankBlock;
import df.block.IndustrialTankBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** 用连续圆柱几何绘制 5×3×3 卧式储罐，避免普通盒体模型产生方罐感。 */
public final class IndustrialTankRenderer implements BlockEntityRenderer<IndustrialTankBlockEntity> {
    private static final ResourceLocation SHELL =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_shell.png");
    private static final ResourceLocation END =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_end.png");
    private static final ResourceLocation SUPPORT =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_support.png");
    private static final ResourceLocation TRIM =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_trim.png");
    private static final ResourceLocation INPUT =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_input.png");
    private static final ResourceLocation OUTPUT =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_output.png");

    private static final int SEGMENTS = 20;
    private static final float CENTER_Y = 24.0F;
    private static final float RADIUS = 16.0F;

    public IndustrialTankRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(IndustrialTankBlockEntity tank, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = tank.getBlockState().getValue(IndustrialTankBlock.FACING);
        float yaw = switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };

        pose.pushPose();
        pose.translate(0.5D, 0.0D, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        PoseStack.Pose transform = pose.last();

        // 顶点缓冲必须按 RenderType 分组：取得新缓冲会提交上一种缓冲，不能提前缓存多个 consumer。
        VertexConsumer shell = buffers.getBuffer(RenderType.entityCutoutNoCull(SHELL));
        cylinder(shell, transform, -28.0F, 28.0F, RADIUS, packedLight, packedOverlay);

        VertexConsumer support = buffers.getBuffer(RenderType.entityCutoutNoCull(SUPPORT));
        box(support, transform, -30.0F, 0.0F, -13.0F, -16.0F, 4.0F, 13.0F, packedLight, packedOverlay);
        box(support, transform, 16.0F, 0.0F, -13.0F, 30.0F, 4.0F, 13.0F, packedLight, packedOverlay);
        box(support, transform, -27.0F, 4.0F, -6.0F, -19.0F, 8.0F, 6.0F, packedLight, packedOverlay);
        box(support, transform, 19.0F, 4.0F, -6.0F, 27.0F, 8.0F, 6.0F, packedLight, packedOverlay);
        box(support, transform, -27.0F, 4.0F, -9.0F, -19.0F, 10.0F, -6.0F, packedLight, packedOverlay);
        box(support, transform, -27.0F, 4.0F, 6.0F, -19.0F, 10.0F, 9.0F, packedLight, packedOverlay);
        box(support, transform, 19.0F, 4.0F, -9.0F, 27.0F, 10.0F, -6.0F, packedLight, packedOverlay);
        box(support, transform, 19.0F, 4.0F, 6.0F, 27.0F, 10.0F, 9.0F, packedLight, packedOverlay);
        box(support, transform, -27.0F, 4.0F, -12.0F, -19.0F, 11.0F, -9.0F, packedLight, packedOverlay);
        box(support, transform, -27.0F, 4.0F, 9.0F, -19.0F, 11.0F, 12.0F, packedLight, packedOverlay);
        box(support, transform, 19.0F, 4.0F, -12.0F, 27.0F, 11.0F, -9.0F, packedLight, packedOverlay);
        box(support, transform, 19.0F, 4.0F, 9.0F, 27.0F, 11.0F, 12.0F, packedLight, packedOverlay);
        box(support, transform, -6.0F, 39.0F, -6.0F, 6.0F, 42.0F, 6.0F, packedLight, packedOverlay);
        box(support, transform, -7.0F, 46.0F, -2.0F, 7.0F, 48.0F, 2.0F, packedLight, packedOverlay);

        VertexConsumer end = buffers.getBuffer(RenderType.entityCutoutNoCull(END));
        cylinder(end, transform, -32.0F, -28.0F, 14.0F, packedLight, packedOverlay);
        cylinder(end, transform, -36.0F, -32.0F, 10.0F, packedLight, packedOverlay);
        cylinder(end, transform, -40.0F, -36.0F, 6.0F, packedLight, packedOverlay);
        cylinder(end, transform, 28.0F, 32.0F, 14.0F, packedLight, packedOverlay);
        cylinder(end, transform, 32.0F, 36.0F, 10.0F, packedLight, packedOverlay);
        cylinder(end, transform, 36.0F, 40.0F, 6.0F, packedLight, packedOverlay);
        annulus(end, transform, -28.0F, 14.0F, 16.0F, -1, packedLight, packedOverlay);
        annulus(end, transform, -32.0F, 10.0F, 14.0F, -1, packedLight, packedOverlay);
        annulus(end, transform, -36.0F, 6.0F, 10.0F, -1, packedLight, packedOverlay);
        annulus(end, transform, 28.0F, 14.0F, 16.0F, 1, packedLight, packedOverlay);
        annulus(end, transform, 32.0F, 10.0F, 14.0F, 1, packedLight, packedOverlay);
        annulus(end, transform, 36.0F, 6.0F, 10.0F, 1, packedLight, packedOverlay);
        disk(end, transform, -40.0F, 6.0F, -1, packedLight, packedOverlay);
        disk(end, transform, 40.0F, 6.0F, 1, packedLight, packedOverlay);

        VertexConsumer trim = buffers.getBuffer(RenderType.entityCutoutNoCull(TRIM));
        box(trim, transform, -5.0F, 42.0F, -5.0F, 5.0F, 46.0F, 5.0F, packedLight, packedOverlay);
        box(trim, transform, -4.0F, 10.0F, -18.0F, 4.0F, 16.0F, -14.0F, packedLight, packedOverlay);
        box(trim, transform, -4.0F, 10.0F, 14.0F, 4.0F, 16.0F, 18.0F, packedLight, packedOverlay);

        VertexConsumer input = buffers.getBuffer(RenderType.entityCutoutNoCull(INPUT));
        box(input, transform, -5.0F, 4.0F, -24.0F, 5.0F, 10.0F, -18.0F, packedLight, packedOverlay);

        VertexConsumer output = buffers.getBuffer(RenderType.entityCutoutNoCull(OUTPUT));
        box(output, transform, -5.0F, 4.0F, 18.0F, 5.0F, 10.0F, 24.0F, packedLight, packedOverlay);

        pose.popPose();
    }

    private static void cylinder(VertexConsumer consumer, PoseStack.Pose pose, float x0, float x1,
                                 float radius, int light, int overlay) {
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / SEGMENTS);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / SEGMENTS);
            float y0 = CENTER_Y + radius * Mth.cos(a0);
            float z0 = radius * Mth.sin(a0);
            float y1 = CENTER_Y + radius * Mth.cos(a1);
            float z1 = radius * Mth.sin(a1);
            float mid = (a0 + a1) * 0.5F;
            float nx = 0.0F;
            float ny = Mth.cos(mid);
            float nz = Mth.sin(mid);
            float shade = Mth.clamp(0.82F + ny * 0.16F + nz * 0.02F, 0.62F, 1.0F);
            vertex(consumer, pose, x0, y0, z0, 0.0F, (float) i / SEGMENTS, nx, ny, nz, shade, light, overlay);
            vertex(consumer, pose, x0, y1, z1, 0.0F, (float) (i + 1) / SEGMENTS, nx, ny, nz, shade, light, overlay);
            vertex(consumer, pose, x1, y1, z1, 1.0F, (float) (i + 1) / SEGMENTS, nx, ny, nz, shade, light, overlay);
            vertex(consumer, pose, x1, y0, z0, 1.0F, (float) i / SEGMENTS, nx, ny, nz, shade, light, overlay);
        }
    }

    private static void annulus(VertexConsumer consumer, PoseStack.Pose pose, float x, float inner, float outer,
                                int sign, int light, int overlay) {
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / SEGMENTS);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / SEGMENTS);
            float cy0 = CENTER_Y + inner * Mth.cos(a0);
            float cz0 = inner * Mth.sin(a0);
            float cy1 = CENTER_Y + inner * Mth.cos(a1);
            float cz1 = inner * Mth.sin(a1);
            float oy0 = CENTER_Y + outer * Mth.cos(a0);
            float oz0 = outer * Mth.sin(a0);
            float oy1 = CENTER_Y + outer * Mth.cos(a1);
            float oz1 = outer * Mth.sin(a1);
            float shade = sign < 0 ? 0.88F : 0.91F;
            vertex(consumer, pose, x, oy0, oz0, 0.0F, 1.0F, sign, 0, 0, shade, light, overlay);
            vertex(consumer, pose, x, cy0, cz0, 0.0F, 0.0F, sign, 0, 0, shade, light, overlay);
            vertex(consumer, pose, x, cy1, cz1, 1.0F, 0.0F, sign, 0, 0, shade, light, overlay);
            vertex(consumer, pose, x, oy1, oz1, 1.0F, 1.0F, sign, 0, 0, shade, light, overlay);
        }
    }

    private static void disk(VertexConsumer consumer, PoseStack.Pose pose, float x, float radius,
                             int sign, int light, int overlay) {
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / SEGMENTS);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / SEGMENTS);
            float y0 = CENTER_Y + radius * Mth.cos(a0);
            float z0 = radius * Mth.sin(a0);
            float y1 = CENTER_Y + radius * Mth.cos(a1);
            float z1 = radius * Mth.sin(a1);
            float shade = sign < 0 ? 0.86F : 0.89F;
            vertex(consumer, pose, x, CENTER_Y, 0.0F, 0.5F, 0.5F, sign, 0, 0, shade, light, overlay);
            vertex(consumer, pose, x, y0, z0, 0.5F + Mth.cos(a0) * 0.5F,
                    0.5F + Mth.sin(a0) * 0.5F, sign, 0, 0, shade, light, overlay);
            vertex(consumer, pose, x, y1, z1, 0.5F + Mth.cos(a1) * 0.5F,
                    0.5F + Mth.sin(a1) * 0.5F, sign, 0, 0, shade, light, overlay);
            vertex(consumer, pose, x, y1, z1, 0.5F + Mth.cos(a1) * 0.5F,
                    0.5F + Mth.sin(a1) * 0.5F, sign, 0, 0, shade, light, overlay);
        }
    }

    private static void box(VertexConsumer consumer, PoseStack.Pose pose,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            int light, int overlay) {
        quad(consumer, pose, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0,
                0, 0, -1, 0.78F, light, overlay);
        quad(consumer, pose, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1,
                0, 0, 1, 0.70F, light, overlay);
        quad(consumer, pose, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1,
                -1, 0, 0, 0.76F, light, overlay);
        quad(consumer, pose, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0,
                1, 0, 0, 0.76F, light, overlay);
        quad(consumer, pose, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1,
                0, 1, 0, 1.0F, light, overlay);
        quad(consumer, pose, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0,
                0, -1, 0, 0.52F, light, overlay);
    }

    private static void quad(VertexConsumer consumer, PoseStack.Pose pose,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, float shade, int light, int overlay) {
        vertex(consumer, pose, ax, ay, az, 0.0F, 1.0F, nx, ny, nz, shade, light, overlay);
        vertex(consumer, pose, bx, by, bz, 1.0F, 1.0F, nx, ny, nz, shade, light, overlay);
        vertex(consumer, pose, cx, cy, cz, 1.0F, 0.0F, nx, ny, nz, shade, light, overlay);
        vertex(consumer, pose, dx, dy, dz, 0.0F, 0.0F, nx, ny, nz, shade, light, overlay);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, float shade, int light, int overlay) {
        consumer.addVertex(pose, x / 16.0F, y / 16.0F, z / 16.0F)
                .setColor(shade, shade, shade, 1.0F)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(IndustrialTankBlockEntity tank) {
        return new AABB(tank.getBlockPos()).inflate(3.0D, 0.0D, 3.0D)
                .expandTowards(0.0D, 3.0D, 0.0D);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
