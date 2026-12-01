package df.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import df.RealIndustry;
import df.block.IndustrialTankBlock;
import df.block.IndustrialTankBlockEntity;
import df.io.TankPortMode;
import df.io.TankPortSlot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * 5×3×3 卧式工业储罐渲染器（罐车圆筒本体 + 双座落地鞍形工业钢支架 + 6 个可自定义实时变色流体接口）：
 * - 正面 2 接口（前左 x=+16 / 前右 x=-16）、背面 2 接口（后左/后右）、顶部 1 接口（穹顶正中 y=48）、底部 1 接口（正底中央 y=0）；
 * - 每个接口法兰实时依据 TankPortConfig 模式切换为工业蓝（输入）/ 琥珀橙（输出）/ 暗灰盲板（禁用）。
 */
public final class IndustrialTankRenderer implements BlockEntityRenderer<IndustrialTankBlockEntity> {
    private static final ResourceLocation SHELL =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_shell.png");
    private static final ResourceLocation END =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_end.png");
    private static final ResourceLocation SUPPORT =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_support.png");
    private static final ResourceLocation TRIM =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_trim.png");
    private static final ResourceLocation PORT_INPUT =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_input.png");
    private static final ResourceLocation PORT_OUTPUT =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_output.png");
    private static final ResourceLocation PORT_NONE =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "textures/block/industrial_tank_none.png");

    private static final int BARREL_SEGMENTS = 16;
    private static final int DOME_SEGMENTS = 12;
    private static final float CENTER_Y = 24.0F;
    private static final float BARREL_R = 14.8F;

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

        // === 1. 主卧式大圆筒罐体（V 半圈镜像使安全黄腰线笔直贯穿前后双腰） ===
        VertexConsumer shell = buffers.getBuffer(RenderType.entityCutoutNoCull(SHELL));
        horizontalBarrel(shell, transform, -28.0F, 28.0F, BARREL_R, packedLight, packedOverlay);

        // === 2. 两端四阶饱满碟形球冠封头 + 顶部膨胀圆柱穹顶 ===
        VertexConsumer end = buffers.getBuffer(RenderType.entityCutoutNoCull(END));
        renderDomedEnd(end, transform, -1, packedLight, packedOverlay);
        renderDomedEnd(end, transform, 1, packedLight, packedOverlay);
        verticalCylinder(end, transform, 0.0F, 0.0F, 37.6F, 43.8F, 6.6F, DOME_SEGMENTS, packedLight, packedOverlay);
        verticalDisk(end, transform, 0.0F, 0.0F, 43.8F, 6.6F, 1, DOME_SEGMENTS, packedLight, packedOverlay);

        // === 3. 两座落地鞍形工业钢支架（外移至 ±25.2 为正面/背面双接口留出宽敞工位） + 底部集液歧管 ===
        VertexConsumer support = buffers.getBuffer(RenderType.entityCutoutNoCull(SUPPORT));
        for (float cx : new float[]{-25.2F, 25.2F}) {
            // 左右双锚固地脚板（稳稳贴合地面 Y = 0.0）
            box(support, transform, cx - 3.4F, 0.0F, -14.5F, cx + 3.4F, 1.8F, -6.8F, packedLight, packedOverlay);
            box(support, transform, cx - 3.4F, 0.0F, 6.8F, cx + 3.4F, 1.8F, 14.5F, packedLight, packedOverlay);
            // 左右两根主承重立柱（托住罐腹两侧弧面）
            box(support, transform, cx - 2.5F, 1.8F, -13.2F, cx + 2.5F, 15.2F, -9.2F, packedLight, packedOverlay);
            box(support, transform, cx - 2.5F, 1.8F, 9.2F, cx + 2.5F, 15.2F, 13.2F, packedLight, packedOverlay);
            // 底部防倾拉梁
            box(support, transform, cx - 1.2F, 2.2F, -9.2F, cx + 1.2F, 3.8F, 9.2F, packedLight, packedOverlay);
            // 上部鞍形托腹横梁与内阶梯弧托
            box(support, transform, cx - 2.5F, 7.2F, -9.2F, cx + 2.5F, 9.8F, 9.2F, packedLight, packedOverlay);
            box(support, transform, cx - 2.2F, 9.8F, -11.5F, cx + 2.2F, 12.8F, -7.8F, packedLight, packedOverlay);
            box(support, transform, cx - 2.2F, 9.8F, 7.8F, cx + 2.2F, 12.8F, 11.5F, packedLight, packedOverlay);
            // 与支架垂直贯通的环罐紧箍钢带
            horizontalBarrelStrap(support, transform, cx - 1.1F, cx + 1.1F, BARREL_R + 0.45F, packedLight, packedOverlay);
        }
        // 中央独立底阀箱（仅服务正底 BOTTOM 接口垂直直入罐底，绝不横向一分为二）
        box(support, transform, -4.5F, 4.5F, -4.5F, 4.5F, 10.6F, 4.5F, packedLight, packedOverlay);
        // 4 个侧口（前左/前右/后左/后右）各自独立短弯管直插罐腹圆筒，与对应法兰一一直连，绝不汇管分叉
        for (float px : new float[]{-16.0F, 16.0F}) {
            // 正面侧口独立直连罐腹：水平接入段 + 垂直直插罐腹段 + 焊口加固法兰环 + 接地支墩
            box(support, transform, px - 2.6F, 5.4F, -14.5F, px + 2.6F, 10.6F, -6.8F, packedLight, packedOverlay);
            box(support, transform, px - 2.6F, 5.4F, -11.5F, px + 2.6F, 16.2F, -6.8F, packedLight, packedOverlay);
            box(support, transform, px - 3.2F, 10.4F, -12.0F, px + 3.2F, 12.2F, -6.3F, packedLight, packedOverlay);
            box(support, transform, px - 2.2F, 0.0F, -18.5F, px + 2.2F, 3.6F, -15.0F, packedLight, packedOverlay);

            // 背面侧口对称独立直连罐腹
            box(support, transform, px - 2.6F, 5.4F, 6.8F, px + 2.6F, 10.6F, 14.5F, packedLight, packedOverlay);
            box(support, transform, px - 2.6F, 5.4F, 6.8F, px + 2.6F, 16.2F, 11.5F, packedLight, packedOverlay);
            box(support, transform, px - 3.2F, 10.4F, 6.3F, px + 3.2F, 12.2F, 12.0F, packedLight, packedOverlay);
            box(support, transform, px - 2.2F, 0.0F, 15.0F, px + 2.2F, 3.6F, 18.5F, packedLight, packedOverlay);
        }

        // 罐侧双面液位视镜金属外框（正面 -Z / 背面 +Z）
        for (float sz : new float[]{-15.25F, 14.55F}) {
            box(support, transform, 8.5F, 16.0F, sz, 13.5F, 32.0F, sz + 0.7F, packedLight, packedOverlay);
        }

        // === 4. 顶部人孔盖环、安全阀、顶部走台护栏与正面居中落地钢爬梯 ===
        VertexConsumer trim = buffers.getBuffer(RenderType.entityCutoutNoCull(TRIM));
        verticalCylinder(trim, transform, 0.0F, 0.0F, 43.4F, 44.4F, 7.25F, DOME_SEGMENTS, packedLight, packedOverlay);
        verticalDisk(trim, transform, 0.0F, 0.0F, 44.4F, 7.25F, 1, DOME_SEGMENTS, packedLight, packedOverlay);
        // 高压泄压安全阀立管（移至圆顶偏侧，给中央顶部接口法兰留出正中位置）
        box(trim, transform, 4.6F, 43.6F, -3.6F, 6.2F, 46.5F, -2.0F, packedLight, packedOverlay);

        // 顶部检修走台板 + 安全护栏
        box(trim, transform, -24.0F, 39.0F, -6.2F, -6.5F, 40.0F, 6.2F, packedLight, packedOverlay);
        box(trim, transform, 6.5F, 39.0F, -6.2F, 24.0F, 40.0F, 6.2F, packedLight, packedOverlay);
        box(trim, transform, -7.2F, 39.0F, -7.4F, 7.2F, 40.0F, -5.8F, packedLight, packedOverlay);
        box(trim, transform, -7.2F, 39.0F, 5.8F, 7.2F, 40.0F, 7.4F, packedLight, packedOverlay);
        for (float rz : new float[]{-6.0F, 5.2F}) {
            box(trim, transform, -24.0F, 45.0F, rz, 24.0F, 45.8F, rz + 0.8F, packedLight, packedOverlay);
            box(trim, transform, -24.0F, 42.3F, rz, 24.0F, 43.0F, rz + 0.8F, packedLight, packedOverlay);
            for (float px : new float[]{-24.0F, -14.0F, -6.8F, 6.0F, 13.2F, 23.2F}) {
                box(trim, transform, px, 40.0F, rz, px + 0.8F, 45.4F, rz + 0.8F, packedLight, packedOverlay);
            }
        }
        for (float ex : new float[]{-24.0F, 23.2F}) {
            box(trim, transform, ex, 45.0F, -6.0F, ex + 0.8F, 45.8F, 6.0F, packedLight, packedOverlay);
        }

        // 正面正中央落地直通罐顶钢爬梯（位于左右双正面接口之间，对称利落不挡管道）
        box(trim, transform, -2.6F, 0.0F, -15.6F, -1.7F, 40.0F, -14.7F, packedLight, packedOverlay);
        box(trim, transform, 1.7F, 0.0F, -15.6F, 2.6F, 40.0F, -14.7F, packedLight, packedOverlay);
        for (int rung = 0; rung < 8; rung++) {
            float ry = 4.0F + rung * 4.5F;
            box(trim, transform, -1.7F, ry, -15.5F, 1.7F, ry + 0.7F, -14.8F, packedLight, packedOverlay);
        }

        // === 5. 全部 6 个可自定义流体接口法兰（实时按当前模式呈现蓝/橙/暗灰盲板）===
        // 正面左 (x=+16, z=-24..-14.5) & 正面右 (x=-16, z=-24..-14.5)
        renderPortBox(buffers, transform, tank.getPortConfig().getMode(TankPortSlot.FRONT_LEFT),
                11.5F, 3.5F, -24.0F, 20.5F, 12.5F, -14.5F, packedLight, packedOverlay);
        renderPortBox(buffers, transform, tank.getPortConfig().getMode(TankPortSlot.FRONT_RIGHT),
                -20.5F, 3.5F, -24.0F, -11.5F, 12.5F, -14.5F, packedLight, packedOverlay);
        // 背面左 (x=+16, z=+14.5..+24) & 背面右 (x=-16, z=+14.5..+24)
        renderPortBox(buffers, transform, tank.getPortConfig().getMode(TankPortSlot.BACK_LEFT),
                11.5F, 3.5F, 14.5F, 20.5F, 12.5F, 24.0F, packedLight, packedOverlay);
        renderPortBox(buffers, transform, tank.getPortConfig().getMode(TankPortSlot.BACK_RIGHT),
                -20.5F, 3.5F, 14.5F, -11.5F, 12.5F, 24.0F, packedLight, packedOverlay);
        // 顶部中央接口 (x=0, y=44.2..48.0, z=0，齐平顶面无缝对接顶部管道)
        renderPortBox(buffers, transform, tank.getPortConfig().getMode(TankPortSlot.TOP),
                -4.5F, 44.2F, -4.5F, 4.5F, 48.0F, 4.5F, packedLight, packedOverlay);
        // 底部中央接口 (x=0, y=0.0..4.5, z=0，齐平底面无缝对接地下管道)
        renderPortBox(buffers, transform, tank.getPortConfig().getMode(TankPortSlot.BOTTOM),
                -4.5F, 0.0F, -4.5F, 4.5F, 4.5F, 4.5F, packedLight, packedOverlay);

        // === 6. 罐身前后双侧实时动态液位视镜内柱 ===
        renderSightGlassFluid(tank, transform, buffers, packedLight, packedOverlay);

        pose.popPose();
    }

    private static void renderPortBox(MultiBufferSource buffers, PoseStack.Pose transform, TankPortMode mode,
                                      float x0, float y0, float z0, float x1, float y1, float z1,
                                      int light, int overlay) {
        ResourceLocation tex = switch (mode) {
            case INPUT -> PORT_INPUT;
            case OUTPUT -> PORT_OUTPUT;
            case NONE -> PORT_NONE;
        };
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
        box(vc, transform, x0, y0, z0, x1, y1, z1, light, overlay);
    }

    private static void renderSightGlassFluid(IndustrialTankBlockEntity tank, PoseStack.Pose pose,
                                              MultiBufferSource buffers, int light, int overlay) {
        FluidStack fluid = tank.getTank().getFluid();
        float ratio = fluid.isEmpty() ? 0.0F
                : Mth.clamp((float) fluid.getAmount() / (float) IndustrialTankBlockEntity.CAPACITY, 0.04F, 1.0F);
        int argb = fluid.isEmpty() ? 0xFF141920
                : (IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid) | 0xFF000000);
        float fr = Math.min(1.0F, (((argb >> 16) & 255) / 255.0F) * 1.25F + 0.05F);
        float fg = Math.min(1.0F, (((argb >> 8) & 255) / 255.0F) * 1.25F + 0.05F);
        float fb = Math.min(1.0F, ((argb & 255) / 255.0F) * 1.25F + 0.05F);

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TRIM));
        float minY = 17.0F;
        float maxY = 31.0F;
        float fluidTop = minY + (maxY - minY) * ratio;

        tintedQuad(vc, pose, 9.5F, minY, -15.32F, 12.5F, minY, -15.32F, 12.5F, maxY, -15.32F, 9.5F, maxY, -15.32F,
                0, 0, -1, 0.14F, 0.17F, 0.21F, light, overlay);
        tintedQuad(vc, pose, 12.5F, minY, 15.32F, 9.5F, minY, 15.32F, 9.5F, maxY, 15.32F, 12.5F, maxY, 15.32F,
                0, 0, 1, 0.14F, 0.17F, 0.21F, light, overlay);

        if (ratio > 0.0F) {
            tintedQuad(vc, pose, 9.5F, minY, -15.38F, 12.5F, minY, -15.38F, 12.5F, fluidTop, -15.38F, 9.5F, fluidTop, -15.38F,
                    0, 0, -1, fr, fg, fb, light, overlay);
            tintedQuad(vc, pose, 12.5F, minY, 15.38F, 9.5F, minY, 15.38F, 9.5F, fluidTop, 15.38F, 12.5F, fluidTop, 15.38F,
                    0, 0, 1, fr, fg, fb, light, overlay);
        }
    }

    private static void horizontalBarrel(VertexConsumer consumer, PoseStack.Pose pose, float x0, float x1,
                                         float radius, int light, int overlay) {
        for (int i = 0; i < BARREL_SEGMENTS; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / BARREL_SEGMENTS);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / BARREL_SEGMENTS);
            float y0 = CENTER_Y + radius * Mth.cos(a0);
            float z0 = radius * Mth.sin(a0);
            float y1 = CENTER_Y + radius * Mth.cos(a1);
            float z1 = radius * Mth.sin(a1);
            float mid = (a0 + a1) * 0.5F;
            float ny = Mth.cos(mid);
            float nz = Mth.sin(mid);
            float shade = Mth.clamp(0.78F + ny * 0.20F + nz * 0.02F, 0.56F, 1.0F);
            float v0 = barrelV(i);
            float v1 = barrelV(i + 1);
            vertex(consumer, pose, x0, y0, z0, 0.0F, v0, 0, ny, nz, shade, light, overlay);
            vertex(consumer, pose, x0, y1, z1, 0.0F, v1, 0, ny, nz, shade, light, overlay);
            vertex(consumer, pose, x1, y1, z1, 2.0F, v1, 0, ny, nz, shade, light, overlay);
            vertex(consumer, pose, x1, y0, z0, 2.0F, v0, 0, ny, nz, shade, light, overlay);
        }
    }

    private static float barrelV(int segIndex) {
        int half = BARREL_SEGMENTS / 2;
        if (segIndex <= half) {
            return (float) segIndex / (float) half;
        }
        return (float) (BARREL_SEGMENTS - segIndex) / (float) half;
    }

    private static void horizontalBarrelStrap(VertexConsumer consumer, PoseStack.Pose pose, float x0, float x1,
                                              float radius, int light, int overlay) {
        for (int i = 0; i < BARREL_SEGMENTS; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / BARREL_SEGMENTS);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / BARREL_SEGMENTS);
            float y0 = CENTER_Y + radius * Mth.cos(a0);
            float z0 = radius * Mth.sin(a0);
            float y1 = CENTER_Y + radius * Mth.cos(a1);
            float z1 = radius * Mth.sin(a1);
            float mid = (a0 + a1) * 0.5F;
            float ny = Mth.cos(mid);
            float nz = Mth.sin(mid);
            float shade = Mth.clamp(0.75F + ny * 0.20F, 0.52F, 0.96F);
            vertex(consumer, pose, x0, y0, z0, 0.0F, 0.0F, 0, ny, nz, shade, light, overlay);
            vertex(consumer, pose, x0, y1, z1, 0.0F, 1.0F, 0, ny, nz, shade, light, overlay);
            vertex(consumer, pose, x1, y1, z1, 1.0F, 1.0F, 0, ny, nz, shade, light, overlay);
            vertex(consumer, pose, x1, y0, z0, 1.0F, 0.0F, 0, ny, nz, shade, light, overlay);
        }
    }

    private static void renderDomedEnd(VertexConsumer consumer, PoseStack.Pose pose, int sign, int light, int overlay) {
        float[] xs = {28.0F, 30.2F, 32.2F, 33.8F, 34.8F};
        float[] rs = {BARREL_R, 13.6F, 11.2F, 7.6F, 3.4F};
        for (int s = 0; s < xs.length - 1; s++) {
            float xA = sign * xs[s];
            float xB = sign * xs[s + 1];
            float rA = rs[s];
            float rB = rs[s + 1];
            for (int i = 0; i < BARREL_SEGMENTS; i++) {
                float a0 = (float) (Math.PI * 2.0D * i / BARREL_SEGMENTS);
                float a1 = (float) (Math.PI * 2.0D * (i + 1) / BARREL_SEGMENTS);
                float yA0 = CENTER_Y + rA * Mth.cos(a0), zA0 = rA * Mth.sin(a0);
                float yA1 = CENTER_Y + rA * Mth.cos(a1), zA1 = rA * Mth.sin(a1);
                float yB0 = CENTER_Y + rB * Mth.cos(a0), zB0 = rB * Mth.sin(a0);
                float yB1 = CENTER_Y + rB * Mth.cos(a1), zB1 = rB * Mth.sin(a1);
                float mid = (a0 + a1) * 0.5F;
                float ny = Mth.cos(mid) * 0.65F;
                float nz = Mth.sin(mid) * 0.65F;
                float nx = sign * 0.76F;
                float shade = Mth.clamp(0.78F + ny * 0.20F, 0.58F, 0.96F);
                // 整体平面投影 UV，整面封头无缝一体，绝不按扇区重复拼贴
                vertex(consumer, pose, xA, yA0, zA0, endU(zA0), endV(yA0), nx, ny, nz, shade, light, overlay);
                vertex(consumer, pose, xA, yA1, zA1, endU(zA1), endV(yA1), nx, ny, nz, shade, light, overlay);
                vertex(consumer, pose, xB, yB1, zB1, endU(zB1), endV(yB1), nx, ny, nz, shade, light, overlay);
                vertex(consumer, pose, xB, yB0, zB0, endU(zB0), endV(yB0), nx, ny, nz, shade, light, overlay);
            }
        }
        float tipX = sign * xs[xs.length - 1];
        float tipR = rs[rs.length - 1];
        for (int i = 0; i < BARREL_SEGMENTS; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / BARREL_SEGMENTS);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / BARREL_SEGMENTS);
            float y0 = CENTER_Y + tipR * Mth.cos(a0), z0 = tipR * Mth.sin(a0);
            float y1 = CENTER_Y + tipR * Mth.cos(a1), z1 = tipR * Mth.sin(a1);
            float shade = sign < 0 ? 0.84F : 0.88F;
            vertex(consumer, pose, tipX, CENTER_Y, 0.0F, 0.5F, 0.5F, sign, 0, 0, shade, light, overlay);
            vertex(consumer, pose, tipX, y0, z0, endU(z0), endV(y0), sign, 0, 0, shade, light, overlay);
            vertex(consumer, pose, tipX, y1, z1, endU(z1), endV(y1), sign, 0, 0, shade, light, overlay);
            vertex(consumer, pose, tipX, y1, z1, endU(z1), endV(y1), sign, 0, 0, shade, light, overlay);
        }
    }

    private static float endU(float z) {
        return Mth.clamp(0.5F + z / (BARREL_R * 2.0F), 0.02F, 0.98F);
    }

    private static float endV(float y) {
        return Mth.clamp(0.5F - (y - CENTER_Y) / (BARREL_R * 2.0F), 0.02F, 0.98F);
    }

    private static void verticalCylinder(VertexConsumer consumer, PoseStack.Pose pose, float cx, float cz,
                                         float y0, float y1, float radius, int segs, int light, int overlay) {
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / segs);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / segs);
            float x0 = cx + radius * Mth.cos(a0), z0 = cz + radius * Mth.sin(a0);
            float x1 = cx + radius * Mth.cos(a1), z1 = cz + radius * Mth.sin(a1);
            float mid = (a0 + a1) * 0.5F;
            float nx = Mth.cos(mid), nz = Mth.sin(mid);
            float shade = Mth.clamp(0.80F + nx * 0.10F + nz * 0.06F, 0.68F, 0.94F);
            vertex(consumer, pose, x0, y0, z0, 0.0F, 1.0F, nx, 0, nz, shade, light, overlay);
            vertex(consumer, pose, x1, y0, z1, 1.0F, 1.0F, nx, 0, nz, shade, light, overlay);
            vertex(consumer, pose, x1, y1, z1, 1.0F, 0.0F, nx, 0, nz, shade, light, overlay);
            vertex(consumer, pose, x0, y1, z0, 0.0F, 0.0F, nx, 0, nz, shade, light, overlay);
        }
    }

    private static void verticalDisk(VertexConsumer consumer, PoseStack.Pose pose, float cx, float cz,
                                     float y, float radius, int signY, int segs, int light, int overlay) {
        float shade = signY > 0 ? 0.95F : 0.60F;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / segs);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / segs);
            vertex(consumer, pose, cx, y, cz, 0.5F, 0.5F, 0, signY, 0, shade, light, overlay);
            vertex(consumer, pose, cx + radius * Mth.cos(a0), y, cz + radius * Mth.sin(a0),
                    0.5F + 0.5F * Mth.cos(a0), 0.5F + 0.5F * Mth.sin(a0), 0, signY, 0, shade, light, overlay);
            vertex(consumer, pose, cx + radius * Mth.cos(a1), y, cz + radius * Mth.sin(a1),
                    0.5F + 0.5F * Mth.cos(a1), 0.5F + 0.5F * Mth.sin(a1), 0, signY, 0, shade, light, overlay);
            vertex(consumer, pose, cx + radius * Mth.cos(a1), y, cz + radius * Mth.sin(a1),
                    0.5F + 0.5F * Mth.cos(a1), 0.5F + 0.5F * Mth.sin(a1), 0, signY, 0, shade, light, overlay);
        }
    }

    private static void box(VertexConsumer consumer, PoseStack.Pose pose,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            int light, int overlay) {
        quad(consumer, pose, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1, 0.80F, light, overlay);
        quad(consumer, pose, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, 0, 1, 0.72F, light, overlay);
        quad(consumer, pose, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1, 0, 0, 0.76F, light, overlay);
        quad(consumer, pose, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0, 0.76F, light, overlay);
        quad(consumer, pose, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0, 0.96F, light, overlay);
        quad(consumer, pose, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0, -1, 0, 0.52F, light, overlay);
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

    private static void tintedQuad(VertexConsumer consumer, PoseStack.Pose pose,
                                   float ax, float ay, float az, float bx, float by, float bz,
                                   float cx, float cy, float cz, float dx, float dy, float dz,
                                   float nx, float ny, float nz, float r, float g, float b, int light, int overlay) {
        tintedVertex(consumer, pose, ax, ay, az, 0.25F, 0.75F, nx, ny, nz, r, g, b, light, overlay);
        tintedVertex(consumer, pose, bx, by, bz, 0.75F, 0.75F, nx, ny, nz, r, g, b, light, overlay);
        tintedVertex(consumer, pose, cx, cy, cz, 0.75F, 0.25F, nx, ny, nz, r, g, b, light, overlay);
        tintedVertex(consumer, pose, dx, dy, dz, 0.25F, 0.25F, nx, ny, nz, r, g, b, light, overlay);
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

    private static void tintedVertex(VertexConsumer consumer, PoseStack.Pose pose,
                                     float x, float y, float z, float u, float v,
                                     float nx, float ny, float nz, float r, float g, float b,
                                     int light, int overlay) {
        consumer.addVertex(pose, x / 16.0F, y / 16.0F, z / 16.0F)
                .setColor(r, g, b, 1.0F)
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
