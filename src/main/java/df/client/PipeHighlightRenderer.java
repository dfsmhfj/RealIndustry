package df.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import df.RealIndustry;
import df.block.IndustrialPipeBlock;
import df.block.PipeConnection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.common.Tags;

/**
 * Mekanism 风格管道分部位高亮线框渲染器：
 * 手持扳手瞄准管道且未潜行时，根据 Sub-hitbox 射线检测结果仅高亮当前准星指中的连接臂或中心核心，
 * 并按模式呈现蓝（抽取）/ 橙红（推入）/ 青白（普通）/ 冷灰（中心核心不可切换）清晰色标。
 */
@EventBusSubscriber(modid = RealIndustry.MODID, value = Dist.CLIENT)
public final class PipeHighlightRenderer {

    private PipeHighlightRenderer() {
    }

    @SubscribeEvent
    public static void onRenderBlockHighlight(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || player.isShiftKeyDown()) {
            return;
        }
        boolean holdingWrench = player.getMainHandItem().is(Tags.Items.TOOLS_WRENCH)
                || player.getOffhandItem().is(Tags.Items.TOOLS_WRENCH);
        if (!holdingWrench) {
            return;
        }

        BlockHitResult target = event.getTarget();
        BlockPos pos = target.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof IndustrialPipeBlock)) {
            return;
        }

        PipeConnection[] conns = IndustrialPipeBlock.resolveConnections(state, level, pos);
        Direction hitArm = IndustrialPipeBlock.rayTraceArm(state, level, pos, player, target.getLocation());

        VoxelShape shape;
        float r, g, b, a;
        if (hitArm != null) {
            PipeConnection mode = conns[hitArm.ordinal()];
            shape = IndustrialPipeBlock.getArmShape(hitArm, mode);
            switch (mode) {
                case PULL -> {
                    r = 0.24F; g = 0.72F; b = 1.0F; a = 0.95F;
                }
                case PUSH -> {
                    r = 1.0F; g = 0.45F; b = 0.16F; a = 0.95F;
                }
                default -> {
                    r = 0.86F; g = 0.95F; b = 1.0F; a = 0.90F;
                }
            }
        } else {
            shape = IndustrialPipeBlock.getCoreShape(state, conns);
            r = 0.55F; g = 0.60F; b = 0.66F; a = 0.65F;
        }

        if (shape.isEmpty()) {
            return;
        }

        Vec3 cam = event.getCamera().getPosition();
        double ox = pos.getX() - cam.x;
        double oy = pos.getY() - cam.y;
        double oz = pos.getZ() - cam.z;

        PoseStack poseStack = event.getPoseStack();
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = event.getMultiBufferSource().getBuffer(RenderType.lines());

        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            float dx = (float) (x2 - x1);
            float dy = (float) (y2 - y1);
            float dz = (float) (z2 - z1);
            float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            if (len > 1.0E-6F) {
                dx /= len;
                dy /= len;
                dz /= len;
            }
            vc.addVertex(pose, (float) (x1 + ox), (float) (y1 + oy), (float) (z1 + oz))
                    .setColor(r, g, b, a)
                    .setNormal(pose, dx, dy, dz);
            vc.addVertex(pose, (float) (x2 + ox), (float) (y2 + oy), (float) (z2 + oz))
                    .setColor(r, g, b, a)
                    .setNormal(pose, dx, dy, dz);
        });

        event.setCanceled(true);
    }
}
