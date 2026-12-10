package net.nexium.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.nexium.Nexium;
import net.nexium.temppad.TemppadDoorway;

/**
 * A Temppad doorway: a tall glowing portal like the time doors of the TVA, drawn as a see-through, full-bright panel (a ghost of a
 * block) with a bright edge, a light down the middle and slow bands of light drifting up through it. The one you open is green, the
 * one at the saved place (the return doorway) blue. It opens from a thin slit and fades out when it closes.
 */
public class TemppadDoorwayRenderer extends EntityRenderer<TemppadDoorway, TemppadDoorwayRenderer.State> {
    public static final Identifier TEXTURE = Nexium.id("textures/entity/temppad_doorway.png");
    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(TEXTURE);
    private static final RenderType GLOW = RenderTypes.lightning();
    private static final int FULL_BRIGHT = 0xF000F0;
    /** The panel is a grid of this many cells, each corner coloured by itself, so the colours blend smoothly. */
    private static final int COLUMNS = 28, ROWS = 44;
    private static final float WIDTH = 1.0F, HEIGHT = 2.0F, DEPTH = 0.07F;

    public static class State extends EntityRenderState {
        float yaw;
        int kind;
        int closingSince = -1;
    }

    public TemppadDoorwayRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TemppadDoorway doorway, State state, float partialTick) {
        super.extractRenderState(doorway, state, partialTick);
        state.yaw = doorway.getYRot();
        state.kind = doorway.kind();
        state.closingSince = doorway.closingSince();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float age = state.ageInTicks;
        float open = Math.min(1.0F, age / TemppadDoorway.FADE_TICKS);
        if (state.closingSince >= 0) open = Math.min(open, 1.0F - Math.min(1.0F, (age - state.closingSince) / TemppadDoorway.FADE_TICKS));
        if (open <= 0.0F) return;
        float time = age;
        int kind = state.kind;
        float opening = open;
        poseStack.pushPose();
        // A doorway faces the way its yaw says (a south-facing one has yaw 0)
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        // A faint second panel just behind the main one, with its own drifting light, gives the doorway some depth like a ghost block
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> {
            draw(pose, buffer, time + 53.0F, kind, opening, false, -DEPTH, 0.3F);
            draw(pose, buffer, time, kind, opening, false, 0.0F, 1.0F);
        });
        // The light the doorway gives off, added on top of the panel
        collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> draw(pose, buffer, time, kind, opening, true, 0.0F, 1.0F));
        poseStack.popPose();
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** The panel (or, with {@code glow}, the light it gives off) and its frame. */
    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, float time, int kind, float open, boolean glow, float z, float strength) {
        // Opens as a bright slit that grows tall, then wide; closes the same way back
        float tall = smooth(0.0F, 0.55F, open);
        float wide = 0.06F + 0.94F * smooth(0.3F, 1.0F, open);
        float fade = Math.min(1.0F, open * 2.0F);
        // A flash of light as the doorway finishes unfolding (and as it starts to fold up again)
        float flash = Math.max(0.0F, 1.0F - Math.abs(open - 0.72F) / 0.28F);
        // Each cell is drawn facing both ways, so the doorway shows from either side
        for (int side = 0; side < (glow ? 1 : 2); side++) {
            for (int row = 0; row < ROWS; row++) {
                float w0 = row / (float) ROWS, w1 = (row + 1) / (float) ROWS;
                for (int col = 0; col < COLUMNS; col++) {
                    float u0 = -1.0F + 2.0F * col / COLUMNS, u1 = -1.0F + 2.0F * (col + 1) / COLUMNS;
                    if (side == 0) {
                        vertex(pose, buffer, u0, w0, wide, tall, time, kind, fade, glow, z, strength, flash);
                        vertex(pose, buffer, u1, w0, wide, tall, time, kind, fade, glow, z, strength, flash);
                        vertex(pose, buffer, u1, w1, wide, tall, time, kind, fade, glow, z, strength, flash);
                        vertex(pose, buffer, u0, w1, wide, tall, time, kind, fade, glow, z, strength, flash);
                    } else {
                        vertex(pose, buffer, u0, w1, wide, tall, time, kind, fade, glow, z, strength, flash);
                        vertex(pose, buffer, u1, w1, wide, tall, time, kind, fade, glow, z, strength, flash);
                        vertex(pose, buffer, u1, w0, wide, tall, time, kind, fade, glow, z, strength, flash);
                        vertex(pose, buffer, u0, w0, wide, tall, time, kind, fade, glow, z, strength, flash);
                    }
                }
            }
        }
        if (!glow && strength >= 1.0F) frame(pose, buffer, wide, tall, kind, fade, time);
    }

    /** The bright edge of the doorway, a thin bar on each side. */
    private static void frame(PoseStack.Pose pose, VertexConsumer buffer, float wide, float tall, int kind, float fade, float time) {
        float halfW = 0.5F * WIDTH * wide, halfH = 0.5F * HEIGHT * tall, mid = HEIGHT * 0.5F, t = 0.05F;
        float pulse = 0.85F + 0.15F * Mth.sin(time * 0.25F);
        float r = kind == TemppadDoorway.RETURN ? 0.55F : 0.6F, g = kind == TemppadDoorway.RETURN ? 0.92F : 1.0F, b = kind == TemppadDoorway.RETURN ? 1.0F : 0.6F;
        int a = to255(0.95F * pulse * fade);
        float z = 0.004F;
        bar(pose, buffer, -halfW, mid - halfH, -halfW + t, mid + halfH, z, r, g, b, a);
        bar(pose, buffer, halfW - t, mid - halfH, halfW, mid + halfH, z, r, g, b, a);
        bar(pose, buffer, -halfW, mid + halfH - t, halfW, mid + halfH, z, r, g, b, a);
        bar(pose, buffer, -halfW, mid - halfH, halfW, mid - halfH + t, z, r, g, b, a);
    }

    private static void bar(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float x1, float y1, float z, float r, float g, float b, int a) {
        float[][] front = {{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}};
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 4; i++) {
                float[] c = front[side == 0 ? i : 3 - i];
                buffer.addVertex(pose, c[0], c[1], z).setColor(to255(r), to255(g), to255(b), a)
                        .setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
            }
        }
    }

    /** One corner of the grid: its place on the panel, coloured by how bright the portal is there. */
    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float u, float w, float wide, float tall, float time, int kind, float fade, boolean glow, float z, float strength, float flash) {
        float v = w * 2.0F - 1.0F;
        // How near the edge: a rounded rectangle, so the corners glow a little less than the sides
        float edge = Math.max(Math.abs(u), Math.abs(v));
        float corner = (float) Math.sqrt((u * u + v * v) / 2.0);
        float rim = smooth(0.55F, 1.0F, edge * 0.8F + corner * 0.2F);
        float swirl = 0.5F + 0.5F * Mth.sin(time * 0.18F + w * 8.0F + 2.2F * Mth.sin(u * 2.5F + time * 0.07F));
        float bands = 0.5F + 0.5F * Mth.sin(-time * 0.11F + w * 13.0F - u * 4.0F);
        // Thin bright streaks of light that bend and drift upward
        float streak = (float) Math.pow(0.5F + 0.5F * Mth.sin(u * 15.0F + 1.8F * Mth.sin(w * 5.0F - time * 0.16F) + time * 0.04F), 7.0);
        float beam = (float) Math.exp(-u * u * 5.0F) * (0.7F + 0.3F * Mth.sin(time * 0.1F));
        float bright = Mth.clamp(0.2F * swirl + 0.35F * streak + 0.3F * beam + 0.6F * rim + 0.5F * flash, 0.0F, 1.0F);
        float r, g, b;
        if (kind == TemppadDoorway.RETURN) {
            r = Mth.lerp(bright, 0.12F, 0.7F); g = Mth.lerp(bright, 0.6F, 0.97F); b = 1.0F;
        } else {
            r = Mth.lerp(bright, 0.1F, 0.65F); g = 1.0F; b = Mth.lerp(bright, 0.3F, 0.7F);
        }
        float alpha = glow ? (0.05F + 0.42F * rim + 0.12F * beam + 0.12F * streak) * 0.8F * (1.0F + 2.0F * flash) * fade
                : (0.12F + 0.08F * swirl + 0.04F * bands + 0.12F * streak + 0.06F * beam + 0.3F * rim) * (1.0F + 0.8F * flash) * fade * strength;
        float x = u * 0.5F * WIDTH * wide;
        float y = HEIGHT * 0.5F + v * 0.5F * HEIGHT * tall;
        var vertex = buffer.addVertex(pose, x, y, z).setColor(to255(r), to255(g), to255(b), to255(Mth.clamp(alpha, 0.0F, 0.95F)));
        if (!glow) vertex.setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
    }

    private static int to255(float f) {
        return Mth.clamp((int) (f * 255.0F + 0.5F), 0, 255);
    }
}
