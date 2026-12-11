package net.nexium.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.projectile.TridentModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.nexium.Nexium;
import org.joml.Vector3fc;

/**
 * Draws the Nexium Trident in the hand with its own texture (vanilla's trident renderer is fixed to vanilla's texture). A thrown
 * trident is drawn by the thrown-trident entity renderer, which still uses vanilla's texture in flight.
 */
public final class NexiumTridentRenderer implements NoDataSpecialModelRenderer {
    private static final Identifier TEXTURE = Nexium.id("textures/entity/trident/nexium_trident.png");

    private final TridentModel model;

    public NexiumTridentRenderer(TridentModel model) {
        this.model = model;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean glint, int outline) {
        if (glint) {
            collector.submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entitySolidGlint(TEXTURE), light, overlay, outline);
        } else {
            collector.submitModel(model, Unit.INSTANCE, poseStack, TEXTURE, light, overlay, outline);
        }
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        model.root().getExtentsForGui(new PoseStack(), output);
    }

    /** The item definition's {@code {"type": "nexium:trident"}}. */
    public record Unbaked() implements NoDataSpecialModelRenderer.Unbaked {
        public static final Unbaked INSTANCE = new Unbaked();
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(INSTANCE);

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext context) {
            return new NexiumTridentRenderer(new TridentModel(context.entityModelSet().bakeLayer(ModelLayers.TRIDENT)));
        }
    }
}
