package torcherino.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import torcherino.Torcherino;
import torcherino.Selector;
import torcherino.block.entity.Targets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import java.util.BitSet;
import java.util.OptionalDouble;

/**
 * Draws the range outline for the torch the player sneak-clicked.
 *
 * Only the 12 edges are drawn. An earlier version also filled the bottom face with a translucent
 * quad, but under Iris/Oculus that quad flickers: it is a POSITION_COLOR draw, and Iris routes those
 * through its gbuffer pipeline whose vertex format does not match, so the result is unstable.
 * The lines use POSITION_COLOR_NORMAL, which Iris handles natively.
 */
@Mod.EventBusSubscriber(modid = Torcherino.MOD_ID, value = Dist.CLIENT)
public final class RangeOverlayRenderer extends RenderStateShard {
    private static final float RED = 0.33F;
    private static final float GREEN = 1.0F;
    private static final float BLUE = 0.33F;

    // Explicit RenderSystem.disableDepthTest() at batch flush + no depth write: visible through blocks, like 1.12.2.
    private static final RenderStateShard.DepthTestStateShard NO_DEPTH_TEST =
            new RenderStateShard.DepthTestStateShard("always", GL11.GL_ALWAYS);
    private static final RenderStateShard.WriteMaskStateShard COLOR_ONLY =
            new RenderStateShard.WriteMaskStateShard(true, false);
    private static final RenderStateShard.CullStateShard NO_CULL = new RenderStateShard.CullStateShard(false);

    private static final RenderType LINES = RenderType.create("torcherino_range_lines",
            DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getRendertypeLinesShader))
                    .setDepthTestState(NO_DEPTH_TEST)
                    .setWriteMaskState(COLOR_ONLY)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    private static RenderType marker(boolean through) {
        return RenderType.create("torcherino_marks_" + through, DefaultVertexFormat.POSITION_COLOR_NORMAL,
                VertexFormat.Mode.LINES, 4096, false, false, RenderType.CompositeState.builder()
                .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getRendertypeLinesShader))
                .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(3.5)))
                .setDepthTestState(through ? NO_DEPTH_TEST : new RenderStateShard.DepthTestStateShard("lequal", GL11.GL_LEQUAL))
                .setWriteMaskState(COLOR_ONLY).setCullState(NO_CULL).createCompositeState(false));
    }

    private static final RenderType VISIBLE = marker(false), THROUGH = marker(true);
    private static CompoundTag cached;
    private static BitSet base, delta;
    private static int[] indices;

    private static void drawSelection(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof Selector)) return;
        CompoundTag link = mc.player.getMainHandItem().getTagElement("Link");
        if (!Selector.here(mc.level, link)) return;
        if (cached != link) {
            cached = link;
            base = Targets.read(link, "Base");
            delta = Targets.read(link, "Delta");
            BitSet union = (BitSet) base.clone();
            union.or(delta);
            indices = union.stream().toArray();
        }
        BlockPos origin = BlockPos.of(link.getLong("Pos"));
        RenderType type = mc.player.isShiftKeyDown() ? THROUGH : VISIBLE;
        var buffers = mc.renderBuffers().bufferSource();
        var lines = buffers.getBuffer(type);
        PoseStack pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        LevelRenderer.renderLineBox(pose, lines, new AABB(origin).inflate(0.008), 0.12F, 0.52F, 1, 1);
        for (int i : indices) {
            AABB box = new AABB(Targets.position(origin, i)).inflate(0.004);
            if (!event.getFrustum().isVisible(box)) continue;
            boolean changed = delta.get(i);
            LevelRenderer.renderLineBox(pose, lines, box, changed ? 1 : 0.12F,
                    changed && base.get(i) ? 0.1F : 1, 0.12F, 1);
        }
        // DepthTestStateShard("always", 519) leaves depth test unchanged: toggle it explicitly around the flush.
        if (type == THROUGH) RenderSystem.disableDepthTest();
        buffers.endBatch(type);
        if (type == THROUGH) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
        }
        pose.popPose();
    }

    private RangeOverlayRenderer() {
        super("torcherino_overlay", () -> {}, () -> {});
    }

    /**
     * Iris/Oculus re-runs the level render hooks while building the shadow map. Drawing there leaks
     * the outline into the shadow map. Reflective so Oculus stays an optional dependency.
     */
    private static final java.util.function.BooleanSupplier IN_SHADOW_PASS = shadowPassProbe();

    private static java.util.function.BooleanSupplier shadowPassProbe() {
        try {
            Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object api = apiClass.getMethod("getInstance").invoke(null);
            java.lang.reflect.Method probe = apiClass.getMethod("isRenderingShadowPass");
            return () -> {
                try {
                    return (Boolean) probe.invoke(api);
                } catch (ReflectiveOperationException e) {
                    return false;
                }
            };
        } catch (Throwable ignored) {
            return () -> false;
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || IN_SHADOW_PASS.getAsBoolean()) {
            return;
        }
        drawSelection(event);
        if (!RangeDisplay.visible()) return;

        BlockPos pos = RangeDisplay.getPos();
        double x0 = pos.getX() - RangeDisplay.getXRange();
        double y0 = pos.getY() - RangeDisplay.getYRange();
        double z0 = pos.getZ() - RangeDisplay.getZRange();
        double x1 = pos.getX() + RangeDisplay.getXRange() + 1;
        double y1 = pos.getY() + RangeDisplay.getYRange() + 1;
        double z1 = pos.getZ() + RangeDisplay.getZRange() + 1;

        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);

        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        LevelRenderer.renderLineBox(poseStack, buffers.getBuffer(LINES), x0, y0, z0, x1, y1, z1, RED, GREEN, BLUE, 1.0F);
        RenderSystem.disableDepthTest();
        buffers.endBatch(LINES);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);

        poseStack.popPose();
    }
}
